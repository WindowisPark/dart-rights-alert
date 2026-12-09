package io.github.windowispark.rightsalert.corp;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * corpCode.xml zip을 읽는다. 12만 줄이라 DOM 대신 StAX로 흘려 읽는다.
 */
final class CorpCodeParser {

    private CorpCodeParser() {
    }

    static List<Corp> parse(byte[] zip) {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            if (in.getNextEntry() == null) {
                throw new IllegalArgumentException("zip이 비어 있다");
            }
            XMLInputFactory factory = XMLInputFactory.newFactory();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader r = factory.createXMLStreamReader(in, "UTF-8");

            List<Corp> result = new ArrayList<>();
            Map<String, String> row = null;
            while (r.hasNext()) {
                int event = r.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    if (r.getLocalName().equals("list")) {
                        row = new HashMap<>();
                    } else if (row != null) {
                        row.put(r.getLocalName(), r.getElementText().strip());
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && r.getLocalName().equals("list")) {
                    result.add(toCorp(row));
                    row = null;
                }
            }
            return result;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalArgumentException("corpCode.xml을 읽지 못했다", e);
        }
    }

    private static Corp toCorp(Map<String, String> row) {
        return new Corp(
                row.get("corp_code"),
                row.get("corp_name"),
                blankToNull(row.get("stock_code")),
                parseDate(row.get("modify_date")));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static LocalDate parseDate(String s) {
        return s == null || s.isBlank() ? null : LocalDate.parse(s, DateTimeFormatter.BASIC_ISO_DATE);
    }
}
