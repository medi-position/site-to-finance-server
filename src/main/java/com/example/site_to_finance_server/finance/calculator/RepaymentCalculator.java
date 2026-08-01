package com.example.site_to_finance_server.finance.calculator;

import java.math.BigDecimal;

/**
 * 5단계 — 상환 시뮬레이션, 채널별 원리금균등 (finance-spec.md 4장 5단계).
 *
 * <p>여기서 말하는 "거치중"/"거치후"는 상환 국면이다. UX의 Phase 1/Phase 2와 다른 개념이라
 * {@code repayDuringGrace}/{@code repayAfterGrace}로 이름을 분리했다(레퍼런스의
 * {@code phase1}/{@code phase2} 표기를 따르지 않는 이유).
 *
 * <p>신보 채널의 금리는 {@code r_bank}가 아니라 보증료 포함 실효금리({@code r_bank + g})를
 * 그대로 넘겨야 한다 — 담보·닥터론은 보증료가 없어 표면금리와 같다.
 */
public class RepaymentCalculator {

    /**
     * @param principal          배분액(만원)
     * @param annualRatePercent  연 금리(퍼센트, 예: 4.2). 신보 채널은 r_bank+g를 넘길 것
     * @param termMonths         만기(개월)
     * @param graceMonths        거치개월. 0이면 거치중 국면에도 원리금균등을 낸다
     */
    public record ChannelInput(BigDecimal principal, BigDecimal annualRatePercent, int termMonths, int graceMonths) {
    }

    public record Result(BigDecimal repayDuringGrace, BigDecimal repayAfterGrace) {
    }

    public Result calculate(ChannelInput collateral, ChannelInput sinbo, ChannelInput doctor) {
        BigDecimal collateralAnnuity = postGraceAnnuity(collateral);
        BigDecimal sinboAnnuity = postGraceAnnuity(sinbo);
        BigDecimal doctorAnnuity = postGraceAnnuity(doctor);

        BigDecimal collateralDuring = duringGracePayment(collateral, collateralAnnuity);
        BigDecimal sinboDuring = duringGracePayment(sinbo, sinboAnnuity);
        BigDecimal doctorDuring = duringGracePayment(doctor, doctorAnnuity);

        BigDecimal repayDuringGrace = collateralDuring
                .add(sinboDuring, FinanceMath.MC)
                .add(doctorDuring, FinanceMath.MC);
        BigDecimal repayAfterGrace = collateralAnnuity
                .add(sinboAnnuity, FinanceMath.MC)
                .add(doctorAnnuity, FinanceMath.MC);

        return new Result(repayDuringGrace, repayAfterGrace);
    }

    /** 거치 0개월 채널은 거치중에도 원리금균등(annuity)을, 거치가 있는 채널은 이자만 낸다. */
    private BigDecimal duringGracePayment(ChannelInput channel, BigDecimal annuity) {
        return channel.graceMonths() == 0 ? annuity : monthlyInterestOnly(channel);
    }

    private BigDecimal monthlyRate(ChannelInput channel) {
        // 연 퍼센트 → 월 소수: /12/100
        return channel.annualRatePercent().divide(BigDecimal.valueOf(1200), FinanceMath.MC);
    }

    private BigDecimal monthlyInterestOnly(ChannelInput channel) {
        return channel.principal().multiply(monthlyRate(channel), FinanceMath.MC);
    }

    private BigDecimal postGraceAnnuity(ChannelInput channel) {
        if (channel.principal().compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal r = monthlyRate(channel);
        int n = channel.termMonths() - channel.graceMonths();
        BigDecimal onePlusR = BigDecimal.ONE.add(r, FinanceMath.MC);
        BigDecimal pow = onePlusR.pow(n, FinanceMath.MC);
        BigDecimal numerator = channel.principal().multiply(r, FinanceMath.MC).multiply(pow, FinanceMath.MC);
        BigDecimal denominator = pow.subtract(BigDecimal.ONE, FinanceMath.MC);
        return numerator.divide(denominator, FinanceMath.MC);
    }
}
