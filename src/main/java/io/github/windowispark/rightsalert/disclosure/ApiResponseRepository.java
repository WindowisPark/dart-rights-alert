package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.dart.RawResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ApiResponseRepository {

    /**
     * from~to 공시마다 (API, 고유번호, 원본 공시 접수일, 정정 원문의 최초제출일).
     * 보고서명 판정은 ReportName.isTarget과 맞추고, 첨부만 정정한 공시는 값이 안 바뀌어서 뺀다
     */
    private static final String EVENTS = """
            SELECT DISTINCT
                   CASE WHEN d.report_nm LIKE '%증권신고서(지분증권)%' THEN 'estkRs' ELSE 'piicDecsn' END AS api,
                   d.corp_code,
                   o.rcept_dt AS origin_rcept_dt,
                   d.origin_submit_dt
              FROM disclosure d
              LEFT JOIN disclosure o ON o.rcept_no = d.origin_rcept_no
             WHERE d.rcept_dt BETWEEN ? AND ?
               AND d.report_nm NOT LIKE '%[첨부정정]%'
            """;

    // 같은 요청(API, 고유번호, 조회 기간)의 직전 응답과 본문이 같으면 넣지 않는다.
    // API가 최신 정정본만 주므로, 쌓인 행이 곧 그 이벤트의 값이 바뀐 이력이다
    private static final String INSERT_IF_CHANGED = """
            INSERT INTO api_response (api_name, corp_code, request_params, status_code, body)
            SELECT ?, ?, ?::jsonb, ?, ?::jsonb
            WHERE NOT EXISTS (
                SELECT 1 FROM (
                    SELECT body FROM api_response
                     WHERE api_name = ? AND corp_code = ? AND request_params = ?::jsonb
                     ORDER BY fetched_at DESC, id DESC LIMIT 1
                ) last
                WHERE last.body = ?::jsonb
            )
            """;

    private final JdbcTemplate jdbc;

    ApiResponseRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<EventRow> events(LocalDate from, LocalDate to) {
        return jdbc.query(EVENTS, (rs, i) -> new EventRow(
                        rs.getString("api"),
                        rs.getString("corp_code"),
                        rs.getObject("origin_rcept_dt", LocalDate.class),
                        rs.getObject("origin_submit_dt", LocalDate.class)),
                from, to);
    }

    /** 새로 저장했으면 true */
    boolean saveIfChanged(DetailRequest request, String requestParams, RawResponse response) {
        return jdbc.update(INSERT_IF_CHANGED,
                request.api(), request.corpCode(), requestParams, response.status(), response.body(),
                request.api(), request.corpCode(), requestParams, response.body()) == 1;
    }

    /** 원본 공시 접수일(원본을 이었을 때)과 최초제출일(원문에서 읽었을 때). 둘 다 없을 수 있다 */
    record EventRow(String api, String corpCode, LocalDate originRceptDate, LocalDate originSubmitDate) {
    }
}
