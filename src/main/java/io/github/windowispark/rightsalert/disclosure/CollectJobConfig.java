package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.batch.BatchRunListener;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.DefaultJobParametersValidator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 하루치(또는 기간) 수집: 공시 목록 → 정정공시를 원본에 잇기 → 상세 API 원본.
 * 파라미터: from (필수), to (선택), run (선택, 끝난 기간을 다시 돌릴 때 구분용)
 */
@Configuration
class CollectJobConfig {

    @Bean
    Job collectJob(JobRepository jobRepository, Step disclosureListStep, Step disclosureOriginStep,
                   Step disclosureDetailStep, BatchRunListener batchRunListener) {
        return new JobBuilder("collectJob", jobRepository)
                .validator(new DefaultJobParametersValidator(new String[] {"from"}, new String[] {"to", "run"}))
                .listener(batchRunListener)
                .start(disclosureListStep)
                .next(disclosureOriginStep)
                .next(disclosureDetailStep)
                .build();
    }
}
