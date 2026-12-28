package com.interviewprep.web;

import java.io.IOException;
import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the built React app in production. In development, Vite serves it and these files don't
 * exist.
 */
@Configuration
class ReactFilesConfig implements WebMvcConfigurer {

	private static final String FILES = "classpath:/static/";

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		// Vite puts a hash of the content in these names, so a changed file always has a new name.
		registry.addResourceHandler("/assets/**")
			.addResourceLocations(FILES + "assets/")
			.setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
		registry.addResourceHandler("/**")
			.addResourceLocations(FILES)
			// Browsers must check for a new version of the page every time.
			.setCacheControl(CacheControl.noCache())
			.resourceChain(false)
			.addResolver(new PageResolver());
	}

	/** Pages such as /jobs/7 only exist in React, so the server answers them all with index.html. */
	private static final class PageResolver extends PathResourceResolver {

		@Override
		protected Resource getResource(String path, Resource location) throws IOException {
			Resource file = super.getResource(path, location);
			boolean isPage = !path.contains(".") && !path.equals("api") && !path.startsWith("api/");
			return (file == null && isPage) ? super.getResource("index.html", location) : file;
		}

	}

}
