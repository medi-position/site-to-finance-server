package com.example.site_to_finance_server.report.dto;

import com.example.site_to_finance_server.report.entity.FinanceReport;
import com.example.site_to_finance_server.report.entity.LocationReport;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * 통합 자금 리포트 응답(finance-spec.md 3절 ④).
 *
 * <p>{@code survival5y}에 {@code @JsonProperty}가 붙어 있는 이유: 전역 SNAKE_CASE
 * 전략은 camelCase 경계로 단어를 나누는데, "survival5y"는 "5" 앞에 대문자 경계가 없어
 * "survival5y"로 그대로 나가버린다(실제 API 스모크 테스트로 발견). 스펙 필드명
 * {@code survival_5y}를 명시적으로 고정한다.
 */
public record FinanceReportResponse(
        UUID financeReportId,
        UUID reportId,
        BigDecimal totalNeed,
        BigDecimal fundGap,
        boolean fullySelfFunded,
        BigDecimal allocCollateral,
        BigDecimal allocSinbo,
        BigDecimal allocDoctor,
        BigDecimal weightedRate,
        BigDecimal repayDuringGrace,
        BigDecimal repayAfterGrace,
        BigDecimal dscr,
        BigDecimal dscrDisp,
        String grade,
        String survGrade,
        String combinedGrade,
        String combinedReason,
        BigDecimal runwayMonths,
        boolean fundingFeasible,
        BigDecimal unfundedAmount,
        @JsonProperty("survival_5y") BigDecimal survival5y,
        BigDecimal survPct,
        String inflationComparison,
        String revenueEstimateDisclaimer,
        String guaranteeShortfallRiskNote,
        ReasonsResponse reasons) {

    public static FinanceReportResponse from(FinanceReport report, LocationReport locationReport) {
        return new FinanceReportResponse(
                report.getFinanceReportId(),
                report.getLocationReportId(),
                report.getTotalNeed(),
                report.getFundGap(),
                report.isFullySelfFunded(),
                report.getAllocCollateral(),
                report.getAllocSinbo(),
                report.getAllocDoctor(),
                report.getWeightedRate(),
                report.getRepayDuringGrace(),
                report.getRepayAfterGrace(),
                report.getDscr(),
                report.getDscrDisp(),
                report.getGrade(),
                report.getSurvGrade(),
                report.getCombinedGrade(),
                report.getCombinedReason(),
                report.getRunwayMonths(),
                report.isFundingFeasible(),
                report.getUnfundedAmount(),
                locationReport.getSurvival5y(),
                locationReport.getSurvPct(),
                report.getInflationComparison(),
                report.getRevenueEstimateDisclaimer(),
                report.getGuaranteeShortfallRiskNote(),
                ReasonsResponse.from(report));
    }
}
