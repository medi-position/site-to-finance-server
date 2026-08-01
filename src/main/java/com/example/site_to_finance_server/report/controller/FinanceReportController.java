package com.example.site_to_finance_server.report.controller;

import com.example.site_to_finance_server.report.dto.FinanceReportRequest;
import com.example.site_to_finance_server.report.dto.FinanceReportResponse;
import com.example.site_to_finance_server.report.service.FinanceReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 2 — 통합 자금 리포트.
 *
 * <p>경로는 AI팀 Phase 1 계약({@code POST /api/v1/analysis/location})과 짝을 맞춘
 * 제안값이다. 프론트팀과 별도로 합의된 경로가 있으면 이쪽만 바꾸면 된다 — 나머지
 * 서비스/DTO 로직은 경로와 무관하다.
 */
@RestController
public class FinanceReportController {

    private final FinanceReportService financeReportService;

    public FinanceReportController(FinanceReportService financeReportService) {
        this.financeReportService = financeReportService;
    }

    @PostMapping("/api/v1/analysis/finance")
    public ResponseEntity<FinanceReportResponse> createFinanceReport(@Valid @RequestBody FinanceReportRequest request) {
        FinanceReportResponse response = financeReportService.createReport(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
