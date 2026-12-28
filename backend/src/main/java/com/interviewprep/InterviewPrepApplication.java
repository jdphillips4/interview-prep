package com.interviewprep;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class InterviewPrepApplication {

	public static void main(String[] args) {
		SpringApplication app = new SpringApplication(InterviewPrepApplication.class);
		// Hosts give one DATABASE_URL. Settings such as DB_HOST still win if they're set too.
		app.setDefaultProperties(DatabaseUrl.toSettings(System.getenv("DATABASE_URL")));
		app.run(args);
	}

}
