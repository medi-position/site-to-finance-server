package com.example.site_to_finance_server.report.repository;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.report.entity.SpecialtyCostReference;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpecialtyCostReferenceRepository extends JpaRepository<SpecialtyCostReference, Specialty> {
}
