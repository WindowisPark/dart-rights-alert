package io.github.windowispark.rightsalert.disclosure;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** 원문 모양은 실제 document.xml(2026-12-09 내려받음)에서 앞부분을 줄여 가져왔다 */
class OriginDateParserTest {

    @Test
    void 주요사항보고서_정정의_최초제출일을_읽는다() throws IOException {
        // 아이에이 20261208000255
        String xml = """
                <DOCUMENT><TABLE><TR><TD><P>1. 정정대상 공시서류 : 주요사항보고서(유상증자결정)</P></TD></TR>
                <TR><TD><P>2. 정정대상 공시서류의 최초제출일 : 2026년 08월 18일</P></TD></TR></TABLE></DOCUMENT>
                """;

        assertThat(OriginDateParser.parse(zip("20261208000255", xml), "20261208000255"))
                .contains(LocalDate.of(2026, 8, 18));
    }

    @Test
    void 날짜가_다른_태그에_있어도_읽는다() throws IOException {
        // 20250702000333: 날짜가 SPAN 안에 있다
        String xml = """
                <TD>2. 정정대상 공시서류의 최초제출일 : </TD><TD><SPAN USERMARK="F-14">2023년 3월 21일</SPAN></TD>
                """;

        assertThat(OriginDateParser.parse(zip("20250702000333", xml), "20250702000333"))
                .contains(LocalDate.of(2023, 3, 21));
    }

    @Test
    void 발행조건확정의_최초제출일을_읽는다() throws IOException {
        // 20250917000210: 문구가 "신고서의 최초제출일"이다
        String xml = """
                <P>(전 화) 02) 587-9060</P><P>1. 정정대상 신고서의 최초제출일 : 2025년 8월 21일</P>
                <P>2. 모집 또는 매출 증권의 종류 : 기명식 보통주 3,400,000주</P>
                """;

        assertThat(OriginDateParser.parse(zip("20250917000210", xml), "20250917000210"))
                .contains(LocalDate.of(2025, 8, 21));
    }

    @Test
    void 날짜_오타와_숫자_사이_공백을_견딘다() throws IOException {
        // 지니틱스 20250611000339, 아이에스동서 계열 20250829001954, 엑셀세라퓨틱스 20261124000227
        assertThat(OriginDateParser.parse(zip("a", "<P>2. 정정대상 공시서류의 최초제출일 : 2025년 06년 10일</P>"), "a"))
                .contains(LocalDate.of(2025, 6, 10));
        assertThat(OriginDateParser.parse(zip("b", "<P>2. 정정대상 공시서류의 최초제출일 : 2024년 11얼 07일</P>"), "b"))
                .contains(LocalDate.of(2024, 11, 7));
        assertThat(OriginDateParser.parse(zip("c", "<P>2. 정정대상 공시서류의 최초제출일 : 202 6년 11 월 24 일</P>"), "c"))
                .contains(LocalDate.of(2026, 11, 24));
    }

    @Test
    void 머리말_칸이_비면_연혁_표에서_읽는다() throws IOException {
        // SKC 20260312001052: 최초제출일 칸이 비고 연혁 표가 바로 뒤에 온다. 문서 날짜(2026-03-12)를 잡으면 안 된다
        String xml = """
                <P>정 정 신 고 (보고)</P><P>2026년 03월 12일</P><P>1. 정정대상 공시서류 : 증권신고서(지분증권)</P>
                <P>2. 정정대상 공시서류의 최초제출일 :</P><P>[증권신고서 제출 및 정정 연혁]</P>
                <TABLE><TR><TD>제출일자</TD><TD>문서명</TD><TD>비고</TD></TR>
                <TR><TD>2026년 02월 26일</TD><TD>증권신고서(지분증권)</TD><TD>최초 제출</TD></TR>
                <TR><TD>2026년 03월 12일</TD><TD>[기재정정]증권신고서(지분증권)</TD><TD>자진 정정</TD></TR></TABLE>
                """;

        assertThat(OriginDateParser.parse(zip("20260312001052", xml), "20260312001052"))
                .contains(LocalDate.of(2026, 2, 26));
    }

    @Test
    void 정정_머리말이_없는_원문은_비어_있다() throws IOException {
        // [첨부추가] 원본 20250717000445: 원본 문서를 그대로 다시 싣는다
        String xml = """
                <P>주요사항보고서 / 거래소 신고의무 사항</P><P>2025년 7월 17일</P><P>유상증자 결정</P>
                """;

        assertThat(OriginDateParser.parse(zip("20250717000445", xml), "20250717000445")).isEmpty();
    }

    @Test
    void 본문_파일을_골라_읽는다() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            put(z, "20261208000255_00760.xml", "<P>첨부: 이사회의사록</P>");
            put(z, "20261208000255.xml", "<P>2. 정정대상 공시서류의 최초제출일 : 2026년 08월 18일</P>");
        }

        assertThat(OriginDateParser.parse(out.toByteArray(), "20261208000255"))
                .contains(LocalDate.of(2026, 8, 18));
    }

    private static byte[] zip(String rceptNo, String xml) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            put(z, rceptNo + ".xml", xml);
        }
        return out.toByteArray();
    }

    private static void put(ZipOutputStream z, String name, String content) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(content.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }
}
