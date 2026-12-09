-- V1: v1(주주배정 유상증자) 기본 스키마
-- 설계 근거: 노션 "④ 데이터 설계"의 테이블 초안, "① 기획"의 지표에서 나온 설계 요구

-- 공시 목록 (OpenDART list.json). 접수번호가 키라서 같은 공시를 두 번 넣지 않는다
CREATE TABLE disclosure (
    rcept_no        VARCHAR(14) PRIMARY KEY,
    corp_code       CHAR(8)      NOT NULL,
    corp_name       VARCHAR(200) NOT NULL,
    corp_cls        CHAR(1),                  -- Y 유가, K 코스닥, N 코넥스, E 기타
    stock_code      VARCHAR(6),
    report_nm       TEXT         NOT NULL,
    rcept_dt        DATE         NOT NULL,
    filer_nm        VARCHAR(200),
    is_correction   BOOLEAN      NOT NULL DEFAULT FALSE,   -- 보고서명에 [기재정정] 등이 붙었는지
    collected_at    TIMESTAMPTZ  NOT NULL DEFAULT now()    -- 지표: 알림 지연, 수집 재현율
);
CREATE INDEX idx_disclosure_corp ON disclosure (corp_code, rcept_dt);

-- API 응답 원본. 파싱이 틀렸을 때 다시 볼 수 있게 그대로 저장한다
CREATE TABLE api_response (
    id              BIGSERIAL PRIMARY KEY,
    api_name        VARCHAR(30)  NOT NULL,    -- list, piicDecsn, estkRs, ksdRightsSchedule ...
    corp_code       CHAR(8),
    request_params  JSONB        NOT NULL,    -- 인증키는 넣지 않는다
    status_code     VARCHAR(3),
    body            JSONB        NOT NULL,
    fetched_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_api_response_corp ON api_response (api_name, corp_code, fetched_at);

-- 유상증자 이벤트. 최초 주요사항보고서 접수번호로 이벤트를 구분하고, 정정되면 같은 행을 갱신한다
CREATE TABLE rights_offering (
    id                       BIGSERIAL PRIMARY KEY,
    corp_code                CHAR(8)      NOT NULL,
    stock_code               VARCHAR(6),
    origin_decision_rcept_no VARCHAR(14)  NOT NULL UNIQUE,  -- 최초 주요사항보고서
    latest_decision_rcept_no VARCHAR(14),                   -- 최신 주요사항보고서(정정 포함)
    latest_registration_rcept_no VARCHAR(14),               -- 최신 증권신고서(정정 포함)
    allotment_method         VARCHAR(40),                   -- 주주배정증자, 주주배정후 실권주 일반공모 ...
    new_shares               BIGINT,
    shares_before            BIGINT,
    allot_ratio              NUMERIC(24, 10),               -- 1주당 신주배정주식수 (소수점 10자리)
    oversub_ratio            NUMERIC(8, 4),                 -- 초과청약 비율 (보통 0.2)
    price_planned            BIGINT,                        -- 예정 발행가
    price_final              BIGINT,                        -- 확정 발행가
    record_date              DATE,                          -- 신주배정기준일
    ex_rights_date           DATE,                          -- 권리락일 (계산값)
    rights_trade_start       DATE,                          -- 신주인수권증서 매매 시작
    rights_trade_end         DATE,
    subscribe_start          DATE,                          -- 구주주 청약
    subscribe_end            DATE,
    payment_date             DATE,
    listing_date             DATE,
    status                   VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'NEEDS_REVIEW', 'WITHDRAWN', 'COMPLETED')),
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_rights_offering_stock ON rights_offering (stock_code);

-- 필드별 값 이력. 출처마다 한 줄씩 남기고, 현재 쓰는 값은 is_current로 표시한다
CREATE TABLE field_value (
    id              BIGSERIAL PRIMARY KEY,
    offering_id     BIGINT       NOT NULL REFERENCES rights_offering (id),
    field_name      VARCHAR(40)  NOT NULL,
    value_text      TEXT,                     -- 정규화한 값 (날짜는 YYYY-MM-DD)
    raw_text        TEXT,                     -- 원본 문자열 ("2019년 04월 03일", "2,960,601", "-")
    source          VARCHAR(30)  NOT NULL
        CHECK (source IN ('API_PIIC', 'API_ESTKRS', 'DOC_DECISION', 'DOC_REGISTRATION', 'KSD', 'CALC', 'MANUAL')),
    source_rcept_no VARCHAR(14),
    verification    VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
        CHECK (verification IN ('PENDING', 'MATCHED', 'MISMATCHED', 'SINGLE_SOURCE')),
    is_current      BOOLEAN      NOT NULL DEFAULT TRUE,
    recorded_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_field_value_current ON field_value (offering_id, field_name, is_current);

-- 보유 수량. v1은 텔레그램 chat id가 사용자다. 관심종목은 v2 후보라 v1에는 없다
CREATE TABLE holding (
    id              BIGSERIAL PRIMARY KEY,
    chat_id         BIGINT       NOT NULL,
    stock_code      VARCHAR(6)   NOT NULL,
    quantity        BIGINT       NOT NULL CHECK (quantity > 0),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (chat_id, stock_code)
);

-- 알림 발송 기록. 같은 알림을 두 번 보내지 않는다
CREATE TABLE alert_log (
    id              BIGSERIAL PRIMARY KEY,
    offering_id     BIGINT       NOT NULL REFERENCES rights_offering (id),
    recipient       VARCHAR(40)  NOT NULL,    -- chat id 또는 OPERATOR(전체 이벤트 채널)
    alert_type      VARCHAR(30)  NOT NULL,    -- DISCLOSURE, EX_RIGHTS_EVE, RIGHTS_TRADE_FIRST, RIGHTS_TRADE_LAST, SUBSCRIBE_EVE
    message_version VARCHAR(20)  NOT NULL,    -- 문구 버전
    sent_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),   -- 지표: 알림 지연
    UNIQUE (offering_id, recipient, alert_type)
);

-- 배치 실행 기록. target_date로 과거 날짜 재생도 기록한다
CREATE TABLE batch_run (
    id              BIGSERIAL PRIMARY KEY,
    job_name        VARCHAR(60)  NOT NULL,
    target_date     DATE         NOT NULL,
    is_replay       BOOLEAN      NOT NULL DEFAULT FALSE,
    started_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    finished_at     TIMESTAMPTZ,
    success         BOOLEAN,
    processed_count INTEGER,
    error_message   TEXT
);
CREATE INDEX idx_batch_run_job ON batch_run (job_name, target_date);
