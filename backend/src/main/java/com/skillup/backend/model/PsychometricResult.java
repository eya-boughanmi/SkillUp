package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "psychometric_results")
public class PsychometricResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id", nullable = false)
    private CandidateProfile candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private PsychometricTest test;

    /** IN_PROGRESS | COMPLETED */
    @Column(nullable = false, length = 20)
    private String status = "IN_PROGRESS";

    @Column(name = "overall_score")
    private Double overallScore;

    @Column(name = "profile_type", length = 100)
    private String profileType;

    @Column(name = "dimension_scores", columnDefinition = "JSON")
    private String dimensionScores;

    @Column(columnDefinition = "JSON")
    private String answers;

    @Column(columnDefinition = "LONGTEXT")
    private String report;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "current_index", nullable = false)
    private int currentIndex;

    @Column(name = "consent_given_at")
    private LocalDateTime consentGivenAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
