package com.example.site_to_finance_server.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.site_to_finance_server.report.repository.RegionRegulationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

/**
 * 노원구 19개 동 규제여부 시딩(finance-spec.md 3절 ③ "노원구 규제지역 편입") 검증.
 * 가운뎃점이 든 동명("상계6·7동" 등)이 JPA 왕복에서 깨지지 않는지도 함께 확인한다 —
 * 실제로 MySQL CLI 조회 중 클라이언트 인코딩 설정 때문에 깨져 보인 적이 있어서
 * (서버 저장값 자체는 정상이었음) 이 경계에서 명시적으로 잡아둔다.
 */
@DataJpaTest
@TestPropertySource(properties = "spring.sql.init.data-locations=classpath:test-data.sql")
class RegionRegulationRepositoryTest {

    @Autowired
    private RegionRegulationRepository repository;

    @Test
    void seedsAllNineteenNowonDongs() {
        assertThat(repository.findAll()).hasSize(19);
    }

    @Test
    void dongNameWithMiddleDotRoundTripsCorrectly() {
        var region = repository.findById("상계6·7동").orElseThrow();
        assertThat(region.getDongName()).isEqualTo("상계6·7동");
        assertThat(region.isRegulated()).isTrue();
    }

    @Test
    void allSeededDongsAreRegulated() {
        assertThat(repository.findAll()).allSatisfy(r -> assertThat(r.isRegulated()).isTrue());
    }

    @Test
    void unmappedRegionIsAbsentNotFalse() {
        // 노원구 밖 지역은 아직 매핑이 없다 — 없는 것과 "비규제"는 다르다.
        // 실제 규제 판정 시 서비스 레이어가 이 빈 결과를 보수적으로 규제지역 처리한다
        // (FinanceReportService.resolveRegionRegulated).
        assertThat(repository.findById("강남구 역삼동")).isEmpty();
    }
}
