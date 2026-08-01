# site-to-finance-server

의료 개원 입지 추천 + 자금조달 상품 추천을 결합한 백엔드 서버. 1차 대상 지역: 노원구.

이 문서는 **작업 규약**만 담는다. 도메인 로직·수식·필드·기대값은 전부
**`docs/finance-spec.md`** 에 있다. 금융 계산이나 인터페이스를 건드리기 전에 반드시 읽을 것.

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
./gradlew test           # 테스트만
./gradlew test --tests '*FinanceCalculatorTest'   # 금융 로직만
```

**금융 계산 로직을 수정했다면 반드시 `./gradlew test` 통과 후 작업을 마칠 것.**
`docs/finance-spec.md` 6절의 골든 케이스가 깨지면 수정이 잘못된 것이다 — 기대값을 고치지 말고
코드를 고쳐라. 기대값 자체를 바꿔야 한다고 판단되면 작업을 멈추고 사람에게 확인받는다.

## 프로젝트 구조

```
src/main/java/com/example/site_to_finance_server/
  SiteToFinanceServerApplication.java
  common/          공통 타입(Money, Rate), 예외, 응답 래퍼
  location/        Phase 1 — 입지 리포트, AI 모듈 연동 포트
  finance/         Phase 2 — 결정론 계산 (6단계)
    calculator/      단계별 계산기 (순수 함수, Spring 의존성 없음)
    config/          FinanceAssumptions (@ConfigurationProperties)
  llm/             해석문 생성 (실패해도 리포트는 성립해야 함)
  report/          Phase 1/2 리포트 조립·영속화
src/main/resources/
  application.yaml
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

## 착수 순서 (현재 위치)

```
✅ 착수 가능   1~6단계 금융 결정론 로직 전체 — 참조표 실측값 확보 완료.
              Python 레퍼런스를 Java로 포팅한다. 골든 케이스 A~I로 검증.

✅ 착수 가능   Phase 1 데이터 계약 — 입력(`specialty`/`budget`/`preferred_zones`)·히트맵·
              후보구역 Top-N 전부 확정(`finance-spec.md` 1절 "Phase 1 계약"). 단 아래
              3개는 여전히 열려 있어 착수 전 확인 필요: `factors` 노출 여부·Phase 1 포트
              설계(`LocationScoringPort` 미정)·`budget` 3필드 세분화 여부.

⛔ 미착수      API 엔드포인트 명세(경로·메서드·JSON 예시) — 컨트롤러 작업 전 확정 필요.
              임의로 경로를 정하지 말 것.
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

- [ ] DB 스키마 설계 (JPA 엔티티 — 저장 대상은 `docs/finance-spec.md` 7절 참고)
- [ ] LLM 해석 레이어 프롬프트/연동 설계
- [ ] Phase 1 API 설계 (히트맵·후보구역 Top-N — 데이터 계약은 확정됨, 엔드포인트·포트 설계만 남음)
- [ ] Phase 2 API 설계 (통합 자금 리포트)
- [ ] 지역명 → 규제여부 매핑 테이블 신규 작성 (2025.10.15 지정 기준, `zone_id`의 SGIS 코드로 키잉)