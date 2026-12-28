package com.interviewprep.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tells the host that the app is up. It doesn't check the database: the host restarts an app that
 * fails this, and restarting wouldn't fix a database problem.
 */
@RestController
class HealthController {

	@GetMapping("/api/health")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void health() {
	}

}
