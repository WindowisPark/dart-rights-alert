package io.github.windowispark.rightsalert.disclosure;

/**
 * 보고서명 판정 (노션 ④ 데이터 설계 "데이터 흐름" 1번).
 * 이름 앞에 [기재정정], [첨부정정], [정정제출요구], [발행조건확정] 같은 머리말이 붙을 수 있다.
 */
final class ReportName {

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
}
