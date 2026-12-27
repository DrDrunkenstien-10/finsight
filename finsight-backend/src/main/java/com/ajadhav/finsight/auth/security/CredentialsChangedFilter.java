package com.ajadhav.finsight.auth.security;

import com.ajadhav.finsight.auth.model.AppUser;
import com.ajadhav.finsight.auth.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ends sessions that were started before the password last changed. Comparing with the database, rather than
 * keeping a list of sessions, also covers a reset made by the separate reset-password process.
 */
class CredentialsChangedFilter extends OncePerRequestFilter {

	private final AppUserRepository users;

	CredentialsChangedFilter(AppUserRepository users) {
		this.users = users;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AppUserPrincipal principal
				&& !isCurrent(principal)) {
			SecurityContextHolder.clearContext();
			HttpSession session = request.getSession(false);
			if (session != null) {
				session.invalidate();
			}
		}
		chain.doFilter(request, response);
	}

	private boolean isCurrent(AppUserPrincipal principal) {
		return users.findByUsername(principal.username())
			.map(AppUser::getPasswordHash)
			.filter(principal.passwordHash()::equals)
			.isPresent();
	}

}
