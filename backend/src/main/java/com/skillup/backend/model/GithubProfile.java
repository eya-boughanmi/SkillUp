package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "github_profiles")
public class GithubProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id", nullable = false, unique = true)
    private CandidateProfile candidate;

    @Column(nullable = false, length = 100)
    private String username;

    @Column(name = "github_user_id")
    private Long githubUserId;

    @Column(name = "display_name", length = 200)
    private String displayName;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "html_url", length = 500)
    private String htmlUrl;

    @Column(length = 1000)
    private String bio;

    @Column(length = 200)
    private String location;

    @Column(length = 500)
    private String blog;

    @Column(name = "public_repos", nullable = false)
    private int publicRepos;

    @Column(nullable = false)
    private int followers;

    @Column(nullable = false)
    private int following;

    @Column(name = "account_created_at")
    private LocalDateTime accountCreatedAt;

    /** NEVER | OK | PARTIAL | FAILED */
    @Column(name = "sync_status", nullable = false, length = 20)
    private String syncStatus = "NEVER";

    @Column(name = "sync_message", length = 500)
    private String syncMessage;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;
}
