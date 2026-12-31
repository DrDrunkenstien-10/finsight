package com.ajadhav.finsight.auth.security;

import com.ajadhav.finsight.auth.repository.AppUserRepository;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Session-cookie security for the API. Everything outside {@code /api} is the
 * public app shell. No cookie sets {@code Secure} here: by default each one gets
 * it when the request came over HTTPS.
 */
@Configuration
@ConditionalOnWebApplication
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, CookieCsrfTokenRepository csrfTokens,
			TokenBasedRememberMeServices rememberMe, AppUserRepository users,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
		return http
			.authorizeHttpRequests(requests -> requests
				.requestMatchers("/api/v1/auth/status", "/api/v1/auth/setup", "/api/v1/auth/login")
				.permitAll()
				.requestMatchers("/api/**")
				.authenticated()
				.anyRequest()
				.permitAll())
			// spa() also chooses a repository, so ours must come second.
			.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
			.rememberMe(remember -> remember.rememberMeServices(rememberMe).key(rememberMe.getKey()))
			.addFilterBefore(new CredentialsChangedFilter(users), RememberMeAuthenticationFilter.class)
			.logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			// Let the global exception handler write these responses too.
			.exceptionHandling(handling -> handling
				.authenticationEntryPoint((request, response, ex) -> errors.resolveException(request, response, null, ex))
				.accessDeniedHandler((request, response, ex) -> errors.resolveException(request, response, null, ex)))
			.requestCache(AbstractHttpConfigurer::disable)
			.build();
	}

	/** Readable by the client, which sends the value back in the {@code X-XSRF-TOKEN} header. */
	@Bean
	CookieCsrfTokenRepository csrfTokenRepository() {
		CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
		repository.setCookieCustomizer(cookie -> cookie.sameSite("Strict"));
		return repository;
	}

	@Bean
	TokenBasedRememberMeServices rememberMeServices(@Value("${finsight.data-dir}") Path dataDir,
			AppUserDetailsService users) throws IOException {
		TokenBasedRememberMeServices services = new TokenBasedRememberMeServices(
				RememberMeKey.loadOrCreate(dataDir.resolve("remember-me.key")), users);
		// SessionService calls it only when the user asked to be remembered.
		services.setAlwaysRemember(true);
		services.setTokenValiditySeconds((int) Duration.ofDays(30).toSeconds());
		services.setCookieCustomizer(cookie -> cookie.setAttribute("SameSite", "Strict"));
		return services;
	}

}
