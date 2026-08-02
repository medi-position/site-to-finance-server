package com.example.site_to_finance_server.location.service;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.common.exception.DomainException;
import com.example.site_to_finance_server.finance.calculator.CapitalNeedCalculator;
import com.example.site_to_finance_server.finance.calculator.CostReference;
import com.example.site_to_finance_server.finance.calculator.FinanceMath;
import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import com.example.site_to_finance_server.location.CandidateZone;
import com.example.site_to_finance_server.location.LocationScoringResult;
import com.example.site_to_finance_server.location.dto.LocationAnalysisRequest;
import com.example.site_to_finance_server.location.dto.LocationAnalysisResponse;
import com.example.site_to_finance_server.location.dto.LocationReportSummary;
import com.example.site_to_finance_server.location.port.LocationScoringPort;
import com.example.site_to_finance_server.report.entity.LocationReport;
import com.example.site_to_finance_server.report.entity.SpecialtyCostReference;
import com.example.site_to_finance_server.report.repository.LocationReportRepository;
import com.example.site_to_finance_server.report.repository.SpecialtyCostReferenceRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 1 오케스트레이션. {@link LocationScoringPort}(현재는
 * {@link com.example.site_to_finance_server.location.port.FixtureLocationScoringAdapter})가
 * 내준 후보 전부를 각각 {@link LocationReport}로 저장해 후보별 report_id를 발급한다
 * (finance-spec.md 1절 "후보구역이 여러 개면 구역별로 report_id가 다르다" — 프론트가
 * Top-N 중 하나를 골라 그 report_id로 바로 Phase 2를 부를 수 있어야 한다).
 */
@Service
public class LocationAnalysisService {

    private static final int REPORT_TTL_HOURS = 24;

    private final LocationScoringPort locationScoringPort;
    private final LocationReportRepository locationReportRepository;
    private final SpecialtyCostReferenceRepository costReferenceRepository;
    private final FinanceAssumptions assumptions;
    private final CapitalNeedCalculator capitalNeedCalculator = new CapitalNeedCalculator();

    public LocationAnalysisService(
            LocationScoringPort locationScoringPort,
            LocationReportRepository locationReportRepository,
            SpecialtyCostReferenceRepository costReferenceRepository,
            FinanceAssumptions assumptions) {
        this.locationScoringPort = locationScoringPort;
        this.locationReportRepository = locationReportRepository;
        this.costReferenceRepository = costReferenceRepository;
        this.assumptions = assumptions;
    }

    @Transactional
    public LocationAnalysisResponse analyze(LocationAnalysisRequest request) {
        LocationScoringResult scoring = locationScoringPort.score(request.specialty(), request.preferredDistrict());

        if (scoring.candidates().isEmpty()) {
            return new LocationAnalysisResponse(scoring.heatmap(), List.of(), null);
        }

        List<CandidateZone> candidatesWithReportId = scoring.candidates().stream()
                .map(candidate -> candidate.withReportId(
                        persistLocationReport(request.specialty(), candidate).getReportId()))
                .toList();

        CandidateZone topCandidate = candidatesWithReportId.stream()
                .filter(c -> c.rank() == 1)
                .findFirst()
                .orElse(candidatesWithReportId.get(0));

        String text = buildDiagnosisText(request, topCandidate);
        LocationReportSummary summary =
                new LocationReportSummary(topCandidate.reportId(), "template", text, Instant.now());

        return new LocationAnalysisResponse(scoring.heatmap(), candidatesWithReportId, summary);
    }

    private LocationReport persistLocationReport(Specialty specialty, CandidateZone candidate) {
        validateRevenueRange(candidate);
        Instant now = Instant.now();
        LocationReport report = new LocationReport(
                UUID.randomUUID(),
                specialty,
                candidate.revMonthMin(),
                candidate.revMonthMax(),
                candidate.survival5y(),
                candidate.pd1y(),
                candidate.survPct(),
                candidate.depositEst(),
                candidate.zoneId(),
                candidate.lat(),
                candidate.lng(),
                now,
                now.plus(REPORT_TTL_HOURS, ChronoUnit.HOURS));
        return locationReportRepository.save(report);
    }

    /**
     * finance-spec.md 5장 — {@code rev_month_min/max}는 재무 체인 전체가 의존하는
     * 값이라 누락·역전·0 이하를 폴백 없이 400으로 거부한다. 인터페이스①은 원래 AI
     * 모듈 응답을 검증하는 규칙이지만, 이 서비스에서 그 값을 만드는 게
     * {@link com.example.site_to_finance_server.location.port.StaticDatasetLocationScoringAdapter}이므로
     * 여기서 같은 규칙을 적용한다 — 데이터셋 품질 문제가 있어도 조용히 넘어가지 않는다.
     */
    private void validateRevenueRange(CandidateZone candidate) {
        BigDecimal min = candidate.revMonthMin();
        BigDecimal max = candidate.revMonthMax();
        if (min == null || max == null || min.compareTo(BigDecimal.ZERO) <= 0 || max.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException("rev_month_min/max가 누락되었거나 0 이하입니다: " + candidate.zoneId());
        }
        if (min.compareTo(max) > 0) {
            throw new DomainException("rev_month_min이 rev_month_max보다 큽니다: " + candidate.zoneId());
        }
    }

    /** budget은 계산에 안 쓰고, 여기 진단문 생성(적합성 안내)에만 참고로 쓴다. */
    private String buildDiagnosisText(LocationAnalysisRequest request, CandidateZone topCandidate) {
        StringBuilder text = new StringBuilder();
        text.append(topCandidate.dongName())
                .append(" 지역이 ")
                .append(request.specialty().label())
                .append(" 개원 후보 1순위로 산출되었습니다. 진료과 내 생존확률 백분위 상위 ")
                .append(percentileDescription(topCandidate.survPct()))
                .append("%에 해당합니다.");

        if (request.budget() != null) {
            BigDecimal totalNeed = estimateTotalNeed(request.specialty());
            if (totalNeed != null) {
                text.append(' ');
                if (request.budget().compareTo(totalNeed) >= 0) {
                    text.append("입력하신 예산(")
                            .append(FinanceMath.roundMoney(request.budget()))
                            .append("만원)으로 개원이 가능한 범위입니다(예상 총소요 ")
                            .append(FinanceMath.roundMoney(totalNeed))
                            .append("만원).");
                } else {
                    text.append("입력하신 예산(")
                            .append(FinanceMath.roundMoney(request.budget()))
                            .append("만원)이 예상 총소요(")
                            .append(FinanceMath.roundMoney(totalNeed))
                            .append("만원)보다 적어 추가 조달 계획이 필요합니다.");
                }
            }
        }
        return text.toString();
    }

    private String percentileDescription(BigDecimal survPct) {
        if (survPct == null) {
            return "정보 없음";
        }
        BigDecimal percentileFromTop = BigDecimal.valueOf(100).subtract(survPct.multiply(BigDecimal.valueOf(100)));
        return FinanceMath.roundMoney(percentileFromTop).toPlainString();
    }

    private BigDecimal estimateTotalNeed(Specialty specialty) {
        return costReferenceRepository.findById(specialty)
                .map(this::toTotalNeed)
                .orElse(null);
    }

    private BigDecimal toTotalNeed(SpecialtyCostReference costRef) {
        CostReference cost = new CostReference(
                costRef.getInteriorRaw(), costRef.getEquipRaw(), costRef.getKInterior(), costRef.getKEquip());
        // 픽스처 어댑터가 늘 10,000을 주므로 여기서도 동일 고정치를 쓴다(실 연동 전 임시).
        CapitalNeedCalculator.Result result = capitalNeedCalculator.calculate(
                cost, BigDecimal.valueOf(10000), assumptions.getPermitEtc(), assumptions.getWorkingCapital(), true);
        return result.totalNeed();
    }
}
