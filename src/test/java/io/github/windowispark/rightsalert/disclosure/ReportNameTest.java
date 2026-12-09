package io.github.windowispark.rightsalert.disclosure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 보고서명은 아이에이 등 실제 list.json 응답(2026-12-09)에서 가져왔다 */
class ReportNameTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서(유상증자결정)                         | true  | false
            [기재정정]주요사항보고서(유상증자결정)               | true  | true
            [첨부정정]주요사항보고서(유상증자결정)               | true  | false
            [정정제출요구]증권신고서(지분증권)                   | true  | false
            [정정제출요구][기재정정]증권신고서(지분증권)         | true  | true
            주요사항보고서(유무상증자결정)                       | false | false
            주요사항보고서(무상증자결정)                         | false | false
            [기재정정]주요사항보고서(전환사채권발행결정)         | false | true
            [첨부추가]주요사항보고서(주식교환ㆍ이전결정)         | false | false
            """)
    void 대상과_정정을_판정한다(String reportNm, boolean target, boolean correction) {
        assertThat(ReportName.isTarget(reportNm)).isEqualTo(target);
        assertThat(ReportName.isCorrection(reportNm)).isEqualTo(correction);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            주요사항보고서(유상증자결정)                         | true  | false
            [정정제출요구]증권신고서(지분증권)                   | true  | false
            [첨부추가]증권신고서(지분증권)                       | true  | false
            [정정제출요구][첨부추가]증권신고서(지분증권)         | true  | false
            [정정명령부과]주요사항보고서(유상증자결정)           | true  | false
            [기재정정]주요사항보고서(유상증자결정)               | false | true
            [정정제출요구][기재정정]증권신고서(지분증권)         | false | true
            [발행조건확정]증권신고서(지분증권)                   | false | true
            [첨부정정]주요사항보고서(유상증자결정)               | false | false
            [처음보는머리말]증권신고서(지분증권)                 | false | true
            """)
    void 원본과_원문을_읽을_정정을_가른다(String reportNm, boolean original, boolean needsLookup) {
        assertThat(ReportName.isOriginal(reportNm)).isEqualTo(original);
        assertThat(ReportName.needsOriginLookup(reportNm)).isEqualTo(needsLookup);
    }
}
