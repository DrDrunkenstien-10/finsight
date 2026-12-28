package com.ajadhav.finsight.gpay.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ajadhav.finsight.gpay.exception.InvalidStatementException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StatementReaderTests {

	private final StatementReader reader = new StatementReader();

	@Test
	void readsTheLinesOfEachPage() throws IOException {
		List<String> pages = reader.readPages(pdf(null, List.of("One", "Two"), List.of("Three")));
		assertThat(pages).hasSize(2);
		assertThat(pages.get(0).lines()).containsExactly("One", "Two");
		assertThat(pages.get(1).lines()).containsExactly("Three");
	}

	@Test
	void refusesFilesItCannotRead() throws IOException {
		assertRefused(pdf("secret", List.of("One")), "password-protected");
		assertRefused(pdf(null, List.of()), "no readable text");
		assertRefused("not a pdf".getBytes(), "can't be read");
		assertRefused(new byte[0], "can't be read");
	}

	/** PERF-6: 500 rows of six lines, 10 rows on a page. */
	@Test
	void readsALargeStatementQuickly() throws IOException {
		List<String> page = Collections.nCopies(60, "UPI reference number: 100000000001");
		@SuppressWarnings("unchecked")
		byte[] pdf = pdf(null, Collections.nCopies(50, page).toArray(List[]::new));
		List<String> pages = Assertions.assertTimeout(Duration.ofSeconds(5), () -> reader.readPages(pdf));
		assertThat(pages).hasSize(50);
	}

	private void assertRefused(byte[] file, String message) {
		assertThatThrownBy(() -> reader.readPages(file)).isInstanceOf(InvalidStatementException.class)
			.hasMessageContaining(message)
			.hasNoCause();
	}

	@SafeVarargs
	private static byte[] pdf(String password, List<String>... pages) throws IOException {
		try (PDDocument document = new PDDocument()) {
			for (List<String> lines : pages) {
				PDPage page = new PDPage();
				document.addPage(page);
				try (PDPageContentStream content = new PDPageContentStream(document, page)) {
					content.beginText();
					content.setFont(new PDType1Font(FontName.HELVETICA), 9);
					content.setLeading(12);
					content.newLineAtOffset(50, 750);
					for (String line : lines) {
						content.showText(line);
						content.newLine();
					}
					content.endText();
				}
			}
			if (password != null) {
				document.protect(new StandardProtectionPolicy(password, password, new AccessPermission()));
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			document.save(out);
			return out.toByteArray();
		}
	}

}
