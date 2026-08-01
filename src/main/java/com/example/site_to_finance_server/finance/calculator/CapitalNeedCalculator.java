package com.example.site_to_finance_server.finance.calculator;

import java.math.BigDecimal;

/**
 * 1단계 — 자금소요 계산 (finance-spec.md 4장 1단계, 레퍼런스 {@code finance_chain.capital_need()}).
 * 순수 함수. Spring 의존성·DB 접근 없음.
 */
public class CapitalNeedCalculator {

    /**
     * @param interiorRaw    인테리어 원자료(만원)
     * @param equipRaw       장비 원자료(만원)
     * @param interiorCurrent 인테리어 현재가(만원) = interiorRaw × kInterior(적용 시)
     * @param equipCurrent   장비 현재가(만원) = equipRaw × kEquip(적용 시)
     * @param depositEst     임대보증금(만원)
     * @param permitEtc      인허가·기타비용(만원, 백엔드 고정값)
     * @param workingCapital 초기운전자금(만원, 백엔드 고정값)
     * @param totalNeed      총소요자금(만원) = 위 다섯 항목의 합
     */
    public record Result(
            BigDecimal interiorRaw,
            BigDecimal equipRaw,
            BigDecimal kInterior,
            BigDecimal kEquip,
            BigDecimal interiorCurrent,
            BigDecimal equipCurrent,
            BigDecimal depositEst,
            BigDecimal permitEtc,
            BigDecimal workingCapital,
            BigDecimal totalNeed) {
    }

    /**
     * @param applyInflation false면 kInterior/kEquip을 1.0으로 두고 계산한다
     *                       ({@code inflation_comparison} 표시용 반사실 계산 — 4장 1단계 "물가 보정 전후 비교").
     *                       계산 결과를 바꾸는 기능이 아니라 표시 전용이므로, 실제 자금소요 산정에는
     *                       항상 {@code applyInflation=true}를 쓴다.
     */
    public Result calculate(
            CostReference cost,
            BigDecimal depositEst,
            BigDecimal permitEtc,
            BigDecimal workingCapital,
            boolean applyInflation) {
        BigDecimal kInterior = applyInflation ? cost.kInterior() : BigDecimal.ONE;
        BigDecimal kEquip = applyInflation ? cost.kEquip() : BigDecimal.ONE;

        BigDecimal interiorCurrent = cost.interiorRaw().multiply(kInterior, FinanceMath.MC);
        BigDecimal equipCurrent = cost.equipRaw().multiply(kEquip, FinanceMath.MC);

        BigDecimal totalNeed = interiorCurrent
                .add(equipCurrent, FinanceMath.MC)
                .add(depositEst, FinanceMath.MC)
                .add(permitEtc, FinanceMath.MC)
                .add(workingCapital, FinanceMath.MC);

        return new Result(
                cost.interiorRaw(),
                cost.equipRaw(),
                cost.kInterior(),
                cost.kEquip(),
                interiorCurrent,
                equipCurrent,
                depositEst,
                permitEtc,
                workingCapital,
                totalNeed);
    }
}
