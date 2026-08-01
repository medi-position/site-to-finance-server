package com.example.site_to_finance_server.finance.calculator;

import java.math.BigDecimal;

/**
 * 4단계 — 조달 포트폴리오 배분, 실효비용 워터폴 (finance-spec.md 4장 4단계).
 *
 * <p>배분 순서: 담보(있으면 항상 1순위) → 신보/닥터론 중 실효비용 낮은 쪽 → 나머지.
 * 2순위 tie-break는 신보 우선(신보 한도가 매출 연동이라 상한이 낮고, 닥터론을 후순위
 * 버퍼로 남기는 편이 유리하다는 확정 규칙).
 *
 * <p>PD → 금리 매핑은 하지 않는다(의도적 결정) — 생존확률은 실효비용 계산 어디에도
 * 들어가지 않는다.
 */
public class WaterfallAllocationCalculator {

    public record ChannelLimits(BigDecimal collateralLimit, BigDecimal sinboLimit, BigDecimal doctorLimit) {
    }

    public record EffectiveCosts(BigDecimal collateral, BigDecimal sinbo, BigDecimal doctor) {
    }

    public record Result(
            BigDecimal allocCollateral,
            BigDecimal allocSinbo,
            BigDecimal allocDoctor,
            BigDecimal unfundedAmount,
            /** null이면 조달이 전혀 일어나지 않은 것(fund_gap=0) — 0%가 아니라 정의 불가(divergence #1). */
            BigDecimal weightedRate) {
    }

    public Result calculate(BigDecimal fundGap, ChannelLimits limits, EffectiveCosts costs) {
        BigDecimal allocCollateral = limits.collateralLimit().min(fundGap);
        BigDecimal remaining1 = fundGap.subtract(allocCollateral, FinanceMath.MC);

        BigDecimal allocSinbo;
        BigDecimal allocDoctor;
        // tie-break: 실효비용이 같으면 신보를 우선한다 (<=)
        if (costs.sinbo().compareTo(costs.doctor()) <= 0) {
            allocSinbo = limits.sinboLimit().min(remaining1);
            BigDecimal remaining2 = remaining1.subtract(allocSinbo, FinanceMath.MC);
            allocDoctor = limits.doctorLimit().min(remaining2);
        } else {
            allocDoctor = limits.doctorLimit().min(remaining1);
            BigDecimal remaining2 = remaining1.subtract(allocDoctor, FinanceMath.MC);
            allocSinbo = limits.sinboLimit().min(remaining2);
        }

        BigDecimal totalAllocated = allocCollateral.add(allocSinbo, FinanceMath.MC).add(allocDoctor, FinanceMath.MC);
        BigDecimal unfundedAmount = fundGap.subtract(totalAllocated, FinanceMath.MC);

        BigDecimal weightedRate = null;
        if (totalAllocated.compareTo(BigDecimal.ZERO) != 0) {
            BigDecimal weightedSum = allocCollateral.multiply(costs.collateral(), FinanceMath.MC)
                    .add(allocSinbo.multiply(costs.sinbo(), FinanceMath.MC), FinanceMath.MC)
                    .add(allocDoctor.multiply(costs.doctor(), FinanceMath.MC), FinanceMath.MC);
            weightedRate = weightedSum.divide(totalAllocated, FinanceMath.MC);
        }

        return new Result(allocCollateral, allocSinbo, allocDoctor, unfundedAmount, weightedRate);
    }
}
