package com.ajadhav.finsight.auth.security;

import com.ajadhav.finsight.auth.model.AppUser;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The signed-in user. Keeps the password hash so that sessions from before a password change can be detected. */
public record AppUserPrincipal(String username, String passwordHash) implements UserDetails {

	public AppUserPrincipal(AppUser user) {
		this(user.getUsername(), user.getPasswordHash());
	}

	@Override
	public String getUsername() {
		return username;
	}

	@Override
	public String getPassword() {
		return passwordHash;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of();
	}

	/** Leaves out the hash so that it can't reach the logs. */
	@Override
	public String toString() {
		return "AppUserPrincipal[username=" + username + "]";
	}

}
