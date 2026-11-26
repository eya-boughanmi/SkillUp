package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "cv_analyses")
public class CvAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cv_id", nullable = false)
    private Cv cv;

    /** PENDING | COMPLETED | FAILED */
    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "ats_score")
    private Double atsScore;

    @Column(name = "keywords_score")
    private Double keywordsScore;

    @Column(name = "experience_score")
    private Double experienceScore;

    @Column(name = "formatting_score")
    private Double formattingScore;

    @Column(name = "skills_score")
    private Double skillsScore;

    @Column(name = "extracted_text", columnDefinition = "MEDIUMTEXT")
    private String extractedText;

    @Column(name = "extracted_data", columnDefinition = "LONGTEXT")
    private String extractedData;

    @Column(name = "page_count")
    private Integer pageCount;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(columnDefinition = "TEXT")
    private String recommendations;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "analyzed_at")
    private LocalDateTime analyzedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
