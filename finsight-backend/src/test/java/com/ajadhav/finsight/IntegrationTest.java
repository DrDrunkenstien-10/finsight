package com.ajadhav.finsight;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base for tests that need the whole application. Uses a temporary data folder,
 * never {@code ./data}.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

	@DynamicPropertySource
	static void dataDir(DynamicPropertyRegistry registry) {
		// Evaluated once per application context, so each context gets its own
		// database.
		registry.add("finsight.data-dir", new CachedTempDir()::get);
	}

	private static final class CachedTempDir {

		private String path;

		synchronized String get() {
			if (path == null) {
				try {
					path = Files.createTempDirectory(Path.of("target"), "test-data-").toString();
				} catch (IOException ex) {
					throw new IllegalStateException(ex);
				}
			}
			return path;
		}

	}
}
