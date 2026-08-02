# site-to-finance-server

의료 개원 입지 추천(Phase 1) + 자금조달 계획(Phase 2)을 결합한 백엔드. 1차 대상 지역은 서울 노원구.

도메인 로직·수식·API 계약의 전체 스펙은 [`docs/finance-spec.md`](docs/finance-spec.md)에 있고,
작업 규약·현재 진행 상태는 [`AGENTS.md`](AGENTS.md)에 있습니다. 이 문서는 "어떻게 띄우는가"만 다룹니다.

## 기술 스택

Java 21 · Spring Boot 4.0.7 · Spring Data JPA · MySQL 8 · Gradle

## 로컬 개발

```bash
docker compose up -d mysql     # MySQL만 컨테이너로 (호스트 포트 3309)
./gradlew bootRun              # 앱은 로컬에서 직접 — 코드 수정 시 재빌드 없이 바로 반영
```

기동 시 노원구 실측 스코어링 데이터(11,728행)를 자동 적재합니다. 확인:

```bash
# Phase 1 — 입지 추천
curl -X POST http://localhost:8080/api/v1/analysis/location \
  -H "Content-Type: application/json" \
  -d '{"specialty": "정형외과"}'
# 응답의 location_report.report_id를 아래 Phase 2 요청에 사용

# Phase 2 — 통합 자금 리포트
curl -X POST http://localhost:8080/api/v1/analysis/finance \
  -H "Content-Type: application/json" \
  -d '{"report_id": "<위에서 받은 UUID>", "specialty": "정형외과", "equity": 8000}'
```

## 테스트

```bash
./gradlew test    # 전부 내장 H2로 동작 — MySQL 없이도 실행 가능
```

## 배포 (Oracle Cloud Free Tier)

Oracle Cloud Free Tier는 상시 가동되는 VM을 영구 무료로 제공합니다(PaaS 무료 티어처럼
무요청 시 슬립되지 않음). `docker-compose.yml`에 앱·DB가 모두 정의돼 있습니다.

Ampere A1 Flex는 리전에 따라 용량 부족(`Out of capacity`)으로 생성이 실패할 수 있어
그 경우 E2.1.Micro(AMD, 1 OCPU/1GB)로 대체합니다. 다만 1GB RAM에서는 Gradle 빌드가
스왑 없이 메모리를 거의 다 써버려 SSH 접속조차 끊길 정도로 무거우므로, **애플리케이션
빌드는 VM이 아니라 로컬에서** 하고 결과물(jar)만 옮깁니다.

1. Oracle Cloud에서 Always Free 규격 VM 인스턴스 생성 (Ampere A1 Flex 권장, 용량 부족 시
   E2.1.Micro), Oracle Linux 9 이미지 기준
2. 보안 목록(Security List)/NSG에서 인바운드 포트 **22**(SSH), **8080**(앱) 허용
3. VM에 SSH 접속 후 OS 방화벽(firewalld)에서도 8080 허용:
   ```bash
   sudo firewall-cmd --permanent --add-port=8080/tcp
   sudo firewall-cmd --reload
   ```
4. Docker 설치 (Oracle Linux는 dnf 기반 — Docker 공식 저장소는 CentOS용을 그대로 씀):
   ```bash
   sudo dnf install -y dnf-utils git
   sudo dnf config-manager --add-repo=https://download.docker.com/linux/centos/docker-ce.repo
   sudo dnf install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
   sudo systemctl enable --now docker
   sudo usermod -aG docker $USER   # 재로그인 필요
   ```
5. 저장소 클론:
   ```bash
   git clone <repo-url> && cd site-to-finance-server
   ```
6. **로컬 머신**에서 jar 빌드 후 VM으로 전송 (VM에서 빌드하지 않음):
   ```bash
   ./gradlew bootJar
   scp -i <ssh-key> build/libs/*.jar opc@<VM 공인 IP>:~/site-to-finance-server/build/libs/
   ```
   Java 바이트코드는 플랫폼 독립적이라 로컬 OS/아키텍처와 무관하게 그대로 동작합니다.
7. VM에서 기동 (Dockerfile이 빌드 없이 jar를 그대로 복사만 하므로 가볍습니다):
   ```bash
   docker compose up -d --build
   ```
8. `http://<VM 공인 IP>:8080/api/v1/analysis/location`으로 확인

코드를 수정할 때마다 6~7번(로컬 빌드 → scp → `docker compose up -d --build`)을 반복합니다.

`docker-compose.yml`의 MySQL 계정(`app`/`app`)은 로컬 개발용 기본값입니다. 실제
배포에서는 `MYSQL_PASSWORD` 등을 환경변수로 덮어써서 바꾸는 걸 권장합니다.

## 현재 한계

- Phase 1의 `rev_month_min/max`(매출 추정)·`factors`(변수별 기여도)는 AI팀의 실측
  산출물이 아직 없어 임시값입니다. 생존확률·백분위·히트맵은 전부 실측치입니다.
- `region_regulation`(담보물 소재지 규제여부)은 노원구 19개 동만 매핑돼 있고,
  그 밖 지역은 보수적으로 규제지역 처리됩니다.
- LLM 해석 레이어는 `feature/llm-interpretation` 브랜치에 구현은 끝났지만 무료 티어
  API 키를 아직 확보하지 못해 `main`에 병합 전입니다. 숫자 리포트 자체는 이 레이어
  없이 완결됩니다.

자세한 진행 상태는 [`AGENTS.md`](AGENTS.md)의 "현재 상태" 절을 참고하세요.
