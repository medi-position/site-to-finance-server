package com.example.site_to_finance_server.report.entity;

import com.example.site_to_finance_server.common.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 진료과별 개원비용 참조표 (finance-spec.md 3절 ③ COST_TABLE, 7절).
 * 진료과당 1행. 인테리어·장비 원자료와 물가 보정계수는 과거 지수라 확정 시 불변이며
 * 연 1회 갱신 대상이다 — 실시간 API로 대체하지 않는다.
 */
@Entity
@Table(name = "specialty_cost_reference")
public class SpecialtyCostReference {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "specialty", length = 30)
    private Specialty specialty;

    /** 인테리어 원자료(만원). 정형·소아=2008 의협, 치과·한의=업체견적. */
    @Column(name = "interior_raw", precision = 19, scale = 4, nullable = false)
    private BigDecimal interiorRaw;

    /** 장비 원자료(만원). 한의원은 0. */
    @Column(name = "equip_raw", precision = 19, scale = 4, nullable = false)
    private BigDecimal equipRaw;

    /** 인테리어 물가 보정계수. 치과·한의는 원자료 연도 불명이라 1.00(보정 보류). */
    @Column(name = "k_interior", precision = 19, scale = 4, nullable = false)
    private BigDecimal kInterior;

    /** 장비 물가 보정계수. */
    @Column(name = "k_equip", precision = 19, scale = 4, nullable = false)
    private BigDecimal kEquip;

    /** 값 확인 상태 추적용 — AGENTS.md의 yaml "상태|출처|최종확인일" 관행과 동일 목적. */
    @Column(name = "last_verified_at")
    private LocalDate lastVerifiedAt;

    protected SpecialtyCostReference() {
        // JPA
    }

    public SpecialtyCostReference(
            Specialty specialty,
            BigDecimal interiorRaw,
            BigDecimal equipRaw,
            BigDecimal kInterior,
            BigDecimal kEquip,
            LocalDate lastVerifiedAt) {
        this.specialty = specialty;
        this.interiorRaw = interiorRaw;
        this.equipRaw = equipRaw;
        this.kInterior = kInterior;
        this.kEquip = kEquip;
        this.lastVerifiedAt = lastVerifiedAt;
    }

    public Specialty getSpecialty() {
        return specialty;
    }

    public BigDecimal getInteriorRaw() {
        return interiorRaw;
    }

    public BigDecimal getEquipRaw() {
        return equipRaw;
    }

    public BigDecimal getKInterior() {
        return kInterior;
    }

    public BigDecimal getKEquip() {
        return kEquip;
    }

    public LocalDate getLastVerifiedAt() {
        return lastVerifiedAt;
    }
}
