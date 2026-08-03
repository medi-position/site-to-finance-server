# site-to-finance-server

의료 개원 **입지 추천**과 **자금조달 리포트**를 결합한 백엔드 서버. 1차 파일럿 지역은 서울 노원구.

두 단계 API로 구성된다.

1. **Phase 1 — 입지 추천**: 진료과·선호 지역을 입력받아 후보 구역(생존확률·예상매출·임대보증금 추정 포함)과 히트맵을 반환한다. 후보 구역마다 `report_id`가 발급된다.
2. **Phase 2 — 자금조달 리포트**: Phase 1에서 받은 `report_id`와 개인 재무 정보(자기자본, 담보 여부, 소득 등)를 입력받아 자금소요액·채널별 조달한도·상환계획·DSCR까지 계산한 통합 리포트를 생성한다.

두 Phase 사이 경계는 명확하다 — 입지 모듈(AI)은 매출·생존확률 등 **입력값만** 추정하고, 조달 배분·상환액·DSCR은 전부 **규칙 기반 계산**이다. 금액·금리 계산에는 생존확률이 관여하지 않는다.

## 라이브 데모

```
https://131-186-34-136.sslip.io
```

Caddy가 Let's Encrypt로 자동 발급한 HTTPS 종단이다. 대회 데모 목적이라 **인증이 없다** — API를 아는 누구나 호출 가능하다(아래 "보안" 절 참고).

## API

### `POST /api/v1/analysis/location` — Phase 1 입지 추천

| 필드 | 타입 | 필수 | 비고 |
| --- | --- | --- | --- |
| `specialty` | string | ✅ | `정형외과` / `소아청소년과` / `치과` / `한의원` |
| `budget` | number | | 표시용 참고값(계산에 미반영) |
| `preferred_district` | string | | |
| `collateral`, `existing_debt` | number | | 저장하지 않음 — Phase 2에서 다시 받는다 |

응답: `heatmap`(격자별 스코어), `candidates`(후보 구역 목록, 각각 `report_id` 포함), `location_report`(1순위 후보 요약 진단문).

### `POST /api/v1/analysis/finance` — Phase 2 자금조달 리포트

| 필드 | 타입 | 필수 | 비고 |
| --- | --- | --- | --- |
| `report_id` | UUID | ✅ | Phase 1 응답에서 받은 값. 발급 후 24시간 TTL |
| `specialty` | string | ✅ | |
| `equity` | number | ✅ | 자기자본 |
| `collateral_yn`, `collateral_region`, `collateral_value` | | | 담보 제공 시 `collateral_region`·`collateral_value` 필수 |
| `age`, `income`, `css_grade`, `existing_credit` | | | 선택 입력 |

응답: `total_need`(총자금소요), `fund_gap`(자기자본 초과분), `alloc_collateral`/`alloc_sinbo`/`alloc_doctor`(채널별 배분액), `weighted_rate`, `repay_during_grace`/`repay_after_grace`, `dscr`/`grade`, `surv_grade`, `combined_grade`, `runway_months`, `funding_feasible`, `reasons`(각 판단 근거를 조립한 문장 6종) 등.

두 API 모두 400(요청 오류)·404(`report_id` 없음/만료) 상황을 명시적으로 처리하며, "조달 불가"는 예외가 아니라 `funding_feasible: false` 플래그로 200 응답에 담긴다 — 리포트 자체가 산출물이기 때문이다.

## 기술 스택

- Java 21, Spring Boot 4.0.7 (Gradle)
- Spring Data JPA, Spring Security(인증 없이 CORS 설정 용도), Bean Validation, Spring WebMVC
- MySQL 8.4(운영) / H2(테스트)
- Docker Compose + Caddy 2(HTTPS 리버스 프록시, Let's Encrypt 자동 발급·갱신)

## 실행 방법

### 테스트만 실행 (MySQL 불필요)

```bash
./gradlew test          # 39개 테스트, 전부 H2로 동작
./gradlew test --tests '*FinanceChainGoldenTest'   # 금융 계산 골든 케이스만
```

### 로컬에서 앱까지 띄우기

```bash
cp .env.example .env         # 로컬 개발은 예시값 그대로 사용 가능
docker compose up -d mysql   # 호스트 포트 3309, 127.0.0.1에만 바인딩
./gradlew bootRun            # 기동 시 노원구 입지 데이터(11,728행) 자동 적재
```

### Docker Compose로 전체(앱 + DB + HTTPS) 배포

```bash
cp .env.example .env   # 배포 시 반드시 강한 비밀번호로 값을 바꿀 것
./gradlew bootJar
docker compose up -d --build   # mysql + app + caddy
```

## 프로젝트 구조

```
src/main/java/com/example/site_to_finance_server/
  common/       진료과 enum, SecurityConfig(CORS), 공통 예외·핸들러
  location/     Phase 1 — 입지 추천 (port/dto/service/controller)
  finance/      Phase 2 — 결정론 계산 6단계(자금소요·한도·신보심사·워터폴·상환·DSCR).
                Spring 의존성 없는 순수 함수라 골든 테스트로 회귀 검증한다.
  report/       영속화 엔티티·리포지토리·Phase 2 오케스트레이션(FinanceReportService)
src/main/resources/
  application.yaml            datasource, 금융 상수(금리·한도·기간 등, 출처·확인일 명시)
  data.sql                    COST_TABLE + 노원구 19개 동 규제여부 시딩
  location-score-nowon.json   노원구 격자 데이터 11,728행
docker-compose.yml, Caddyfile, Dockerfile   배포 구성
```

## 도메인 로직 상세

금융 계산 6단계(자금소요 → 조달한도 → 신보 심사 → 워터폴 배분 → 상환계획 → DSCR)의 수식·상수·엣지케이스 계약·골든 테스트 픽스처는 [`docs/finance-spec.md`](docs/finance-spec.md)에 정리되어 있다. 가정치는 전부 `application.yaml`에 출처와 최종 확인일을 명시해뒀다.

## 보안 관련 참고

대회 데모 범위이므로 인증이 없다(Spring Security는 CORS 설정 용도로만 사용). 개인정보 성격의 `income`, `css_grade`, `collateral_value`는 영속화하지 않으며, 리포트 스냅샷에는 파생 결과(한도·배분액)만 남는다.
