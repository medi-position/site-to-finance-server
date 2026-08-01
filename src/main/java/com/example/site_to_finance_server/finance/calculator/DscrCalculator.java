package com.example.site_to_finance_server.finance.calculator;

import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import java.math.BigDecimal;
import java.util.List;

/**
 * 6단계 — DSCR·상환여력·종합 리스크 등급 (finance-spec.md 4장 6단계, 레퍼런스
 * {@code finance_chain.compute_dscr()}). BEP는 스코프 밖이라 없다.
 *
 * <p>DSCR 표시는 반올림이 아니라 2자리 내림({@link FinanceMath#floorDscrDisplay})이다.
 * 등급 판정은 표시값이 아니라 원값으로 한다 — 그래야 "표시 ≥ 1.20이면 양호"가 항상 성립한다.
 *
 * <p>종합 리스크 등급 = min(DSCR 등급, 생존 등급). {@code surv_pct}가 없으면 생존 등급 없이
 * DSCR 등급 그대로다. min이므로 생존확률은 등급을 낮출 수만 있고 절대 완화하지 못한다.
 */
public class DscrCalculator {

    private static final List<String> GRADE_RANK = List.of("위험", "주의", "양호");

    public record Input(
            BigDecimal revMonthMin,
            BigDecimal revMonthMax,
            BigDecimal opMarginPercent,
            /** 기본 0. API로 노출하지 않는다(8절 #2 미결정) — 시그니처만 유지. */
            BigDecimal livingCost,
            BigDecimal repayDuringGrace,
            BigDecimal repayAfterGrace,
            BigDecimal workingCapital,
            /** null 허용 — 진료과 내 생존확률 백분위. */
            BigDecimal survPct) {
    }

    public record Result(
            /** null이면 repay_after_grace=0(전액 자기자본 등) — 0이 아니라 정의 불가(divergence #2). */
            BigDecimal dscr,
            BigDecimal dscrDisplay,
            String grade,
            String survGrade,
            String combinedGrade,
            String combinedReason,
            /** null이면 두 상환액이 모두 0(divergence #3). */
            BigDecimal runwayMonths) {
    }

    public Result calculate(Input in, FinanceAssumptions assumptions) {
        BigDecimal avgRevenue = in.revMonthMin()
                .add(in.revMonthMax(), FinanceMath.MC)
                .divide(BigDecimal.valueOf(2), FinanceMath.MC);
        BigDecimal opProfit = avgRevenue
                .multiply(in.opMarginPercent(), FinanceMath.MC)
                .divide(BigDecimal.valueOf(100), FinanceMath.MC);
        BigDecimal numerator = opProfit.subtract(in.livingCost(), FinanceMath.MC);

        BigDecimal dscr = null;
        BigDecimal dscrDisplay = null;
        String grade;
        if (in.repayAfterGrace().compareTo(BigDecimal.ZERO) == 0) {
            grade = "N/A";
        } else {
            dscr = numerator.divide(in.repayAfterGrace(), FinanceMath.MC);
            dscrDisplay = FinanceMath.floorDscrDisplay(dscr);
            grade = gradeOf(dscr, assumptions.getDscrGrade().getGood(), assumptions.getDscrGrade().getWarn());
        }

        String survGrade = null;
        if (in.survPct() != null) {
            survGrade = gradeOf(
                    in.survPct(), assumptions.getSurvivalGrade().getGood(), assumptions.getSurvivalGrade().getWarn());
        }

        String combinedGrade = combine(grade, survGrade);
        String combinedReason = buildReason(grade, survGrade, combinedGrade);

        // 현재 채널 구성(거치 있는 채널이 닥터론 하나뿐)에서는 거치후 ≥ 거치중이 항상 성립해
        // repayAfterGrace만 써도 결과가 같다(증명·속성 테스트: finance-spec.md 6절 Case E,
        // RepaymentInvariantTest). max()를 유지하는 건 이 불변식이 깨지는 미래 설계 변경
        // (거치 있는 채널이 2개 이상으로 늘어나는 등)에 대한 방어다.
        BigDecimal denom = in.repayDuringGrace().max(in.repayAfterGrace());
        BigDecimal runwayMonths = denom.compareTo(BigDecimal.ZERO) == 0
                ? null
                : FinanceMath.roundRunway(in.workingCapital().divide(denom, FinanceMath.MC));

        return new Result(dscr, dscrDisplay, grade, survGrade, combinedGrade, combinedReason, runwayMonths);
    }

    private String gradeOf(BigDecimal value, BigDecimal goodCut, BigDecimal warnCut) {
        if (value.compareTo(goodCut) >= 0) {
            return "양호";
        }
        if (value.compareTo(warnCut) >= 0) {
            return "주의";
        }
        return "위험";
    }

    private String combine(String dscrGrade, String survGrade) {
        if ("N/A".equals(dscrGrade) || survGrade == null) {
            return dscrGrade;
        }
        return rank(dscrGrade) <= rank(survGrade) ? dscrGrade : survGrade;
    }

    private int rank(String grade) {
        return GRADE_RANK.indexOf(grade);
    }

    private String buildReason(String dscrGrade, String survGrade, String combinedGrade) {
        if (survGrade == null) {
            return "생존확률 백분위 정보가 없어 DSCR 등급(" + dscrGrade + ")을 종합 등급으로 사용합니다.";
        }
        return "DSCR 등급(" + dscrGrade + ")과 입지 생존 등급(" + survGrade + ") 중 낮은 쪽을 종합 등급("
                + combinedGrade + ")으로 판정합니다. 생존 등급은 진료과 내 상대 순위 기준이며 절대 위험을 "
                + "뜻하지 않습니다.";
    }
}
