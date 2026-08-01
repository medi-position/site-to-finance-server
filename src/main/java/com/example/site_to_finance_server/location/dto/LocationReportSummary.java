package com.example.site_to_finance_server.location.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Phase 1 진단 리포트 요약(AI팀 계약 2-3). {@code reportId}는 Top-1 후보구역에
 * 대해서만 발급한다 — 다중 후보 각각의 report_id 지원은 후속 과제로 미룬다.
 */
public record LocationReportSummary(UUID reportId, String mode, String text, Instant generatedAt) {
}
