package com.example.site_to_finance_server.report.repository;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.report.entity.LocationScorePoint;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationScorePointRepository extends JpaRepository<LocationScorePoint, Long> {

    List<LocationScorePoint> findBySpecialty(Specialty specialty);
}
