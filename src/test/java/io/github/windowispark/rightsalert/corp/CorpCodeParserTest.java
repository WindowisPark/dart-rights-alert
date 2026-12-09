package io.github.windowispark.rightsalert.corp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

class CorpCodeParserTest {

    // 실제 응답(2026-12-09)에서 두 줄을 가져왔다. 비상장은 stock_code가 공백 한 칸이다
    private static final String XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <result>
                <list>
                    <corp_code>00434003</corp_code>
                    <corp_name>다코</corp_name>
                    <corp_eng_name>Daco corporation</corp_eng_name>
                    <stock_code> </stock_code>
                    <modify_date>20170630</modify_date>
                </list>
                <list>
                    <corp_code>00252269</corp_code>
                    <corp_name>아이에이</corp_name>
                    <corp_eng_name>iA, Inc.</corp_eng_name>
                    <stock_code>038880</stock_code>
                    <modify_date>20260409</modify_date>
                </list>
            </result>
            """;

    @Test
    void 상장사와_비상장사를_읽는다() throws IOException {
        List<Corp> corps = CorpCodeParser.parse(zip(XML));

        assertThat(corps).containsExactly(
                new Corp("00434003", "다코", null, LocalDate.of(2017, 6, 30)),
                new Corp("00252269", "아이에이", "038880", LocalDate.of(2026, 4, 9)));
    }

    private static byte[] zip(String xml) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.putNextEntry(new ZipEntry("CORPCODE.xml"));
            z.write(xml.strip().getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
        }
        return out.toByteArray();
    }
}
