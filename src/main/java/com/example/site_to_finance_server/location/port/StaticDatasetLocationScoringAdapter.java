package com.example.site_to_finance_server.location.port;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.location.CandidateZone;
import com.example.site_to_finance_server.location.FactorContribution;
import com.example.site_to_finance_server.location.HeatmapPoint;
import com.example.site_to_finance_server.location.LocationScoringResult;
import com.example.site_to_finance_server.report.entity.LocationScorePoint;
import com.example.site_to_finance_server.report.repository.LocationScorePointRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * {@link LocationScoringPort}의 실제 구현 — {@link LocationScoreDatasetLoader}가
 * 적재한 정적 데이터셋({@code location_score_point})을 조회한다.
 *
 * <p>후보구역 선정은 location-spec.md 3절 규칙 그대로다: 행정동별 {@code surv_pct}
 * 최고 격자 1개로 축약한 뒤 상위 N개. 히트맵 {@code composite_score}(0~100)는
 * {@code surv_pct}(0~1)를 100배 한 값이다.
 */
@Component
public class StaticDatasetLocationScoringAdapter implements LocationScoringPort {

    private static final int TOP_N = 5;

    private final LocationScorePointRepository repository;
    private final ObjectMapper objectMapper;

    public StaticDatasetLocationScoringAdapter(LocationScorePointRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public LocationScoringResult score(Specialty specialty, String preferredDistrict) {
        List<LocationScorePoint> points = repository.findBySpecialty(specialty);

        List<HeatmapPoint> heatmap = points.stream()
                .map(p -> new HeatmapPoint(p.getLat(), p.getLng(), p.getSurvPct().multiply(BigDecimal.valueOf(100))))
                .toList();

        List<LocationScorePoint> filtered = filterByDistrict(points, preferredDistrict);
        List<CandidateZone> candidates = topCandidatesByDong(filtered);

        return new LocationScoringResult(heatmap, candidates);
    }

    private List<LocationScorePoint> filterByDistrict(List<LocationScorePoint> points, String preferredDistrict) {
        if (preferredDistrict == null || preferredDistrict.isBlank()) {
            return points;
        }
        String needle = preferredDistrict.trim();
        return points.stream().filter(p -> p.getDongName().contains(needle)).toList();
    }

    /** 행정동별 surv_pct 최고 격자 1개만 남긴 뒤, surv_pct 내림차순 상위 N개. */
    private List<CandidateZone> topCandidatesByDong(List<LocationScorePoint> points) {
        Map<String, LocationScorePoint> bestPerDong = new LinkedHashMap<>();
        for (LocationScorePoint point : points) {
            bestPerDong.merge(
                    point.getDongName(), point,
                    (a, b) -> a.getSurvPct().compareTo(b.getSurvPct()) >= 0 ? a : b);
        }

        List<LocationScorePoint> ranked = bestPerDong.values().stream()
                .sorted(Comparator.comparing(LocationScorePoint::getSurvPct).reversed())
                .limit(TOP_N)
                .toList();

        List<CandidateZone> candidates = new ArrayList<>();
        int rank = 1;
        for (LocationScorePoint point : ranked) {
            candidates.add(toCandidateZone(point, rank++));
        }
        return candidates;
    }

    private CandidateZone toCandidateZone(LocationScorePoint point, int rank) {
        return new CandidateZone(
                point.getZoneId(),
                rank,
                point.getLat(),
                point.getLng(),
                point.getDongName(),
                point.getSurvival5y(),
                point.getPd1y(),
                point.getSurvPct(),
                point.getRevMonthMin(),
                point.getRevMonthMax(),
                point.getDepositEst(),
                parseFactors(point.getFactorsJson()),
                null);
    }

    private List<FactorContribution> parseFactors(String factorsJson) {
        if (factorsJson == null || factorsJson.isBlank()) {
            return List.of();
        }
        FactorContribution[] factors = objectMapper.readValue(factorsJson, FactorContribution[].class);
        return List.of(factors);
    }
}
