package io.github.windowispark.rightsalert.dart;

/** 파싱하지 않은 응답 본문과 DART 상태 코드 (000 정상, 013 데이터 없음) */
public record RawResponse(String status, String body) {
}
