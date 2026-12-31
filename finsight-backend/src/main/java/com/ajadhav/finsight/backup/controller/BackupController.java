package com.ajadhav.finsight.backup.controller;

import com.ajadhav.finsight.backup.dto.Backup;
import com.ajadhav.finsight.backup.service.BackupService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Downloads and restores backups. */
@RestController
@RequestMapping("/api/v1/backup")
public class BackupController {

	private final BackupService backups;

	private final ZoneId zone;

	public BackupController(BackupService backups, @Value("${finsight.time-zone}") ZoneId zone) {
		this.backups = backups;
		this.zone = zone;
	}

	/** All the user's data as a JSON file. */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Backup> download() {
		Backup backup = backups.create();
		String name = "finsight-backup-%s.json".formatted(LocalDate.ofInstant(backup.createdAt(), zone));
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
			.body(backup);
	}

	/** Replaces all data with the backup in the body. The login stays the same. */
	@PostMapping(path = "/restore", consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@io.swagger.v3.oas.annotations.parameters.RequestBody(
			content = @Content(schema = @Schema(implementation = Backup.class)))
	public void restore(@RequestBody byte[] file) {
		backups.restore(file);
	}

}
