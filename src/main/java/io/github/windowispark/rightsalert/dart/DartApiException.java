package io.github.windowispark.rightsalert.dart;

/**
 * OpenDART 호출 실패. 원래 예외는 메시지에 인증키가 든 URL을 담을 수 있어서
 * cause로 붙이지 않고, 키를 가린 메시지만 남긴다.
 */
public class DartApiException extends RuntimeException {

    public DartApiException(String message) {
        super(message);
    }
}
