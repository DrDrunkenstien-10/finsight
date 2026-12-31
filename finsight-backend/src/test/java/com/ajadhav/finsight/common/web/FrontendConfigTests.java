package com.ajadhav.finsight.common.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Uses the stand-in for the built app in {@code src/test/resources/static}. */
class FrontendConfigTests extends IntegrationTest {

	private static final String INDEX = "<!doctype html><title>Test index</title>";

	@Autowired
	private MockMvc mvc;

	@Test
	void theRootIsTheApp() throws Exception {
		mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
	}

	@Test
	void anExistingFileIsServed() throws Exception {
		mvc.perform(get("/assets/app.js"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith("text/javascript"))
				.andExpect(content().string("// Test script\n"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/index.html", "/login", "/transactions/42", "/assets", "/nope.js", "/apiary" })
	void otherPathsReturnTheIndexPage(String path) throws Exception {
		mvc.perform(get(path))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
				.andExpect(content().string(INDEX + "\n"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api", "/api/", "/api/v1/nope" })
	void unknownApiPathsAreNotFound(String path) throws Exception {
		mvc.perform(get(path).with(user("asha")))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void unknownApiPathsStillNeedASession() throws Exception {
		mvc.perform(get("/api/v1/nope")).andExpect(status().isUnauthorized());
	}
}
