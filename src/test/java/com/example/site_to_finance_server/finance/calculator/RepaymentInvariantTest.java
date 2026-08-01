package com.example.site_to_finance_server.finance.calculator;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * finance-spec.md 6절 Case E — 런웨이 분모 불변식. "거치중 &gt; 거치후"인 입력을 찾아
 * 골든 케이스로 추가하려 했으나, 현재 설계에서는 그런 입력이 존재할 수 없음을 증명으로
 * 닫았다 — 이 테스트는 그 증명을 코드로 박아두는 속성 테스트다.
 *
 * <p><b>증명 요지</b>: 거치가 있는 채널은 닥터론뿐이다(담보·신보는 grace=0 고정이라
 * 거치중/거치후 상환액이 항상 같다). 닥터론의 거치중 상환액은 이자만({@code P×r})이고
 * 거치후는 원리금균등({@code P×r(1+r)^n/((1+r)^n−1)})이다. 임의의 {@code n≥1, r>0}에서
 * 원리금균등 계수 {@code r(1+r)^n/((1+r)^n−1)}는 항상 {@code r}보다 크다 — 분모
 * {@code (1+r)^n−1}이 분자의 {@code (1+r)^n}보다 항상 작기 때문이다. 따라서 닥터론
 * 배분액이 0보다 크면 거치후 &gt; 거치중이 엄격하게 성립하고, 그 외에는 두 값이 같다.
 * 즉 {@code repay_after_grace ≥ repay_during_grace}가 입력에 관계없이 항상 성립한다.
 *
 * <p>거치가 있는 채널이 2개 이상으로 늘어나는 등 미래 설계가 바뀌면 이 불변식이 깨질 수
 * 있다 — {@link DscrCalculator}가 {@code max(repayDuringGrace, repayAfterGrace)}를
 * 굳이 유지하는 이유가 그 방어다. 이 테스트가 실패하기 시작하면 그 변경이 실제로
 * 일어난 것이니 런웨이 계산 쪽을 다시 점검해야 한다.
 */
class RepaymentInvariantTest {

    private static final int ITERATIONS = 5000;
    private static final RepaymentCalculator CALCULATOR = new RepaymentCalculator();

    @Test
    void repayAfterGraceIsNeverLessThanRepayDuringGrace() {
        Random random = new Random(42); // 재현 가능하도록 시드 고정

        for (int i = 0; i < ITERATIONS; i++) {
            // 담보·신보는 스펙상 거치 0개월로 고정된 채널이다 — 무작위로 흔들지 않는다.
            RepaymentCalculator.ChannelInput collateral = randomChannel(random, 0);
            RepaymentCalculator.ChannelInput sinbo = randomChannel(random, 0);

            // 거치가 있을 수 있는 채널은 닥터론뿐이다. term은 1개월 이상, grace는 0~(term-1).
            int doctorTerm = 1 + random.nextInt(360);
            int doctorGrace = random.nextInt(doctorTerm);
            BigDecimal doctorPrincipal = randomPrincipal(random);
            BigDecimal doctorRate = randomRate(random);
            RepaymentCalculator.ChannelInput doctor =
                    new RepaymentCalculator.ChannelInput(doctorPrincipal, doctorRate, doctorTerm, doctorGrace);

            RepaymentCalculator.Result result = CALCULATOR.calculate(collateral, sinbo, doctor);

            assertThat(result.repayAfterGrace())
                    .as("iteration %d: doctor principal=%s rate=%s term=%d grace=%d",
                            i, doctorPrincipal, doctorRate, doctorTerm, doctorGrace)
                    .isGreaterThanOrEqualTo(result.repayDuringGrace());

            boolean doctorHasGraceAndBalance =
                    doctorGrace > 0 && doctorPrincipal.compareTo(BigDecimal.ZERO) > 0;
            if (doctorHasGraceAndBalance) {
                assertThat(result.repayAfterGrace())
                        .as("iteration %d: 닥터론에 거치+잔액이 있으면 거치후가 엄격히 커야 한다", i)
                        .isGreaterThan(result.repayDuringGrace());
            }
        }
    }

    private RepaymentCalculator.ChannelInput randomChannel(Random random, int graceMonths) {
        int term = 12 + random.nextInt(348); // 1~29년
        return new RepaymentCalculator.ChannelInput(
                randomPrincipal(random), randomRate(random), term, graceMonths);
    }

    private BigDecimal randomPrincipal(Random random) {
        // 0~100,000만원. 0을 포함해 "배분액 없음" 경계도 같이 검증한다.
        return BigDecimal.valueOf(random.nextInt(100_001));
    }

    private BigDecimal randomRate(Random random) {
        // 0.1~15.0% 사이 연 금리. 0%는 이자·원리금이 둘 다 0이 되어 불변식이 무의미해지므로 제외.
        double rate = 0.1 + random.nextDouble() * 14.9;
        return BigDecimal.valueOf(rate);
    }
}
