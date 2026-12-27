package com.ajadhav.finsight.auth.service;

import com.ajadhav.finsight.auth.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.rememberme.AbstractRememberMeServices;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

/** Starts sessions. Does what Spring Security's form login would do, for the JSON endpoints. */
@Service
public class SessionService {

	private final ChangeSessionIdAuthenticationStrategy sessionFixationProtection = new ChangeSessionIdAuthenticationStrategy();

	private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

	private final CsrfAuthenticationStrategy csrfRotation;

	private final TokenBasedRememberMeServices rememberMe;

	public SessionService(CookieCsrfTokenRepository csrfTokens, TokenBasedRememberMeServices rememberMe) {
		this.rememberMe = rememberMe;
		this.csrfRotation = new CsrfAuthenticationStrategy(csrfTokens);
		CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler();
		// Writes the new cookie at once. By default it waits until the token is read, which never happens here,
		// and the client's next write would fail.
		handler.setCsrfRequestAttributeName(null);
		this.csrfRotation.setRequestHandler(handler);
	}

	/** Signs the user in with a new session ID and CSRF token, and a remember-me cookie if asked for. */
	public void start(AppUserPrincipal principal, boolean remember, HttpServletRequest request,
			HttpServletResponse response) {
		Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null,
				principal.getAuthorities());
		sessionFixationProtection.onAuthentication(authentication, request, response);
		csrfRotation.onAuthentication(authentication, request, response);
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		contexts.saveContext(context, request, response);
		if (remember) {
			rememberMe.loginSuccess(request, response, authentication);
		}
	}

	/** Keeps the user signed in after a password change, which invalidates the old session and cookie. */
	public void renew(AppUserPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
		boolean remembered = WebUtils.getCookie(request,
				AbstractRememberMeServices.SPRING_SECURITY_REMEMBER_ME_COOKIE_KEY) != null;
		start(principal, remembered, request, response);
	}

}
