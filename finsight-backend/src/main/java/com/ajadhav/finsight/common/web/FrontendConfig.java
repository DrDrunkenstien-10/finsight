package com.ajadhav.finsight.common.web;

import java.io.IOException;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the built React app from {@code static/} on the classpath. Paths that
 * match no file get {@code index.html}, so that client-side routes work when
 * opened directly.
 */
@Configuration
class FrontendConfig implements WebMvcConfigurer {

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler("/**")
				.addResourceLocations("classpath:/static/")
				.resourceChain(false)
				.addResolver(new IndexFallbackResolver());
	}

	private static final class IndexFallbackResolver extends PathResourceResolver {

		@Override
		protected Resource getResource(String path, Resource location) throws IOException {
			// An unknown API path stays a 404, not a page.
			if (path.equals("api") || path.startsWith("api/")) {
				return null;
			}
			Resource file = super.getResource(path, location);
			return file != null ? file : super.getResource("index.html", location);
		}

	}
}
