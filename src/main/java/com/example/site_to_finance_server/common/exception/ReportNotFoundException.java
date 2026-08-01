package com.example.site_to_finance_server.common.exception;

import java.util.UUID;

/** report_id가 없거나 TTL(24h)이 만료된 경우 — 404 (finance-spec.md 5장). */
public class ReportNotFoundException extends RuntimeException {

    public ReportNotFoundException(UUID reportId) {
        super("report_id를 찾을 수 없거나 만료되었습니다: " + reportId);
    }
}
