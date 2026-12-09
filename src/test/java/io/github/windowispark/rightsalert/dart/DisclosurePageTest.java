package io.github.windowispark.rightsalert.dart;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class DisclosurePageTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void 조회_결과가_없는_응답도_읽는다() {
        // 2026-08-01(토) 실제 응답 모양: total_page와 list가 없다
        DisclosurePage page = mapper.readValue("""
                {"status":"013","message":"조회된 데이타가 없습니다."}
                """, DisclosurePage.class);

        assertThat(page.status()).isEqualTo("013");
        assertThat(page.totalPage()).isNull();
    }

    @Test
    void 공시_목록을_읽는다() {
        DisclosurePage page = mapper.readValue("""
                {"status":"000","message":"정상","page_no":1,"page_count":100,"total_count":1,"total_page":1,
                 "list":[{"corp_code":"00252269","corp_name":"아이에이","stock_code":"038880","corp_cls":"K",
                          "report_nm":"[기재정정]주요사항보고서(유상증자결정)","rcept_no":"20261208000255",
                          "flr_nm":"아이에이","rcept_dt":"20261208","rm":""}]}
                """, DisclosurePage.class);

        assertThat(page.totalPage()).isEqualTo(1);
        assertThat(page.list()).singleElement().satisfies(d -> {
            assertThat(d.rceptNo()).isEqualTo("20261208000255");
            assertThat(d.reportNm()).isEqualTo("[기재정정]주요사항보고서(유상증자결정)");
        });
    }
}
