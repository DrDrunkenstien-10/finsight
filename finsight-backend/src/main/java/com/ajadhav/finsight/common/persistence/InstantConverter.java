package com.ajadhav.finsight.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Stores {@link Instant} as ISO-8601 UTC text with exactly three fraction
 * digits, for example
 * {@code 2026-12-26T10:15:30.000Z}. This is the format of the schema's SQL
 * defaults, so text order
 * is also time order. Without it, {@code sqlite-jdbc} would write epoch
 * milliseconds.
 */
@Converter(autoApply = true)
public class InstantConverter implements AttributeConverter<Instant, String> {

	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'")
			.withZone(ZoneOffset.UTC);

	@Override
	public String convertToDatabaseColumn(Instant instant) {
		return instant == null ? null : FORMAT.format(instant);
	}

	@Override
	public Instant convertToEntityAttribute(String text) {
		return text == null ? null : Instant.parse(text);
	}
}
