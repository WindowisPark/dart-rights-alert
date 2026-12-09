package io.github.windowispark.rightsalert.corp;

import java.time.LocalDate;

/** corpCode.xml의 회사 한 줄. 비상장이면 stockCode가 null이다. */
public record Corp(String corpCode, String corpName, String stockCode, LocalDate modifyDate) {
}
