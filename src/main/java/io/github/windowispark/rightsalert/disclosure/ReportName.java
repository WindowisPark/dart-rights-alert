package io.github.windowispark.rightsalert.disclosure;

import java.util.List;

/**
 * 보고서명 판정 (노션 ④ 데이터 설계 "데이터 흐름" 1번).
 * 이름 앞에 붙는 머리말은 세 종류다 (2025-01~2026-12 공시 5,450건에서 확인):
 * 원본에 나중에 붙는 표시 [정정제출요구]·[정정명령부과]·[첨부추가], 내용 정정 [기재정정]·[발행조건확정],
 * 첨부만 정정 [첨부정정].
 */
final class ReportName {

    /** 원본 공시 이름에 나중에 붙는 표시. 별도 공시가 아니다 */
    private static final List<String> ORIGINAL_MARKERS = List.of("[정정제출요구]", "[정정명령부과]", "[첨부추가]");

    private ReportName() {
    }

    /** v1 대상: 유상증자결정 주요사항보고서, 증권신고서(지분증권). 유무상증자결정은 v1에서 뺐다 */
    static boolean isTarget(String reportNm) {
        return reportNm.contains("주요사항보고서(유상증자결정)") || reportNm.contains("증권신고서(지분증권)");
    }

    /** 내용을 고친 정정공시. 첨부만 바꾼 [첨부정정]과 금감원 요구 표시인 [정정제출요구]는 아니다 */
    static boolean isCorrection(String reportNm) {
        return reportNm.contains("[기재정정]");
    }

    /** 이벤트의 원본 공시. 원본 표시 머리말을 떼고 남은 머리말이 없으면 원본이다 (모르는 머리말은 정정으로 본다) */
    static boolean isOriginal(String reportNm) {
        String rest = reportNm.strip();
        boolean stripped = true;
        while (stripped) {
            stripped = false;
            for (String marker : ORIGINAL_MARKERS) {
                if (rest.startsWith(marker)) {
                    rest = rest.substring(marker.length());
                    stripped = true;
                }
            }
        }
        return !rest.startsWith("[");
    }

    /**
     * 원문에서 최초제출일을 읽어야 하는 정정공시. [첨부정정]은 원문(document.xml)이 없고
     * 본문 값도 바뀌지 않아서 뺀다
     */
    static boolean needsOriginLookup(String reportNm) {
        return !isOriginal(reportNm) && !reportNm.contains("[첨부정정]");
    }
}
