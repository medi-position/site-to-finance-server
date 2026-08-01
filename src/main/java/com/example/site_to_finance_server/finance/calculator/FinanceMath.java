package com.example.site_to_finance_server.finance.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * 계산 규약 공통 유틸(finance-spec.md 2절). 중간 계산은 DECIMAL64로 반올림 없이
 * 전파하고, 출력 직전에만 규약대로 반올림한다.
 */
public final class FinanceMath {

    public static final MathContext MC = MathContext.DECIMAL64;

    private FinanceMath() {
    }

    /** 금액 표시 — scale 0 HALF_UP. */
    public static BigDecimal roundMoney(BigDecimal value) {
        return value.setScale(0, RoundingMode.HALF_UP);
    }

    /** 금리·비율 표시(퍼센트) — scale 4 HALF_UP. */
    public static BigDecimal roundRate(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * DSCR 표시 전용 — scale 2 FLOOR(내림). 반올림 금지.
     * 등급 판정에는 이 값이 아니라 원값을 써야 한다(2절 경계 케이스 참고).
     */
    public static BigDecimal floorDscrDisplay(BigDecimal value) {
        return value.setScale(2, RoundingMode.FLOOR);
    }

    /** 런웨이(개월) 표시 — scale 1 HALF_UP. */
    public static BigDecimal roundRunway(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP);
    }
}
