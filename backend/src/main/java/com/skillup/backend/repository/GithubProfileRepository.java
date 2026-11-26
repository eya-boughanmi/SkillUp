package com.skillup.backend.repository;

import com.skillup.backend.model.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface GithubProfileRepository extends JpaRepository<GithubProfile, Long> {

    Optional<GithubProfile> findByCandidateId(Long candidateId);

    long countBySyncStatusIn(List<String> statuses);
}
