package com.ajadhav.finsight.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.ajadhav.finsight.IntegrationTest;
import com.ajadhav.finsight.auth.service.SetupCodeService;
import com.ajadhav.finsight.auth.service.SetupCodes;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** Checks the real cookies against a real server, which MockMvc doesn't reproduce. Acts as the UI does. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthCookieTests extends IntegrationTest {

	private static final String LOGIN = """
			{"username": "asha", "password": "correct horse battery", "rememberMe": true}""";

	private final HttpClient http = HttpClient.newHttpClient();

	private final Map<String, String> cookies = new TreeMap<>();

	/** Whether to act as a reverse proxy that received the request over HTTPS. */
	private boolean https;

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private SetupCodeService setupCodeService;

	@BeforeEach
	void setUp() throws Exception {
		jdbc.update("DELETE FROM app_user");
		assertThat(send("GET", "/status", null).statusCode()).isEqualTo(200);
		assertThat(send("POST", "/setup", """
				{"setupCode": "%s", "username": "asha", "password": "correct horse battery"}"""
			.formatted(SetupCodes.issue(setupCodeService))).statusCode()).isEqualTo(201);
	}

	@Test
	void allCookiesAreSameSiteStrict() throws Exception {
		HttpResponse<String> response = send("POST", "/login", LOGIN);
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().allValues("Set-Cookie")).allSatisfy(
				cookie -> assertThat(cookie).containsIgnoringCase("SameSite=Strict"));
		assertThat(setCookie(response, "JSESSIONID")).containsIgnoringCase("HttpOnly");
		assertThat(setCookie(response, "remember-me")).containsIgnoringCase("HttpOnly");
		assertThat(setCookie(response, "XSRF-TOKEN")).doesNotContainIgnoringCase("HttpOnly");
	}

	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void cookiesAreSecureOnlyOverHttps(boolean overHttps) throws Exception {
		https = overHttps;
		cookies.clear();
		send("GET", "/status", null);
		HttpResponse<String> login = send("POST", "/login", LOGIN);
		HttpResponse<String> logout = send("POST", "/logout", null);

		for (String name : List.of("JSESSIONID", "remember-me", "XSRF-TOKEN")) {
			assertThat(isSecure(setCookie(login, name))).as(name).isEqualTo(overHttps);
		}
		assertThat(logout.headers().allValues("Set-Cookie")).isNotEmpty()
			.allSatisfy(cookie -> assertThat(isSecure(cookie)).isEqualTo(overHttps));
	}

	@Test
	void signingInChangesTheIdOfAnExistingSession() throws Exception {
		String before = cookies.get("JSESSIONID");
		assertThat(before).isNotBlank();
		send("POST", "/login", LOGIN);
		String after = cookies.get("JSESSIONID");
		assertThat(after).isNotBlank().isNotEqualTo(before);

		cookies.put("JSESSIONID", before);
		cookies.remove("remember-me");
		assertThat(send("GET", "/status", null).body()).contains("\"username\":null");
	}

	@Test
	void signingInReplacesTheCsrfTokenWithAUsableOne() throws Exception {
		String before = cookies.get("XSRF-TOKEN");
		send("POST", "/login", LOGIN);
		assertThat(cookies.get("XSRF-TOKEN")).isNotBlank().isNotEqualTo(before);
		// 400 means that the request got past the CSRF and session checks.
		assertThat(send("PUT", "/password", "{}").statusCode()).isEqualTo(400);
	}

	@Test
	void rememberMeCanSignInOnAWrite() throws Exception {
		send("POST", "/login", LOGIN);
		cookies.remove("JSESSIONID");
		assertThat(send("PUT", "/password", "{}").statusCode()).isEqualTo(400);
		assertThat(cookies).containsKey("JSESSIONID");
		assertThat(send("PUT", "/password", "{}").statusCode()).isEqualTo(400);
	}

	@Test
	void signingOutRemovesTheCookiesAndAllowsSigningInAgain() throws Exception {
		send("POST", "/login", LOGIN);
		assertThat(send("POST", "/logout", null).statusCode()).isEqualTo(204);
		assertThat(cookies).doesNotContainKeys("remember-me", "XSRF-TOKEN");
		assertThat(send("GET", "/status", null).body()).contains("\"username\":null");
		assertThat(send("POST", "/login", LOGIN).statusCode()).isEqualTo(200);
	}

	private HttpResponse<String> send(String method, String path, String body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth" + path))
			.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
			.header("Content-Type", "application/json");
		if (https) {
			request.header("X-Forwarded-Proto", "https");
		}
		if (!cookies.isEmpty()) {
			request.header("Cookie",
					cookies.entrySet().stream().map(c -> c.getKey() + "=" + c.getValue()).collect(Collectors.joining("; ")));
		}
		if (!method.equals("GET") && cookies.containsKey("XSRF-TOKEN")) {
			request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
		}
		HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
		for (String cookie : response.headers().allValues("Set-Cookie")) {
			String[] pair = cookie.split(";", 2)[0].split("=", 2);
			if (pair[1].isEmpty() || cookie.contains("Max-Age=0")) {
				cookies.remove(pair[0]);
			}
			else {
				cookies.put(pair[0], pair[1]);
			}
		}
		return response;
	}

	private static boolean isSecure(String cookie) {
		return cookie.toLowerCase(Locale.ROOT).contains("; secure");
	}

	/** The last one wins, as in a browser. */
	private static String setCookie(HttpResponse<String> response, String name) {
		return response.headers()
			.allValues("Set-Cookie")
			.stream()
			.filter(cookie -> cookie.startsWith(name + "="))
			.reduce((first, second) -> second)
			.orElseThrow();
	}

}
