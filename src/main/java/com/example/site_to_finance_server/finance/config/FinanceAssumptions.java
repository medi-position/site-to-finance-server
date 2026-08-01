package com.example.site_to_finance_server.finance.config;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.finance.calculator.CssGrade;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * finance-spec.md 3절 ③ "금리·한도·조건" 표를 그대로 옮긴 설정값. ★ 가정치를 코드에
 * 하드코딩하지 않는다는 규칙에 따라 전부 application.yaml에서 주입한다.
 *
 * <p>{@code target_dscr}(1.25)은 일부러 옮기지 않았다 — 레퍼런스에 정의만 있고
 * 어떤 계산에도 쓰이지 않아서, 옮기면 판정 기준으로 오해받는다(3절 ③ 주의사항).
 * {@code living_cost}도 여기 없다 — 계산기 메서드의 선택 인자로만 받는다(API 미노출,
 * 8절 #2 미결정).
 */
@ConfigurationProperties(prefix = "finance")
public class FinanceAssumptions {

    private Rate rate = new Rate();
    private GuaranteeFee guaranteeFee = new GuaranteeFee();
    private Ltv ltv = new Ltv();
    private Term term = new Term();
    private Grace grace = new Grace();
    private DscrGrade dscrGrade = new DscrGrade();
    private SurvivalGrade survivalGrade = new SurvivalGrade();

    private BigDecimal sinboReviewCap;
    private BigDecimal doctorLoanCap;
    private BigDecimal permitEtc;
    private BigDecimal workingCapital;
    private int youthAgeThreshold;
    private BigDecimal youthGuaranteeCap;
    private Map<CssGrade, BigDecimal> cssMultiplier = new EnumMap<>(CssGrade.class);
    /** 진료과별 영업이익률(%) — DSCR 분자. AI 모듈 출력이 아니라 백엔드 상수(3절 ③). */
    private Map<Specialty, BigDecimal> opMargin = new EnumMap<>(Specialty.class);

    public Map<Specialty, BigDecimal> getOpMargin() {
        return opMargin;
    }

    public void setOpMargin(Map<Specialty, BigDecimal> opMargin) {
        this.opMargin = opMargin;
    }

    public Rate getRate() {
        return rate;
    }

    public void setRate(Rate rate) {
        this.rate = rate;
    }

    public GuaranteeFee getGuaranteeFee() {
        return guaranteeFee;
    }

    public void setGuaranteeFee(GuaranteeFee guaranteeFee) {
        this.guaranteeFee = guaranteeFee;
    }

    public Ltv getLtv() {
        return ltv;
    }

    public void setLtv(Ltv ltv) {
        this.ltv = ltv;
    }

    public Term getTerm() {
        return term;
    }

    public void setTerm(Term term) {
        this.term = term;
    }

    public Grace getGrace() {
        return grace;
    }

    public void setGrace(Grace grace) {
        this.grace = grace;
    }

    public DscrGrade getDscrGrade() {
        return dscrGrade;
    }

    public void setDscrGrade(DscrGrade dscrGrade) {
        this.dscrGrade = dscrGrade;
    }

    public SurvivalGrade getSurvivalGrade() {
        return survivalGrade;
    }

    public void setSurvivalGrade(SurvivalGrade survivalGrade) {
        this.survivalGrade = survivalGrade;
    }

    public BigDecimal getSinboReviewCap() {
        return sinboReviewCap;
    }

    public void setSinboReviewCap(BigDecimal sinboReviewCap) {
        this.sinboReviewCap = sinboReviewCap;
    }

    public BigDecimal getDoctorLoanCap() {
        return doctorLoanCap;
    }

    public void setDoctorLoanCap(BigDecimal doctorLoanCap) {
        this.doctorLoanCap = doctorLoanCap;
    }

    public BigDecimal getPermitEtc() {
        return permitEtc;
    }

    public void setPermitEtc(BigDecimal permitEtc) {
        this.permitEtc = permitEtc;
    }

    public BigDecimal getWorkingCapital() {
        return workingCapital;
    }

    public void setWorkingCapital(BigDecimal workingCapital) {
        this.workingCapital = workingCapital;
    }

    public int getYouthAgeThreshold() {
        return youthAgeThreshold;
    }

    public void setYouthAgeThreshold(int youthAgeThreshold) {
        this.youthAgeThreshold = youthAgeThreshold;
    }

    public BigDecimal getYouthGuaranteeCap() {
        return youthGuaranteeCap;
    }

    public void setYouthGuaranteeCap(BigDecimal youthGuaranteeCap) {
        this.youthGuaranteeCap = youthGuaranteeCap;
    }

    public Map<CssGrade, BigDecimal> getCssMultiplier() {
        return cssMultiplier;
    }

    public void setCssMultiplier(Map<CssGrade, BigDecimal> cssMultiplier) {
        this.cssMultiplier = cssMultiplier;
    }

    /** 담보/신보 은행측/닥터론 표면금리(%). */
    public static class Rate {
        private BigDecimal mortgage;
        private BigDecimal sinboBank;
        private BigDecimal doctorLoan;

        public BigDecimal getMortgage() {
            return mortgage;
        }

        public void setMortgage(BigDecimal mortgage) {
            this.mortgage = mortgage;
        }

        public BigDecimal getSinboBank() {
            return sinboBank;
        }

        public void setSinboBank(BigDecimal sinboBank) {
            this.sinboBank = sinboBank;
        }

        public BigDecimal getDoctorLoan() {
            return doctorLoan;
        }

        public void setDoctorLoan(BigDecimal doctorLoan) {
            this.doctorLoan = doctorLoan;
        }
    }

    /** 신보 보증료율(%) — 청년특례 고정 vs 등급별 고정(개인별 차등 없음, 6-1 합의). */
    public static class GuaranteeFee {
        private BigDecimal youth;
        private BigDecimal standard;

        public BigDecimal getYouth() {
            return youth;
        }

        public void setYouth(BigDecimal youth) {
            this.youth = youth;
        }

        public BigDecimal getStandard() {
            return standard;
        }

        public void setStandard(BigDecimal standard) {
            this.standard = standard;
        }
    }

    /** 담보대출 LTV — 항상 무주택 기준(주택보유상태 미반영, 6-3 합의). */
    public static class Ltv {
        private BigDecimal regulated;
        private BigDecimal normal;

        public BigDecimal getRegulated() {
            return regulated;
        }

        public void setRegulated(BigDecimal regulated) {
            this.regulated = regulated;
        }

        public BigDecimal getNormal() {
            return normal;
        }

        public void setNormal(BigDecimal normal) {
            this.normal = normal;
        }
    }

    /** 채널별 만기(개월). */
    public static class Term {
        private int collateralMonths;
        private int sinboMonths;
        private int doctorMonths;

        public int getCollateralMonths() {
            return collateralMonths;
        }

        public void setCollateralMonths(int collateralMonths) {
            this.collateralMonths = collateralMonths;
        }

        public int getSinboMonths() {
            return sinboMonths;
        }

        public void setSinboMonths(int sinboMonths) {
            this.sinboMonths = sinboMonths;
        }

        public int getDoctorMonths() {
            return doctorMonths;
        }

        public void setDoctorMonths(int doctorMonths) {
            this.doctorMonths = doctorMonths;
        }
    }

    /** 채널별 거치기간(개월). */
    public static class Grace {
        private int collateralMonths;
        private int sinboMonths;
        private int doctorMonths;

        public int getCollateralMonths() {
            return collateralMonths;
        }

        public void setCollateralMonths(int collateralMonths) {
            this.collateralMonths = collateralMonths;
        }

        public int getSinboMonths() {
            return sinboMonths;
        }

        public void setSinboMonths(int sinboMonths) {
            this.sinboMonths = sinboMonths;
        }

        public int getDoctorMonths() {
            return doctorMonths;
        }

        public void setDoctorMonths(int doctorMonths) {
            this.doctorMonths = doctorMonths;
        }
    }

    /** DSCR 등급 컷 — 양호 ≥ good, 주의 ≥ warn, 그 미만 위험. 판정은 원값 기준(2절). */
    public static class DscrGrade {
        private BigDecimal good;
        private BigDecimal warn;

        public BigDecimal getGood() {
            return good;
        }

        public void setGood(BigDecimal good) {
            this.good = good;
        }

        public BigDecimal getWarn() {
            return warn;
        }

        public void setWarn(BigDecimal warn) {
            this.warn = warn;
        }
    }

    /** 생존 등급 컷(진료과 내 백분위 3분위, ★관행적 구간). */
    public static class SurvivalGrade {
        private BigDecimal good;
        private BigDecimal warn;

        public BigDecimal getGood() {
            return good;
        }

        public void setGood(BigDecimal good) {
            this.good = good;
        }

        public BigDecimal getWarn() {
            return warn;
        }

        public void setWarn(BigDecimal warn) {
            this.warn = warn;
        }
    }
}
