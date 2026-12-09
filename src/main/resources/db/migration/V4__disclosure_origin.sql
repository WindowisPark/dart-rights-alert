-- V4: 정정공시를 원본 공시(이벤트의 시작)에 잇는다
-- 근거: 노션 "④ 데이터 설계"의 "상세 API 날짜 조건". 상세 API는 원본 공시의 접수일로 걸러서,
-- 정정공시만 보고는 그 이벤트를 부를 수 없다
ALTER TABLE disclosure
    ADD COLUMN origin_rcept_no  VARCHAR(14),  -- 이 공시가 속한 이벤트의 원본 공시. 원본이면 자기 자신, 못 찾으면 NULL
    ADD COLUMN origin_submit_dt DATE;         -- 정정 원문에 적힌 "정정대상 공시서류의 최초제출일" (원본의 접수번호 날짜와 같다)
CREATE INDEX idx_disclosure_origin ON disclosure (origin_rcept_no);
