package io.github.windowispark.rightsalert.corp;

import io.github.windowispark.rightsalert.batch.BatchRunListener;
import io.github.windowispark.rightsalert.dart.DartClient;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 고유번호 전체를 받아 corp 테이블에 upsert한다. 파라미터가 없어서 실행마다 run.id를 올린다.
 */
@Configuration
class CorpCodeJobConfig {

    private static final Logger log = LoggerFactory.getLogger(CorpCodeJobConfig.class);

    @Bean
    Job corpCodeJob(JobRepository jobRepository, Step corpCodeStep, BatchRunListener batchRunListener) {
        return new JobBuilder("corpCodeJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .listener(batchRunListener)
                .start(corpCodeStep)
                .build();
    }

    @Bean
    Step corpCodeStep(JobRepository jobRepository, PlatformTransactionManager tx,
                      DartClient dart, CorpRepository corps) {
        return new StepBuilder("corpCodeStep", jobRepository)
                .tasklet((contribution, context) -> {
                    List<Corp> list = CorpCodeParser.parse(dart.corpCodeZip());
                    int written = corps.upsertAll(list);
                    contribution.incrementWriteCount(written);
                    log.info("고유번호 {}건 적재 (종목코드 있는 회사 {}건)",
                            written, list.stream().filter(c -> c.stockCode() != null).count());
                    return RepeatStatus.FINISHED;
                }, tx)
                .build();
    }
}
