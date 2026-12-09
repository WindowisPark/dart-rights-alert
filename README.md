# dart-rights-alert

주주배정 유상증자 공시를 매일 수집하고 여러 출처로 검증해서, 내 보유 수량 기준 신주인수권 수·필요 자금·기한을 텔레그램으로 알려 주는 개인 학습용 비상업 프로젝트.

청약하라거나 말라는 판단은 하지 않는다. 숫자와 기한만 알린다.

## 상태

v1 개발 중 (2026-12 ~ 2027-01). 대상은 주주배정 유상증자 하나.

## 로컬 설정

1. `.env.example`을 `.env`로 복사한다 (이미 있으면 생략)
2. `.env`에 키를 채운다
   - `DART_API_KEY`: [OpenDART](https://opendart.fss.or.kr) 인증키
3. `.env`는 `.gitignore`에 들어 있어서 커밋되지 않는다. 키를 다른 파일에 적지 않는다

## 실행

필요한 것: JDK 21, Docker Desktop

```
./gradlew test        # 단위 테스트 (Windows: gradlew.bat test)
./gradlew bootRun     # compose.yaml의 Postgres를 띄우고, Flyway로 스키마를 만든 뒤 설정을 확인하고 끝난다
```

정상이면 로그에 `DART_API_KEY 로드됨 (길이 40자)`가 보인다. Postgres는 호스트 5433 포트로 뜬다.

### 수집 Job

Job은 기본으로 꺼져 있고, 실행할 때 켜고 이름을 준다.

```
# 고유번호 전체(약 12만 건)를 corp에 적재
./gradlew bootRun --args="--spring.batch.job.enabled=true --spring.batch.job.name=corpCodeJob"

# 수집: from 하루, 또는 from~to 기간
#   1) 공시 목록(유상증자결정, 증권신고서(지분증권)) → disclosure
#   2) 정정공시 원문에서 최초제출일을 읽어 원본 공시에 잇는다 → disclosure.origin_rcept_no
#   3) 이벤트마다 유상증자결정(piicDecsn)·증권신고서(estkRs) API 원본 → api_response (직전과 같으면 저장하지 않음)
./gradlew bootRun --args="--spring.batch.job.enabled=true --spring.batch.job.name=collectJob from=2026-12-08"
./gradlew bootRun --args="--spring.batch.job.enabled=true --spring.batch.job.name=collectJob from=2026-08-01 to=2026-12-08"
```

- 실패한 Job을 같은 파라미터로 다시 돌리면 실패한 지점부터 이어서 한다
- 이미 끝난 기간을 다시 받으려면 `run=2`처럼 파라미터를 하나 더 붙인다 (Spring Batch는 끝난 실행을 같은 파라미터로 다시 돌리지 않는다). 접수번호로 upsert하므로 건수는 늘지 않는다
- 실행 기록은 `batch_run`에 남는다

## 구조

- Java 21, Spring Boot 4.1, Spring Batch 6, Gradle
- PostgreSQL 17 (로컬은 Docker Compose), 스키마는 Flyway 마이그레이션(`src/main/resources/db/migration`). Spring Batch 메타 테이블(`batch_*`)도 Flyway로 만든다
- 테이블: `corp`(고유번호), `disclosure`(공시 목록), `api_response`(응답 원본), `rights_offering`(유상증자 이벤트), `field_value`(필드별 값·출처·검증 이력), `holding`(보유 수량), `alert_log`(알림 발송 기록), `batch_run`(배치 실행 기록)

## 데이터 출처

- 금융감독원 OpenDART (공시검색, 주요사항보고서, 증권신고서)
- 공공데이터포털 금융위원회 주식권리일정정보 (한국예탁결제원)
