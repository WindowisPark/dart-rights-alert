package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.dart.DartClient;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * from~to의 정정공시마다 원문을 받아 최초제출일을 읽고, 끝나면 정정공시를 원본 공시에 잇는다.
 * 접수번호 순으로 BATCH_SIZE건씩 커밋하고 마지막 접수번호를 저장해서, 실패하면 거기부터 다시 한다.
 */
@Configuration
class DisclosureOriginStepConfig {

    private static final Logger log = LoggerFactory.getLogger(DisclosureOriginStepConfig.class);

    private static final int BATCH_SIZE = 20;
    private static final String CURSOR = "lastRceptNo";

    @Bean
    Step disclosureOriginStep(JobRepository jobRepository, PlatformTransactionManager tx,
                              DartClient dart, DisclosureRepository disclosures) {
        return new StepBuilder("disclosureOriginStep", jobRepository)
                .tasklet((contribution, context) -> {
                    StepExecution step = context.getStepContext().getStepExecution();
                    JobParameters params = step.getJobParameters();
                    LocalDate from = LocalDate.parse(params.getString("from"));
                    LocalDate to = LocalDate.parse(params.getString("to", from.toString()));
                    ExecutionContext saved = step.getExecutionContext();
                    String cursor = saved.getString(CURSOR, "");

                    List<DisclosureRepository.Candidate> batch =
                            disclosures.originCandidates(from, to, cursor, BATCH_SIZE);
                    if (batch.isEmpty()) {
                        int linked = disclosures.resolveOrigins();
                        log.info("정정공시 {}건을 원본 공시에 이었다", linked);
                        return RepeatStatus.FINISHED;
                    }

                    int found = 0;
                    int missing = 0;
                    for (DisclosureRepository.Candidate c : batch) {
                        if (!ReportName.needsOriginLookup(c.reportNm())) {
                            continue;
                        }
                        Optional<LocalDate> submitDate = dart.document(c.rceptNo())
                                .flatMap(zip -> OriginDateParser.parse(zip, c.rceptNo()));
                        if (submitDate.isPresent()) {
                            disclosures.saveOriginSubmitDate(c.rceptNo(), submitDate.get());
                            found++;
                        } else {
                            missing++;
                            log.warn("{} {} 최초제출일을 찾지 못했다", c.rceptNo(), c.reportNm());
                        }
                    }
                    contribution.incrementWriteCount(found);
                    log.info("최초제출일 {}건 찾음, {}건 못 찾음 (~{})", found, missing, batch.getLast().rceptNo());

                    saved.putString(CURSOR, batch.getLast().rceptNo());
                    return RepeatStatus.CONTINUABLE;
                }, tx)
                .build();
    }
}
