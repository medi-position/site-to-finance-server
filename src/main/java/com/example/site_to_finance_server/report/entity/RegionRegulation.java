package com.example.site_to_finance_server.report.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * 행정동 → 규제여부 매핑 (finance-spec.md 7절 — "아직 없음, 신규 작성 대상").
 * 4장 2단계의 담보대출 LTV(규제 40% / 비규제 70%) 판정에 쓰인다. 판정 대상은
 * 개원 예정지가 아니라 담보물 소재지(collateral_region)임에 주의.
 *
 * <p>PK를 행정동명 문자열로 뒀지만, 행정동명은 통폐합·표기 흔들림에 약하다
 * (예: "상계6·7동" vs "상계6.7동"). 지역 코드 기반 키(SGIS 등)로 대체할지는
 * Phase 1 API 계약이 확정될 때 재검토가 필요하다.
 */
@Entity
@Table(name = "region_regulation")
public class RegionRegulation {

    @Id
    @Column(name = "dong_name", length = 30)
    private String dongName;

    /** true = 규제지역(LTV 40%), false = 비규제(LTV 70%). */
    @Column(name = "regulated", nullable = false)
    private boolean regulated;

    /** 규제 지정 기준일 (예: 2025-10-15 대책). */
    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    protected RegionRegulation() {
        // JPA
    }

    public RegionRegulation(String dongName, boolean regulated, LocalDate effectiveDate) {
        this.dongName = dongName;
        this.regulated = regulated;
        this.effectiveDate = effectiveDate;
    }

    public String getDongName() {
        return dongName;
    }

    public boolean isRegulated() {
        return regulated;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }
}
