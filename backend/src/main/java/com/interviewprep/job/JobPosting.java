package com.interviewprep.job;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "job_postings")
public class JobPosting {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private String title;

	private String company;

	private String description;

	private Instant createdAt;

	@Enumerated(EnumType.STRING)
	private JobStatus status;

	protected JobPosting() {
	}

	public JobPosting(Long userId, String title, String company, String description, Instant createdAt) {
		this.userId = userId;
		this.title = title;
		this.company = company;
		this.description = description;
		this.createdAt = createdAt;
		this.status = JobStatus.PROCESSING;
	}

	public Long getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getCompany() {
		return company;
	}

	public String getDescription() {
		return description;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public JobStatus getStatus() {
		return status;
	}

}
