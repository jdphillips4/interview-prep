package com.interviewprep.job;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * Every method takes the user's id. This extends the empty Repository type instead of
 * JpaRepository, so there is no findById that would skip the ownership check.
 */
public interface JobRepository extends Repository<JobPosting, Long> {

	JobPosting save(JobPosting job);

	Optional<JobPosting> findByIdAndUserId(Long id, Long userId);

	/** Leaves out the descriptions, which the list doesn't show and can be long. */
	@Query("""
			select new com.interviewprep.job.JobSummary(j.id, j.title, j.company, j.createdAt)
			from JobPosting j
			where j.userId = :userId
			order by j.createdAt desc, j.id desc
			""")
	List<JobSummary> findSummaries(Long userId);

	long countByUserId(Long userId);

	/** Returns how many rows were deleted. */
	long deleteByIdAndUserId(Long id, Long userId);

}
