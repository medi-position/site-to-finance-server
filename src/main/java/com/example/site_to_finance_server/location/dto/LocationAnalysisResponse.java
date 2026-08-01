package com.example.site_to_finance_server.location.dto;

import com.example.site_to_finance_server.location.CandidateZone;
import com.example.site_to_finance_server.location.HeatmapPoint;
import java.util.List;

/** Phase 1 응답(AI팀 계약 2절). */
public record LocationAnalysisResponse(
        List<HeatmapPoint> heatmap,
        List<CandidateZone> candidates,
        LocationReportSummary locationReport) {
}
