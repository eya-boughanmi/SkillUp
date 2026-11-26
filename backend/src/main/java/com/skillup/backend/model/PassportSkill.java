package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "passport_skills")
public class PassportSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "passport_id", nullable = false)
    private SkillPassport passport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 40)
    private String category;

    /** DETECTED | MULTIPLE_PROJECTS | STRONG_EVIDENCE */
    @Column(name = "evidence_level", nullable = false, length = 30)
    private String evidenceLevel;

    @Column(nullable = false)
    private Double confidence;

    @Column(name = "project_count", nullable = false)
    private int projectCount;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @Column(columnDefinition = "LONGTEXT")
    private String evidence;
}
