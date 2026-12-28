package com.ajadhav.finsight.gpay.service;

import com.ajadhav.finsight.gpay.exception.InvalidStatementException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Extracts the text of a PDF, entirely in memory (GPAY-12). */
@Component
public class StatementReader {

	/** The text of each page. The exceptions leave out their cause, which could quote the file. */
	public List<String> readPages(byte[] pdf) {
		List<String> pages = new ArrayList<>();
		try (PDDocument document = Loader.loadPDF(pdf)) {
			PDFTextStripper stripper = new PDFTextStripper();
			for (int page = 1; page <= document.getNumberOfPages(); page++) {
				stripper.setStartPage(page);
				stripper.setEndPage(page);
				pages.add(stripper.getText(document));
			}
		}
		catch (InvalidPasswordException ex) {
			throw new InvalidStatementException("This PDF is password-protected. Upload one without a password.");
		}
		catch (IOException | RuntimeException ex) {
			// PDFBox also throws unchecked exceptions for some damaged files.
			throw new InvalidStatementException("This file can't be read. Upload the PDF statement from Google Pay.");
		}
		if (pages.stream().allMatch(String::isBlank)) {
			throw new InvalidStatementException(
					"This PDF has no readable text. Upload the original statement from Google Pay, not a scan.");
		}
		return pages;
	}

}
