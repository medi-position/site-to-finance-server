package com.example.site_to_finance_server.location.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Phase 1 → Phase 2 전체 플로우 통합 테스트. Phase 1이 발급한 report_id를 그대로
 * Phase 2에 넘겨 전체 파이프라인이 끊기지 않고 이어지는지 확인한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(properties = "spring.sql.init.data-locations=classpath:test-data.sql")
class LocationAnalysisControllerTest {

    @Autowired
    private MockMvcTester mockMvc;

    @Test
    void createsLocationReportForEveryCandidate() {
        String body = """
                {
                  "specialty": "정형외과·재활의학과",
                  "budget": 50000,
                  "preferred_district": null
                }
                """;

        var result = mockMvc.post().uri("/api/v1/analysis/location")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(200);
        assertThat(result).bodyJson().extractingPath("$.heatmap").asArray().isNotEmpty();
        assertThat(result).bodyJson().extractingPath("$.candidates").asArray().hasSize(5);
        assertThat(result).bodyJson().extractingPath("$.candidates[0].rank").isEqualTo(1);
        assertThat(result).bodyJson().extractingPath("$.location_report.mode").isEqualTo("template");
        assertThat(result).bodyJson().extractingPath("$.location_report.report_id").isNotNull();
        for (int i = 0; i < 5; i++) {
            assertThat(result).bodyJson().extractingPath("$.candidates[%d].report_id".formatted(i)).isNotNull();
        }
    }

    @Test
    void acceptsAllThreeSpecialtySpellings() {
        for (String label : new String[] {"정형외과", "정형외과·재활의학과", "정형·재활"}) {
            String body = "{\"specialty\": \"%s\"}".formatted(label);
            var result = mockMvc.post().uri("/api/v1/analysis/location")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body)
                    .exchange();
            assertThat(result).hasStatus(200);
        }
    }

    @Test
    void phase1ReportIdWorksDirectlyInPhase2() {
        String phase1Body = """
                {"specialty": "정형외과"}
                """;
        var phase1Result = mockMvc.post().uri("/api/v1/analysis/location")
                .contentType(MediaType.APPLICATION_JSON)
                .content(phase1Body)
                .exchange();
        assertThat(phase1Result).hasStatus(200);

        String reportId = extractReportId(phase1Result);

        String phase2Body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000
                }
                """.formatted(reportId);

        var phase2Result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(phase2Body)
                .exchange();

        assertThat(phase2Result).hasStatus(201);
        assertThat(phase2Result).bodyJson().extractingPath("$.total_need").isEqualTo(69592);
    }

    @Test
    void nonTop1CandidateReportIdAlsoWorksInPhase2() {
        String phase1Body = """
                {"specialty": "정형외과"}
                """;
        var phase1Result = mockMvc.post().uri("/api/v1/analysis/location")
                .contentType(MediaType.APPLICATION_JSON)
                .content(phase1Body)
                .exchange();
        assertThat(phase1Result).hasStatus(200);

        String rank2ReportId = extractNthReportId(phase1Result, 2);

        String phase2Body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000
                }
                """.formatted(rank2ReportId);

        var phase2Result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(phase2Body)
                .exchange();

        assertThat(phase2Result).hasStatus(201);
    }

    private String extractReportId(org.springframework.test.web.servlet.assertj.MvcTestResult result) {
        return extractNthReportId(result, 1);
    }

    /** candidates 배열 안의 report_id는 등장 순서 = rank 순서라, n번째 매치가 candidates[n-1].report_id다. */
    private String extractNthReportId(org.springframework.test.web.servlet.assertj.MvcTestResult result, int n) {
        try {
            String body = result.getResponse().getContentAsString();
            java.util.regex.Matcher matcher =
                    java.util.regex.Pattern.compile("\"report_id\":\"([^\"]+)\"").matcher(body);
            String match = null;
            for (int i = 0; i < n; i++) {
                if (!matcher.find()) {
                    throw new IllegalStateException("응답에서 %d번째 report_id를 찾을 수 없습니다: %s".formatted(n, body));
                }
                match = matcher.group(1);
            }
            return match;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
