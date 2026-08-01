package com.example.site_to_finance_server.report.entity;

import com.example.site_to_finance_server.common.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * AI팀이 내보낸 정적 스코어링 데이터셋(노원 100m 격자 × 진료과, {@code nowon_scores.json}
 * 계열) 한 행. 실시간 Python 서비스 호출 대신 이 테이블을 조회해 히트맵·후보구역을
 * 만든다 — 노원구 파일럿 범위가 고정·유한하고 매출 추정도 시드 고정 몬테카를로라
 * 결과가 항상 같으므로, 매 요청마다 다시 계산할 필요가 없다는 전제다.
 *
 * <p>{@code factorsJson}은 선택 필드다. AI팀 1차 인수인계에는 없을 수 있어 null을
 * 허용하고, 값이 있으면 {@link com.example.site_to_finance_server.location.FactorContribution}
 * 배열의 JSON 직렬화 문자열로 저장한다.
 */
@Entity
@Table(name = "location_score_point")
public class LocationScorePoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "specialty", nullable = false, length = 30)
    private Specialty specialty;

    @Column(name = "zone_id", length = 50)
    private String zoneId;

    @Column(name = "dong_name", nullable = false, length = 30)
    private String dongName;

    @Column(name = "lat", precision = 9, scale = 6, nullable = false)
    private BigDecimal lat;

    @Column(name = "lng", precision = 9, scale = 6, nullable = false)
    private BigDecimal lng;

    @Column(name = "survival_5y", precision = 6, scale = 4, nullable = false)
    private BigDecimal survival5y;

    @Column(name = "pd_1y", precision = 6, scale = 4, nullable = false)
    private BigDecimal pd1y;

    @Column(name = "surv_pct", precision = 6, scale = 4, nullable = false)
    private BigDecimal survPct;

    @Column(name = "rev_month_min", precision = 19, scale = 4, nullable = false)
    private BigDecimal revMonthMin;

    @Column(name = "rev_month_max", precision = 19, scale = 4, nullable = false)
    private BigDecimal revMonthMax;

    @Column(name = "deposit_est", precision = 19, scale = 4, nullable = false)
    private BigDecimal depositEst;

    @Column(name = "factors_json", columnDefinition = "TEXT")
    private String factorsJson;

    protected LocationScorePoint() {
        // JPA
    }

    public LocationScorePoint(
            Specialty specialty,
            String zoneId,
            String dongName,
            BigDecimal lat,
            BigDecimal lng,
            BigDecimal survival5y,
            BigDecimal pd1y,
            BigDecimal survPct,
            BigDecimal revMonthMin,
            BigDecimal revMonthMax,
            BigDecimal depositEst,
            String factorsJson) {
        this.specialty = specialty;
        this.zoneId = zoneId;
        this.dongName = dongName;
        this.lat = lat;
        this.lng = lng;
        this.survival5y = survival5y;
        this.pd1y = pd1y;
        this.survPct = survPct;
        this.revMonthMin = revMonthMin;
        this.revMonthMax = revMonthMax;
        this.depositEst = depositEst;
        this.factorsJson = factorsJson;
    }

    public Long getId() {
        return id;
    }

    public Specialty getSpecialty() {
        return specialty;
    }

    public String getZoneId() {
        return zoneId;
    }

    public String getDongName() {
        return dongName;
    }

    public BigDecimal getLat() {
        return lat;
    }

    public BigDecimal getLng() {
        return lng;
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

    public BigDecimal getRevMonthMin() {
        return revMonthMin;
    }

    public BigDecimal getRevMonthMax() {
        return revMonthMax;
    }

    public BigDecimal getDepositEst() {
        return depositEst;
    }

    public String getFactorsJson() {
        return factorsJson;
    }
}
