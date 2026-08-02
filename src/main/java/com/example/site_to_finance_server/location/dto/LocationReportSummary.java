package com.example.site_to_finance_server.location.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Phase 1 진단 리포트 요약(AI팀 계약 2-3). 여기 {@code reportId}는 1순위 후보구역
 * 것이지만, 다른 순위 후보로 Phase 2를 부르려면 {@code candidates[i].report_id}를
 * 쓰면 된다 — 모든 후보가 각자의 report_id를 갖는다.
 */
public record LocationReportSummary(UUID reportId, String mode, String text, Instant generatedAt) {
}
