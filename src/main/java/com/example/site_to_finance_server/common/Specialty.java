package com.example.site_to_finance_server.common;

/**
 * 진료과 4종. finance-spec.md 8절 #8 "진료과 enum 값 최종 확정"이 아직 미결정 항목으로
 * 남아 있다 — 여기 쓰인 상수명·한글 라벨은 스펙 전반에서 일관되게 쓰인 표기를 따른
 * 잠정안이며, 구현 착수 전 최종 확정이 필요하다.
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

    public String label() {
        return label;
    }
}
