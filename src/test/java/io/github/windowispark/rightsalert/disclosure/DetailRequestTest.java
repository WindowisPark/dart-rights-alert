package io.github.windowispark.rightsalert.disclosure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DetailRequestTest {

    private static final LocalDate FROM = LocalDate.of(2025, 3, 1);
    private static final LocalDate TO = LocalDate.of(2025, 3, 31);

    @Test
    void 원본을_이었으면_원본_접수일_하루만_부른다() {
        // 엑스페릭스: 2025-02-28 장 마감 뒤 제출, 접수일 2025-03-04
        var row = new ApiResponseRepository.EventRow("piicDecsn", "01231786",
                LocalDate.of(2025, 3, 4), LocalDate.of(2025, 2, 28));

        assertThat(DetailRequest.of(row, FROM, TO)).isEqualTo(new DetailRequest("piicDecsn", "01231786",
                LocalDate.of(2025, 3, 4), LocalDate.of(2025, 3, 4)));
    }

    @Test
    void 최초제출일만_알면_그날부터_일주일을_부른다() {
        var row = new ApiResponseRepository.EventRow("piicDecsn", "01231786", null, LocalDate.of(2025, 2, 28));

        assertThat(DetailRequest.of(row, FROM, TO)).isEqualTo(new DetailRequest("piicDecsn", "01231786",
                LocalDate.of(2025, 2, 28), LocalDate.of(2025, 3, 7)));
    }

    @Test
    void 둘_다_모르면_3년_전부터_부른다() {
        var row = new ApiResponseRepository.EventRow("estkRs", "00252269", null, null);

        assertThat(DetailRequest.of(row, FROM, TO)).isEqualTo(new DetailRequest("estkRs", "00252269",
                LocalDate.of(2022, 3, 1), TO));
    }
}
