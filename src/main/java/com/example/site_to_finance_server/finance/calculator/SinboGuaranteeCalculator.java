package com.example.site_to_finance_server.finance.calculator;

import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import java.math.BigDecimal;

/**
 * 3단계 — 신용보증기금 예비창업보증 심사 (finance-spec.md 4장 3단계).
 *
 * <p>보증한도 자체는 2단계의 신보한도 공식과 동일 구조라 별도 계산이 없다. 이 단계의
 * 실제 역할은 보증료율 {@code g} 판정뿐이다 — 청년특례(만39↓) 0.3% 또는 등급별 고정 1.25%.
 *
 * <p>청년특례 판정의 순환 의존(4장 3단계 "청년특례 판정의 순환 의존 — 해소 규칙"):
 * 청년특례 조건은 "만39↓ AND 보증금액 3억↓"인데 보증금액은 워터폴 배분 결과라 순환이
 * 생긴다. 현재 상수(신보심사한도=청년특례 보증상한=30,000)에서는 이 순환이 성립하지 않아
 * 나이만으로 판정한다. 이 불변식이 깨지면(신보심사한도를 3억 초과로 올리면) 2-pass
 * 재판정이 필요한데, 그건 아직 구현하지 않았다 — 현재 상수에서는 도달 불가능한 경로라
 * 예외로 막아둔다.
 */
public class SinboGuaranteeCalculator {

    public BigDecimal determineGuaranteeFeeRate(Integer age, FinanceAssumptions assumptions) {
        if (assumptions.getSinboReviewCap().compareTo(assumptions.getYouthGuaranteeCap()) > 0) {
            throw new IllegalStateException(
                    "신보심사한도(" + assumptions.getSinboReviewCap() + ")가 청년특례 보증상한("
                            + assumptions.getYouthGuaranteeCap() + ")을 초과합니다. "
                            + "이 경우 청년특례 판정에 순환 의존이 생겨 2-pass 재판정이 필요한데 "
                            + "아직 구현돼 있지 않습니다(finance-spec.md 4장 3단계 참고).");
        }
        boolean youth = age != null && age <= assumptions.getYouthAgeThreshold();
        return youth ? assumptions.getGuaranteeFee().getYouth() : assumptions.getGuaranteeFee().getStandard();
    }

    /** 리포트에 반드시 노출할 고지 2건(4장 3단계) — LLM 입력 ④의 필수 필드. */
    public static final class Disclaimers {

        public static final String REVENUE_ESTIMATE_DISCLAIMER =
                "신보 심사에서 추정매출액은 세무사·컨설팅업체를 통해 객관적으로 산정된 자료 제출이 "
                        + "원칙입니다. 본 서비스의 매출 추정치는 참고용이며, 실제 신청 시 공식 자료로 "
                        + "교체해야 합니다.";

        public static final String GUARANTEE_SHORTFALL_RISK_NOTE =
                "보증기간 만료 시 추정매출액을 달성하지 못하면 실제 매출액의 50% 기준으로 보증금 "
                        + "상환이 재산정·요구될 수 있습니다.";

        private Disclaimers() {
        }
    }
}
