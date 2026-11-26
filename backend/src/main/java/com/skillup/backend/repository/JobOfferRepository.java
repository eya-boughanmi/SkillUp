package com.skillup.backend.repository;

import com.skillup.backend.model.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long>, JpaSpecificationExecutor<JobOffer> {

    long countByStatus(JobStatus status);

    long countByCompanyIdAndStatus(Long companyId, JobStatus status);

    List<JobOffer> findByCompanyIdAndStatusNotOrderByIdDesc(Long companyId, JobStatus status);

    List<JobOffer> findTop6ByStatusOrderByPublishedAtDesc(JobStatus status);

    @Query("SELECT s.name, COUNT(j) FROM JobOffer j JOIN j.skills s WHERE j.status = :status GROUP BY s.name ORDER BY COUNT(j) DESC")
    List<Object[]> topSkills(@Param("status") JobStatus status, Pageable pageable);

    @Query("SELECT COUNT(j) FROM JobOffer j JOIN j.skills s WHERE s.id = :skillId")
    long countUsingSkill(@Param("skillId") Long skillId);

    long countByCategoryId(Long categoryId);
}
