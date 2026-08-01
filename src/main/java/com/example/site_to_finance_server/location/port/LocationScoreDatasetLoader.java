package com.example.site_to_finance_server.location.port;

import com.example.site_to_finance_server.report.entity.LocationScorePoint;
import com.example.site_to_finance_server.report.repository.LocationScorePointRepository;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 앱 기동 시 AI팀이 내보낸 정적 스코어링 데이터셋(JSON)을 읽어 {@code location_score_point}
 * 테이블을 통째로 교체한다. 이 테이블은 파일의 파생 캐시일 뿐이라 매번 전량 재적재한다 —
 * 부분 upsert 키 관리보다 단순하고, 새 데이터셋을 받으면 파일만 바꾸면 된다.
 *
 * <p>{@code location.dataset.path}(기본 {@code classpath:location-score-nowon.json})는
 * AI팀 저장소 {@code outputs/tables/nowon_scores.json}(11,728행, 격자 2,932 × 진료과 4종)을
 * 변환한 실데이터다 — {@code 위도/경도/행정동/진료과/surv_5y/pd_1y/pct}는 그대로 실측값이고,
 * {@code zone_id}는 location-spec.md 3.2의 SGIS 코드 매핑으로 붙였다.
 *
 * <p>⚠ {@code rev_month_min/max}는 아직 실 데이터가 아니다 — {@code revenue_estimate.py}
 * 산출물이 이 스코어링 파일에 없어서 진료과별 flat 임시값을 넣었다(위치별로 변하지 않음).
 * {@code factors}(변수별 기여도)도 {@code explain.py} 산출물이 없어 전부 빈 배열이다.
 * 두 값은 AI팀이 별도로 내보내주면 이 파일만 교체해서 채우면 된다.
 */
@Component
public class LocationScoreDatasetLoader implements ApplicationRunner {

    private final LocationScorePointRepository repository;
    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final String datasetPath;

    public LocationScoreDatasetLoader(
            LocationScorePointRepository repository,
            ObjectMapper objectMapper,
            ResourceLoader resourceLoader,
            @Value("${location.dataset.path:classpath:location-score-nowon.json}") String datasetPath) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
        this.datasetPath = datasetPath;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Resource resource = resourceLoader.getResource(datasetPath);
        LocationScoreRawRow[] rows;
        try (InputStream in = resource.getInputStream()) {
            rows = objectMapper.readValue(in, LocationScoreRawRow[].class);
        }

        List<LocationScorePoint> entities = new ArrayList<>(rows.length);
        for (LocationScoreRawRow row : rows) {
            String factorsJson = (row.factors() == null || row.factors().isEmpty())
                    ? null
                    : objectMapper.writeValueAsString(row.factors());
            entities.add(new LocationScorePoint(
                    row.specialty(),
                    row.zoneId(),
                    row.dongName(),
                    row.lat(),
                    row.lng(),
                    row.survival5y(),
                    row.pd1y(),
                    row.survPct(),
                    row.revMonthMin(),
                    row.revMonthMax(),
                    row.depositEst(),
                    factorsJson));
        }

        repository.deleteAllInBatch();
        repository.saveAll(entities);
    }
}
