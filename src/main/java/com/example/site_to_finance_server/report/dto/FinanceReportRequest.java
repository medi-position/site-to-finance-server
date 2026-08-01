package com.example.site_to_finance_server.report.dto;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.finance.calculator.CssGrade;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Phase 2 사용자 입력(finance-spec.md 3절 ②). 필드명·필수여부는 스펙 표를 그대로 따른다.
 *
 * <p>{@code collateralHousingStatus}는 의도적으로 자유 문자열이다 — LTV 계산에 반영되지
 * 않는 "수집만" 필드라(decisions.md 6-3) 타입을 엄격히 하는 실익이 없다.
 */
public record FinanceReportRequest(
        @NotNull UUID reportId,
        @NotNull Specialty specialty,
        @NotNull BigDecimal equity,
        Boolean collateralYn,
        String collateralRegion,
        BigDecimal collateralValue,
        String collateralHousingStatus,
        Integer age,
        BigDecimal income,
        CssGrade cssGrade,
        BigDecimal existingCredit) {

    public boolean hasCollateral() {
        return Boolean.TRUE.equals(collateralYn);
    }

    public BigDecimal existingCreditOrZero() {
        return existingCredit != null ? existingCredit : BigDecimal.ZERO;
    }
}
