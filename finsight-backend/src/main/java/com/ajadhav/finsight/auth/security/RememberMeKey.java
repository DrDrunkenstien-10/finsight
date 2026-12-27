package com.ajadhav.finsight.auth.security;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Set;

/**
 * The secret that signs remember-me cookies. It is created on first start and kept in a file beside the database, so
 * cookies survive restarts, but a leaked copy of the database alone can't be used to forge one.
 */
final class RememberMeKey {

	private RememberMeKey() {
	}

	static String loadOrCreate(Path file) throws IOException {
		if (Files.exists(file)) {
			return Files.readString(file);
		}
		byte[] secret = new byte[32];
		new SecureRandom().nextBytes(secret);
		String key = HexFormat.of().formatHex(secret);
		try (SeekableByteChannel channel = Files.newByteChannel(file,
				Set.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE),
				PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))) {
			channel.write(ByteBuffer.wrap(key.getBytes(StandardCharsets.UTF_8)));
		}
		return key;
	}

}
