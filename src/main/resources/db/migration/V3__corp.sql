-- V3: OpenDART 고유번호(corpCode.xml). 종목코드 → 고유번호 연결에 쓴다 (보유 등록은 종목코드로 받는다)
CREATE TABLE corp (
    corp_code       CHAR(8)      PRIMARY KEY,
    corp_name       VARCHAR(200) NOT NULL,
    stock_code      VARCHAR(6),               -- 비상장이면 NULL (원본은 공백 한 칸)
    modify_date     DATE,                     -- DART 최종변경일자
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_corp_stock ON corp (stock_code);
