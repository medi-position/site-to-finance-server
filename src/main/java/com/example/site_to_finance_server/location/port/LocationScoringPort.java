package com.example.site_to_finance_server.location.port;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.location.LocationScoringResult;

/**
 * 히트맵·후보구역 산출 경로 — AI/입지 모듈(Cox 생존모형, 배후인구 기반 매출추정)
 * 결합 지점. 실 연동(Python 서비스 호출 등)이 결정되기 전까지는
 * {@link FixtureLocationScoringAdapter}만 쓴다. 연동이 확정되면 이 인터페이스의
 * 구현체만 교체하면 되고, 컨트롤러·서비스·엔티티는 손대지 않는다
 * ({@code RevenueEstimatePort}와 동일한 패턴, finance-spec.md 3절 참고).
 */
public interface LocationScoringPort {

    /**
     * @param preferredDistrict 선호 행정동명. null/blank면 노원구 전역 대상
     */
    LocationScoringResult score(Specialty specialty, String preferredDistrict);
}
