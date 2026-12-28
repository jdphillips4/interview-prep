package com.interviewprep.resume;

import com.interviewprep.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResumeService {

	private final ResumeRepository resumes;

	private final Clock clock;

	ResumeService(ResumeRepository resumes, Clock clock) {
		this.resumes = resumes;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public ResumeResponse get(Long userId) {
		return resumes.findByUserId(userId)
			.map((resume) -> new ResumeResponse(resume.getContent(), resume.getUpdatedAt()))
			.orElseThrow(ApiException::notFound);
	}

	@Transactional
	public ResumeResponse save(Long userId, ResumeRequest request) {
		// Postgres keeps microseconds, so round now to return exactly what was stored.
		Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
		resumes.upsert(userId, request.content(), now);
		return new ResumeResponse(request.content(), now);
	}

	/** Deleting a resume that isn't there is fine: either way, it's gone. */
	@Transactional
	public void delete(Long userId) {
		resumes.deleteByUserId(userId);
	}

}
