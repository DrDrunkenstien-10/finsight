package com.ajadhav.finsight.gpay.controller;

import com.ajadhav.finsight.gpay.dto.GpayImportRequest;
import com.ajadhav.finsight.gpay.dto.GpayImportResult;
import com.ajadhav.finsight.gpay.dto.GpayPreview;
import com.ajadhav.finsight.gpay.service.GpayImportService;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Imports monthly Google Pay statements. */
@RestController
@RequestMapping("/api/v1/imports/gpay")
public class GpayImportController {

	private final GpayImportService imports;

	public GpayImportController(GpayImportService imports) {
		this.imports = imports;
	}

	/** Reads a PDF statement for review. Neither the file nor its contents are saved. */
	@PostMapping(path = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public GpayPreview preview(@RequestPart MultipartFile file) throws IOException {
		return imports.preview(file.getBytes());
	}

	/** Adds the rows that the user confirmed: all of them, or none if one can't be saved. */
	@PostMapping
	public GpayImportResult importStatement(@Valid @RequestBody GpayImportRequest body) {
		return imports.importStatement(body);
	}

}
