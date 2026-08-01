package com.example.site_to_finance_server.location.port;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.location.LocationScoringResult;

/**
 * 히트맵·후보구역 산출 경로 — AI/입지 모듈(Cox 생존모형, 배후인구 기반 매출추정)
 * 결합 지점. 노원구 파일럿 범위가 고정·유한하고 매출 추정도 시드 고정 몬테카를로라
 * 실시간 서비스 호출 없이 {@link StaticDatasetLocationScoringAdapter}가 AI팀이
 * 내보낸 정적 데이터셋을 조회하는 것으로 충분하다는 결정에 따른 구현이다. 노원구
 * 밖으로 확장하거나 모델이 실시간으로 갱신돼야 하면 이 인터페이스의 구현체만
 * 교체하면 된다({@code RevenueEstimatePort}와 동일한 패턴, finance-spec.md 3절 참고).
 */
public interface LocationScoringPort {

    /**
     * @param preferredDistrict 선호 행정동명. null/blank면 노원구 전역 대상
     */
    LocationScoringResult score(Specialty specialty, String preferredDistrict);
}
