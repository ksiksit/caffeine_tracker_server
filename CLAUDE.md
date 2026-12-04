# CLAUDE.md

캡스톤 카페인 트래커 백엔드 REST API. Java 21 / Spring Boot 3.5 / MySQL 8.
iOS 앱은 thin-client, 계산·저장은 서버가 한다. 사람용 온보딩(스택·환경변수·실행·API 예시)과
패키지 트리는 README.md 참조.

## 명령어
- `./gradlew build` — 빌드+테스트 (테스트는 H2, 환경변수 불필요)
- `./gradlew build -x test` — 컴파일만
- `./gradlew bootRun` — 로컬 실행 (환경변수 4개 필요, README 참조)
- `./gradlew e2eTest` — E2E (Docker 필요, `build`·CI와 별개). `src/e2eTest`는 블랙박스 — main 코드를 import 하지 않는다
- `sh monitoring/check.sh` — 경보 규칙·Alertmanager 설정·Terraform 문법 검사 (promtool·amtool 없으면 Docker, CI도 실행)

## 배치 규칙
- `com.jongbeom.server.domain.<도메인>/` 아래 `controller/`·`service/`·`repository/`·`entity/`·`dto/`·`exception/`.
  테스트도 같은 구조로 미러링, 통합 테스트는 `*IT` 접미사.
- 레이어가 아닌 컴포넌트(`JwtTokenProvider`, `RefreshTokenVerifier`, `LearningSkipReason`, `*Metrics`)는 도메인 루트.
- 모듈 경계(모듈러 모놀리스 — 도메인 하나가 모듈 하나): 다른 도메인에서는 `service/`와 도메인 루트 타입만 쓴다. `repository/`·`entity/`·`dto/`·`exception/`·`controller/`는
  그 도메인 내부 — 밖에 줄 값은 도메인 루트에 읽기용 record로 둔다(`SettingsSnapshot`, `CaffeineStatus`), 바꾸는 일은 그 도메인 서비스 메서드로.
  `calc/`는 JDK만 의존하고 전체가 공개. `global/`은 도메인을 import 하지 않는다(도메인에 묶인 설정은 그 도메인에 — `JwtConfig`는 `auth`).
  도메인 간 순환 금지. 예외는 `auth → user` 하나(user 의 애플리케이션 계층). `ModuleBoundaryTest`(ArchUnit)가 대조한다.
  어느 도메인이 어느 도메인을 쓰는지는 `ModuleBoundaryTest.MODULE_DEPENDENCIES`가 원본 — 연결을 만들거나 끊으면 표도 고친다
  (표에 없는 연결·안 쓰는 연결·표에 없는 도메인 모두 실패).
- 인프라는 `global/`(config·error·web·entity). `ServerApplication`은 패키지 루트 고정(컴포넌트 스캔 베이스).
- 새 엔드포인트는 `SecurityConfig.authorizeHttpRequests`에 등록 (미등록 = authenticated).

## 코드 규칙
- DTO는 record, `*Request`/`*Response`, Jakarta Validation + 컨트롤러 `@Valid`.
- 엔티티: `BaseTimeEntity` 상속, `@NoArgsConstructor(access = PROTECTED)`, `@Data` 금지.
- 컨트롤러는 `ApiResponse<T>` 직접 반환(`ok(data)`/`ok()`, 201은 `@ResponseStatus`). `ResponseEntity`·DTO 직접 반환 금지.
  타임존 파라미터는 `ZoneId tz`로 바인딩. JWT userId는 `CurrentUser.id(jwt)`.
- 예외는 `*/exception/`에 `BusinessException` 상속으로 두면 `GlobalExceptionHandler`가 봉투로 변환.
  실패 봉투를 만드는 곳은 그 핸들러와 `JsonSecurityErrorHandler`(401/403) 둘뿐 — 컨트롤러/서비스 ad-hoc try/catch 금지.
- Lombok: `@Getter`, `@RequiredArgsConstructor`, `@Slf4j`.

## 바꾸면 같이 바꿀 것
- 엔티티/테이블 → `docs/db/db-schema.sql`의 CREATE 갱신 + `docs/db/db-schema.md` 변경 이력에 ALTER 기록.
  앱은 스키마를 만들지 않고(`ddl-auto: validate`) 테스트가 같은 DDL을 H2에 적용해 대조하므로 안 고치면 빌드 실패.
- 엔드포인트/DTO/ErrorCode → `docs/api/api.md` + `docs/api/openapi.yaml` 둘 다. `ApiDocsConsistencyIT`가 엔드포인트 목록·
  api.md 필드 표·openapi 스키마·enum을 코드와 대조한다. **이름은 잡고 설명 문구는 못 잡는다.**
  api.md 필드 표의 경로 표기(`a[].b`·`*Suffix[]` 등)는 파서가 읽으므로 api.md "필드 표 표기" 절을 따른다.
- 사용자에게 보이는 기능 → `docs/features.md` 표. 동작 조건·임계값은 여기 적는다 — 그 괄호가 그대로 테스트 케이스 목록이다.
- 도메인 메트릭(`*Metrics`) 이름·태그 → `monitoring/grafana/dashboards/caffeine-app.json` 쿼리 + `docs/ops/운영-가이드.md`
  "도메인 메트릭" 표. 태그에 userId 등 사용자별 값 금지(시계열 폭증). 대시보드 쿼리는 테스트가 대조하지 않는다.
  경보 규칙(`monitoring/prometheus/alerts.yml`)은 `AlertRuleMetricsIT`가 메트릭·라벨 이름을 대조하므로, 이름을 바꾸면 규칙도 같이 바꾼다.
- 경보 규칙·Alertmanager 설정 → `alerts.test.yml` 경계값 테스트 + `sh monitoring/check.sh`. 운영·로컬 Alertmanager 설정의
  route·inhibit_rules는 같아야 한다(스크립트가 대조). 메시지 템플릿을 바꾸면 `monitoring/alertmanager/testdata/*.expected.txt`도 갱신.
- AWS 자원(`infra/terraform/`, 경보는 `modules/alerting/`) → `docs/ops/기반-AWS-설정.md`·`docs/ops/경보-AWS-설정.md`의 "생기는 것" 표와 변수 표.
  실행은 PC에서 직접 한다(CI는 `fmt`·`validate`만 — plan·apply를 CI에 넣지 않는다). 테스트는 문법만 본다 — 동작은 실제 계정이나 moto로 확인.
  비밀(DB 비밀번호·Discord 웹훅)은 변수·state에 넣지 않고 SSM 파라미터에 둔다. EC2에서 나가는 인터넷은 닫힌 상태가 기본(`ec2_egress_open` 기본값 false 유지).
- 경보 Lambda(`monitoring/lambda/alert-relay/`) → `relay.test.mjs`(check.sh가 실행). 로직은 `relay.mjs`에 의존성 주입으로 두고
  `index.mjs`는 AWS 클라이언트 연결만. 외부 의존성 없이 유지(런타임 내장 SDK v3). 배포는 `terraform apply`(zip을 Terraform이 묶는다).
- 새 엔드포인트 → `README.md` API 표에도 한 줄. **경로와 `features.md`의 기능 이름만** 적고 동작 세부는 옮기지 않는다.
  테스트가 대조하지 않는 유일한 사본이라, 세부를 적으면 낡아도 빌드가 통과한다.

## 절대 규칙
- `domain/calc/` 상수(반감기 clamp 3~7h, alpha 15/beta 0.10/sigmaObs 10, trust region 0.5h 등)는 도메인 근거값 — 변경 금지.
  iOS Swift 포팅이라 골든 테스트와 일치해야 한다.
- Flyway/Liquibase/부팅 시 자동 스키마 적용 재도입 제안 금지 — 수동 적용이 결정 사항.
- CD 자동화 제안 금지 — 수동 배포 유지가 결정 사항.
- 리프레시 토큰은 JWT(`typ=refresh`·`ver` 클레임)로 발급하고 DB에 저장하지 않는다. 무효화는 `users.token_version`으로만 한다.

## 도메인 계약 (코드만 보고는 의도인지 알 수 없는 것)
- 타임존: `timestamp`/`start`/`end`는 UTC `Instant`로 저장. 하루 경계·취침시각·24h 윈도우 같은 로컬 달력 연산만
  요청 `tz`(IANA)로 `LocalCalendar`에서 변환. 연산 엔드포인트는 `tz`(+필요시 `now`) 파라미터 필수.
- JSON 날짜: 입력은 ISO-8601+오프셋(`OffsetDateTime`), 응답은 UTC `Instant`(`...Z`).
- learning: 오래된→최신 순 순차 prior 체이닝(매 night마다 settings의 갱신 prior 재사용).
  `half_life_observations`는 `UNIQUE(user_id, obs_date)`. 관측 저장 성공 후에만 settings 반영.
- 알림: 서버는 푸시를 보내지 않는다(운영 EC2 외부 인터넷 불가 → APNs 미사용). `GET /api/notifications/plan`이 `now` 이후에
  울릴 항목(종류·시각·문구)만 계산해 내려주고 iOS가 로컬 알림으로 예약한다. 설정 `notifications.*`가 꺼진 종류는 생략.
  카페 근처 알림은 시각이 아니라 금지 구간(`cafeNearbyWindows`)으로 내려준다 — 서버는 "언제"만, 앱이 "어디"(지오펜스)와
  진입 순간 판정을 맡는다. 카페 좌표·사용자 위치는 서버로 받지 않는다.
- 시간 의존 로직은 주입 `Clock`(`ClockConfig`) 사용, 테스트는 `@MockBean Clock`으로 고정.
- 같은 사용자의 "읽고→판단→쓰기" 트랜잭션(확인 후 삽입, 설정 행 갱신)은 **첫 문장으로** `UserWriteLock.lock(userId)`.
  MySQL REPEATABLE READ는 첫 SELECT에서 스냅숏이 고정돼 잠금보다 먼저 읽으면 앞 트랜잭션의 커밋이 안 보인다.
  H2 테스트는 READ COMMITTED라 순서를 어겨도 통과한다. 동시성 회귀 테스트는 `ConcurrentRequestIT`, 순서 위반은
  MySQL E2E `ConcurrentWriteE2ETest`만 잡는다(CI 밖 — 순서를 건드리면 `./gradlew e2eTest`).

## 환경
- `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`/`JWT_SECRET` 없으면 부팅 즉시 실패. `JWT_SECRET`은 32바이트 이상.
  `application-local.yaml`은 gitignore(로컬 시크릿 보관처).

## 배포
- 수동 배포. "배포 준비 됐냐"는 이 레포의 준비 상태만 답한다. EC2·RDS는 사용자 관리 인프라 — 준비된 것으로 간주, 재검증 금지.
- 절차·체크리스트·현재 상태: `docs/ops/운영-가이드.md`.

## 개발 흐름 (스펙 먼저)
- 사용자는 코드 대신 계약(동작 문장·테스트 이름·API 표·CI 결과)을 리뷰한다. 기능 PR은 커밋을 둘로 나눈다.
  1. 스펙 커밋: `features.md` 괄호 조건 + `api.md`/`openapi.yaml` 변경 + 실패하는 테스트(한글 메서드 이름이 곧 문장).
     구현 전에 테스트 이름 목록을 평이한 문장으로 사용자에게 보여 주고 "맞다/빠졌다"를 받는다.
  2. 구현 커밋: 그 테스트가 통과하게 만든다. 확인받은 테스트 이름을 바꾸거나 지우지 않는다(바꿔야 하면 다시 확인).
- PR 본문은 `.github/pull_request_template.md` 네 칸(바뀐 동작·약속(테스트)·API·DB 변경·확인)을 채운다. 파일별 변경 나열 금지.

## 브랜치 (GitHub Flow)
- 브랜치는 항상 최신 `origin/main`에서 딴다. 다른 작업 브랜치 위에 쌓지 않는다.
- 브랜치 하나에 주제 하나. PR 제목과 내용이 어긋나면 나눈다.
- main 직접 push 금지. PR로만 합치고, CI(`build-and-push`) 통과 후 머지 커밋으로 머지한다.
  GitHub 브랜치 보호가 관리자에게도 강제하며, 머지된 브랜치는 원격에서 자동 삭제된다.
