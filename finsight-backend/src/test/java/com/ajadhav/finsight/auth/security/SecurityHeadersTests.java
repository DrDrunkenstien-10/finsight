package com.ajadhav.finsight.auth.security;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import com.ajadhav.finsight.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class SecurityHeadersTests extends IntegrationTest {

	@Autowired
	private MockMvc mvc;

	/** A page, an API response and an API error. */
	@ParameterizedTest
	@ValueSource(strings = { "/login", "/api/v1/auth/status", "/api/v1/accounts" })
	void everyResponseHasTheSecurityHeaders(String path) throws Exception {
		mvc.perform(get(path))
				.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
				.andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
				.andExpect(header().string("Content-Security-Policy", not(containsString("script-src"))))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"))
				.andExpect(header().string("Referrer-Policy", "same-origin"));
	}

	@Test
	void hstsIsSentOnlyOverHttps() throws Exception {
		mvc.perform(get("/login").secure(true))
				.andExpect(header().string("Strict-Transport-Security", "max-age=31536000"));
		mvc.perform(get("/login")).andExpect(header().doesNotExist("Strict-Transport-Security"));
	}
}
