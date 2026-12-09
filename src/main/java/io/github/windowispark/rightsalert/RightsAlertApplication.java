package io.github.windowispark.rightsalert;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RightsAlertApplication {

    public static void main(String[] args) {
        SpringApplication.run(RightsAlertApplication.class, args);
    }
}
