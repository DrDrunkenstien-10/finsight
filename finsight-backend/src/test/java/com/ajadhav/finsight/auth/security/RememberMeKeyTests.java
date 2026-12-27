package com.ajadhav.finsight.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RememberMeKeyTests {

	@Test
	void isCreatedOnceAndReadableOnlyByTheOwner(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("remember-me.key");
		String key = RememberMeKey.loadOrCreate(file);
		assertThat(key).hasSize(64);
		assertThat(RememberMeKey.loadOrCreate(file)).isEqualTo(key);
		assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(file))).isEqualTo("rw-------");
		assertThat(RememberMeKey.loadOrCreate(dir.resolve("other.key"))).isNotEqualTo(key);
	}

}
