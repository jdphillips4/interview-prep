package com.interviewprep.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Rejects huge requests before reading them, so they can't fill the server's memory. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestSizeFilter extends OncePerRequestFilter {

	/** Room for 20,000 characters, even if each takes several bytes. */
	static final long MAX_BYTES = 256 * 1024;

	private final ApiErrorWriter errors;

	RequestSizeFilter(ApiErrorWriter errors) {
		this.errors = errors;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		// A chunked request doesn't say how big it is. Browsers don't send them for our forms.
		boolean unknownSize = request.getHeader(HttpHeaders.TRANSFER_ENCODING) != null;
		if (unknownSize || request.getContentLengthLong() > MAX_BYTES) {
			errors.write(response, HttpStatus.CONTENT_TOO_LARGE,
					ApiError.of("too_large", "That's too much text to send at once."));
			return;
		}
		chain.doFilter(request, response);
	}

}
