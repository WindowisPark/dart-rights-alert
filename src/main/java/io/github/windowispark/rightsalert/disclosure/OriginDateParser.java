package io.github.windowispark.rightsalert.disclosure;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 정정공시 원문(document.xml zip)에서 "정정대상 공시서류의 최초제출일"을 읽는다.
 * 문구는 주요사항보고서·증권신고서 정정이 "공시서류의 최초제출일", 발행조건확정이 "신고서의 최초제출일"이다.
 * 이 날짜는 원본 공시의 접수번호 날짜(제출일)이고, 장 마감 뒤 제출이면 목록의 접수일(rcept_dt)보다 앞선다.
 */
final class OriginDateParser {

    // 원문 맨 앞 표에 나와서 앞부분만 읽는다. 표본 정정 원문 20건에서 모두 3KB 안쪽이었다 (본문은 최대 5MB)
    private static final int READ_LIMIT = 64 * 1024;

    // 공백을 모두 지운 글에 맞춘다 ("202 6년 11 월 24 일" 같은 원문이 있다).
    // 날짜 구분 글자는 오타가 있어서 숫자가 아닌 글자 1~2개로 받는다 ("2025년 06년 10일", "2024년 11얼 07일")
    private static final String DATE = "(\\d{4})\\D{1,2}?(\\d{1,2})\\D{1,2}?(\\d{1,2})";

    /** 머리말 표: "2. 정정대상 공시서류의 최초제출일 : 2026년 08월 18일" (발행조건확정은 "신고서의 최초제출일") */
    private static final Pattern HEADER = Pattern.compile("정정대상.{0,30}?최초제출일[:：]?" + DATE);

    /** 머리말 칸이 비어 있을 때 바로 뒤 연혁 표: "2025년 03월 20일 증권신고서(지분증권) 최초 제출" */
    private static final Pattern HISTORY = Pattern.compile(DATE + "일?\\D{0,30}?최초제출(?!일)");

    private OriginDateParser() {
    }

    static Optional<LocalDate> parse(byte[] zip, String rceptNo) {
        String xml = mainDocument(zip, rceptNo);
        String text = xml.replaceAll("<[^>]+>", "")
                .replace("&nbsp;", "")
                .replaceAll("\\s+", "");
        return find(HEADER, text).or(() -> find(HISTORY, text));
    }

    private static Optional<LocalDate> find(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.of(
                    Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    /** 본문은 {접수번호}.xml이다. 없으면 첫 파일을 쓴다 */
    private static String mainDocument(byte[] zip, String rceptNo) {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            String first = null;
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                String head = new String(in.readNBytes(READ_LIMIT), StandardCharsets.UTF_8);
                if (entry.getName().equals(rceptNo + ".xml")) {
                    return head;
                }
                if (first == null) {
                    first = head;
                }
            }
            if (first == null) {
                throw new IllegalArgumentException(rceptNo + " 원문 zip이 비어 있다");
            }
            return first;
        } catch (IOException e) {
            throw new IllegalArgumentException(rceptNo + " 원문 zip을 읽지 못했다", e);
        }
    }
}
