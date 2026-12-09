package io.github.windowispark.rightsalert.dart;

import io.github.windowispark.rightsalert.config.DartProperties;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * OpenDART HTTP 호출. 네트워크 오류와 5xx만 재시도하고, DART 상태 코드 오류는 재시도하지 않는다.
 */
@Component
public class DartClient {

    private static final Duration MIN_INTERVAL = Duration.ofMillis(100);

    private final RestClient rest;
    private final DartProperties props;
    private final JsonMapper json;
    private final RetryTemplate retry;
    private long lastCallAt;

    DartClient(RestClient.Builder builder, DartProperties props, JsonMapper json) {
        this.rest = builder.baseUrl(props.baseUrl()).build();
        this.props = props;
        this.json = json;
        this.retry = new RetryTemplate(RetryPolicy.builder()
                .maxRetries(3)
                .delay(Duration.ofSeconds(2))
                .multiplier(2)
                .includes(ResourceAccessException.class, HttpServerErrorException.class)
                .build());
    }

    /** 고유번호 전체 파일 (zip 안에 CORPCODE.xml 하나) */
    public byte[] corpCodeZip() {
        byte[] body = call("corpCode.xml", () -> rest.get()
                .uri(u -> u.path("/corpCode.xml").queryParam("crtfc_key", apiKey()).build())
                .retrieve()
                .body(byte[].class));
        // 키가 틀리거나 한도를 넘으면 zip 대신 오류 XML이 온다
        if (!isZip(body)) {
            throw new DartApiException("corpCode.xml 응답이 zip이 아니다: " + head(body));
        }
        return body;
    }

    /**
     * 공시 원문 zip. 원문이 없으면(014) 비어 있다. 첨부만 정정한 공시([첨부정정])가 그렇다.
     */
    public Optional<byte[]> document(String rceptNo) {
        byte[] body = call("document.xml", () -> rest.get()
                .uri(u -> u.path("/document.xml")
                        .queryParam("crtfc_key", apiKey())
                        .queryParam("rcept_no", rceptNo)
                        .build())
                .retrieve()
                .body(byte[].class));
        if (isZip(body)) {
            return Optional.of(body);
        }
        String head = head(body);
        if (head.contains("<status>014</status>")) {
            return Optional.empty();
        }
        throw new DartApiException("document.xml 응답이 zip이 아니다 (" + rceptNo + "): " + head);
    }

    private static boolean isZip(byte[] body) {
        return body != null && body.length >= 2 && body[0] == 'P' && body[1] == 'K';
    }

    private static String head(byte[] body) {
        return body == null ? "" : new String(body, 0, Math.min(body.length, 300), StandardCharsets.UTF_8);
    }

    /**
     * 공시검색 하루치 한 페이지. detailType은 공시상세유형(B001 주요사항보고서, C001 증권신고서(지분증권) 등).
     * 조회 결과가 없으면(013) 빈 페이지를 돌려준다.
     */
    public DisclosurePage list(LocalDate date, String detailType, int pageNo) {
        String day = date.format(DateTimeFormatter.BASIC_ISO_DATE);
        DisclosurePage page = call("list.json", () -> rest.get()
                .uri(u -> u.path("/list.json")
                        .queryParam("crtfc_key", apiKey())
                        .queryParam("bgn_de", day)
                        .queryParam("end_de", day)
                        .queryParam("pblntf_detail_ty", detailType)
                        .queryParam("page_no", pageNo)
                        .queryParam("page_count", 100)
                        .build())
                .retrieve()
                .body(DisclosurePage.class));
        if (page == null) {
            throw new DartApiException("list.json 응답이 비어 있다");
        }
        return switch (page.status()) {
            case "000" -> page;
            case "013" -> DisclosurePage.empty();
            default -> throw new DartApiException("list.json 오류 " + page.status() + ": " + page.message());
        };
    }

    /**
     * 고유번호 하나로 부르는 상세 API(piicDecsn, estkRs 등)를 원본 그대로 받는다.
     * 날짜 조건은 이벤트의 최초 공시 접수일에 걸리고, 내용은 항상 최신 정정본이다 (2026-12-09 아이에이로 확인).
     */
    public RawResponse detail(String api, String corpCode, LocalDate bgn, LocalDate end) {
        String body = call(api, () -> rest.get()
                .uri(u -> u.path("/" + api + ".json")
                        .queryParam("crtfc_key", apiKey())
                        .queryParam("corp_code", corpCode)
                        .queryParam("bgn_de", bgn.format(DateTimeFormatter.BASIC_ISO_DATE))
                        .queryParam("end_de", end.format(DateTimeFormatter.BASIC_ISO_DATE))
                        .build())
                .retrieve()
                .body(String.class));
        JsonNode node = json.readTree(body == null ? "{}" : body);
        String status = node.path("status").asString("");
        if (!status.equals("000") && !status.equals("013")) {
            throw new DartApiException(api + " 오류 " + status + ": " + node.path("message").asString(""));
        }
        return new RawResponse(status, body);
    }

    private <T> T call(String api, Supplier<T> request) {
        throttle();
        try {
            return retry.execute(request::get);
        } catch (RetryException e) {
            Throwable last = e.getCause() != null ? e.getCause() : e;
            Throwable root = last;
            while (root.getCause() != null) {
                root = root.getCause();
            }
            String message = api + " 호출 실패 (" + last.getClass().getSimpleName() + "): " + mask(last.getMessage());
            if (root != last) {
                message += " / 원인 (" + root.getClass().getSimpleName() + "): " + mask(root.getMessage());
            }
            throw new DartApiException(message);
        }
    }

    /** 호출 사이에 최소 간격을 둔다. 분당 한도는 확인하지 못했지만, 막히면 하루치 수집이 멈춘다 */
    private synchronized void throttle() {
        long wait = lastCallAt + MIN_INTERVAL.toMillis() - System.currentTimeMillis();
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new DartApiException("호출 대기 중 중단됐다");
            }
        }
        lastCallAt = System.currentTimeMillis();
    }

    private String apiKey() {
        if (!props.hasApiKey()) {
            throw new DartApiException("DART_API_KEY가 비어 있다");
        }
        return props.apiKey();
    }

    private String mask(String message) {
        if (message == null || !props.hasApiKey()) {
            return String.valueOf(message);
        }
        return message.replace(props.apiKey(), "***");
    }
}
