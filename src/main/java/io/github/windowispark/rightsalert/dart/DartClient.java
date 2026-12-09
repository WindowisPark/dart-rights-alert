package io.github.windowispark.rightsalert.dart;

import io.github.windowispark.rightsalert.config.DartProperties;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * OpenDART HTTP 호출. 네트워크 오류와 5xx만 재시도하고, DART 상태 코드 오류는 재시도하지 않는다.
 */
@Component
public class DartClient {

    private final RestClient rest;
    private final DartProperties props;
    private final RetryTemplate retry;

    DartClient(RestClient.Builder builder, DartProperties props) {
        this.rest = builder.baseUrl(props.baseUrl()).build();
        this.props = props;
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
        if (body == null || body.length < 2 || body[0] != 'P' || body[1] != 'K') {
            String head = body == null ? "" : new String(body, 0, Math.min(body.length, 300), StandardCharsets.UTF_8);
            throw new DartApiException("corpCode.xml 응답이 zip이 아니다: " + head);
        }
        return body;
    }

    private <T> T call(String api, Supplier<T> request) {
        try {
            return retry.execute(request::get);
        } catch (RetryException e) {
            Throwable last = e.getCause() != null ? e.getCause() : e;
            throw new DartApiException(api + " 호출 실패 (" + last.getClass().getSimpleName() + "): " + mask(last.getMessage()));
        }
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
