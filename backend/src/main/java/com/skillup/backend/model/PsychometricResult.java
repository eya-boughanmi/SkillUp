package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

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

    @Column(nullable = false, length = 20)
    private String status = "IN_PROGRESS";

    @Column(name = "overall_score")
    private Double overallScore;

    @Column(name = "profile_type", length = 100)
    private String profileType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dimension_scores")
    private Map<String, Double> dimensionScores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "answers")
    private Map<String, Object> answers;

    @Column(columnDefinition = "TEXT")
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