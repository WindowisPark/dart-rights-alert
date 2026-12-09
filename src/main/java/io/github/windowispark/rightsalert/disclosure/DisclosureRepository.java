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
    // collected_at은 처음 수집한 시각이라 그대로 둔다 (지표: 알림 지연)
    private static final String UPSERT = """
            INSERT INTO disclosure (rcept_no, corp_code, corp_name, corp_cls, stock_code,
                                    report_nm, rcept_dt, filer_nm, is_correction)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (rcept_no) DO UPDATE SET
                corp_name = EXCLUDED.corp_name,
                corp_cls = EXCLUDED.corp_cls,
                stock_code = EXCLUDED.stock_code,
                report_nm = EXCLUDED.report_nm,
                filer_nm = EXCLUDED.filer_nm,
                is_correction = EXCLUDED.is_correction
            """;

    private final JdbcTemplate jdbc;

    DisclosureRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    int upsertAll(List<DisclosurePage.Item> items) {
        jdbc.batchUpdate(UPSERT, items, 100, (ps, d) -> {
            ps.setString(1, d.rceptNo());
            ps.setString(2, d.corpCode());
            ps.setString(3, d.corpName());
            ps.setString(4, d.corpCls());
            ps.setString(5, d.stockCode() == null || d.stockCode().isBlank() ? null : d.stockCode());
            ps.setString(6, d.reportNm().strip());
            ps.setObject(7, LocalDate.parse(d.rceptDt(), DateTimeFormatter.BASIC_ISO_DATE));
            ps.setString(8, d.flrNm());
            ps.setBoolean(9, ReportName.isCorrection(d.reportNm()));
        });
        return items.size();
    }
}
