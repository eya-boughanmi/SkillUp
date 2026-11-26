package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "skill_passports")
public class SkillPassport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id", nullable = false, unique = true)
    private CandidateProfile candidate;

    @Column(name = "share_token", nullable = false, unique = true, length = 64)
    private String shareToken;

    @Column(name = "sharing_enabled", nullable = false)
    private boolean sharingEnabled;

    @Column(name = "public_link_enabled", nullable = false)
    private boolean publicLinkEnabled;

    @Column(name = "share_github_stats", nullable = false)
    private boolean shareGithubStats = true;

    @Column(name = "share_repositories", nullable = false)
    private boolean shareRepositories = true;

    @Column(columnDefinition = "LONGTEXT")
    private String summary;

    @Column(name = "generated_at")
    private LocalDateTime generatedAt;

    @OneToMany(mappedBy = "passport", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("confidence DESC")
    private List<PassportSkill> skills = new ArrayList<>();
}
