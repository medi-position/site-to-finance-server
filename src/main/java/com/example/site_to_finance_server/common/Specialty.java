package com.example.site_to_finance_server.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.List;

/**
 * 진료과 4종. finance-spec.md 8절 #8 "진료과 enum 값 최종 확정"이 아직 미결정 항목으로
 * 남아 있다 — 여기 쓰인 상수명은 잠정안이며, 구현 착수 전 최종 확정이 필요하다.
 *
 * <p>같은 진료과를 문서마다 다르게 표기한다 — Phase 2 스펙(finance-spec.md)은
 * {@code "정형외과"}, Phase 1 계약(AI팀 문서)은 {@code "정형외과·재활의학과"}, 입지
 * 모듈 자체(location-spec.md)는 {@code "정형·재활"}을 쓴다. 이 enum을 Phase 1/2
 * 공용으로 쓰기 위해 역직렬화 시 세 표기를 전부 별칭으로 받아들인다. 직렬화(응답 출력)는
 * 항상 Phase 2 표준 표기({@link #label()})로 나간다.
 */
public enum Specialty {
    ORTHOPEDICS("정형외과", "정형외과·재활의학과", "정형·재활"),
    PEDIATRICS("소아청소년과"),
    DENTAL("치과"),
    ORIENTAL_MEDICINE("한의원");

    private final String label;
    private final List<String> aliases;

    Specialty(String label, String... aliases) {
        this.label = label;
        this.aliases = List.of(aliases);
    }

    @JsonValue
    public String label() {
        return label;
    }

    @JsonCreator
    public static Specialty fromLabel(String label) {
        for (Specialty specialty : values()) {
            if (specialty.label.equals(label) || specialty.aliases.contains(label)) {
                return specialty;
            }
        }
        throw new IllegalArgumentException("알 수 없는 진료과: " + label);
    }
}
