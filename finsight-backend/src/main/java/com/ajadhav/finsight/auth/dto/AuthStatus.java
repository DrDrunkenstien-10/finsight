package com.ajadhav.finsight.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What the UI needs to choose between the setup screen, the sign-in screen and the app.
 *
 * @param username the signed-in user, or null when signed out
 */
public record AuthStatus(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean setupRequired,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "string", "null" }) String username) {
}
