package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.dart.DisclosurePage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class DisclosureRepository {

    // 보고서명은 나중에 바뀔 수 있어서 덮어쓴다 (예: 금감원 정정요구 뒤 [정정제출요구]가 붙는다).
    // collected_at은 처음 수집한 시각이라 그대로 둔다 (지표: 알림 지연).
    // origin_rcept_no는 원본이면 자기 자신이고, 한번 정해지면 바꾸지 않는다
    private static final String UPSERT = """
            INSERT INTO disclosure (rcept_no, corp_code, corp_name, corp_cls, stock_code,
                                    report_nm, rcept_dt, filer_nm, is_correction, origin_rcept_no)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (rcept_no) DO UPDATE SET
                corp_name = EXCLUDED.corp_name,
                corp_cls = EXCLUDED.corp_cls,
                stock_code = EXCLUDED.stock_code,
                report_nm = EXCLUDED.report_nm,
                filer_nm = EXCLUDED.filer_nm,
                is_correction = EXCLUDED.is_correction,
                origin_rcept_no = COALESCE(disclosure.origin_rcept_no, EXCLUDED.origin_rcept_no)
            """;

    private static final String ORIGIN_CANDIDATES = """
            SELECT rcept_no, report_nm FROM disclosure
             WHERE rcept_dt BETWEEN ? AND ?
               AND origin_rcept_no IS NULL AND origin_submit_dt IS NULL
               AND rcept_no > ?
             ORDER BY rcept_no
             LIMIT ?
            """;

    // 최초제출일은 보통 원본의 접수번호 날짜(제출일)이고, 몇몇 회사는 목록의 접수일(rcept_dt)을 적는다.
    // 같은 회사·같은 종류(주요사항보고서/증권신고서) 원본이 그날 딱 하나일 때만 잇는다. 제출일로 먼저 찾고,
    // 제출일이 같은 원본이 하나도 없을 때만 접수일로 찾는다 (네오리진 2025-10-22: 제출일 기준 두 건인데
    // 하나는 장 마감 뒤라 접수일이 다음 날이다. 접수일로 찾으면 둘 중 하나에 잘못 잇는다).
    // 못 찾거나(수집 범위 밖) 둘 이상이면(같은 날 제3자배정을 여러 건 낸 경우 등) 비워 둔다
    private static final String RESOLVE_ORIGINS = """
            UPDATE disclosure d
               SET origin_rcept_no = o.rcept_no
              FROM (
                    SELECT corp_code,
                           report_nm LIKE '%%증권신고서%%' AS registration,
                           %s AS day,
                           min(rcept_no) AS rcept_no,
                           count(*) AS n
                      FROM disclosure
                     WHERE origin_rcept_no = rcept_no
                     GROUP BY 1, 2, 3
                   ) o
             WHERE d.origin_rcept_no IS NULL
               AND d.origin_submit_dt IS NOT NULL
               AND o.n = 1
               AND o.corp_code = d.corp_code
               AND o.registration = (d.report_nm LIKE '%%증권신고서%%')
               AND o.day = d.origin_submit_dt
               %s
            """;
    private static final String SUBMIT_DAY = "to_date(left(rcept_no, 8), 'YYYYMMDD')";
    private static final String BY_SUBMIT_DAY = RESOLVE_ORIGINS.formatted(SUBMIT_DAY, "");
    private static final String BY_RCEPT_DT = RESOLVE_ORIGINS.formatted("rcept_dt", """
            AND NOT EXISTS (
                SELECT 1 FROM disclosure x
                 WHERE x.origin_rcept_no = x.rcept_no
                   AND x.corp_code = d.corp_code
                   AND (x.report_nm LIKE '%증권신고서%') = (d.report_nm LIKE '%증권신고서%')
                   AND to_date(left(x.rcept_no, 8), 'YYYYMMDD') = d.origin_submit_dt)
            """);

    private final JdbcTemplate jdbc;

    DisclosureRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    int upsertAll(List<DisclosurePage.Item> items) {
        jdbc.batchUpdate(UPSERT, items, 100, (ps, d) -> {
            String reportNm = d.reportNm().strip();
            ps.setString(1, d.rceptNo());
            ps.setString(2, d.corpCode());
            ps.setString(3, d.corpName());
            ps.setString(4, d.corpCls());
            ps.setString(5, d.stockCode() == null || d.stockCode().isBlank() ? null : d.stockCode());
            ps.setString(6, reportNm);
            ps.setObject(7, LocalDate.parse(d.rceptDt(), DateTimeFormatter.BASIC_ISO_DATE));
            ps.setString(8, d.flrNm());
            ps.setBoolean(9, ReportName.isCorrection(reportNm));
            ps.setString(10, ReportName.isOriginal(reportNm) ? d.rceptNo() : null);
        });
        return items.size();
    }

    /** 아직 원본을 모르는 공시를 접수번호 순으로 afterRceptNo 다음부터 limit건 */
    List<Candidate> originCandidates(LocalDate from, LocalDate to, String afterRceptNo, int limit) {
        return jdbc.query(ORIGIN_CANDIDATES,
                (rs, i) -> new Candidate(rs.getString("rcept_no"), rs.getString("report_nm")),
                from, to, afterRceptNo, limit);
    }

    void saveOriginSubmitDate(String rceptNo, LocalDate submitDate) {
        jdbc.update("UPDATE disclosure SET origin_submit_dt = ? WHERE rcept_no = ?", submitDate, rceptNo);
    }

    /** 최초제출일을 아는 정정공시를 원본에 잇는다. 범위와 상관없이 전부 본다 (나중에 원본이 수집된 경우도 잇기 위해) */
    int resolveOrigins() {
        return jdbc.update(BY_SUBMIT_DAY) + jdbc.update(BY_RCEPT_DT);
    }

    record Candidate(String rceptNo, String reportNm) {
    }
}
