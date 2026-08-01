package com.example.site_to_finance_server.report.service;

import com.example.site_to_finance_server.common.exception.DomainException;
import com.example.site_to_finance_server.common.exception.ReportNotFoundException;
import com.example.site_to_finance_server.finance.calculator.CapitalNeedCalculator;
import com.example.site_to_finance_server.finance.calculator.CostReference;
import com.example.site_to_finance_server.finance.calculator.DscrCalculator;
import com.example.site_to_finance_server.finance.calculator.FinanceMath;
import com.example.site_to_finance_server.finance.calculator.FundingLimitCalculator;
import com.example.site_to_finance_server.finance.calculator.ReasonsAssembler;
import com.example.site_to_finance_server.finance.calculator.RepaymentCalculator;
import com.example.site_to_finance_server.finance.calculator.SinboGuaranteeCalculator;
import com.example.site_to_finance_server.finance.calculator.WaterfallAllocationCalculator;
import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import com.example.site_to_finance_server.report.dto.FinanceReportRequest;
import com.example.site_to_finance_server.report.dto.FinanceReportResponse;
import com.example.site_to_finance_server.report.entity.FinanceReport;
import com.example.site_to_finance_server.report.entity.LocationReport;
import com.example.site_to_finance_server.report.entity.RegionRegulation;
import com.example.site_to_finance_server.report.entity.SpecialtyCostReference;
import com.example.site_to_finance_server.report.repository.FinanceReportRepository;
import com.example.site_to_finance_server.report.repository.LocationReportRepository;
import com.example.site_to_finance_server.report.repository.RegionRegulationRepository;
import com.example.site_to_finance_server.report.repository.SpecialtyCostReferenceRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 2 오케스트레이션 — finance-spec.md 4장 1~6단계 계산기를 순서대로 호출해
 * {@link FinanceReport}로 조립·저장한다. 계산기 자체(finance/calculator/**)는 여전히
 * Spring 의존성이 없는 순수 함수이고, 이 서비스가 그 경계 바깥에서 DB·설정과 이어준다.
 */
@Service
public class FinanceReportService {

    private final LocationReportRepository locationReportRepository;
    private final SpecialtyCostReferenceRepository costReferenceRepository;
    private final RegionRegulationRepository regionRegulationRepository;
    private final FinanceReportRepository financeReportRepository;
    private final FinanceAssumptions assumptions;

    private final CapitalNeedCalculator capitalNeedCalculator = new CapitalNeedCalculator();
    private final FundingLimitCalculator fundingLimitCalculator = new FundingLimitCalculator();
    private final SinboGuaranteeCalculator sinboGuaranteeCalculator = new SinboGuaranteeCalculator();
    private final WaterfallAllocationCalculator waterfallAllocationCalculator = new WaterfallAllocationCalculator();
    private final RepaymentCalculator repaymentCalculator = new RepaymentCalculator();
    private final DscrCalculator dscrCalculator = new DscrCalculator();
    private final ReasonsAssembler reasonsAssembler = new ReasonsAssembler();

    public FinanceReportService(
            LocationReportRepository locationReportRepository,
            SpecialtyCostReferenceRepository costReferenceRepository,
            RegionRegulationRepository regionRegulationRepository,
            FinanceReportRepository financeReportRepository,
            FinanceAssumptions assumptions) {
        this.locationReportRepository = locationReportRepository;
        this.costReferenceRepository = costReferenceRepository;
        this.regionRegulationRepository = regionRegulationRepository;
        this.financeReportRepository = financeReportRepository;
        this.assumptions = assumptions;
    }

    @Transactional
    public FinanceReportResponse createReport(FinanceReportRequest request) {
        LocationReport locationReport = locationReportRepository.findById(request.reportId())
                .filter(report -> !report.isExpired(Instant.now()))
                .orElseThrow(() -> new ReportNotFoundException(request.reportId()));

        validate(request);

        SpecialtyCostReference costRef = costReferenceRepository.findById(request.specialty())
                .orElseThrow(() -> new IllegalStateException(
                        "COST_TABLE에 없는 진료과입니다: " + request.specialty() + " (8절 #7 enum 확정 필요)"));
        CostReference cost = new CostReference(
                costRef.getInteriorRaw(), costRef.getEquipRaw(), costRef.getKInterior(), costRef.getKEquip());

        BigDecimal opMargin = assumptions.getOpMargin().get(request.specialty());
        if (opMargin == null) {
            throw new IllegalStateException("OP_MARGIN 설정에 없는 진료과입니다: " + request.specialty());
        }

        boolean regionRegulated = resolveRegionRegulated(request);

        ChainOutput withInflation = runChain(request, locationReport, cost, opMargin, regionRegulated, true);
        ChainOutput withoutInflation = runChain(request, locationReport, cost, opMargin, regionRegulated, false);

        FinanceReport entity = assemble(request, locationReport, withInflation, withoutInflation);
        FinanceReport saved = financeReportRepository.save(entity);

        return FinanceReportResponse.from(saved, locationReport);
    }

    /** 담보 시 소재지·평가액 필수(5장 엣지케이스). 그 외는 전부 선택 필드라 여기서 막지 않는다. */
    private void validate(FinanceReportRequest request) {
        if (request.hasCollateral()
                && (request.collateralValue() == null
                        || request.collateralRegion() == null
                        || request.collateralRegion().isBlank())) {
            throw new DomainException(
                    "담보 제공 시 담보 평가액(collateral_value)과 담보물 소재지(collateral_region)는 필수입니다.");
        }
    }

    /**
     * region_regulation 매핑 테이블은 아직 시드 데이터가 없다(finance-spec.md 7절, 신규 작성
     * 대상). 담보물 소재지가 테이블에 없으면 LTV가 더 낮은 규제지역(40%)으로 보수적으로
     * 처리한다 — 실제 규제 여부를 확인하기 전까지 한도를 과다 산정하지 않기 위함.
     */
    private boolean resolveRegionRegulated(FinanceReportRequest request) {
        if (!request.hasCollateral()) {
            return false;
        }
        return regionRegulationRepository.findById(request.collateralRegion())
                .map(RegionRegulation::isRegulated)
                .orElse(true);
    }

    private record ChainOutput(
            CapitalNeedCalculator.Result capitalNeed,
            FundingLimitCalculator.Result fundingLimit,
            WaterfallAllocationCalculator.EffectiveCosts effectiveCosts,
            WaterfallAllocationCalculator.Result allocation,
            RepaymentCalculator.Result repayment,
            DscrCalculator.Result dscr) {
    }

    private ChainOutput runChain(
            FinanceReportRequest request,
            LocationReport locationReport,
            CostReference cost,
            BigDecimal opMargin,
            boolean regionRegulated,
            boolean applyInflation) {
        CapitalNeedCalculator.Result capitalNeed = capitalNeedCalculator.calculate(
                cost, locationReport.getDepositEst(), assumptions.getPermitEtc(), assumptions.getWorkingCapital(),
                applyInflation);

        FundingLimitCalculator.Result fundingLimit = fundingLimitCalculator.calculate(
                new FundingLimitCalculator.Input(
                        capitalNeed.totalNeed(),
                        request.equity(),
                        request.hasCollateral(),
                        regionRegulated,
                        request.collateralValue(),
                        request.income(),
                        request.cssGrade(),
                        request.existingCreditOrZero(),
                        locationReport.getRevMonthMin(),
                        locationReport.getRevMonthMax()),
                assumptions);

        BigDecimal guaranteeFeeRate = sinboGuaranteeCalculator.determineGuaranteeFeeRate(request.age(), assumptions);

        var effectiveCosts = new WaterfallAllocationCalculator.EffectiveCosts(
                assumptions.getRate().getMortgage(),
                assumptions.getRate().getSinboBank().add(guaranteeFeeRate),
                assumptions.getRate().getDoctorLoan());
        var limits = new WaterfallAllocationCalculator.ChannelLimits(
                fundingLimit.collateralLimit(), fundingLimit.sinboLimit(), fundingLimit.doctorLimit());
        WaterfallAllocationCalculator.Result allocation =
                waterfallAllocationCalculator.calculate(fundingLimit.fundGap(), limits, effectiveCosts);

        RepaymentCalculator.Result repayment = repaymentCalculator.calculate(
                new RepaymentCalculator.ChannelInput(
                        allocation.allocCollateral(), assumptions.getRate().getMortgage(),
                        assumptions.getTerm().getCollateralMonths(), assumptions.getGrace().getCollateralMonths()),
                new RepaymentCalculator.ChannelInput(
                        allocation.allocSinbo(), effectiveCosts.sinbo(),
                        assumptions.getTerm().getSinboMonths(), assumptions.getGrace().getSinboMonths()),
                new RepaymentCalculator.ChannelInput(
                        allocation.allocDoctor(), assumptions.getRate().getDoctorLoan(),
                        assumptions.getTerm().getDoctorMonths(), assumptions.getGrace().getDoctorMonths()));

        DscrCalculator.Result dscr = dscrCalculator.calculate(
                new DscrCalculator.Input(
                        locationReport.getRevMonthMin(),
                        locationReport.getRevMonthMax(),
                        opMargin,
                        BigDecimal.ZERO,
                        repayment.repayDuringGrace(),
                        repayment.repayAfterGrace(),
                        assumptions.getWorkingCapital(),
                        locationReport.getSurvPct()),
                assumptions);

        return new ChainOutput(capitalNeed, fundingLimit, effectiveCosts, allocation, repayment, dscr);
    }

    private FinanceReport assemble(
            FinanceReportRequest request,
            LocationReport locationReport,
            ChainOutput real,
            ChainOutput counterfactual) {
        boolean fullySelfFunded = real.fundingLimit().fundGap().compareTo(BigDecimal.ZERO) == 0;
        boolean fundingFeasible = real.allocation().unfundedAmount().compareTo(BigDecimal.ZERO) == 0;

        FinanceReport.Builder builder = FinanceReport.builder()
                .financeReportId(UUID.randomUUID())
                .locationReportId(locationReport.getReportId())
                .createdAt(Instant.now())
                .totalNeed(FinanceMath.roundMoney(real.capitalNeed().totalNeed()))
                .fundGap(FinanceMath.roundMoney(real.fundingLimit().fundGap()))
                .fullySelfFunded(fullySelfFunded)
                .allocCollateral(FinanceMath.roundMoney(real.allocation().allocCollateral()))
                .allocSinbo(FinanceMath.roundMoney(real.allocation().allocSinbo()))
                .allocDoctor(FinanceMath.roundMoney(real.allocation().allocDoctor()))
                .repayDuringGrace(FinanceMath.roundMoney(real.repayment().repayDuringGrace()))
                .repayAfterGrace(FinanceMath.roundMoney(real.repayment().repayAfterGrace()))
                .dscr(real.dscr().dscr())
                .dscrDisp(real.dscr().dscrDisplay())
                .grade(real.dscr().grade())
                .survGrade(real.dscr().survGrade())
                .combinedGrade(real.dscr().combinedGrade())
                .combinedReason(real.dscr().combinedReason())
                .runwayMonths(real.dscr().runwayMonths())
                .fundingFeasible(fundingFeasible)
                .unfundedAmount(FinanceMath.roundMoney(real.allocation().unfundedAmount()))
                .inflationComparison(buildInflationComparison(real, counterfactual))
                .revenueEstimateDisclaimer(SinboGuaranteeCalculator.Disclaimers.REVENUE_ESTIMATE_DISCLAIMER)
                .guaranteeShortfallRiskNote(SinboGuaranteeCalculator.Disclaimers.GUARANTEE_SHORTFALL_RISK_NOTE);

        if (real.allocation().weightedRate() != null) {
            builder.weightedRate(FinanceMath.roundRate(real.allocation().weightedRate()));
        }

        var reasons = reasonsAssembler.assemble(new ReasonsAssembler.Input(
                request.hasCollateral(),
                real.effectiveCosts(),
                real.allocation(),
                real.dscr(),
                locationReport.getRevMonthMin(),
                locationReport.getRevMonthMax(),
                assumptions.getOpMargin().get(request.specialty()),
                locationReport.getSurvPct(),
                real.capitalNeed(),
                counterfactual.capitalNeed(),
                counterfactual.dscr()));
        builder.reasonAllocationOrder(reasons.allocationOrder())
                .reasonDscr(reasons.dscrReason())
                .reasonFunding(reasons.funding())
                .reasonInflation(reasons.inflation())
                .reasonSurvival(reasons.survival());

        return builder.build();
    }

    /** 4장 1단계 "물가 보정 전후 비교" — 계산 결과를 바꾸지 않는 표시 전용 값. */
    private String buildInflationComparison(ChainOutput withInflation, ChainOutput withoutInflation) {
        String totalNeedPart = FinanceMath.roundMoney(withoutInflation.capitalNeed().totalNeed())
                + " → " + FinanceMath.roundMoney(withInflation.capitalNeed().totalNeed()) + "만원";
        String dscrPart = describeDscr(withoutInflation.dscr()) + " → " + describeDscr(withInflation.dscr());
        return totalNeedPart + " · DSCR " + dscrPart;
    }

    private String describeDscr(DscrCalculator.Result dscr) {
        String display = dscr.dscrDisplay() == null ? "N/A" : dscr.dscrDisplay().toPlainString();
        return display + "(" + dscr.grade() + ")";
    }
}
