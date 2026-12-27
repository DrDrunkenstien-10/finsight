package com.ajadhav.finsight.auth.service;

/** Gives tests in other packages a valid setup code, which otherwise only the log shows. */
public final class SetupCodes {

	private SetupCodes() {
	}

	public static String issue(SetupCodeService service) {
		return service.issue();
	}

}
