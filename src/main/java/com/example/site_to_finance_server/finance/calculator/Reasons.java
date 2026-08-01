package com.example.site_to_finance_server.finance.calculator;

/**
 * 백엔드 출력 → LLM 입력(finance-spec.md 3절 ④)의 근거 문장 조각. 레퍼런스
 * {@code finance_chain}이 만드는 {@code reasons} 딕셔너리(allocation_order/dscr_reason/
 * combined_risk/funding/inflation/survival)를 그대로 옮긴 구조다.
 *
 * <p>LLM은 숫자를 생성하지 않는다는 원칙상, 해석의 근거는 백엔드가 문장 조각으로
 * 미리 확정해 넘겨야 한다 — 이 레코드가 그 역할이다. {@link ReasonsAssembler}가 조립한다.
 */
public record Reasons(
        String allocationOrder,
        String dscrReason,
        String combinedRisk,
        String funding,
        String inflation,
        String survival) {
}
