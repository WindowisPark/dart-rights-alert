package io.github.windowispark.rightsalert.disclosure;

import java.time.LocalDate;

/**
 * 상세 API(piicDecsn, estkRs) 한 번의 호출. 이 API들은 원본 공시의 접수일(rcept_dt)로 거르고 최신 정정본을 준다.
 * 조회 기간은 아는 만큼 좁힌다 (노션 ④ 데이터 설계 "상세 API 날짜 조건"):
 * <ol>
 *   <li>원본 공시를 이었으면 그 접수일 하루. 응답에 그 이벤트만 온다</li>
 *   <li>최초제출일만 알면 그날부터 일주일. 장 마감 뒤 제출이면 접수일이 다음 영업일로 밀리고, 연휴면 더 밀린다</li>
 *   <li>둘 다 모르면 from 3년 전부터 to까지</li>
 * </ol>
 */
record DetailRequest(String api, String corpCode, LocalDate bgn, LocalDate end) {

    static final int SUBMIT_TO_RCEPT_DAYS = 7;
    static final int FALLBACK_YEARS = 3;

    static DetailRequest of(ApiResponseRepository.EventRow row, LocalDate from, LocalDate to) {
        if (row.originRceptDate() != null) {
            return new DetailRequest(row.api(), row.corpCode(), row.originRceptDate(), row.originRceptDate());
        }
        if (row.originSubmitDate() != null) {
            return new DetailRequest(row.api(), row.corpCode(),
                    row.originSubmitDate(), row.originSubmitDate().plusDays(SUBMIT_TO_RCEPT_DAYS));
        }
        return new DetailRequest(row.api(), row.corpCode(), from.minusYears(FALLBACK_YEARS), to);
    }
}
