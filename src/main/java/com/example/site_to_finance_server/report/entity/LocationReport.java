package com.example.site_to_finance_server.report.entity;

import com.example.site_to_finance_server.common.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Phase 1 결과 스냅샷 (finance-spec.md 3절 ① + 1절 "Phase 1 → Phase 2 상태 전달").
 * report_id가 PK이며 TTL 24시간 — 만료 후 조회 시 404, 클라이언트는 Phase 1 재실행.
 * 클라이언트가 이 값을 재전송하는 방식은 쓰지 않는다(변조 시 Phase 2 전체 계산이 오염됨).
 */
@Entity
@Table(name = "location_report")
public class LocationReport {

    @Id
    @Column(name = "report_id")
    private UUID reportId;

    @Enumerated(EnumType.STRING)
    @Column(name = "specialty", nullable = false, length = 30)
    private Specialty specialty;

    /** 예상매출 P25(월, 만원). 필수 — 누락/역전/0 이하는 400(폴백 금지). */
    @Column(name = "rev_month_min", precision = 19, scale = 4, nullable = false)
    private BigDecimal revMonthMin;

    /** 예상매출 P75(월, 만원). */
    @Column(name = "rev_month_max", precision = 19, scale = 4, nullable = false)
    private BigDecimal revMonthMax;

    /** 5년 생존확률(0~1). 진단 참고용 — 결정론 계산엔 미사용. */
    @Column(name = "survival_5y", precision = 6, scale = 4, nullable = false)
    private BigDecimal survival5y;

    /** 1년 부도확률(0~1). 진단 참고용 — 결정론 계산엔 미사용. */
    @Column(name = "pd_1y", precision = 6, scale = 4, nullable = false)
    private BigDecimal pd1y;

    /** 진료과 내 생존확률 백분위(0~1). null 허용 — null이면 종합 리스크 등급이 DSCR 등급으로 떨어진다. */
    @Column(name = "surv_pct", precision = 6, scale = 4)
    private BigDecimal survPct;

    /** 임대보증금 구역 추정치(만원). 현재는 시세 모듈 미구현으로 파일럿 고정치 10,000. */
    @Column(name = "deposit_est", precision = 19, scale = 4, nullable = false)
    private BigDecimal depositEst;

    @Column(name = "zone_id", length = 50)
    private String zoneId;

    @Column(name = "lat", precision = 9, scale = 6)
    private BigDecimal lat;

    @Column(name = "lng", precision = 9, scale = 6)
    private BigDecimal lng;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** createdAt + 24h. 조회 시점에 now > expiresAt이면 404 처리. */
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected LocationReport() {
        // JPA
    }

    public LocationReport(
            UUID reportId,
            Specialty specialty,
            BigDecimal revMonthMin,
            BigDecimal revMonthMax,
            BigDecimal survival5y,
            BigDecimal pd1y,
            BigDecimal survPct,
            BigDecimal depositEst,
            String zoneId,
            BigDecimal lat,
            BigDecimal lng,
            Instant createdAt,
            Instant expiresAt) {
        this.reportId = reportId;
        this.specialty = specialty;
        this.revMonthMin = revMonthMin;
        this.revMonthMax = revMonthMax;
        this.survival5y = survival5y;
        this.pd1y = pd1y;
        this.survPct = survPct;
        this.depositEst = depositEst;
        this.zoneId = zoneId;
        this.lat = lat;
        this.lng = lng;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public UUID getReportId() {
        return reportId;
    }

    public Specialty getSpecialty() {
        return specialty;
    }

    public BigDecimal getRevMonthMin() {
        return revMonthMin;
    }

    public BigDecimal getRevMonthMax() {
        return revMonthMax;
    }

    public BigDecimal getSurvival5y() {
        return survival5y;
    }

    public BigDecimal getPd1y() {
        return pd1y;
    }

    public BigDecimal getSurvPct() {
        return survPct;
    }

    public BigDecimal getDepositEst() {
        return depositEst;
    }

    public String getZoneId() {
        return zoneId;
    }

    public BigDecimal getLat() {
        return lat;
    }

    public BigDecimal getLng() {
        return lng;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }
}
