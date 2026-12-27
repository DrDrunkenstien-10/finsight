package com.ajadhav.finsight;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Profiles;

@SpringBootApplication
public class FinsightBackendApplication {

	public static void main(String[] args) {
		ConfigurableApplicationContext context = SpringApplication.run(FinsightBackendApplication.class, args);
		if (context.getEnvironment().acceptsProfiles(Profiles.of("reset-password"))) {
			System.exit(SpringApplication.exit(context));
		}
	}

}
