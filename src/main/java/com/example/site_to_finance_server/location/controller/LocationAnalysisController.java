package com.example.site_to_finance_server.location.controller;

import com.example.site_to_finance_server.location.dto.LocationAnalysisRequest;
import com.example.site_to_finance_server.location.dto.LocationAnalysisResponse;
import com.example.site_to_finance_server.location.service.LocationAnalysisService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Phase 1 — 입지 추천. 경로는 AI팀 계약 그대로({@code POST /api/v1/analysis/location}). */
@RestController
public class LocationAnalysisController {

    private final LocationAnalysisService locationAnalysisService;

    public LocationAnalysisController(LocationAnalysisService locationAnalysisService) {
        this.locationAnalysisService = locationAnalysisService;
    }

    @PostMapping("/api/v1/analysis/location")
    public ResponseEntity<LocationAnalysisResponse> analyze(@Valid @RequestBody LocationAnalysisRequest request) {
        return ResponseEntity.ok(locationAnalysisService.analyze(request));
    }
}
