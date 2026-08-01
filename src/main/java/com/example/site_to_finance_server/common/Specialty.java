package com.example.site_to_finance_server.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 진료과 4종. finance-spec.md 8절 #8 "진료과 enum 값 최종 확정"이 아직 미결정 항목으로
 * 남아 있다 — 여기 쓰인 상수명·한글 라벨은 Phase 2 스펙(finance-spec.md 인터페이스②,
 * COST_TABLE, OP_MARGIN)에서 일관되게 쓰인 표기를 따른 잠정안이며, 구현 착수 전 최종
 * 확정이 필요하다.
 *
 * <p>주의: Phase 1 계약(AI팀 문서)은 {@code "정형외과·재활의학과"}(가운뎃점 포함)를 쓰고
 * 입지 모듈 자체는 {@code "정형·재활"}을 쓴다 — 셋 다 표기가 다른 같은 진료과다. Phase 1
 * 응답을 파싱할 때는 별도 매핑이 필요하며, 이 enum은 Phase 2(finance-spec.md 인터페이스②)
 * 전용이다.
 */
public enum Specialty {
    ORTHOPEDICS("정형외과"),
    PEDIATRICS("소아청소년과"),
    DENTAL("치과"),
    ORIENTAL_MEDICINE("한의원");

    private final String label;

    Specialty(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    @JsonCreator
    public static Specialty fromLabel(String label) {
        for (Specialty specialty : values()) {
            if (specialty.label.equals(label)) {
                return specialty;
            }
        }
        throw new IllegalArgumentException("알 수 없는 진료과: " + label);
    }
}
