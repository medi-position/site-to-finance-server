package com.example.site_to_finance_server.report.repository;

import com.example.site_to_finance_server.report.entity.LocationReport;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationReportRepository extends JpaRepository<LocationReport, UUID> {
}
