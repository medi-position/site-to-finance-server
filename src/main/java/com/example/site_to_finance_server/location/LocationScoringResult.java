package com.example.site_to_finance_server.location;

import java.util.List;

/** {@link com.example.site_to_finance_server.location.port.LocationScoringPort} 출력. */
public record LocationScoringResult(List<HeatmapPoint> heatmap, List<CandidateZone> candidates) {
}
