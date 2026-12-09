package io.github.windowispark.rightsalert.disclosure;

import io.github.windowispark.rightsalert.dart.DartClient;
import io.github.windowispark.rightsalert.dart.RawResponse;
import java.time.LocalDate;
import java.util.Comparator;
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
 * from~to 공시가 속한 이벤트마다 유상증자결정(piicDecsn)·증권신고서(estkRs) API를 불러 원본을 저장한다.
 * 조회 기간을 정하는 규칙은 DetailRequest에 있다.
 */
@Configuration
class DisclosureDetailStepConfig {

    private static final Logger log = LoggerFactory.getLogger(DisclosureDetailStepConfig.class);

    private static final int BATCH_SIZE = 20;
    private static final String NEXT_INDEX = "nextIndex";
    private static final Comparator<DetailRequest> ORDER = Comparator
            .comparing(DetailRequest::api)
            .thenComparing(DetailRequest::corpCode)
            .thenComparing(DetailRequest::bgn)
            .thenComparing(DetailRequest::end);

    @Bean
    Step disclosureDetailStep(JobRepository jobRepository, PlatformTransactionManager tx,
                              DartClient dart, ApiResponseRepository responses, JsonMapper json) {
        return new StepBuilder("disclosureDetailStep", jobRepository)
                .tasklet((contribution, context) -> {
                    StepExecution step = context.getStepContext().getStepExecution();
                    JobParameters params = step.getJobParameters();
                    LocalDate from = LocalDate.parse(params.getString("from"));
                    LocalDate to = LocalDate.parse(params.getString("to", from.toString()));

                    // 재시작할 때 같은 순서가 되도록 정렬한다
                    List<DetailRequest> requests = responses.events(from, to).stream()
                            .map(row -> DetailRequest.of(row, from, to))
                            .distinct()
                            .sorted(ORDER)
                            .toList();
                    ExecutionContext saved = step.getExecutionContext();
                    int start = saved.containsKey(NEXT_INDEX) ? saved.getInt(NEXT_INDEX) : 0;
                    int end = Math.min(start + BATCH_SIZE, requests.size());

                    int changed = 0;
                    for (DetailRequest r : requests.subList(start, end)) {
                        RawResponse response = dart.detail(r.api(), r.corpCode(), r.bgn(), r.end());
                        Map<String, String> request = new LinkedHashMap<>();
                        request.put("corp_code", r.corpCode());
                        request.put("bgn_de", r.bgn().toString());
                        request.put("end_de", r.end().toString());
                        if (responses.saveIfChanged(r, json.writeValueAsString(request), response)) {
                            changed++;
                        }
                    }
                    contribution.incrementWriteCount(changed);
                    log.info("상세 API {}~{} / {}건 호출, 새 응답 {}건", start + 1, end, requests.size(), changed);

                    saved.putInt(NEXT_INDEX, end);
                    return end < requests.size() ? RepeatStatus.CONTINUABLE : RepeatStatus.FINISHED;
                }, tx)
                .build();
    }
}
