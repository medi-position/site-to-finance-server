package com.example.site_to_finance_server.report.dto;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.finance.calculator.CssGrade;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
        @NotNull @DecimalMin(value = "0", message = "equity는 0 이상이어야 합니다") BigDecimal equity,
        Boolean collateralYn,
        String collateralRegion,
        @DecimalMin(value = "0", message = "collateral_value는 0 이상이어야 합니다") BigDecimal collateralValue,
        String collateralHousingStatus,
        @Min(value = 1, message = "age는 1 이상이어야 합니다")
        @Max(value = 120, message = "age는 120 이하여야 합니다") Integer age,
        @DecimalMin(value = "0", message = "income은 0 이상이어야 합니다") BigDecimal income,
        CssGrade cssGrade,
        @DecimalMin(value = "0", message = "existing_credit은 0 이상이어야 합니다") BigDecimal existingCredit) {

    public boolean hasCollateral() {
        return Boolean.TRUE.equals(collateralYn);
    }

    public BigDecimal existingCreditOrZero() {
        return existingCredit != null ? existingCredit : BigDecimal.ZERO;
    }
}
