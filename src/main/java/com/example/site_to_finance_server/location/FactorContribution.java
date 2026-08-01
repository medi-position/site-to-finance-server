package com.example.site_to_finance_server.location;

import java.math.BigDecimal;

/**
 * 변수별 기여도 한 행(AI팀 Phase 1 계약 2-2 factors). 양수=생존에 유리, 음수=불리.
 * 표시 전용 — 어떤 결정론 계산에도 들어가지 않는다.
 */
public record FactorContribution(String feature, String label, BigDecimal value, BigDecimal contribution) {
}
