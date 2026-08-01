package com.example.site_to_finance_server.finance.calculator;

import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import java.math.BigDecimal;

/**
 * 2단계 — 조달 한도 산정 (finance-spec.md 4장 2단계).
 *
 * <p>주의: "총조달가능액 = 담보 + 신용대출" 같은 중간 집계는 만들지 않는다. 각 채널 한도만
 * 독립적으로 계산하고, 최종 충족 여부는 4단계 워터폴 이후 미충당잔액으로 판정한다.
 */
public class FundingLimitCalculator {

    public record Input(
            BigDecimal totalNeed,
            BigDecimal equity,
            boolean collateralYn,
            boolean regionRegulated,
            BigDecimal collateralValue,
            BigDecimal income,
            CssGrade cssGrade,
            BigDecimal existingCredit,
            BigDecimal revMonthMin,
            BigDecimal revMonthMax) {
    }

    public record Result(
            BigDecimal fundGap,
            BigDecimal collateralLimit,
            BigDecimal doctorLimit,
            BigDecimal sinboLimit,
            BigDecimal revAnnual) {
    }

    public Result calculate(Input in, FinanceAssumptions assumptions) {
        BigDecimal fundGap = in.totalNeed().subtract(in.equity(), FinanceMath.MC).max(BigDecimal.ZERO);

        BigDecimal collateralLimit = BigDecimal.ZERO;
        if (in.collateralYn()) {
            BigDecimal ltv = in.regionRegulated()
                    ? assumptions.getLtv().getRegulated()
                    : assumptions.getLtv().getNormal();
            collateralLimit = ltv.multiply(in.collateralValue(), FinanceMath.MC);
        }

        BigDecimal doctorLimit = BigDecimal.ZERO;
        if (in.income() != null && in.cssGrade() != null) {
            BigDecimal multiplier = assumptions.getCssMultiplier().get(in.cssGrade());
            BigDecimal existingCredit = in.existingCredit() != null ? in.existingCredit() : BigDecimal.ZERO;
            BigDecimal raw = in.income().multiply(multiplier, FinanceMath.MC);
            BigDecimal capped = raw.min(assumptions.getDoctorLoanCap());
            doctorLimit = capped.subtract(existingCredit, FinanceMath.MC).max(BigDecimal.ZERO);
        }

        BigDecimal revAnnual = in.revMonthMin()
                .add(in.revMonthMax(), FinanceMath.MC)
                .divide(BigDecimal.valueOf(2), FinanceMath.MC)
                .multiply(BigDecimal.valueOf(12), FinanceMath.MC);

        BigDecimal sinboLimit = fundGap
                .min(revAnnual.multiply(BigDecimal.valueOf(0.5), FinanceMath.MC))
                .min(assumptions.getSinboReviewCap());

        return new Result(fundGap, collateralLimit, doctorLimit, sinboLimit, revAnnual);
    }
}
