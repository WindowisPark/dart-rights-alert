package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.batch.BatchRunListener;
import io.github.windowispark.rightsalert.dart.DartClient;
import io.github.windowispark.rightsalert.dart.DisclosurePage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.DefaultJobParametersValidator;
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
 * 공시검색(list.json)으로 from~to 기간의 유상증자결정·증권신고서(지분증권)를 모아 disclosure에 upsert한다.
 * 파라미터: from=YYYY-MM-DD (필수), to=YYYY-MM-DD (없으면 from 하루).
 * 하루를 한 트랜잭션으로 처리하고 다음 날짜를 저장해서, 실패하면 그 날부터 다시 시작한다.
 */
@Configuration
class DisclosureListJobConfig {

    private static final Logger log = LoggerFactory.getLogger(DisclosureListJobConfig.class);

    /** B001 주요사항보고서, C001 증권신고서(지분증권) */
    private static final List<String> DETAIL_TYPES = List.of("B001", "C001");
    private static final String NEXT_DATE = "nextDate";

    @Bean
    Job disclosureListJob(JobRepository jobRepository, Step disclosureListStep, BatchRunListener batchRunListener) {
        return new JobBuilder("disclosureListJob", jobRepository)
                .validator(new DefaultJobParametersValidator(new String[] {"from"}, new String[] {"to"}))
                .listener(batchRunListener)
                .start(disclosureListStep)
                .build();
    }

    @Bean
    Step disclosureListStep(JobRepository jobRepository, PlatformTransactionManager tx,
                            DartClient dart, DisclosureRepository disclosures) {
        return new StepBuilder("disclosureListStep", jobRepository)
                .tasklet((contribution, context) -> {
                    StepExecution step = context.getStepContext().getStepExecution();
                    JobParameters params = step.getJobParameters();
                    LocalDate from = LocalDate.parse(params.getString("from"));
                    LocalDate to = LocalDate.parse(params.getString("to", from.toString()));
                    if (to.isBefore(from)) {
                        throw new IllegalArgumentException("to(" + to + ")가 from(" + from + ")보다 앞이다");
                    }

                    ExecutionContext saved = step.getExecutionContext();
                    LocalDate day = saved.containsKey(NEXT_DATE) ? LocalDate.parse(saved.getString(NEXT_DATE)) : from;

                    List<DisclosurePage.Item> targets = fetchTargets(dart, day);
                    contribution.incrementWriteCount(disclosures.upsertAll(targets));
                    log.info("{} 대상 공시 {}건", day, targets.size());

                    saved.putString(NEXT_DATE, day.plusDays(1).toString());
                    return day.isBefore(to) ? RepeatStatus.CONTINUABLE : RepeatStatus.FINISHED;
                }, tx)
                .build();
    }

    private static List<DisclosurePage.Item> fetchTargets(DartClient dart, LocalDate day) {
        List<DisclosurePage.Item> targets = new ArrayList<>();
        for (String type : DETAIL_TYPES) {
            int totalPage = 1;
            for (int page = 1; page <= totalPage; page++) {
                DisclosurePage result = dart.list(day, type, page);
                totalPage = result.totalPage();
                result.list().stream().filter(d -> ReportName.isTarget(d.reportNm())).forEach(targets::add);
            }
        }
        return targets;
    }
}
