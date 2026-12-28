package com.interviewprep.skill;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "skills")
public class Skill {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String canonicalName;

	private String category;

	/** Hibernate needs a no-argument constructor to build objects from rows. */
	protected Skill() {
	}

	public Long getId() {
		return id;
	}

	public String getCanonicalName() {
		return canonicalName;
	}

	public String getCategory() {
		return category;
	}

}
