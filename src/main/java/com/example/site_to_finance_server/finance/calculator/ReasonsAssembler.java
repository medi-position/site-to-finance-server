package com.example.site_to_finance_server.finance.calculator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link Reasons} 조립기. 순수 함수 — 계산기 6단계의 결과값만 받아 문장을 만들 뿐,
 * 새 숫자를 계산하지 않는다(연산이라 봐야 할 것은 이미 계산기들이 끝낸 값의 재표시뿐:
 * 영업이익 재계산은 DSCR 계산기와 같은 입력·같은 공식이라 값이 갈릴 수 없다).
 */
public class ReasonsAssembler {

    public record Input(
            boolean collateralYn,
            WaterfallAllocationCalculator.EffectiveCosts effectiveCosts,
            WaterfallAllocationCalculator.Result allocation,
            DscrCalculator.Result dscr,
            BigDecimal revMonthMin,
            BigDecimal revMonthMax,
            BigDecimal opMarginPercent,
            BigDecimal survPct,
            CapitalNeedCalculator.Result capitalNeedWithInflation,
            CapitalNeedCalculator.Result capitalNeedWithoutInflation,
            DscrCalculator.Result dscrWithoutInflation) {
    }

    public Reasons assemble(Input in) {
        return new Reasons(
                allocationOrder(in),
                dscrReason(in),
                in.dscr().combinedReason(),
                funding(in),
                inflation(in),
                survival(in));
    }

    private String allocationOrder(Input in) {
        WaterfallAllocationCalculator.Result allocation = in.allocation();
        BigDecimal totalAllocated = allocation.allocCollateral()
                .add(allocation.allocSinbo(), FinanceMath.MC)
                .add(allocation.allocDoctor(), FinanceMath.MC);
        if (totalAllocated.compareTo(BigDecimal.ZERO) == 0) {
            return "필요조달액이 없어 채널 배분이 발생하지 않았습니다(전액 자기자본).";
        }

        List<String> steps = new ArrayList<>();
        if (in.collateralYn() && allocation.allocCollateral().signum() > 0) {
            steps.add(step("담보", in.effectiveCosts().collateral(), allocation.allocCollateral()));
        }

        boolean sinboFirst = in.effectiveCosts().sinbo().compareTo(in.effectiveCosts().doctor()) <= 0;
        String firstLabel = sinboFirst ? "신보" : "닥터론";
        String secondLabel = sinboFirst ? "닥터론" : "신보";
        BigDecimal firstAmount = sinboFirst ? allocation.allocSinbo() : allocation.allocDoctor();
        BigDecimal secondAmount = sinboFirst ? allocation.allocDoctor() : allocation.allocSinbo();
        BigDecimal firstCost = sinboFirst ? in.effectiveCosts().sinbo() : in.effectiveCosts().doctor();
        BigDecimal secondCost = sinboFirst ? in.effectiveCosts().doctor() : in.effectiveCosts().sinbo();

        if (firstAmount.signum() > 0) {
            steps.add(step(firstLabel, firstCost, firstAmount));
        }
        if (secondAmount.signum() > 0) {
            steps.add(step(secondLabel, secondCost, secondAmount));
        }

        String order = String.join(" → ", steps);
        String unfundedNote = allocation.unfundedAmount().signum() > 0
                ? " 그래도 " + FinanceMath.roundMoney(allocation.unfundedAmount()) + "만원이 부족합니다."
                : "";
        return "실효비용이 낮은 순서로 " + order + " 순으로 배분했습니다." + unfundedNote;
    }

    private String step(String label, BigDecimal effectiveCost, BigDecimal amount) {
        return label + "(실효비용 " + FinanceMath.roundRate(effectiveCost) + "%) " + FinanceMath.roundMoney(amount) + "만원";
    }

    private String dscrReason(Input in) {
        if (in.dscr().dscr() == null) {
            return "거치후 월 상환액이 없어(전액 자기자본) DSCR을 산정하지 않았습니다(등급 N/A).";
        }
        BigDecimal opProfit = operatingProfit(in.revMonthMin(), in.revMonthMax(), in.opMarginPercent());
        return "예상 영업이익(월) " + FinanceMath.roundMoney(opProfit) + "만원을 거치후 월 상환액으로 나눈 DSCR은 "
                + in.dscr().dscrDisplay() + "로, 등급은 '" + in.dscr().grade()
                + "'입니다(양호 ≥1.20 · 주의 ≥1.00 · 위험 <1.00).";
    }

    private BigDecimal operatingProfit(BigDecimal revMonthMin, BigDecimal revMonthMax, BigDecimal opMarginPercent) {
        BigDecimal avgRevenue = revMonthMin.add(revMonthMax, FinanceMath.MC).divide(BigDecimal.valueOf(2), FinanceMath.MC);
        return avgRevenue.multiply(opMarginPercent, FinanceMath.MC).divide(BigDecimal.valueOf(100), FinanceMath.MC);
    }

    private String funding(Input in) {
        BigDecimal unfunded = in.allocation().unfundedAmount();
        if (unfunded.signum() <= 0) {
            BigDecimal totalAllocated = in.allocation().allocCollateral()
                    .add(in.allocation().allocSinbo(), FinanceMath.MC)
                    .add(in.allocation().allocDoctor(), FinanceMath.MC);
            return totalAllocated.compareTo(BigDecimal.ZERO) == 0
                    ? "자기자본만으로 총소요자금을 전액 충당해 별도 조달이 필요하지 않습니다."
                    : "필요조달액을 담보·신보·닥터론으로 전액 충당했습니다.";
        }
        return "미충당잔액 " + FinanceMath.roundMoney(unfunded) + "만원이 남습니다. 자기자본 확충이나 추가 담보 확보가 "
                + "필요합니다.";
    }

    private String inflation(Input in) {
        BigDecimal withInflation = in.capitalNeedWithInflation().totalNeed();
        BigDecimal withoutInflation = in.capitalNeedWithoutInflation().totalNeed();
        if (withInflation.compareTo(withoutInflation) == 0) {
            return "이 진료과는 물가 보정계수가 적용되지 않아(치과·한의원 등) 원자료와 현재가가 같습니다.";
        }
        return "물가 보정 전 총소요자금은 " + FinanceMath.roundMoney(withoutInflation) + "만원(DSCR "
                + describeDscr(in.dscrWithoutInflation()) + ")이었으나, 보정 후 "
                + FinanceMath.roundMoney(withInflation) + "만원(DSCR " + describeDscr(in.dscr())
                + ")으로 늘어났습니다.";
    }

    private String describeDscr(DscrCalculator.Result dscr) {
        String display = dscr.dscrDisplay() == null ? "N/A" : dscr.dscrDisplay().toPlainString();
        return display + "(" + dscr.grade() + ")";
    }

    private String survival(Input in) {
        if (in.survPct() == null) {
            return "이 구역은 생존확률 백분위 정보가 없어 입지 생존 등급을 별도로 산정하지 않았습니다.";
        }
        BigDecimal percentileFromTop = BigDecimal.valueOf(100)
                .subtract(in.survPct().multiply(BigDecimal.valueOf(100), FinanceMath.MC), FinanceMath.MC);
        return "진료과 내 생존확률 백분위 상위 " + FinanceMath.roundMoney(percentileFromTop) + "%로 입지 생존 등급은 '"
                + in.dscr().survGrade() + "'입니다. 이는 진료과 내 상대 순위 기준이며 절대 위험을 뜻하지 않습니다.";
    }
}
