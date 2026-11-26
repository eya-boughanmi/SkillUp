package com.skillup.backend.repository;

import com.skillup.backend.model.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByJobOfferIdAndCandidateId(Long jobOfferId, Long candidateId);

    Optional<Application> findByJobOfferIdAndCandidateId(Long jobOfferId, Long candidateId);

    List<Application> findByCandidateIdOrderByIdDesc(Long candidateId);

    long countByCandidateId(Long candidateId);

    long countByCandidateIdAndStatus(Long candidateId, ApplicationStatus status);

    long countByJobOfferId(Long jobOfferId);

    long countByStatus(ApplicationStatus status);

    boolean existsByCvId(Long cvId);

    @Query("""
            SELECT a FROM Application a JOIN a.jobOffer j JOIN a.candidate c JOIN c.user u
            WHERE j.company.id = :companyId
              AND (:jobId IS NULL OR j.id = :jobId)
              AND (:status IS NULL OR a.status = :status)
              AND (:q IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                             OR LOWER(j.title) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY a.id DESC""")
    List<Application> searchForCompany(@Param("companyId") Long companyId, @Param("jobId") Long jobId,
                                       @Param("status") ApplicationStatus status, @Param("q") String q);

    @Query("SELECT a.status, COUNT(a) FROM Application a WHERE a.jobOffer.company.id = :companyId GROUP BY a.status")
    List<Object[]> countByStatusForCompany(@Param("companyId") Long companyId);

    @Query("SELECT a.status, COUNT(a) FROM Application a GROUP BY a.status")
    List<Object[]> countByStatusGlobal();

    @Query("SELECT COUNT(a) FROM Application a WHERE a.jobOffer.company.id = :companyId")
    long countForCompany(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(a) > 0 FROM Application a WHERE a.candidate.id = :candidateId AND a.jobOffer.company.id = :companyId")
    boolean candidateAppliedToCompany(@Param("candidateId") Long candidateId, @Param("companyId") Long companyId);

    @Query("SELECT a FROM Application a ORDER BY a.id DESC")
    Page<Application> findAllRecent(Pageable pageable);

    @Query("SELECT a FROM Application a WHERE a.appliedAt >= :since")
    List<Application> findAppliedSince(@Param("since") LocalDateTime since);
}
