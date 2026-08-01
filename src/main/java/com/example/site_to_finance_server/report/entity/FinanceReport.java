package com.example.site_to_finance_server.report.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Phase 2 결과 스냅샷 (finance-spec.md 3절 ④ + 7절). locationReportId로 Phase 1
 * 결과(LocationReport)를 참조한다 — survival_5y/surv_pct 등 Phase 1 소유 필드는
 * 중복 저장하지 않고 조인해서 읽는다.
 *
 * <p>income/css_grade/collateral_value/existing_credit은 절대 이 엔티티에 넣지
 * 않는다(7절 "저장하지 않는다") — 요청 스코프에서만 쓰고 파생 결과(한도·배분액)만 남긴다.
 *
 * <p>weighted_rate/dscr/dscr_disp/repay 필드들/runway_months가 null인 것은 계산 오류가
 * 아니라 fully_self_funded=true(5장 엣지케이스)일 때의 정상 상태다 — 0이 아니라
 * "정의 불가"를 뜻한다.
 */
@Entity
@Table(name = "finance_report")
public class FinanceReport {

    @Id
    @Column(name = "finance_report_id")
    private UUID financeReportId;

    /** Phase 1 결과 참조. FK 제약은 걸지 않는다 — location_report는 TTL 만료 후 삭제될 수 있는 반면, finance_report 스냅샷은 남아야 한다. */
    @Column(name = "location_report_id", nullable = false)
    private UUID locationReportId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    // ── 1단계: 자금소요 ──────────────────────────────────────────────
    @Column(name = "total_need", precision = 19, scale = 4, nullable = false)
    private BigDecimal totalNeed;

    @Column(name = "fund_gap", precision = 19, scale = 4, nullable = false)
    private BigDecimal fundGap;

    @Column(name = "fully_self_funded", nullable = false)
    private boolean fullySelfFunded;

    // ── 4단계: 조달 배분 ─────────────────────────────────────────────
    @Column(name = "alloc_collateral", precision = 19, scale = 4, nullable = false)
    private BigDecimal allocCollateral;

    @Column(name = "alloc_sinbo", precision = 19, scale = 4, nullable = false)
    private BigDecimal allocSinbo;

    @Column(name = "alloc_doctor", precision = 19, scale = 4, nullable = false)
    private BigDecimal allocDoctor;

    /** 가중평균 실효금리(%, 보증료 포함). fund_gap=0이면 null(0%가 아님 — divergence #1). */
    @Column(name = "weighted_rate", precision = 9, scale = 4)
    private BigDecimal weightedRate;

    // ── 5단계: 상환 ──────────────────────────────────────────────────
    @Column(name = "repay_during_grace", precision = 19, scale = 4)
    private BigDecimal repayDuringGrace;

    @Column(name = "repay_after_grace", precision = 19, scale = 4)
    private BigDecimal repayAfterGrace;

    // ── 6단계: DSCR·리스크 등급 ──────────────────────────────────────
    /** DSCR 원값(등급 판정용). repay_after_grace=0이면 null(divergence #2). */
    @Column(name = "dscr", precision = 12, scale = 6)
    private BigDecimal dscr;

    /** DSCR 표시값 — scale 2 FLOOR(내림). 반올림 금지. */
    @Column(name = "dscr_disp", precision = 6, scale = 2)
    private BigDecimal dscrDisp;

    /** 양호/주의/위험/N/A. */
    @Column(name = "grade", length = 10, nullable = false)
    private String grade;

    /** 양호/주의/위험. surv_pct가 null이면 이 필드도 null. */
    @Column(name = "surv_grade", length = 10)
    private String survGrade;

    /** min(grade, survGrade). surv_pct가 null이면 grade와 동일. */
    @Column(name = "combined_grade", length = 10, nullable = false)
    private String combinedGrade;

    @Column(name = "combined_reason", length = 500, nullable = false)
    private String combinedReason;

    /** 운전자금 런웨이(개월). 분모가 0이면 null(divergence #3). */
    @Column(name = "runway_months", precision = 6, scale = 1)
    private BigDecimal runwayMonths;

    // ── 조달 충족 여부 ───────────────────────────────────────────────
    @Column(name = "funding_feasible", nullable = false)
    private boolean fundingFeasible;

    @Column(name = "unfunded_amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal unfundedAmount;

    // ── 표시 전용 ────────────────────────────────────────────────────
    /** 물가 보정 전후 대비 문장(예: "53,285 → 69,592만 · 1.78(양호) → 1.19(주의)"). */
    @Column(name = "inflation_comparison", length = 200)
    private String inflationComparison;

    /** 고정 고지 — 매출추정 공식자료 필요 안내. LLM에 반드시 채워 넘긴다. */
    @Column(name = "revenue_estimate_disclaimer", length = 500, nullable = false)
    private String revenueEstimateDisclaimer;

    /** 고정 고지 — 보증기간 만료 시 재상환 리스크. */
    @Column(name = "guarantee_shortfall_risk_note", length = 500, nullable = false)
    private String guaranteeShortfallRiskNote;

    /** LLM 해석문. 실패/타임아웃 시 null — 숫자 리포트는 이 필드 없이도 성립해야 한다. */
    @Column(name = "llm_summary", length = 2000)
    private String llmSummary;

    // ── reasons (3절 ④ "reasons 딕셔너리" — LLM 프롬프트 근거) ──────────
    // combined_risk는 별도 컬럼 없이 combinedReason을 재사용한다(동일 문장).
    @Column(name = "reason_allocation_order", length = 500)
    private String reasonAllocationOrder;

    @Column(name = "reason_dscr", length = 500)
    private String reasonDscr;

    @Column(name = "reason_funding", length = 500)
    private String reasonFunding;

    @Column(name = "reason_inflation", length = 500)
    private String reasonInflation;

    @Column(name = "reason_survival", length = 500)
    private String reasonSurvival;

    protected FinanceReport() {
        // JPA
    }

    // 필드가 많아 빌더로만 생성한다 — 위치 인자 생성자는 실수 유발.
    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private final FinanceReport target = new FinanceReport();

        public Builder financeReportId(UUID v) { target.financeReportId = v; return this; }
        public Builder locationReportId(UUID v) { target.locationReportId = v; return this; }
        public Builder createdAt(Instant v) { target.createdAt = v; return this; }
        public Builder totalNeed(BigDecimal v) { target.totalNeed = v; return this; }
        public Builder fundGap(BigDecimal v) { target.fundGap = v; return this; }
        public Builder fullySelfFunded(boolean v) { target.fullySelfFunded = v; return this; }
        public Builder allocCollateral(BigDecimal v) { target.allocCollateral = v; return this; }
        public Builder allocSinbo(BigDecimal v) { target.allocSinbo = v; return this; }
        public Builder allocDoctor(BigDecimal v) { target.allocDoctor = v; return this; }
        public Builder weightedRate(BigDecimal v) { target.weightedRate = v; return this; }
        public Builder repayDuringGrace(BigDecimal v) { target.repayDuringGrace = v; return this; }
        public Builder repayAfterGrace(BigDecimal v) { target.repayAfterGrace = v; return this; }
        public Builder dscr(BigDecimal v) { target.dscr = v; return this; }
        public Builder dscrDisp(BigDecimal v) { target.dscrDisp = v; return this; }
        public Builder grade(String v) { target.grade = v; return this; }
        public Builder survGrade(String v) { target.survGrade = v; return this; }
        public Builder combinedGrade(String v) { target.combinedGrade = v; return this; }
        public Builder combinedReason(String v) { target.combinedReason = v; return this; }
        public Builder runwayMonths(BigDecimal v) { target.runwayMonths = v; return this; }
        public Builder fundingFeasible(boolean v) { target.fundingFeasible = v; return this; }
        public Builder unfundedAmount(BigDecimal v) { target.unfundedAmount = v; return this; }
        public Builder inflationComparison(String v) { target.inflationComparison = v; return this; }
        public Builder revenueEstimateDisclaimer(String v) { target.revenueEstimateDisclaimer = v; return this; }
        public Builder guaranteeShortfallRiskNote(String v) { target.guaranteeShortfallRiskNote = v; return this; }
        public Builder llmSummary(String v) { target.llmSummary = v; return this; }
        public Builder reasonAllocationOrder(String v) { target.reasonAllocationOrder = v; return this; }
        public Builder reasonDscr(String v) { target.reasonDscr = v; return this; }
        public Builder reasonFunding(String v) { target.reasonFunding = v; return this; }
        public Builder reasonInflation(String v) { target.reasonInflation = v; return this; }
        public Builder reasonSurvival(String v) { target.reasonSurvival = v; return this; }

        public FinanceReport build() {
            return target;
        }
    }

    public UUID getFinanceReportId() {
        return financeReportId;
    }

    public UUID getLocationReportId() {
        return locationReportId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getTotalNeed() {
        return totalNeed;
    }

    public BigDecimal getFundGap() {
        return fundGap;
    }

    public boolean isFullySelfFunded() {
        return fullySelfFunded;
    }

    public BigDecimal getAllocCollateral() {
        return allocCollateral;
    }

    public BigDecimal getAllocSinbo() {
        return allocSinbo;
    }

    public BigDecimal getAllocDoctor() {
        return allocDoctor;
    }

    public BigDecimal getWeightedRate() {
        return weightedRate;
    }

    public BigDecimal getRepayDuringGrace() {
        return repayDuringGrace;
    }

    public BigDecimal getRepayAfterGrace() {
        return repayAfterGrace;
    }

    public BigDecimal getDscr() {
        return dscr;
    }

    public BigDecimal getDscrDisp() {
        return dscrDisp;
    }

    public String getGrade() {
        return grade;
    }

    public String getSurvGrade() {
        return survGrade;
    }

    public String getCombinedGrade() {
        return combinedGrade;
    }

    public String getCombinedReason() {
        return combinedReason;
    }

    public BigDecimal getRunwayMonths() {
        return runwayMonths;
    }

    public boolean isFundingFeasible() {
        return fundingFeasible;
    }

    public BigDecimal getUnfundedAmount() {
        return unfundedAmount;
    }

    public String getInflationComparison() {
        return inflationComparison;
    }

    public String getRevenueEstimateDisclaimer() {
        return revenueEstimateDisclaimer;
    }

    public String getGuaranteeShortfallRiskNote() {
        return guaranteeShortfallRiskNote;
    }

    public String getLlmSummary() {
        return llmSummary;
    }

    public void setLlmSummary(String llmSummary) {
        this.llmSummary = llmSummary;
    }

    public String getReasonAllocationOrder() {
        return reasonAllocationOrder;
    }

    public String getReasonDscr() {
        return reasonDscr;
    }

    public String getReasonFunding() {
        return reasonFunding;
    }

    public String getReasonInflation() {
        return reasonInflation;
    }

    public String getReasonSurvival() {
        return reasonSurvival;
    }
}
