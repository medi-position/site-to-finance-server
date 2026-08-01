package com.example.site_to_finance_server.finance.calculator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import java.math.BigDecimal;
import java.util.EnumMap;
import org.junit.jupiter.api.Test;

/**
 * finance-spec.md 6절 골든 회귀 픽스처. 계산 코드를 수정한 직후 항상 돌린다.
 *
 * <p>여기서 쓰는 {@link FinanceAssumptions}은 6절 "공통 상수(테스트 프로파일 고정값)"를
 * 코드로 직접 박아 넣은 것이다 — application.yaml 운영값이 나중에 바뀌어도 이 테스트는
 * 흔들리지 않는다(6절이 요구하는 격리를 application-test.yaml 대신 이 방식으로 만족한다).
 *
 * <p>6장 표의 반올림 전 값은 여기서 offset()으로 비교한다(스펙 문서 자체가 34자리 정밀도
 * 검산값을 6자리 안팎으로 줄여 적어뒀기 때문 — DECIMAL64 원값과 마지막 자리가 다를 수 있음).
 * 표시값(정수/2자리 내림 등)은 정확히 일치해야 한다.
 */
class FinanceChainGoldenTest {

    /** 정형외과 COST_TABLE 행(3절 ③). Case A/B/C/D/J가 전부 이 진료과다. */
    private static final CostReference ORTHOPEDICS_COST =
            new CostReference(bd(13000), bd(26285), bd("1.85"), bd("1.20"));

    private record ChainResult(
            CapitalNeedCalculator.Result capitalNeed,
            FundingLimitCalculator.Result fundingLimit,
            BigDecimal guaranteeFeeRate,
            WaterfallAllocationCalculator.Result allocation,
            RepaymentCalculator.Result repayment,
            DscrCalculator.Result dscr) {

        boolean fullySelfFunded() {
            return fundingLimit.fundGap().compareTo(BigDecimal.ZERO) == 0;
        }
    }

    private record Persona(
            Specialty specialty,
            CostReference cost,
            BigDecimal equity,
            boolean collateralYn,
            boolean regionRegulated,
            BigDecimal collateralValue,
            BigDecimal income,
            CssGrade cssGrade,
            BigDecimal existingCredit,
            Integer age,
            BigDecimal revMonthMin,
            BigDecimal revMonthMax,
            BigDecimal survPct) {
    }

    private ChainResult runChain(Persona p, FinanceAssumptions a) {
        CapitalNeedCalculator.Result capitalNeed = new CapitalNeedCalculator()
                .calculate(p.cost(), bd(10000), a.getPermitEtc(), a.getWorkingCapital(), true);

        FundingLimitCalculator.Result fundingLimit = new FundingLimitCalculator().calculate(
                new FundingLimitCalculator.Input(
                        capitalNeed.totalNeed(),
                        p.equity(),
                        p.collateralYn(),
                        p.regionRegulated(),
                        p.collateralValue(),
                        p.income(),
                        p.cssGrade(),
                        p.existingCredit(),
                        p.revMonthMin(),
                        p.revMonthMax()),
                a);

        BigDecimal g = new SinboGuaranteeCalculator().determineGuaranteeFeeRate(p.age(), a);

        var costs = new WaterfallAllocationCalculator.EffectiveCosts(
                a.getRate().getMortgage(),
                a.getRate().getSinboBank().add(g),
                a.getRate().getDoctorLoan());
        var limits = new WaterfallAllocationCalculator.ChannelLimits(
                fundingLimit.collateralLimit(), fundingLimit.sinboLimit(), fundingLimit.doctorLimit());
        WaterfallAllocationCalculator.Result allocation =
                new WaterfallAllocationCalculator().calculate(fundingLimit.fundGap(), limits, costs);

        RepaymentCalculator.Result repayment = new RepaymentCalculator().calculate(
                new RepaymentCalculator.ChannelInput(
                        allocation.allocCollateral(), a.getRate().getMortgage(),
                        a.getTerm().getCollateralMonths(), a.getGrace().getCollateralMonths()),
                new RepaymentCalculator.ChannelInput(
                        allocation.allocSinbo(), costs.sinbo(),
                        a.getTerm().getSinboMonths(), a.getGrace().getSinboMonths()),
                new RepaymentCalculator.ChannelInput(
                        allocation.allocDoctor(), a.getRate().getDoctorLoan(),
                        a.getTerm().getDoctorMonths(), a.getGrace().getDoctorMonths()));

        DscrCalculator.Result dscr = new DscrCalculator().calculate(
                new DscrCalculator.Input(
                        p.revMonthMin(),
                        p.revMonthMax(),
                        a.getOpMargin().get(p.specialty()),
                        BigDecimal.ZERO,
                        repayment.repayDuringGrace(),
                        repayment.repayAfterGrace(),
                        a.getWorkingCapital(),
                        p.survPct()),
                a);

        return new ChainResult(capitalNeed, fundingLimit, g, allocation, repayment, dscr);
    }

    private static FinanceAssumptions goldenAssumptions(BigDecimal doctorLoanRate) {
        FinanceAssumptions a = new FinanceAssumptions();
        a.getRate().setMortgage(bd("4.2"));
        a.getRate().setSinboBank(bd("4.5"));
        a.getRate().setDoctorLoan(doctorLoanRate);
        a.getGuaranteeFee().setYouth(bd("0.3"));
        a.getGuaranteeFee().setStandard(bd("1.25"));
        a.getLtv().setRegulated(bd("0.40"));
        a.getLtv().setNormal(bd("0.70"));
        a.getTerm().setCollateralMonths(240);
        a.getTerm().setSinboMonths(84);
        a.getTerm().setDoctorMonths(84);
        a.getGrace().setCollateralMonths(0);
        a.getGrace().setSinboMonths(0);
        a.getGrace().setDoctorMonths(6);
        a.getDscrGrade().setGood(bd("1.2"));
        a.getDscrGrade().setWarn(bd("1.0"));
        a.getSurvivalGrade().setGood(bd("0.67"));
        a.getSurvivalGrade().setWarn(bd("0.33"));
        a.setSinboReviewCap(bd(30000));
        a.setDoctorLoanCap(bd(30000));
        a.setPermitEtc(bd(1000));
        a.setWorkingCapital(bd(3000));
        a.setYouthAgeThreshold(39);
        a.setYouthGuaranteeCap(bd(30000));

        var cssMultiplier = new EnumMap<CssGrade, BigDecimal>(CssGrade.class);
        cssMultiplier.put(CssGrade.ONE_TWO, bd(5));
        cssMultiplier.put(CssGrade.THREE_FOUR, bd(4));
        cssMultiplier.put(CssGrade.FIVE_SIX, bd(3));
        a.setCssMultiplier(cssMultiplier);

        var opMargin = new EnumMap<Specialty, BigDecimal>(Specialty.class);
        opMargin.put(Specialty.ORTHOPEDICS, bd("26.6"));
        opMargin.put(Specialty.PEDIATRICS, bd("33.5"));
        opMargin.put(Specialty.DENTAL, bd("30.0"));
        opMargin.put(Specialty.ORIENTAL_MEDICINE, bd("36.0"));
        a.setOpMargin(opMargin);

        return a;
    }

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private static BigDecimal bd(long v) {
        return BigDecimal.valueOf(v);
    }

    // ── Case A — 정형외과 페르소나(기준 케이스) ─────────────────────────

    @Test
    void caseA_orthopedicsPersona() {
        FinanceAssumptions a = goldenAssumptions(bd("6.09"));
        Persona persona = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(8000),
                true, true, bd(40000),
                bd(8000), CssGrade.ONE_TWO, bd(0),
                35, bd(2800), bd(4200), null);

        ChainResult r = runChain(persona, a);

        assertThat(r.capitalNeed().totalNeed()).isEqualByComparingTo(bd(69592));
        assertThat(r.fundingLimit().fundGap()).isEqualByComparingTo(bd(61592));
        assertThat(r.fundingLimit().collateralLimit()).isEqualByComparingTo(bd(16000));
        assertThat(r.fundingLimit().sinboLimit()).isEqualByComparingTo(bd(21000));
        assertThat(r.fundingLimit().doctorLimit()).isEqualByComparingTo(bd(30000));
        assertThat(r.guaranteeFeeRate()).isEqualByComparingTo(bd("0.3")); // 만35세 → 청년특례

        assertThat(r.allocation().allocCollateral()).isEqualByComparingTo(bd(16000));
        assertThat(r.allocation().allocSinbo()).isEqualByComparingTo(bd(21000));
        assertThat(r.allocation().allocDoctor()).isEqualByComparingTo(bd(24592));
        assertThat(r.allocation().unfundedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().weightedRate().doubleValue()).isCloseTo(5.159197, offset(0.001));

        assertThat(r.repayment().repayDuringGrace().doubleValue()).isCloseTo(518.2983, offset(0.01));
        assertThat(r.repayment().repayAfterGrace().doubleValue()).isCloseTo(776.0735, offset(0.01));

        assertThat(r.dscr().dscr().doubleValue()).isCloseTo(1.199629, offset(0.0005));
        assertThat(r.dscr().dscrDisplay()).isEqualByComparingTo(bd("1.19"));
        assertThat(r.dscr().grade()).isEqualTo("주의");
        assertThat(r.dscr().survGrade()).isNull();
        assertThat(r.dscr().combinedGrade()).isEqualTo("주의");
        assertThat(r.dscr().runwayMonths()).isEqualByComparingTo(bd("3.9"));
    }

    // ── Case B — 닥터론 우대금리 5.0%(워터폴 순위 역전) ─────────────────

    @Test
    void caseB_doctorLoanPreferentialRateFlipsWaterfallOrder() {
        FinanceAssumptions a = goldenAssumptions(bd("5.0"));
        Persona persona = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(8000),
                true, true, bd(40000),
                bd(8000), CssGrade.ONE_TWO, bd(0),
                45, bd(2800), bd(4200), null); // 45세 → 청년특례 미적용

        ChainResult r = runChain(persona, a);

        assertThat(r.guaranteeFeeRate()).isEqualByComparingTo(bd("1.25"));
        assertThat(r.allocation().allocCollateral()).isEqualByComparingTo(bd(16000));
        assertThat(r.allocation().allocDoctor()).isEqualByComparingTo(bd(30000)); // 한도 소진
        assertThat(r.allocation().allocSinbo()).isEqualByComparingTo(bd(15592)); // 잔여
        assertThat(r.allocation().unfundedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().weightedRate().doubleValue()).isCloseTo(4.982043, offset(0.001));

        assertThat(r.repayment().repayDuringGrace().doubleValue()).isCloseTo(449.5638, offset(0.01));
        assertThat(r.repayment().repayAfterGrace().doubleValue()).isCloseTo(775.8524, offset(0.01));

        assertThat(r.dscr().dscrDisplay()).isEqualByComparingTo(bd("1.19"));
        assertThat(r.dscr().grade()).isEqualTo("주의");
        assertThat(r.dscr().runwayMonths()).isEqualByComparingTo(bd("3.9"));
    }

    // ── Case C — 담보 없음(조달 미충족) ─────────────────────────────────

    @Test
    void caseC_noCollateralLeavesUnfundedGap() {
        FinanceAssumptions a = goldenAssumptions(bd("6.09"));
        Persona persona = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(8000),
                false, true, bd(40000), // collateralYn=false — region/value는 무시됨
                bd(8000), CssGrade.ONE_TWO, bd(0),
                35, bd(2800), bd(4200), null);

        ChainResult r = runChain(persona, a);

        assertThat(r.fundingLimit().collateralLimit()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().allocCollateral()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().allocSinbo()).isEqualByComparingTo(bd(21000));
        assertThat(r.allocation().allocDoctor()).isEqualByComparingTo(bd(30000));
        assertThat(r.allocation().unfundedAmount()).isEqualByComparingTo(bd(10592));
        assertThat(r.allocation().weightedRate().doubleValue()).isCloseTo(5.558824, offset(0.001));

        // 주목: 조달이 1억 이상 부족한데 DSCR은 오히려 "양호"로 올라간다(빚이 적어서).
        assertThat(r.dscr().dscrDisplay()).isEqualByComparingTo(bd("1.22"));
        assertThat(r.dscr().grade()).isEqualTo("양호");
        assertThat(r.dscr().runwayMonths()).isEqualByComparingTo(bd("3.9"));
    }

    // ── Case D — 전액 자기자본(fund_gap=0) ──────────────────────────────

    @Test
    void caseD_fullySelfFundedProducesNullsNotZeros() {
        FinanceAssumptions a = goldenAssumptions(bd("6.09"));
        Persona persona = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(70000),
                true, true, bd(40000),
                bd(8000), CssGrade.ONE_TWO, bd(0),
                35, bd(2800), bd(4200), null);

        ChainResult r = runChain(persona, a);

        assertThat(r.fundingLimit().fundGap()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.fullySelfFunded()).isTrue();
        assertThat(r.allocation().allocCollateral()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().allocSinbo()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().allocDoctor()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().unfundedAmount()).isEqualByComparingTo(BigDecimal.ZERO);

        // divergence #1/#2/#3 — 0이 아니라 null(정의 불가)이어야 한다.
        assertThat(r.allocation().weightedRate()).isNull();
        assertThat(r.dscr().dscr()).isNull();
        assertThat(r.dscr().dscrDisplay()).isNull();
        assertThat(r.dscr().grade()).isEqualTo("N/A");
        assertThat(r.dscr().combinedGrade()).isEqualTo("N/A");
        assertThat(r.dscr().runwayMonths()).isNull();
    }

    // ── Case H — 1단계 진료과별 총소요(참조표 검증) ─────────────────────

    @Test
    void caseH_totalNeedPerSpecialty() {
        BigDecimal deposit = bd(10000);
        BigDecimal permitEtc = bd(1000);
        BigDecimal workingCapital = bd(3000);
        var calc = new CapitalNeedCalculator();

        var orthopedics = calc.calculate(
                new CostReference(bd(13000), bd(26285), bd("1.85"), bd("1.20")),
                deposit, permitEtc, workingCapital, true);
        assertThat(orthopedics.totalNeed()).isEqualByComparingTo(bd(69592));

        var pediatrics = calc.calculate(
                new CostReference(bd(6000), bd(13800), bd("1.85"), bd("1.20")),
                deposit, permitEtc, workingCapital, true);
        assertThat(pediatrics.totalNeed()).isEqualByComparingTo(bd(41660));

        var dental = calc.calculate(
                new CostReference(bd(13000), bd(17500), bd("1.00"), bd("1.00")),
                deposit, permitEtc, workingCapital, true);
        assertThat(dental.totalNeed()).isEqualByComparingTo(bd(44500));

        var orientalMedicine = calc.calculate(
                new CostReference(bd(6500), bd(0), bd("1.00"), bd("1.00")),
                deposit, permitEtc, workingCapital, true);
        assertThat(orientalMedicine.totalNeed()).isEqualByComparingTo(bd(20500));
        assertThat(orientalMedicine.equipCurrent()).isEqualByComparingTo(BigDecimal.ZERO); // 0 곱셈 예외 없음
    }

    // ── Case I — 종합 리스크 등급(surv_pct 반영) ────────────────────────
    // Case A/C에 surv_pct만 바꿔 넣는다. DSCR·금액·금리는 전부 불변이어야 한다.

    @Test
    void caseI_survPctOnlyAffectsGradeNeverAmounts() {
        FinanceAssumptions a = goldenAssumptions(bd("6.09"));
        Persona base = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(8000),
                true, true, bd(40000),
                bd(8000), CssGrade.ONE_TWO, bd(0),
                35, bd(2800), bd(4200), null);

        // I-1: surv_pct 없음 → 생존 등급 미산정, 종합 = DSCR 등급
        ChainResult i1 = runChain(base, a);
        assertThat(i1.dscr().survGrade()).isNull();
        assertThat(i1.dscr().combinedGrade()).isEqualTo("주의");

        // I-2: 생존이 좋아도(0.80=양호) DSCR(주의)이 완화되지 않는다 — min의 핵심 검증
        ChainResult i2 = runChain(withSurvPct(base, bd("0.80")), a);
        assertThat(i2.dscr().survGrade()).isEqualTo("양호");
        assertThat(i2.dscr().combinedGrade()).isEqualTo("주의");

        // I-3: 같은 구간
        ChainResult i3 = runChain(withSurvPct(base, bd("0.50")), a);
        assertThat(i3.dscr().survGrade()).isEqualTo("주의");
        assertThat(i3.dscr().combinedGrade()).isEqualTo("주의");

        // I-4: 생존이 나쁘면(0.20=위험) 종합 등급이 내려간다
        ChainResult i4 = runChain(withSurvPct(base, bd("0.20")), a);
        assertThat(i4.dscr().survGrade()).isEqualTo("위험");
        assertThat(i4.dscr().combinedGrade()).isEqualTo("위험");

        // 금액·금리·DSCR 원값은 I-1~I-4 전부 동일해야 한다.
        for (ChainResult r : new ChainResult[] {i1, i2, i3, i4}) {
            assertThat(r.dscr().dscr().doubleValue()).isCloseTo(1.199629, offset(0.0005));
            assertThat(r.allocation().allocCollateral()).isEqualByComparingTo(bd(16000));
            assertThat(r.allocation().allocSinbo()).isEqualByComparingTo(bd(21000));
            assertThat(r.allocation().allocDoctor()).isEqualByComparingTo(bd(24592));
        }

        // I-5: Case C(담보없음) 베이스 + surv_pct=0.20 → DSCR 양호여도 입지가 나쁘면 하향
        Persona noCollateral = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(8000),
                false, true, bd(40000),
                bd(8000), CssGrade.ONE_TWO, bd(0),
                35, bd(2800), bd(4200), bd("0.20"));
        ChainResult i5 = runChain(noCollateral, a);
        assertThat(i5.dscr().grade()).isEqualTo("양호");
        assertThat(i5.dscr().survGrade()).isEqualTo("위험");
        assertThat(i5.dscr().combinedGrade()).isEqualTo("위험");
        assertThat(i5.allocation().unfundedAmount()).isEqualByComparingTo(bd(10592)); // 조달 실패는 독립적으로 유지
    }

    private Persona withSurvPct(Persona base, BigDecimal survPct) {
        return new Persona(
                base.specialty(), base.cost(), base.equity(), base.collateralYn(), base.regionRegulated(),
                base.collateralValue(), base.income(), base.cssGrade(), base.existingCredit(), base.age(),
                base.revMonthMin(), base.revMonthMax(), survPct);
    }

    // ── Case J — DSCR "위험" 등급(A~I에 없는 분기) ──────────────────────

    @Test
    void caseJ_dscrDangerGradeFromLowerRevenueEstimate() {
        FinanceAssumptions a = goldenAssumptions(bd("6.09"));
        Persona persona = new Persona(
                Specialty.ORTHOPEDICS, ORTHOPEDICS_COST, bd(8000),
                true, true, bd(40000),
                bd(8000), CssGrade.ONE_TWO, bd(0),
                35, bd(2445), bd(3404), null); // 실좌표 예상매출 범위(낮음)

        ChainResult r = runChain(persona, a);

        assertThat(r.fundingLimit().revAnnual()).isEqualByComparingTo(bd(35094));
        assertThat(r.fundingLimit().sinboLimit()).isEqualByComparingTo(bd(17547));
        assertThat(r.allocation().allocCollateral()).isEqualByComparingTo(bd(16000));
        assertThat(r.allocation().allocSinbo()).isEqualByComparingTo(bd(17547));
        assertThat(r.allocation().allocDoctor()).isEqualByComparingTo(bd(28045));
        assertThat(r.allocation().unfundedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.allocation().weightedRate().doubleValue()).isCloseTo(5.231518, offset(0.001));

        assertThat(r.repayment().repayDuringGrace().doubleValue()).isCloseTo(487.3417, offset(0.01));
        assertThat(r.repayment().repayAfterGrace().doubleValue()).isCloseTo(781.3115, offset(0.01));

        assertThat(r.dscr().dscr().doubleValue()).isCloseTo(0.995655, offset(0.0005));
        assertThat(r.dscr().dscrDisplay()).isEqualByComparingTo(bd("0.99"));
        assertThat(r.dscr().grade()).isEqualTo("위험"); // ratio < 1.0 분기 — A~I 어디에도 없던 경로
        assertThat(r.dscr().runwayMonths()).isEqualByComparingTo(bd("3.8"));
    }
}
