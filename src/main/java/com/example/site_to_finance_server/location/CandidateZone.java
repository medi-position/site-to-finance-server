package com.example.site_to_finance_server.location;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * 후보구역 Top-N 한 항목(AI팀 Phase 1 계약 2-2). {@code survival5y}/{@code pd1y}에
 * {@code @JsonProperty}가 붙은 이유는 {@link com.example.site_to_finance_server.report.dto.FinanceReportResponse}와
 * 동일 — 숫자 앞에 camelCase 경계가 없어 전역 SNAKE_CASE 전략이 자동으로 못 쪼갠다.
 *
 * <p>{@code reportId}는 {@link com.example.site_to_finance_server.location.port.LocationScoringPort}가
 * 후보를 낼 때는 null이고, {@code LocationAnalysisService}가 각 후보를 {@code LocationReport}로
 * 저장한 뒤 채워 넣는다 — 5개 후보 전부 각자의 report_id로 Phase 2를 바로 부를 수 있다
 * (finance-spec.md 1절 "구역별로 report_id가 다르다").
 */
public record CandidateZone(
        String zoneId,
        int rank,
        BigDecimal lat,
        BigDecimal lng,
        String dongName,
        @JsonProperty("survival_5y") BigDecimal survival5y,
        @JsonProperty("pd_1y") BigDecimal pd1y,
        BigDecimal survPct,
        BigDecimal revMonthMin,
        BigDecimal revMonthMax,
        BigDecimal depositEst,
        List<FactorContribution> factors,
        UUID reportId) {

    public CandidateZone withReportId(UUID reportId) {
        return new CandidateZone(
                zoneId, rank, lat, lng, dongName, survival5y, pd1y, survPct,
                revMonthMin, revMonthMax, depositEst, factors, reportId);
    }
}
