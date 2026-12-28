package com.ajadhav.finsight.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.LocalDate;

/**
 * Stores {@link LocalDate} as ISO text, for example {@code 2026-12-26}. Without it, {@code sqlite-jdbc} would write
 * epoch milliseconds, which the schema's {@code CHECK} constraints reject.
 */
@Converter(autoApply = true)
public class LocalDateConverter implements AttributeConverter<LocalDate, String> {

	@Override
	public String convertToDatabaseColumn(LocalDate date) {
		return date == null ? null : date.toString();
	}

	@Override
	public LocalDate convertToEntityAttribute(String text) {
		return text == null ? null : LocalDate.parse(text);
	}

}
