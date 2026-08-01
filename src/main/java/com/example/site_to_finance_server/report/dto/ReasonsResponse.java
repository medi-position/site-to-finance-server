package com.example.site_to_finance_server.report.dto;

import com.example.site_to_finance_server.report.entity.FinanceReport;

/** finance-spec.md 3절 ④ "reasons 딕셔너리" — LLM 프롬프트 근거 문장. */
public record ReasonsResponse(
        String allocationOrder,
        String dscrReason,
        String combinedRisk,
        String funding,
        String inflation,
        String survival) {

    public static ReasonsResponse from(FinanceReport report) {
        return new ReasonsResponse(
                report.getReasonAllocationOrder(),
                report.getReasonDscr(),
                report.getCombinedReason(),
                report.getReasonFunding(),
                report.getReasonInflation(),
                report.getReasonSurvival());
    }
}
