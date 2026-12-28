package com.interviewprep.auth;

import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiErrorWriter;
import com.interviewprep.user.UserRepository;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

@Configuration
class SecurityConfig {

	/** The checks every request passes through before it reaches a controller. */
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contexts,
			ApiErrorWriter errors, UserRepository users, LoginSessions loginSessions) throws Exception {
		return http
			.authorizeHttpRequests((requests) -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/health")
				.permitAll()
				// Private by default: a new endpoint needs login unless it's listed above.
				.requestMatchers("/api/**")
				.authenticated()
				// The React app itself, which holds no private data.
				.requestMatchers(HttpMethod.GET, "/**")
				.permitAll()
				.anyRequest()
				.authenticated())
			// Puts a token in a cookie that our React app reads and sends back in a header.
			.csrf(CsrfConfigurer::spa)
			// Browsers may only load code and data from our own site, and nobody may put it in a frame.
			.headers((headers) -> headers.contentSecurityPolicy((policy) -> policy
				.policyDirectives("default-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; "
						+ "frame-ancestors 'none'")))
			.securityContext((context) -> context.securityContextRepository(contexts))
			.logout((logout) -> logout.logoutUrl("/api/auth/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			.exceptionHandling((handling) -> handling
				.authenticationEntryPoint((request, response, ex) -> errors.write(response, HttpStatus.UNAUTHORIZED,
						ApiError.of("not_authenticated", "Please log in.")))
				.accessDeniedHandler((request, response, ex) -> errors.write(response, HttpStatus.FORBIDDEN,
						ApiError.of("forbidden", "That request was blocked. Refresh the page and try again."))))
			// Otherwise Spring creates a session for every logged-out visitor.
			.requestCache(AbstractHttpConfigurer::disable)
			.addFilterBefore(new DeletedAccountFilter(users, loginSessions), AuthorizationFilter.class)
			// We have our own JSON login, so turn off Spring's built-in ones.
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.build();
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	/** Hashes with bcrypt, and stores the algorithm name with the hash so we could change it later. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	UserDetailsService userDetailsService(UserRepository users) {
		return (email) -> users.findByEmail(email)
			.map(CurrentUser::new)
			.orElseThrow(() -> new UsernameNotFoundException("No such user"));
	}

	/**
	 * Checks an email and password. For an unknown email it still does the hashing work, so response
	 * times don't reveal which emails have accounts.
	 */
	@Bean
	AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}

	/** Injected instead of calling Instant.now(), so tests can control the time. */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
