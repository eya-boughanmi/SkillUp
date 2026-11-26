package com.skillup.backend.repository;

import com.skillup.backend.model.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CandidateExperienceRepository extends JpaRepository<CandidateExperience, Long> {

    List<CandidateExperience> findByCandidateIdOrderByStartDateDesc(Long candidateId);
}
