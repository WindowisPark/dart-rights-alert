package io.github.windowispark.rightsalert.dart;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * 공시검색(list.json) 응답 한 페이지. 값은 전부 문자열로 온다.
 * 조회 결과가 없으면(013) total_page와 list가 아예 빠져서 오므로 totalPage는 Integer다
 * (Jackson 3은 기본형에 null을 넣으면 실패한다).
 */
public record DisclosurePage(
        String status,
        String message,
        @JsonProperty("total_page") Integer totalPage,
        List<Item> list) {

    public record Item(
            @JsonProperty("rcept_no") String rceptNo,
            @JsonProperty("corp_code") String corpCode,
            @JsonProperty("corp_name") String corpName,
            @JsonProperty("corp_cls") String corpCls,
            @JsonProperty("stock_code") String stockCode,
            @JsonProperty("report_nm") String reportNm,
            @JsonProperty("rcept_dt") String rceptDt,
            @JsonProperty("flr_nm") String flrNm) {
    }

    static DisclosurePage empty() {
        return new DisclosurePage("013", "조회된 데이터가 없습니다", 0, List.of());
    }
}
