package io.github.windowispark.rightsalert.batch;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.stream.Collectors;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Job 실행마다 batch_run에 한 줄 남긴다 (지표: 배치 성공률).
 * Spring Batch 메타 테이블은 재시작용이고, 지표는 이 테이블에서 본다.
 */
@Component
public class BatchRunListener implements JobExecutionListener {

    private static final String RUN_ID_KEY = "batchRunId";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final JdbcTemplate jdbc;

    BatchRunListener(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void beforeJob(JobExecution execution) {
        Long id = jdbc.queryForObject(
                "INSERT INTO batch_run (job_name, target_date) VALUES (?, ?) RETURNING id",
                Long.class, execution.getJobInstance().getJobName(), targetDate(execution.getJobParameters()));
        execution.getExecutionContext().putLong(RUN_ID_KEY, id);
    }

    @Override
    public void afterJob(JobExecution execution) {
        long written = execution.getStepExecutions().stream().mapToLong(StepExecution::getWriteCount).sum();
        String errors = execution.getAllFailureExceptions().stream()
                .map(t -> t.getClass().getSimpleName() + ": " + t.getMessage())
                .collect(Collectors.joining("\n"));
        jdbc.update("""
                UPDATE batch_run SET finished_at = now(), success = ?, processed_count = ?, error_message = ?
                WHERE id = ?
                """,
                execution.getStatus() == BatchStatus.COMPLETED, written,
                errors.isEmpty() ? null : errors,
                execution.getExecutionContext().getLong(RUN_ID_KEY));
    }

    /** 기간을 받는 Job은 끝 날짜(to, 없으면 from), 날짜가 없는 Job은 실행한 날 */
    private static LocalDate targetDate(JobParameters params) {
        String date = params.getString("to", params.getString("from"));
        return date != null ? LocalDate.parse(date) : LocalDate.now(SEOUL);
    }
}
