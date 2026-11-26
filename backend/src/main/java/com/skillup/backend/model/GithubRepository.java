package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "github_repositories")
public class GithubRepository {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "github_profile_id", nullable = false)
    private GithubProfile profile;

    @Column(name = "github_repo_id", nullable = false)
    private Long githubRepoId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "full_name", nullable = false, length = 300)
    private String fullName;

    @Column(length = 1000)
    private String description;

    @Column(name = "html_url", nullable = false, length = 500)
    private String htmlUrl;

    @Column(length = 500)
    private String homepage;

    @Column(name = "primary_language", length = 60)
    private String primaryLanguage;

    @Column(columnDefinition = "LONGTEXT")
    private String languages;

    @Column(columnDefinition = "LONGTEXT")
    private String topics;

    @Column(name = "detected_technologies", columnDefinition = "LONGTEXT")
    private String detectedTechnologies;

    @Column(nullable = false)
    private int stars;

    @Column(nullable = false)
    private int forks;

    @Column(name = "is_fork", nullable = false)
    private boolean fork;

    @Column(name = "is_archived", nullable = false)
    private boolean archived;

    @Column(name = "has_readme", nullable = false)
    private boolean hasReadme;

    @Column(name = "readme_excerpt", length = 1000)
    private String readmeExcerpt;

    @Column(name = "size_kb", nullable = false)
    private int sizeKb;

    @Column(name = "deep_analyzed", nullable = false)
    private boolean deepAnalyzed;

    @Column(name = "repo_created_at")
    private LocalDateTime repoCreatedAt;

    @Column(name = "repo_updated_at")
    private LocalDateTime repoUpdatedAt;

    @Column(name = "repo_pushed_at")
    private LocalDateTime repoPushedAt;
}
