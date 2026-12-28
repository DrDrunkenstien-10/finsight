package com.ajadhav.finsight.dashboard.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

/**
 * The period to summarise.
 *
 * @param from the first date to include
 * @param to the last date to include
 */
public record DashboardPeriod(@NotNull(message = "is required") @DateTimeFormat(iso = ISO.DATE) LocalDate from,
		@NotNull(message = "is required") @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
}
