package com.example.site_to_finance_server.report.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.report.entity.LocationReport;
import com.example.site_to_finance_server.report.repository.LocationReportRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * 컨트롤러→서비스→계산기→DB까지 실제 HTTP 요청으로 관통하는 통합 테스트.
 * Case A 페르소나로 finance-spec.md 6절 골든 값이 API 레벨에서도 재현되는지 검증한다.
 *
 * <p>classpath:data.sql은 MySQL 문법(운영용)이라 내장 H2로 교체된 이 테스트에서는
 * classpath:test-data.sql(H2 문법)로 오버라이드한다 — SpecialtyCostReferenceRepositoryTest와
 * 동일한 이유(클래스패스 우선순위에 기대면 항상 main 쪽이 잡힘).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(properties = "spring.sql.init.data-locations=classpath:test-data.sql")
class FinanceReportControllerTest {

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private LocationReportRepository locationReportRepository;

    private UUID saveLocationReport(BigDecimal revMin, BigDecimal revMax) {
        UUID reportId = UUID.randomUUID();
        LocationReport report = new LocationReport(
                reportId,
                Specialty.ORTHOPEDICS,
                revMin,
                revMax,
                new BigDecimal("0.85"),
                new BigDecimal("0.044"),
                null,
                new BigDecimal("10000"),
                "nowon-test",
                new BigDecimal("37.6"),
                new BigDecimal("127.1"),
                Instant.now(),
                Instant.now().plus(24, ChronoUnit.HOURS));
        locationReportRepository.save(report);
        return reportId;
    }

    @Test
    void createsFinanceReportForCaseAPersona() {
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));

        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000,
                  "collateral_yn": true,
                  "collateral_region": "노원구",
                  "collateral_value": 40000,
                  "age": 35,
                  "income": 8000,
                  "css_grade": "1~2",
                  "existing_credit": 0
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson()
                .extractingPath("$.total_need").isEqualTo(69592);
        assertThat(result).bodyJson()
                .extractingPath("$.dscr_disp").isEqualTo(1.19);
        assertThat(result).bodyJson()
                .extractingPath("$.grade").isEqualTo("주의");
        assertThat(result).bodyJson()
                .extractingPath("$.funding_feasible").isEqualTo(true);
        assertThat(result).bodyJson()
                .extractingPath("$.alloc_doctor").isEqualTo(24592);
        // 회귀 방지: "survival5y" 필드는 camelCase 경계가 없어 SNAKE_CASE 전략이
        // 자동으로 못 나눈다 — @JsonProperty로 명시했는지 스모크 테스트로 확인.
        assertThat(result).bodyJson()
                .extractingPath("$.survival_5y").isEqualTo(0.85);
    }

    @Test
    void missingReportIdReturns404() {
        String body = """
                {"report_id":"%s","specialty":"정형외과","equity":8000}
                """.formatted(UUID.randomUUID());

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(404);
    }

    @Test
    void collateralYnTrueWithoutValueReturns400() {
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));
        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000,
                  "collateral_yn": true
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(400);
    }

    @Test
    void unknownCssGradeReturns400NotSilentFallback() {
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));
        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000,
                  "income": 8000,
                  "css_grade": "모름"
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(400);
    }

    @Test
    void missingIncomeSkipsChannelWithout400() {
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));
        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.alloc_doctor").isEqualTo(0);
    }

    // ── 5장 엣지케이스 — API 레벨 회귀 (계산기 레벨은 FinanceChainGoldenTest가 커버) ──

    @Test
    void fullySelfFundedReturnsNullsNotZerosAndNaGrade() {
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));
        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 70000,
                  "collateral_yn": true,
                  "collateral_region": "노원구",
                  "collateral_value": 40000,
                  "age": 35,
                  "income": 8000,
                  "css_grade": "1~2"
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.fully_self_funded").isEqualTo(true);
        assertThat(result).bodyJson().extractingPath("$.grade").isEqualTo("N/A");
        assertThat(result).bodyJson().extractingPath("$.combined_grade").isEqualTo("N/A");
        // 0이 아니라 null이어야 한다(divergence #1/#2/#3) — extractingPath는 없는/null 값에
        // isNull()로 응답하므로 이걸로 "0으로 새는" 회귀를 잡는다.
        assertThat(result).bodyJson().extractingPath("$.weighted_rate").isNull();
        assertThat(result).bodyJson().extractingPath("$.dscr").isNull();
        assertThat(result).bodyJson().extractingPath("$.dscr_disp").isNull();
        assertThat(result).bodyJson().extractingPath("$.runway_months").isNull();
    }

    @Test
    void unfundedAmountReturns201WithFundingFeasibleFalse() {
        // Case C 페르소나 — 담보 없음, fund_gap 61592 중 51000만 조달돼 10592 미충당.
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));
        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000,
                  "age": 35,
                  "income": 8000,
                  "css_grade": "1~2"
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        // 미충당잔액이 남아도 4xx가 아니라 201이다 — 리포트 자체가 산출물이기 때문(5장).
        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.funding_feasible").isEqualTo(false);
        assertThat(result).bodyJson().extractingPath("$.unfunded_amount").isEqualTo(10592);
    }

    @Test
    void ageOmittedUsesStandardGuaranteeFeeNotYouthRate() {
        // age를 아예 안 보내면 청년특례(0.3%) 대신 등급별 요율(1.25%)이 적용돼야 한다.
        UUID reportId = saveLocationReport(new BigDecimal("2800"), new BigDecimal("4200"));
        String body = """
                {
                  "report_id": "%s",
                  "specialty": "정형외과",
                  "equity": 8000,
                  "collateral_yn": true,
                  "collateral_region": "노원구",
                  "collateral_value": 40000,
                  "income": 8000,
                  "css_grade": "1~2"
                }
                """.formatted(reportId);

        var result = mockMvc.post().uri("/api/v1/analysis/finance")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();

        assertThat(result).hasStatus(201);
        // Case A(청년특례, age=35)의 weighted_rate는 5.1592였다 — g가 1.25%로 오르면
        // (16000×4.2 + 21000×5.75 + 24592×6.09) / 61592 = 5.4831로 정확히 달라져야 한다.
        assertThat(result).bodyJson().extractingPath("$.weighted_rate").isEqualTo(5.4831);
    }
}
