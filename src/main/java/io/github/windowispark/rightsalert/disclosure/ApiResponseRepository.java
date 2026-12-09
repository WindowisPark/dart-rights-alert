package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.dart.RawResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ApiResponseRepository {

    /** 상세 API를 불러야 할 (API, 고유번호). 보고서명 판정은 ReportName.isTarget과 맞춘다 */
    private static final String TARGETS = """
            SELECT DISTINCT 'piicDecsn' AS api, corp_code FROM disclosure
             WHERE rcept_dt BETWEEN ? AND ? AND report_nm LIKE '%주요사항보고서(유상증자결정)%'
            UNION
            SELECT DISTINCT 'estkRs', corp_code FROM disclosure
             WHERE rcept_dt BETWEEN ? AND ? AND report_nm LIKE '%증권신고서(지분증권)%'
            ORDER BY api, corp_code
            """;

    // 같은 (API, 고유번호)의 직전 응답과 본문이 같으면 넣지 않는다.
    // API가 최신 정정본만 주므로, 쌓인 행이 곧 값이 바뀐 이력이다
    private static final String INSERT_IF_CHANGED = """
            INSERT INTO api_response (api_name, corp_code, request_params, status_code, body)
            SELECT ?, ?, ?::jsonb, ?, ?::jsonb
            WHERE NOT EXISTS (
                SELECT 1 FROM (
                    SELECT body FROM api_response
                     WHERE api_name = ? AND corp_code = ?
                     ORDER BY fetched_at DESC, id DESC LIMIT 1
                ) last
                WHERE last.body = ?::jsonb
            )
            """;

    private final JdbcTemplate jdbc;

    ApiResponseRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<Target> targets(LocalDate from, LocalDate to) {
        return jdbc.query(TARGETS, (rs, i) -> new Target(rs.getString("api"), rs.getString("corp_code")),
                from, to, from, to);
    }

    /** 새로 저장했으면 true */
    boolean saveIfChanged(Target target, String requestParams, RawResponse response) {
        return jdbc.update(INSERT_IF_CHANGED,
                target.api(), target.corpCode(), requestParams, response.status(), response.body(),
                target.api(), target.corpCode(), response.body()) == 1;
    }

    record Target(String api, String corpCode) {
    }
}
