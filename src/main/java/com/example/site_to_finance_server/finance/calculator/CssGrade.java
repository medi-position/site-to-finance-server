package com.example.site_to_finance_server.finance.calculator;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * CSS 신용등급 3구간(finance-spec.md 3절 ③ CSS_MULTIPLIER, 8절 종료 항목 —
 * decisions.md 6-1로 3구간 유지 확정, 4구간 이상 세분화 안 함).
 *
 * <p>Java enum이라 이 3개 밖의 값(예: "5~6" 밖의 임의 문자열, "모름")은 역직렬화
 * 시점에 자동으로 400으로 실패한다 — 9절 divergence #6(미지 등급 조용한 폴백 없이
 * 거부)이 타입 수준에서 이미 보장된다.
 */
public enum CssGrade {
    ONE_TWO("1~2"),
    THREE_FOUR("3~4"),
    FIVE_SIX("5~6");

    private final String label;

    CssGrade(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    @JsonCreator
    public static CssGrade fromLabel(String label) {
        for (CssGrade grade : values()) {
            if (grade.label.equals(label)) {
                return grade;
            }
        }
        throw new IllegalArgumentException("알 수 없는 CSS 신용등급: " + label);
    }
}
