package com.example.site_to_finance_server.location.port;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.location.CandidateZone;
import com.example.site_to_finance_server.location.FactorContribution;
import com.example.site_to_finance_server.location.HeatmapPoint;
import com.example.site_to_finance_server.location.LocationScoringResult;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * {@link LocationScoringPort}의 임시 구현. 실 연동 경로(Python 입지 모듈 호출 등)가
 * 아직 설계되지 않아서, 고정된 노원구 더미 5개 구역 + 작은 히트맵 격자를 반환한다.
 *
 * <p>⚠ 여기 있는 수치는 전부 가짜다 — 골든 케이스 값과 헷갈리지 않도록 일부러 다른
 * 값을 썼다. {@code zone_id}도 {@code "nowon-fixture-N"}으로 표기해 실제 SGIS 코드
 * (location-spec.md 3.1)와 구분되게 했다. 실 연동이 결정되면 이 클래스만 교체한다 —
 * {@link com.example.site_to_finance_server.location.service.LocationAnalysisService}
 * 이하는 이 어댑터가 무엇이든 몰라도 동작해야 한다.
 */
@Component
public class FixtureLocationScoringAdapter implements LocationScoringPort {

    private record ZoneSeed(String dongName, BigDecimal lat, BigDecimal lng) {
    }

    private static final List<ZoneSeed> ZONES = List.of(
            new ZoneSeed("상계6·7동", bd("37.6462"), bd("127.0594")),
            new ZoneSeed("공릉2동", bd("37.6250"), bd("127.0765")),
            new ZoneSeed("중계2·3동", bd("37.6395"), bd("127.0700")),
            new ZoneSeed("하계1동", bd("37.6350"), bd("127.0680")),
            new ZoneSeed("월계3동", bd("37.6180"), bd("127.0600")));

    @Override
    public LocationScoringResult score(Specialty specialty, String preferredDistrict) {
        List<ZoneSeed> filtered = filterByDistrict(preferredDistrict);
        return new LocationScoringResult(buildHeatmap(), buildCandidates(filtered));
    }

    private List<ZoneSeed> filterByDistrict(String preferredDistrict) {
        if (preferredDistrict == null || preferredDistrict.isBlank()) {
            return ZONES;
        }
        List<ZoneSeed> matched = ZONES.stream()
                .filter(zone -> zone.dongName().contains(preferredDistrict.trim()))
                .toList();
        // 픽스처 데이터가 5개뿐이라 매칭이 없으면 빈 목록 대신 전체를 반환한다
        // (실 연동에서는 진짜로 빈 결과가 나올 수 있다 — 이건 어댑터 한정 완화책).
        return matched.isEmpty() ? ZONES : matched;
    }

    private List<CandidateZone> buildCandidates(List<ZoneSeed> zones) {
        List<CandidateZone> candidates = new ArrayList<>();
        int rank = 1;
        for (ZoneSeed zone : zones) {
            BigDecimal survPct = bd("0.90").subtract(bd("0.15").multiply(bd(rank - 1)));
            BigDecimal survival5y = bd("0.88").subtract(bd("0.03").multiply(bd(rank - 1)));
            BigDecimal pd1y = bd("0.03").add(bd("0.01").multiply(bd(rank - 1)));
            BigDecimal revMonthMin = bd(3000 - (rank - 1) * 200);
            BigDecimal revMonthMax = revMonthMin.add(bd(1200));

            List<FactorContribution> factors = List.of(
                    new FactorContribution(
                            "comp_same_1000", "반경 1km 동일 진료과 경쟁",
                            bd(4 + rank), bd(-2.0 - rank * 0.5)),
                    new FactorContribution(
                            "log_pop_dong", "배후인구(로그)",
                            bd("9.5").subtract(bd("0.1").multiply(bd(rank))), bd(3.0 - rank * 0.3)),
                    new FactorContribution(
                            "C1_same_1000", "1km 내 동종 수",
                            bd(2 + rank), bd(-1.0 - rank * 0.2)));

            candidates.add(new CandidateZone(
                    "nowon-fixture-" + rank,
                    rank,
                    zone.lat(),
                    zone.lng(),
                    zone.dongName(),
                    survival5y,
                    pd1y,
                    survPct,
                    revMonthMin,
                    revMonthMax,
                    bd(10000),
                    factors));
            rank++;
        }
        return candidates;
    }

    private List<HeatmapPoint> buildHeatmap() {
        List<HeatmapPoint> points = new ArrayList<>();
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
                BigDecimal lat = bd("37.60").add(bd(row).multiply(bd("0.01")));
                BigDecimal lng = bd("127.05").add(bd(col).multiply(bd("0.01")));
                int score = Math.max(0, 100 - (row * 5 + col * 3));
                points.add(new HeatmapPoint(lat, lng, bd(score)));
            }
        }
        return points;
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static BigDecimal bd(int value) {
        return BigDecimal.valueOf(value);
    }

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }
}
