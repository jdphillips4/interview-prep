package com.interviewprep.resume;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "resumes")
public class Resume {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private String content;

	private Instant updatedAt;

	protected Resume() {
	}

	public String getContent() {
		return content;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
