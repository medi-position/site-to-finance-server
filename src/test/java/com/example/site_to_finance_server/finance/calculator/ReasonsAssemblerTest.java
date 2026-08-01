package com.example.site_to_finance_server.finance.calculator;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * {@link ReasonsAssembler}가 finance-spec.md 3절 ④ "reasons" 6개 필드를 계산기 결과값
 * 그대로 재표시하는지 검증한다 — 새 숫자를 만들지 않는다는 게 이 클래스의 핵심 제약이라,
 * 문장 안의 숫자가 입력값과 정확히 일치하는지를 위주로 확인한다.
 */
class ReasonsAssemblerTest {

    private final ReasonsAssembler assembler = new ReasonsAssembler();

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private CapitalNeedCalculator.Result capitalNeed(String totalNeed) {
        return new CapitalNeedCalculator.Result(
                bd("13000"), bd("26285"), bd("1.85"), bd("1.20"),
                bd("24050"), bd("31542"), bd("10000"), bd("1000"), bd("3000"), bd(totalNeed));
    }

    @Test
    void caseAStyle_normalAllocationWithoutSurvPct() {
        var effectiveCosts = new WaterfallAllocationCalculator.EffectiveCosts(bd("4.2"), bd("4.8"), bd("6.09"));
        var allocation = new WaterfallAllocationCalculator.Result(
                bd("16000"), bd("21000"), bd("24592"), BigDecimal.ZERO, bd("5.1592"));
        var dscrWithInflation = new DscrCalculator.Result(
                bd("1.199629"), bd("1.19"), "주의", null, "주의",
                "생존확률 백분위 정보가 없어 DSCR 등급(주의)을 종합 등급으로 사용합니다.", bd("3.9"));
        var dscrWithoutInflation = new DscrCalculator.Result(
                bd("1.78"), bd("1.78"), "양호", null, "양호", "…", bd("5.0"));

        var input = new ReasonsAssembler.Input(
                true, effectiveCosts, allocation, dscrWithInflation,
                bd("2800"), bd("4200"), bd("26.6"), null,
                capitalNeed("69592"), capitalNeed("53285"), dscrWithoutInflation);

        Reasons reasons = assembler.assemble(input);

        assertThat(reasons.allocationOrder())
                .contains("담보(실효비용 4.2000%) 16000만원")
                .contains("신보(실효비용 4.8000%) 21000만원")
                .contains("닥터론(실효비용 6.0900%) 24592만원")
                .doesNotContain("부족");
        // opProfit = (2800+4200)/2 × 26.6% = 931 — 새 숫자가 아니라 DSCR 계산과 같은 값이어야 한다.
        assertThat(reasons.dscrReason()).contains("931").contains("1.19").contains("주의");
        assertThat(reasons.combinedRisk()).isEqualTo(dscrWithInflation.combinedReason());
        assertThat(reasons.funding()).contains("전액 충당");
        assertThat(reasons.inflation()).contains("53285").contains("69592").contains("1.78").contains("1.19");
        assertThat(reasons.survival()).contains("정보가 없어");
    }

    @Test
    void noCollateral_allocationOrderExcludesCollateralAndFundingReportsShortfall() {
        var effectiveCosts = new WaterfallAllocationCalculator.EffectiveCosts(bd("4.2"), bd("4.8"), bd("6.09"));
        var allocation = new WaterfallAllocationCalculator.Result(
                BigDecimal.ZERO, bd("21000"), bd("30000"), bd("10592"), bd("5.5588"));
        var dscr = new DscrCalculator.Result(
                bd("1.222499"), bd("1.22"), "양호", null, "양호", "…", bd("3.9"));

        var input = new ReasonsAssembler.Input(
                false, effectiveCosts, allocation, dscr,
                bd("2800"), bd("4200"), bd("26.6"), null,
                capitalNeed("69592"), capitalNeed("69592"), dscr);

        Reasons reasons = assembler.assemble(input);

        assertThat(reasons.allocationOrder()).doesNotContain("담보").contains("10592만원이 부족");
        assertThat(reasons.funding()).contains("미충당잔액 10592만원");
    }

    @Test
    void fullySelfFunded_reportsNoAllocationAndNaDscr() {
        var effectiveCosts = new WaterfallAllocationCalculator.EffectiveCosts(bd("4.2"), bd("4.8"), bd("6.09"));
        var allocation = new WaterfallAllocationCalculator.Result(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null);
        var dscr = new DscrCalculator.Result(null, null, "N/A", null, "N/A", "…", null);

        var input = new ReasonsAssembler.Input(
                true, effectiveCosts, allocation, dscr,
                bd("2800"), bd("4200"), bd("26.6"), null,
                capitalNeed("69592"), capitalNeed("69592"), dscr);

        Reasons reasons = assembler.assemble(input);

        assertThat(reasons.allocationOrder()).contains("전액 자기자본");
        assertThat(reasons.funding()).contains("자기자본만으로");
        assertThat(reasons.dscrReason()).contains("N/A");
    }

    @Test
    void survPctPresent_mentionsPercentileAndSurvivalGrade() {
        var effectiveCosts = new WaterfallAllocationCalculator.EffectiveCosts(bd("4.2"), bd("4.8"), bd("6.09"));
        var allocation = new WaterfallAllocationCalculator.Result(
                bd("16000"), bd("21000"), bd("24592"), BigDecimal.ZERO, bd("5.1592"));
        var dscr = new DscrCalculator.Result(
                bd("1.199629"), bd("1.19"), "주의", "양호", "주의", "…", bd("3.9"));

        var input = new ReasonsAssembler.Input(
                true, effectiveCosts, allocation, dscr,
                bd("2800"), bd("4200"), bd("26.6"), bd("0.85"),
                capitalNeed("69592"), capitalNeed("53285"), dscr);

        Reasons reasons = assembler.assemble(input);

        // surv_pct 0.85 → 상위 15% (100 - 85)
        assertThat(reasons.survival()).contains("상위 15%").contains("양호").contains("상대 순위");
    }

    @Test
    void noInflationAdjustment_reportsUnchangedFigure() {
        // 치과·한의원처럼 물가 보정계수가 1.0이면 보정 전후 총소요가 같다.
        var effectiveCosts = new WaterfallAllocationCalculator.EffectiveCosts(bd("4.2"), bd("4.8"), bd("6.09"));
        var allocation = new WaterfallAllocationCalculator.Result(
                bd("16000"), bd("21000"), bd("7500"), BigDecimal.ZERO, bd("4.5"));
        var dscr = new DscrCalculator.Result(bd("2.0"), bd("2.00"), "양호", null, "양호", "…", bd("5.0"));

        var input = new ReasonsAssembler.Input(
                true, effectiveCosts, allocation, dscr,
                bd("2800"), bd("4200"), bd("30.0"), null,
                capitalNeed("44500"), capitalNeed("44500"), dscr);

        Reasons reasons = assembler.assemble(input);

        assertThat(reasons.inflation()).contains("물가 보정계수가 적용되지 않아");
    }
}
