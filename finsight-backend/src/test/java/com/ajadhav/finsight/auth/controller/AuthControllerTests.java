package com.ajadhav.finsight.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import com.ajadhav.finsight.auth.service.AttemptLimiter;
import com.ajadhav.finsight.auth.service.AuthService;
import com.ajadhav.finsight.auth.service.SetupCodeService;
import com.ajadhav.finsight.auth.service.SetupCodes;
import jakarta.servlet.http.Cookie;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@ExtendWith(OutputCaptureExtension.class)
class AuthControllerTests extends IntegrationTest {

	private static final String PASSWORD = "correct horse battery";

	private static final String NEW_PASSWORD = "another good password";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private SetupCodeService setupCodeService;

	@Autowired
	private AuthService auth;

	@Autowired
	private AttemptLimiter limiter;

	private String setupCode;

	@BeforeEach
	void reset() {
		jdbc.update("DELETE FROM app_user");
		limiter.clear("127.0.0.1");
		setupCode = SetupCodes.issue(setupCodeService);
	}

	@Test
	void setupCreatesTheUserAndSignsIn() throws Exception {
		mvc.perform(get("/api/v1/auth/status"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.setupRequired").value(true))
			.andExpect(jsonPath("$.username").value(nullValue()));

		MockHttpSession session = session(setUp(setupCode, "asha", PASSWORD).andExpect(status().isCreated())
			.andExpect(jsonPath("$.setupRequired").value(false))
			.andExpect(jsonPath("$.username").value("asha"))
			.andReturn());
		assertSignedInAs("asha", session);

		assertThat(jdbc.queryForObject("SELECT password_hash FROM app_user", String.class)).startsWith("$2a$12$");
		assertThat(jdbc.queryForObject("SELECT created_at FROM app_user", String.class))
			.matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d{3}Z");
	}

	@Test
	void setupAcceptsTheCodeInAnyCaseWithoutDashes() throws Exception {
		setUp(" " + setupCode.replace("-", "").toLowerCase(Locale.ROOT), "asha", PASSWORD)
			.andExpect(status().isCreated());
	}

	@Test
	void setupRefusesAWrongCode() throws Exception {
		setUp("AAAA-AAAA-AAAA", "asha", PASSWORD).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("setupCode"));
		assertThat(auth.isSetupRequired()).isTrue();
	}

	@Test
	void setupWorksOnlyOnce() throws Exception {
		setUp(setupCode, "asha", PASSWORD).andExpect(status().isCreated());
		setUp(setupCode, "ravi", PASSWORD).andExpect(status().isConflict());
	}

	@ParameterizedTest
	@CsvSource({ "ab, correct horse battery, username", "asha, elevenchars, password" })
	void setupValidatesItsInput(String username, String password, String field) throws Exception {
		setUp(setupCode, username, password).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors.length()").value(1))
			.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	@Test
	void logInIgnoresTheCaseOfTheUsername() throws Exception {
		createUser();
		assertSignedInAs("asha", session(logIn("ASHA ", PASSWORD, false).andExpect(status().isOk()).andReturn()));
	}

	@Test
	void logInGivesTheSameAnswerForAWrongUsernameOrPassword() throws Exception {
		createUser();
		for (String[] credentials : new String[][] { { "asha", "wrong password" }, { "ravi", PASSWORD } }) {
			logIn(credentials[0], credentials[1], false).andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Incorrect username or password"));
		}
	}

	@Test
	void signInsAreLoggedWithoutCredentials(CapturedOutput output) throws Exception {
		createUser();
		logIn("asha", "wrong password", false).andExpect(status().isUnauthorized());
		assertThat(output).contains("Failed sign-in from 127.0.0.1").doesNotContain("Signed in from");
		logIn("asha", PASSWORD, false).andExpect(status().isOk());
		assertThat(output).contains("Signed in from 127.0.0.1").doesNotContain("wrong password", PASSWORD, "asha");
	}

	@Test
	void aBrokenDatabaseIsNotReportedAsAFailedSignIn(CapturedOutput output) throws Exception {
		createUser();
		jdbc.execute("ALTER TABLE app_user RENAME TO app_user_hidden");
		try {
			logIn("asha", PASSWORD, false).andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.detail").value("Something went wrong"));
		}
		finally {
			jdbc.execute("ALTER TABLE app_user_hidden RENAME TO app_user");
		}
		assertThat(output).contains("Unexpected error", "no such table").doesNotContain("Failed sign-in");
	}

	@Test
	void logInIsRateLimited() throws Exception {
		createUser();
		for (int i = 0; i < 5; i++) {
			logIn("asha", "wrong password", false).andExpect(status().isUnauthorized());
		}
		logIn("asha", PASSWORD, false).andExpect(status().isTooManyRequests())
			.andExpect(header().exists("Retry-After"))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void otherEndpointsNeedASession() throws Exception {
		mvc.perform(get("/api/v1/nope"))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Sign in to continue"));
		createUser();
		mvc.perform(get("/api/v1/nope").session(signIn())).andExpect(status().isNotFound());
	}

	@Test
	void writesNeedACsrfToken() throws Exception {
		mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isForbidden())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void logOutEndsTheSession() throws Exception {
		createUser();
		MockHttpSession session = signIn();
		mvc.perform(post("/api/v1/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void rememberMeSignsInWithoutASession() throws Exception {
		createUser();
		assertThat(logIn("asha", PASSWORD, false).andReturn().getResponse().getCookie("remember-me")).isNull();
		Cookie cookie = logIn("asha", PASSWORD, true).andReturn().getResponse().getCookie("remember-me");
		assertThat(cookie.getMaxAge()).isEqualTo(30 * 24 * 60 * 60);
		mvc.perform(get("/api/v1/auth/status").cookie(cookie)).andExpect(jsonPath("$.username").value("asha"));
	}

	@Test
	void rememberMeIsOptional() throws Exception {
		createUser();
		MvcResult result = mvc.perform(json(post("/api/v1/auth/login"), """
				{"username": "asha", "password": "%s"}""".formatted(PASSWORD))).andExpect(status().isOk()).andReturn();
		assertThat(result.getResponse().getCookie("remember-me")).isNull();
	}

	@Test
	void passwordChangeSignsOutEveryOtherDevice() throws Exception {
		createUser();
		MockHttpSession otherSession = signIn();
		Cookie oldCookie = logIn("asha", PASSWORD, true).andReturn().getResponse().getCookie("remember-me");
		MockHttpSession session = signIn();

		MvcResult result = changePassword(session, PASSWORD, NEW_PASSWORD, oldCookie).andExpect(status().isNoContent())
			.andReturn();

		assertSignedInAs("asha", session);
		mvc.perform(get("/api/v1/auth/status").cookie(result.getResponse().getCookie("remember-me")))
			.andExpect(jsonPath("$.username").value("asha"));
		assertSignedInAs(null, otherSession);
		assertThat(otherSession.isInvalid()).isTrue();
		mvc.perform(get("/api/v1/auth/status").cookie(oldCookie))
			.andExpect(jsonPath("$.username").value(nullValue()));
		logIn("asha", PASSWORD, false).andExpect(status().isUnauthorized());
		logIn("asha", NEW_PASSWORD, false).andExpect(status().isOk());
	}

	@Test
	void passwordChangeNeedsTheCurrentPassword() throws Exception {
		createUser();
		changePassword(signIn(), "wrong password", NEW_PASSWORD, null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("currentPassword"));
		mvc.perform(json(put("/api/v1/auth/password"), "{}")).andExpect(status().isUnauthorized());
	}

	@Test
	void resetByTheAdministratorEndsSessions() throws Exception {
		createUser();
		MockHttpSession session = signIn();
		assertThat(auth.resetPassword(NEW_PASSWORD)).hasValue("asha");
		assertSignedInAs(null, session);
		logIn("asha", NEW_PASSWORD, false).andExpect(status().isOk());
	}

	private void createUser() throws Exception {
		setUp(setupCode, "asha", PASSWORD).andExpect(status().isCreated());
	}

	private MockHttpSession signIn() throws Exception {
		return session(logIn("asha", PASSWORD, false).andExpect(status().isOk()).andReturn());
	}

	private ResultActions setUp(String code, String username, String password) throws Exception {
		return mvc.perform(json(post("/api/v1/auth/setup"), """
				{"setupCode": "%s", "username": "%s", "password": "%s"}""".formatted(code, username, password)));
	}

	private ResultActions logIn(String username, String password, boolean rememberMe) throws Exception {
		return mvc.perform(json(post("/api/v1/auth/login"), loginBody(username, password, rememberMe)));
	}

	private static String loginBody(String username, String password, boolean rememberMe) {
		return """
				{"username": "%s", "password": "%s", "rememberMe": %s}""".formatted(username, password, rememberMe);
	}

	private ResultActions changePassword(MockHttpSession session, String current, String replacement, Cookie cookie)
			throws Exception {
		MockHttpServletRequestBuilder request = json(put("/api/v1/auth/password"), """
				{"currentPassword": "%s", "newPassword": "%s"}""".formatted(current, replacement)).session(session);
		return mvc.perform(cookie == null ? request : request.cookie(cookie));
	}

	private void assertSignedInAs(String username, MockHttpSession session) throws Exception {
		mvc.perform(get("/api/v1/auth/status").session(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.username").value(username));
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body).with(csrf());
	}

	private static MockHttpSession session(MvcResult result) {
		return (MockHttpSession) result.getRequest().getSession(false);
	}

}
