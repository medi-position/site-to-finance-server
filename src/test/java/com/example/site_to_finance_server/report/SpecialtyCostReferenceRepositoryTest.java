package com.example.site_to_finance_server.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.report.repository.SpecialtyCostReferenceRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

/**
 * data.sql 시딩이 COST_TABLE(finance-spec.md 3절 ③)과 정확히 일치하는지 검증한다.
 * 여기가 깨지면 1단계 자금소요 계산 전체가 잘못된 참조값으로 돌아간다.
 *
 * <p>classpath:data.sql은 항상 src/main/resources 쪽(MySQL 문법)이 먼저 잡히므로
 * data-locations를 test-data.sql(H2 문법)로 명시적으로 오버라이드한다 — 파일명이 같으면
 * 클래스패스 우선순위에 기대게 되어 깨지기 쉽다.
 */
@DataJpaTest
@TestPropertySource(properties = "spring.sql.init.data-locations=classpath:test-data.sql")
class SpecialtyCostReferenceRepositoryTest {

    @Autowired
    private SpecialtyCostReferenceRepository repository;

    @Test
    void seedsAllFourSpecialties() {
        assertThat(repository.findAll()).hasSize(4);
    }

    @Test
    void orthopedicsMatchesCostTable() {
        var ref = repository.findById(Specialty.ORTHOPEDICS).orElseThrow();
        assertThat(ref.getInteriorRaw()).isEqualByComparingTo(new BigDecimal("13000"));
        assertThat(ref.getEquipRaw()).isEqualByComparingTo(new BigDecimal("26285"));
        assertThat(ref.getKInterior()).isEqualByComparingTo(new BigDecimal("1.85"));
        assertThat(ref.getKEquip()).isEqualByComparingTo(new BigDecimal("1.20"));
    }

    @Test
    void orientalMedicineHasZeroEquipCost() {
        var ref = repository.findById(Specialty.ORIENTAL_MEDICINE).orElseThrow();
        assertThat(ref.getEquipRaw()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(ref.getKInterior()).isEqualByComparingTo(new BigDecimal("1.00"));
    }

    @Test
    void dentalAndOrientalMedicineSkipInflationAdjustment() {
        assertThat(repository.findById(Specialty.DENTAL).orElseThrow().getKEquip())
                .isEqualByComparingTo(BigDecimal.ONE);
        assertThat(repository.findById(Specialty.ORIENTAL_MEDICINE).orElseThrow().getKEquip())
                .isEqualByComparingTo(BigDecimal.ONE);
    }
}
