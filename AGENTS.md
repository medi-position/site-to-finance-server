# site-to-finance-server

의료 개원 입지 추천 + 자금조달 상품 추천을 결합한 백엔드 서버. 1차 대상 지역: 노원구.

이 문서는 **작업 규약**만 담는다. 도메인 로직·수식·필드·기대값은 전부
**`docs/finance-spec.md`** 에 있다. 금융 계산이나 인터페이스를 건드리기 전에 반드시 읽을 것.
기동·배포 방법(사용자용)은 [`README.md`](README.md) 참고.

| 절 | 내용 |
| --- | --- |
| 1~2 | Phase 분리 · 파이프라인 · 계산 규약 |
| 3 | 인터페이스 ①~④ (AI→백엔드 / 사용자→백엔드 / 상수 / 백엔드→LLM) + 포트 계약 |
| 4 | 결정론 로직 1~6단계 (자금소요·한도·신보심사·워터폴·상환·DSCR) |
| 5 | 엣지 케이스 계약 (400/404/200 판정) |
| 6 | 골든 회귀 픽스처 — **계산 코드 수정 직후 항상 확인** |
| 7~8 | 영속화 대상 · 미결정 항목 |

---

## 기술 스택

- Java 21, Spring Boot 4.0.7 (Gradle)
- Spring Data JPA, Spring Security, Bean Validation, Spring WebMVC
- Lombok

> Spring Boot 4.1.0이 GA(2026-06-10)지만 대회 기간 중 마이너 업그레이드는 하지 않는다. 4.0.x 라인 유지.

## 빌드 · 검증

```bash
./gradlew build          # 컴파일 + 테스트
./gradlew test           # 테스트만 (24개, 전부 H2로 동작 — MySQL 불필요)
./gradlew test --tests '*FinanceChainGoldenTest'   # 골든 케이스(A~J)만
```

**금융 계산 로직을 수정했다면 반드시 `./gradlew test` 통과 후 작업을 마칠 것.**
`docs/finance-spec.md` 6절의 골든 케이스가 깨지면 수정이 잘못된 것이다 — 기대값을 고치지 말고
코드를 고쳐라. 기대값 자체를 바꿔야 한다고 판단되면 작업을 멈추고 사람에게 확인받는다.

**로컬 MySQL 기동** (테스트엔 필요 없음, 실행/수동 확인 시에만):

```bash
docker compose up -d      # site-to-finance-mysql, 호스트 포트 3309
./gradlew bootRun         # 앱 기동 시 location-score-nowon.json(11,728행) 자동 적재
```

## 프로젝트 구조

```
src/main/java/com/example/site_to_finance_server/
  SiteToFinanceServerApplication.java
  common/
    Specialty.java         진료과 4종 (Phase 1/2 표기 3종을 별칭으로 흡수)
    config/SecurityConfig  permitAll + CORS (인증 없음, 대회 데모 범위)
    exception/             DomainException(400) · ReportNotFoundException(404) · 핸들러
  location/                Phase 1 — 입지 추천
    port/                  LocationScoringPort + StaticDatasetLocationScoringAdapter
                            (+ LocationScoreDatasetLoader: 기동 시 JSON → DB 적재)
    dto/, service/, controller/   POST /api/v1/analysis/location
  finance/                 Phase 2 — 결정론 계산 (6단계, 순수 함수)
    calculator/            CapitalNeed·FundingLimit·SinboGuarantee·WaterfallAllocation·
                            Repayment·Dscr 6개 계산기. Spring 의존성 없음
    config/FinanceAssumptions   @ConfigurationProperties, 3절③ 상수 전체
  llm/                     ⛔ 미착수 — 해석문 생성 (실패해도 리포트는 성립해야 함)
  report/
    entity/                specialty_cost_reference · region_regulation ·
                            location_report · finance_report · location_score_point
    repository/, dto/, service/, controller/   POST /api/v1/analysis/finance
src/main/resources/
  application.yaml         datasource(MySQL)·finance 상수·jackson SNAKE_CASE
  data.sql                 COST_TABLE 4종 + region_regulation 19개 동 (MySQL 문법)
  location-score-nowon.json   노원 격자 11,728행 (AI팀 nowon_scores.json 변환)
src/test/resources/
  test-data.sql            data.sql과 동일 값의 H2 MERGE 버전 — 절대 따로 놀게 두지 말 것
docker-compose.yml         mysql(로컬 개발, 3309) + app(배포용 — 로컬에선 보통 안 씀)
Dockerfile                 멀티스테이지 빌드(gradle → JRE). docker-compose app 서비스가 사용
```

## 레이어 경계 — 절대 위반 금지

이 서비스의 신뢰성은 아래 3개 경계에 전적으로 의존한다.

1. **AI 예측** (입지 모듈: Cox 생존모형, 배후인구 기반 매출추정 / Phase 1)
   → 매출·생존확률·임대보증금·비용구조 등 **입력값만** 추정한다.
2. **결정론 로직** (백엔드 / Phase 2)
   → 조달 배분, 상환액, DSCR은 **전부 규칙 기반 계산**. AI가 이 영역의 값을 생성·변경하지 않는다.
3. **AI 생성** (LLM)
   → 백엔드가 확정한 최종 수치를 **자연어로 통역만** 한다. 숫자를 생성·재계산·변경하지 않는다.

**AI ↔ 금융 연결점은 2개이고 성격이 다르다:**

- `예상매출 → 신보 한도(0.5 × 연환산예상매출)` — **금액**에 영향
- `생존확률 백분위(surv_pct) → 종합 리스크 등급` — **등급에만** 영향 (금액·금리 불변)

**금리는 어느 쪽에서도 차등하지 않는다.** Cox C-index 0.5992로는 연속값인 금리를 차등할
판별력이 못 된다. 다만 등급은 순위·구간 판단이라 순위 판별력이 근거가 된다.
**금액·금리 계산 어디에도 생존확률이 들어가면 안 된다** — 이 경계를 흐리지 말 것.

`finance/calculator/**` 는 순수 함수로 유지한다. Spring 빈 주입, DB 접근, 외부 호출 금지.
입력은 DTO, 출력은 DTO. 그래야 골든 테스트가 성립한다.

## 코드 규약

### 금액·비율 타입 (어기면 골든 테스트가 깨진다)

- **금액은 `BigDecimal`, 단위는 만원.** `double`/`float` 사용 금지.
- **중간 계산에서 반올림하지 않는다.** `MathContext.DECIMAL64`로 전파하고, 출력 직전에만 반올림.
- 출력 반올림: 금액 `scale 0 HALF_UP` / 금리·비율 `scale 4 HALF_UP`(% 표기) / DSCR `scale 2` / 런웨이(개월) `scale 1`
- 금리는 **소수(0.042)가 아니라 퍼센트(4.2)로 저장**하고, 계산 시점에 `/100`. 상수 테이블 표기와 일치시키기 위함.
- 나눗셈은 반드시 `MathContext` 인자를 넘긴다 (`divide(x)` 단독 호출은 `ArithmeticException` 위험).
- ⚠ **DSCR 표시만 `scale 2 FLOOR`(내림)다. 반올림 금지.** 등급 판정은 원값으로 한다.
  `1.199629`는 표시 `1.19` · 등급 "주의"여야 한다. `HALF_UP`이면 `1.20`으로 떠서
  등급 기준(양호 ≥ 1.20)과 모순된다 — `docs/finance-spec.md` 2절.

### 네이밍

- **외부 JSON은 snake_case, Java 내부는 camelCase.** 전역 `PropertyNamingStrategies.SNAKE_CASE` 적용.
  필드별 `@JsonProperty` 남발 금지 — 전역 정책으로 통일한다.
- 도메인 용어는 명세서 표기를 그대로 쓴다: `fundGap`, `revMonthMin`, `dscr`, `runwayMonths`
- ⚠ **숫자 앞에 camelCase 경계가 없는 필드명은 SNAKE_CASE 전략이 못 쪼갠다.**
  `survival5y` → `survival5y`로 그대로 나간다(`survival_5y`가 아님). 실제 API 호출로
  잡은 버그다 — `pd1y`·`survival5y` 류는 반드시 `@JsonProperty("pd_1y")`로 명시할 것.

### Spring Boot 4.0 / Jackson 3 함정 (이번 포팅에서 실제로 걸림)

- **`@DataJpaTest`/`@AutoConfigureMockMvc`/`@AutoConfigureTestDatabase` 패키지가 이동했다.**
  `org.springframework.boot.test.autoconfigure.*`가 아니라 각각
  `org.springframework.boot.data.jpa.test.autoconfigure` /
  `org.springframework.boot.webmvc.test.autoconfigure` /
  `org.springframework.boot.jdbc.test.autoconfigure`다.
- **Jackson이 3.x다.** `jackson-databind`/`jackson-core`는 `tools.jackson.*`로 groupId·패키지가
  바뀌었다(`tools.jackson.databind.ObjectMapper`). `jackson-annotations`(`@JsonProperty` 등)만
  `com.fasterxml.jackson.annotation`에 남아 있다. `com.fasterxml.jackson.databind.ObjectMapper`를
  쓰려고 하면 컴파일 자체가 안 된다.
- **`classpath:data.sql`이 main/test 양쪽에 같은 이름으로 있으면 항상 main 쪽이 실행된다.**
  test 리소스가 클래스패스에서 먼저 온다고 기대하면 안 된다. H2용 시딩은 다른 파일명
  (`test-data.sql`)으로 만들고 `@TestPropertySource(properties =
  "spring.sql.init.data-locations=classpath:test-data.sql")`로 명시 지정해야 한다.

### 상수

- ★ 가정치를 코드에 하드코딩하지 않는다. 전부 `application.yaml` → `FinanceAssumptions`로 주입.
- yaml 각 항목에 `# 상태(확인/가정) | 출처 | 최종확인일` 주석을 단다. 갱신 주기는 연 1회.
- 상세 목록은 `docs/finance-spec.md` 3절 ③.

### 검증·예외

- 요청 DTO는 Bean Validation. 도메인 규칙 위반은 `DomainException` → 400.
- **"조달 불가"는 예외가 아니다.** 미충당잔액이 남아도 리포트는 200으로 정상 반환한다
  (`funding_feasible: false` 플래그). 리포트 자체가 산출물이기 때문.

## 보안 · 개인정보

- 대회 데모 범위: 인증 없음. Spring Security는 `permitAll` + CORS 설정 용도로만 둔다.
- **`income`, `css_grade`, `collateral_value`는 영속화하지 않는다.** 요청 스코프에서만 사용하고,
  리포트 스냅샷에는 파생 결과(한도·배분액)만 남긴다.

## ⚠ 이 작업은 신규 구현이 아니라 포팅이다

AI팀 저장소(`~/Desktop/site-to-finance`)에 **금융 체인 6단계가 이미 Python으로 전부 구현돼 있다.**

| 레퍼런스 | 내용 |
| --- | --- |
| `src/apply/finance_chain.py` | **1~6단계 전체** + 참조표 + 상수 + 종합 리스크 등급. 스펙의 원본 |
| `src/apply/revenue_estimate.py` | 매출 추정 (`rev_month_min/max` 생성) |
| `src/apply/llm_report.py` | LLM 해석 레이어 (프롬프트 제약 포함) |
| `src/apply/pipeline.py` | 입지 → 매출 → 금융 단일 진입점 |
| `docs/decisions.md` | 설계 수정 이력 (**5절 = 금융 체인 결정 5-1~5-11, 6절 = Phase 2 스코프 밖 3건**) |
| `docs/location-spec.md` | **Phase 1(입지) 출력 계약** — 입력·히트맵·후보구역 Top-N. AI팀 소유 문서 |
| `CLAUDE.md` | 저장소 컨텍스트 요약 |

> 레퍼런스는 계속 갱신된다. **작업 시작 전 `git log --oneline -10`으로 최신 커밋을 확인하고,
> 스펙보다 새로운 변경이 있으면 사람에게 알린다.** (최근 반영: `105a51e` Phase 2 구현범위
> 회신 — CSS 배수·직역 게이트·LTV 주택보유상태 3건 미구현 유지 합의. `95426dd` Phase 1
> 출력 계약은 `docs/finance-spec.md` 1절 "Phase 1 계약"에 반영 완료)

**금융 로직을 구현하기 전에 `finance_chain.py`를 읽는다.** 스펙과 코드가 어긋나면 코드가 정답이다.
단, `docs/finance-spec.md` **9절에 명시된 divergence는 예외** — 그건 일부러 다르게 간다.

```bash
python3 src/apply/finance_chain.py   # 골든 Case A가 그대로 재현된다 — 포팅 결과를 이것과 대조
```

## 현재 상태 (2026-08-01 기준)

```
✅ 완료   DB 스키마 — 엔티티 5개(위 프로젝트 구조 참고), MySQL 연동(docker-compose),
          COST_TABLE·노원구 19개 동 규제여부 시딩.

✅ 완료   금융 결정론 로직 1~6단계 — finance/calculator/**, 골든 케이스 A~D·H~J
          (FinanceChainGoldenTest)로 검증 완료.

✅ 완료   Phase 2 API — POST /api/v1/analysis/finance. report_id 조회·만료(404),
          담보 필수값 누락(400) 등 5장 엣지케이스 처리. 실제 MySQL로 end-to-end 확인.

✅ 완료   Phase 1 API — POST /api/v1/analysis/location. `LocationScoringPort`
          뒤에 `StaticDatasetLocationScoringAdapter`를 둬서 AI팀이 내보낸 정적
          데이터셋(`location-score-nowon.json`, 11,728행 실측 survival_5y/pd_1y/
          surv_pct)을 조회한다 — 노원구 파일럿 범위가 고정·유한하고 매출 추정도
          시드 고정 몬테카를로라 실시간 Python 서비스 호출이 필요 없다는 결정.
          ⚠ `rev_month_min/max`·`factors`는 아직 진료과별 flat 임시값/빈 배열이다
          (원본 파일에 없음 — AI팀이 revenue_estimate.py/explain.py 산출물을
          추가로 내보내면 `location-score-nowon.json`만 교체하면 됨).

🅧 보류    LLM 해석 레이어 — `feature/llm-interpretation` 브랜치에 구현 완료(`GeminiLlmAdapter`,
          Claude는 유료라 Gemini로 결정). 실제로 확보한 키 2개가 전부 무료 티어가
          아니라 선불 크레딧 방식이라 429(RESOURCE_EXHAUSTED)로 막혀 병합 보류 중.
          무료 티어 키 확보되면 그 브랜치에서 이어서 검증 후 PR. `main`은 이 레이어
          없이도 완결된다(`llm_summary` 필드 자체가 없음 — 병합 전까지는 정상).

✅ 완료   `reasons` 구조체 — `ReasonsAssembler`가 계산기 결과값만으로 6개 필드
          (`allocation_order`/`dscr_reason`/`combined_risk`/`funding`/`inflation`/`survival`)를
          조립해 `FinanceReport`에 저장하고 응답 JSON `reasons`로 노출한다. LLM 붙일 때
          프롬프트에 그대로 꽂으면 됨.

✅ 완료   Case E 속성 테스트 — `RepaymentInvariantTest`(무작위 5,000회, 시드 고정)로
          "거치후 ≥ 거치중" 불변식 검증. `DscrCalculator`의 `max()` 유지 근거도 주석으로 남김.

✅ 완료   Case F 엣지케이스 API 레벨 검증 — 전액 자기자본(null 3개+N/A), 미충당잔액(201+
          funding_feasible false), age 누락(청년특례 미적용 → weighted_rate 5.4831로
          변경 확인)을 `FinanceReportControllerTest`에 추가. `LocationAnalysisService`에도
          `rev_month_min/max` 누락·역전·0 이하 방어 검증을 추가했다
          (`LocationAnalysisServiceValidationTest`, Mockito로 나쁜 값 주입).

미정      `region_regulation`은 노원구 19개 동만 시딩됨. 노원구 밖 담보물 소재지는
          여전히 매핑이 없어 보수적으로 규제지역 처리하는 폴백에 의존한다
          (전국 단위 데이터가 있어야 완전히 해소됨).
```

## 에이전트 작업 규칙

- **"코드에 없다"고 명시된 것을 있다고 가정하고 구현하지 말 것.** 특히 BEP·`bep_prob`·
  `cost_var_ratio`·`cost_fixed`, 주택보유상태별 LTV 차등, KB닥터론 자격 판정 목록,
  정책자금 매칭(기업마당 API) — 전부 현재 스코프 밖이다.
- `target_dscr = 1.25`는 레퍼런스에 상수로 **존재하지만 어디서도 쓰이지 않는다.**
  등급 컷은 1.2 / 1.0뿐이다. 판정 기준으로 착각해 옮기지 말 것.
- 스펙에 없는 값이 필요하면 임의로 정하지 말고 `docs/finance-spec.md` 8절
  "미결정 항목"에 추가하고 사람에게 확인받는다.
- **Huff 매출모형은 구현돼 있지 않다** (실제로는 `경쟁기관수 + 1` 균등분배).
  리포트·주석에 "Huff 모형"이라고 쓰지 말 것. 백엔드는 `RevenueEstimatePort` 뒤에서
  값만 받으므로 계산 방식에 영향받지 않는다.
- `op_margin`은 AI 모듈 출력이 아니라 **진료과별 백엔드 상수**다(`OP_MARGIN`).

## TODO

- [x] DB 스키마 설계 (JPA 엔티티 5개, MySQL 연동)
- [x] Phase 1 API (`POST /api/v1/analysis/location`, 정적 데이터셋 어댑터)
- [x] Phase 2 API (`POST /api/v1/analysis/finance`)
- [x] 지역명 → 규제여부 매핑 — 노원구 19개 동만 (전국 확장은 미완, 아래 참고)
- [x] Case E 속성 테스트 — 런웨이 분모 불변식 (`RepaymentInvariantTest`)
- [x] `reasons` 구조체 — `ReasonsAssembler` + `FinanceReport`/`FinanceReportResponse` 반영
- [x] Case F 엣지케이스 API 레벨 검증 (전액 자기자본·미충당잔액·age 누락·rev_month 방어)
- [~] LLM 해석 레이어 — `feature/llm-interpretation`에 구현 완료, 무료 티어 키 확보 전까지 병합 보류
- [ ] `location-score-nowon.json`의 `rev_month_min/max`·`factors` 실데이터 — AI팀에
      `revenue_estimate.py`/`explain.py` 산출물 추가 요청
- [ ] `region_regulation` 전국 확장 — 현재 노원구 밖은 보수적 폴백(규제지역 처리)에 의존
- [ ] API 엔드포인트 경로 프론트팀 확정 — 현재 `/api/v1/analysis/{location,finance}`는
      AI팀 Phase 1 계약과 짝을 맞춘 제안값. 다른 경로로 합의되면 컨트롤러 애노테이션만 수정