package com.skillup.backend.repository;

import com.skillup.backend.model.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CvAnalysisRepository extends JpaRepository<CvAnalysis, Long> {

    Optional<CvAnalysis> findFirstByCvIdOrderByIdDesc(Long cvId);

    @Query("SELECT a FROM CvAnalysis a WHERE a.cv.candidate.id = :candidateId AND a.status = 'COMPLETED' ORDER BY a.id DESC")
    List<CvAnalysis> findCompletedForCandidate(@Param("candidateId") Long candidateId, Pageable pageable);

    long countByStatus(String status);
}
