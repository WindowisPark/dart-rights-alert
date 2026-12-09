package io.github.windowispark.rightsalert.corp;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class CorpRepository {

    private static final String UPSERT = """
            INSERT INTO corp (corp_code, corp_name, stock_code, modify_date)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (corp_code) DO UPDATE SET
                corp_name = EXCLUDED.corp_name,
                stock_code = EXCLUDED.stock_code,
                modify_date = EXCLUDED.modify_date,
                updated_at = now()
            """;

    private final JdbcTemplate jdbc;

    CorpRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    int upsertAll(List<Corp> corps) {
        jdbc.batchUpdate(UPSERT, corps, 1000, (ps, c) -> {
            ps.setString(1, c.corpCode());
            ps.setString(2, c.corpName());
            ps.setString(3, c.stockCode());
            ps.setObject(4, c.modifyDate());
        });
        return corps.size();
    }
}
