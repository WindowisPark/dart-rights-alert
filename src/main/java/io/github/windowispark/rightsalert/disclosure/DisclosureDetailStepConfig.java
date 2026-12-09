package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.dart.DartClient;
import io.github.windowispark.rightsalert.dart.RawResponse;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * from~to에 대상 공시가 있는 회사마다 유상증자결정(piicDecsn)·증권신고서(estkRs) API를 불러 원본을 저장한다.
 * 이 API들은 최초 공시 접수일로 걸러서, 정정공시만 보고 그 날짜로 부르면 아무것도 안 나온다.
 * 그래서 조회 기간을 from 3년 전부터 잡는다. 1년으로는 모자랐다: 금양(2024-10-31 최초)은 2026-09에도 정정이 나왔다.
 * 그래도 못 찾으면 status_code 013으로 저장되니 그걸로 찾는다.
 */
@Configuration
class DisclosureDetailStepConfig {

    private static final Logger log = LoggerFactory.getLogger(DisclosureDetailStepConfig.class);

    private static final int LOOKBACK_YEARS = 3;
    private static final int BATCH_SIZE = 20;
    private static final String NEXT_INDEX = "nextIndex";

    @Bean
    Step disclosureDetailStep(JobRepository jobRepository, PlatformTransactionManager tx,
                              DartClient dart, ApiResponseRepository responses, JsonMapper json) {
        return new StepBuilder("disclosureDetailStep", jobRepository)
                .tasklet((contribution, context) -> {
                    StepExecution step = context.getStepContext().getStepExecution();
                    JobParameters params = step.getJobParameters();
                    LocalDate from = LocalDate.parse(params.getString("from"));
                    LocalDate to = LocalDate.parse(params.getString("to", from.toString()));
                    LocalDate bgn = from.minusYears(LOOKBACK_YEARS);

                    List<ApiResponseRepository.Target> targets = responses.targets(from, to);
                    ExecutionContext saved = step.getExecutionContext();
                    int start = saved.containsKey(NEXT_INDEX) ? saved.getInt(NEXT_INDEX) : 0;
                    int end = Math.min(start + BATCH_SIZE, targets.size());

                    int changed = 0;
                    for (ApiResponseRepository.Target t : targets.subList(start, end)) {
                        RawResponse response = dart.detail(t.api(), t.corpCode(), bgn, to);
                        Map<String, String> request = new LinkedHashMap<>();
                        request.put("corp_code", t.corpCode());
                        request.put("bgn_de", bgn.toString());
                        request.put("end_de", to.toString());
                        if (responses.saveIfChanged(t, json.writeValueAsString(request), response)) {
                            changed++;
                        }
                    }
                    contribution.incrementWriteCount(changed);
                    log.info("상세 API {}~{} / {}건 호출, 새 응답 {}건", start + 1, end, targets.size(), changed);

                    saved.putInt(NEXT_INDEX, end);
                    return end < targets.size() ? RepeatStatus.CONTINUABLE : RepeatStatus.FINISHED;
                }, tx)
                .build();
    }
}
