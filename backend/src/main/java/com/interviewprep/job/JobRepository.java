package com.interviewprep.job;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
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
			select new com.interviewprep.job.JobSummary(j.id, j.title, j.company, j.createdAt, j.status)
			from JobPosting j
			where j.userId = :userId
			order by j.createdAt desc, j.id desc
			""")
	List<JobSummary> findSummaries(Long userId);

	/** Changes the status only if it's currently the expected one. Returns how many rows changed. */
	@Modifying(clearAutomatically = true)
	@Query("""
			update JobPosting j set j.status = :to
			where j.id = :id and j.userId = :userId and j.status = :from
			""")
	int changeStatus(Long id, Long userId, JobStatus from, JobStatus to);

	/** Marks the job ready to study, unless the AI is still working on it. */
	@Modifying(clearAutomatically = true)
	@Query("""
			update JobPosting j set j.status = com.interviewprep.job.JobStatus.READY
			where j.id = :id and j.userId = :userId and j.status <> com.interviewprep.job.JobStatus.PROCESSING
			""")
	int markReady(Long id, Long userId);

	long countByUserId(Long userId);

	/** Returns how many rows were deleted. */
	long deleteByIdAndUserId(Long id, Long userId);

}
