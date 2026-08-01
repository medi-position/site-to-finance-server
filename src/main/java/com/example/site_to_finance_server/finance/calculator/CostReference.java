package com.example.site_to_finance_server.finance.calculator;

import java.math.BigDecimal;

/**
 * 진료과별 개원비용 참조표 한 행(finance-spec.md 3절 ③ COST_TABLE)을 계산기 계층에서
 * 쓰는 순수 값 타입. `report.entity.SpecialtyCostReference`(JPA)와 필드가 겹치지만
 * `finance/calculator/**`는 JPA 의존을 가질 수 없어(AGENTS.md 레이어 경계) 별도로 둔다.
 * 엔티티 → 이 레코드로의 변환은 상위 서비스 계층 몫이다.
 */
public record CostReference(
        BigDecimal interiorRaw,
        BigDecimal equipRaw,
        BigDecimal kInterior,
        BigDecimal kEquip) {
}
