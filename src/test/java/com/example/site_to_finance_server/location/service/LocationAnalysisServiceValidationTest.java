package com.example.site_to_finance_server.location.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.common.exception.DomainException;
import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import com.example.site_to_finance_server.location.CandidateZone;
import com.example.site_to_finance_server.location.LocationScoringResult;
import com.example.site_to_finance_server.location.dto.LocationAnalysisRequest;
import com.example.site_to_finance_server.location.port.LocationScoringPort;
import com.example.site_to_finance_server.report.repository.LocationReportRepository;
import com.example.site_to_finance_server.report.repository.SpecialtyCostReferenceRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * finance-spec.md 5장 — {@code rev_month_min/max} 누락·역전·0 이하는 폴백 없이 400.
 * 실제 정적 데이터셋(11,728행)엔 위반 사례가 없어서, {@link LocationScoringPort}를
 * Mockito로 스텁해 나쁜 값을 강제로 흘려보낸다. Spring 컨텍스트 없이 순수 단위 테스트로
 * 돌아간다 — 이 검증 자체는 DB·HTTP와 무관한 서비스 로직이라서다.
 */
@ExtendWith(MockitoExtension.class)
class LocationAnalysisServiceValidationTest {

    @Mock
    private LocationScoringPort locationScoringPort;

    @Mock
    private LocationReportRepository locationReportRepository;

    @Mock
    private SpecialtyCostReferenceRepository costReferenceRepository;

    private final FinanceAssumptions assumptions = new FinanceAssumptions();

    private LocationAnalysisService service() {
        return new LocationAnalysisService(
                locationScoringPort, locationReportRepository, costReferenceRepository, assumptions);
    }

    private CandidateZone candidateWith(BigDecimal revMin, BigDecimal revMax) {
        return new CandidateZone(
                "zone-1", 1, new BigDecimal("37.6"), new BigDecimal("127.0"), "테스트동",
                new BigDecimal("0.85"), new BigDecimal("0.04"), new BigDecimal("0.5"),
                revMin, revMax, new BigDecimal("10000"), List.of(), null);
    }

    private LocationAnalysisRequest requestFor(Specialty specialty) {
        return new LocationAnalysisRequest(specialty, null, null, null, null);
    }

    @Test
    void revMonthMinGreaterThanMaxIsRejected() {
        var candidate = candidateWith(new BigDecimal("4200"), new BigDecimal("2800"));
        when(locationScoringPort.score(Specialty.ORTHOPEDICS, null))
                .thenReturn(new LocationScoringResult(List.of(), List.of(candidate)));

        assertThatThrownBy(() -> service().analyze(requestFor(Specialty.ORTHOPEDICS)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void revMonthMinZeroIsRejected() {
        var candidate = candidateWith(BigDecimal.ZERO, new BigDecimal("2800"));
        when(locationScoringPort.score(Specialty.ORTHOPEDICS, null))
                .thenReturn(new LocationScoringResult(List.of(), List.of(candidate)));

        assertThatThrownBy(() -> service().analyze(requestFor(Specialty.ORTHOPEDICS)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void revMonthMaxNullIsRejected() {
        var candidate = candidateWith(new BigDecimal("2800"), null);
        when(locationScoringPort.score(Specialty.ORTHOPEDICS, null))
                .thenReturn(new LocationScoringResult(List.of(), List.of(candidate)));

        assertThatThrownBy(() -> service().analyze(requestFor(Specialty.ORTHOPEDICS)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void validRangeIsAccepted() {
        var candidate = candidateWith(new BigDecimal("2800"), new BigDecimal("4200"));
        when(locationScoringPort.score(Specialty.ORTHOPEDICS, null))
                .thenReturn(new LocationScoringResult(List.of(), List.of(candidate)));
        when(locationReportRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service().analyze(requestFor(Specialty.ORTHOPEDICS));

        assertThat(response.locationReport()).isNotNull();
        assertThat(response.candidates()).hasSize(1);
        assertThat(response.candidates().get(0).reportId()).isEqualTo(response.locationReport().reportId());
    }

    @Test
    void everyCandidateGetsItsOwnReportId() {
        var first = candidateWith(new BigDecimal("2800"), new BigDecimal("4200"));
        var second = new CandidateZone(
                "zone-2", 2, new BigDecimal("37.6"), new BigDecimal("127.0"), "테스트동2",
                new BigDecimal("0.80"), new BigDecimal("0.05"), new BigDecimal("0.4"),
                new BigDecimal("2500"), new BigDecimal("3900"), new BigDecimal("10000"), List.of(), null);
        when(locationScoringPort.score(Specialty.ORTHOPEDICS, null))
                .thenReturn(new LocationScoringResult(List.of(), List.of(first, second)));
        when(locationReportRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service().analyze(requestFor(Specialty.ORTHOPEDICS));

        assertThat(response.candidates()).hasSize(2);
        assertThat(response.candidates().get(0).reportId()).isNotNull();
        assertThat(response.candidates().get(1).reportId()).isNotNull();
        assertThat(response.candidates().get(0).reportId()).isNotEqualTo(response.candidates().get(1).reportId());
    }
}
