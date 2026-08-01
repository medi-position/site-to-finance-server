package com.example.site_to_finance_server.location;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

/**
 * 후보구역 Top-N 한 항목(AI팀 Phase 1 계약 2-2). {@code survival5y}/{@code pd1y}에
 * {@code @JsonProperty}가 붙은 이유는 {@link com.example.site_to_finance_server.report.dto.FinanceReportResponse}와
 * 동일 — 숫자 앞에 camelCase 경계가 없어 전역 SNAKE_CASE 전략이 자동으로 못 쪼갠다.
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
        List<FactorContribution> factors) {
}
