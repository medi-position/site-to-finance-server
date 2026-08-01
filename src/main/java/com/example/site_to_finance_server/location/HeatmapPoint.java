package com.example.site_to_finance_server.location;

import java.math.BigDecimal;

/** 히트맵 격자 1점(AI팀 Phase 1 계약 2-1). {@code composite_score}는 0~100 스케일. */
public record HeatmapPoint(BigDecimal lat, BigDecimal lng, BigDecimal compositeScore) {
}
