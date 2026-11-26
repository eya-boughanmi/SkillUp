package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "job_matches")
public class JobMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id", nullable = false)
    private CandidateProfile candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_offer_id", nullable = false)
    private JobOffer jobOffer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cv_analysis_id")
    private CvAnalysis cvAnalysis;

    @Column(name = "match_score", nullable = false)
    private Double matchScore;

    @Column(name = "matched_skills_count", nullable = false)
    private int matchedSkillsCount;

    @Column(name = "missing_skills_count", nullable = false)
    private int missingSkillsCount;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "ats_breakdown", columnDefinition = "LONGTEXT")
    private String atsBreakdown;

    @Column(name = "matched_skills", columnDefinition = "LONGTEXT")
    private String matchedSkills;

    @Column(name = "missing_skills", columnDefinition = "LONGTEXT")
    private String missingSkills;

    @Column(name = "github_match_score")
    private Double githubMatchScore;

    @Column(name = "github_breakdown", columnDefinition = "LONGTEXT")
    private String githubBreakdown;

    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt = LocalDateTime.now();
}
