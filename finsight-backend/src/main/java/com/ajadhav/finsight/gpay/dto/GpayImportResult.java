package com.ajadhav.finsight.gpay.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** How many transactions were added. */
public record GpayImportResult(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int imported) {
}
