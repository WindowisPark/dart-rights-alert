package io.github.windowispark.rightsalert.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 시작할 때 설정이 제대로 들어왔는지만 확인한다. 키 값 자체는 절대 로그에 남기지 않는다.
 */
@Component
class StartupCheck implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupCheck.class);

    private final DartProperties dart;

    StartupCheck(DartProperties dart) {
        this.dart = dart;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (dart.hasApiKey()) {
            log.info("DART_API_KEY 로드됨 (길이 {}자)", dart.apiKey().length());
        } else {
            log.warn("DART_API_KEY가 비어 있다. 프로젝트 루트의 .env를 확인할 것");
        }
    }
}
