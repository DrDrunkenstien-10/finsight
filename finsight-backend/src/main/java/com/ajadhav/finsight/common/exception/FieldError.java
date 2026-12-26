package com.ajadhav.finsight.common.exception;

/**
 * One entry of the {@code errors} member of a validation Problem Details
 * response.
 */
public record FieldError(String field, String message) {
}
