package com.skillup.backend.github;

import com.skillup.backend.config.Json;
import com.skillup.backend.exception.ApiException;
import com.skillup.backend.github.GithubClient.RateLimitException;
import com.skillup.backend.github.TechDetector.Evidence;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.NotificationService;
import com.skillup.backend.service.ProfileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * SkillUp — Digital Skill Passport.
 * Construit un passeport de compétences techniques à partir des dépôts PUBLICS GitHub.
 * Les niveaux exprimés sont des niveaux de PREUVE disponible, jamais des niveaux de maîtrise.
 */
@Service
public class PassportService {

    public static final String METHODOLOGY = "Skills are inferred from public GitHub repositories: language statistics, "
            + "dependency/configuration files, topics, README and descriptions. Evidence levels describe how much public "
            + "evidence exists (Detected → Used in multiple projects → Strong evidence), not proficiency or mastery. "
            + "Stars and repository counts are shown for context only and are not used as proof of expertise.";

    private static final java.util.regex.Pattern USERNAME = java.util.regex.Pattern.compile("^[A-Za-z0-9](?:[A-Za-z0-9]|-(?=[A-Za-z0-9])){0,38}$");
    private static final int MAX_REPO_PAGES = 3;

    private final GithubClient github;
    private final GithubProfileRepository profileRepository;
    private final GithubRepositoryRepository repoRepository;
    private final SkillPassportRepository passportRepository;
    private final SharingPermissionRepository sharingRepository;
    private final SkillRepository skillRepository;
    private final CompanyRepository companyRepository;
    private final ApplicationRepository applicationRepository;
    private final ProfileService profileService;
    private final NotificationService notificationService;
    private final Json json;
    private final int maxDeepRepos;
    private final SecureRandom random = new SecureRandom();

    public PassportService(GithubClient github, GithubProfileRepository profileRepository,
                           GithubRepositoryRepository repoRepository, SkillPassportRepository passportRepository,
                           SharingPermissionRepository sharingRepository, SkillRepository skillRepository,
                           CompanyRepository companyRepository, ApplicationRepository applicationRepository,
                           ProfileService profileService, NotificationService notificationService, Json json,
                           @Value("${skillup.github.max-deep-repos:12}") int maxDeepRepos) {
        this.github = github;
        this.profileRepository = profileRepository;
        this.repoRepository = repoRepository;
        this.passportRepository = passportRepository;
        this.sharingRepository = sharingRepository;
        this.skillRepository = skillRepository;
        this.companyRepository = companyRepository;
        this.applicationRepository = applicationRepository;
        this.profileService = profileService;
        this.notificationService = notificationService;
        this.json = json;
        this.maxDeepRepos = Math.max(1, Math.min(maxDeepRepos, 40));
    }

    // ==================================================================
    // Connexion + synchronisation GitHub
    // ==================================================================

    /** Vérifie que le profil existe sur GitHub puis lance une synchronisation complète. */
    @Transactional
    public Map<String, Object> connect(String rawUsername) {
        String username = rawUsername == null ? "" : rawUsername.trim().replaceFirst("^@", "")
                .replaceFirst("(?i)^https?://(www\\.)?github\\.com/", "").replaceAll("/+$", "");
        if (!USERNAME.matcher(username).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This is not a valid GitHub username.");
        }
        CandidateProfile candidate = profileService.currentCandidate();
        GithubClient.Response user = fetchUser(username);
        GithubProfile profile = profileRepository.findByCandidateId(candidate.getId()).orElseGet(GithubProfile::new);
        if (profile.getId() != null && !profile.getUsername().equalsIgnoreCase(username)) {
            // Changement de compte : l'ancien cache de dépôts n'a plus de sens
            repoRepository.deleteAll(repoRepository.findByProfileIdOrderByRepoPushedAtDesc(profile.getId()));
        }
        profile.setCandidate(candidate);
        applyUser(profile, user.map());
        profile = profileRepository.save(profile);
        return syncProfile(profile);
    }

    @Transactional
    public Map<String, Object> sync() {
        CandidateProfile candidate = profileService.currentCandidate();
        GithubProfile profile = profileRepository.findByCandidateId(candidate.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Connect a GitHub username first."));
        applyUser(profile, fetchUser(profile.getUsername()).map());
        return syncProfile(profile);
    }

    @Transactional
    public void disconnect() {
        CandidateProfile candidate = profileService.currentCandidate();
        profileRepository.findByCandidateId(candidate.getId()).ifPresent(p -> {
            repoRepository.deleteAll(repoRepository.findByProfileIdOrderByRepoPushedAtDesc(p.getId()));
            profileRepository.delete(p);
        });
        passportRepository.findByCandidateId(candidate.getId()).ifPresent(pp -> {
            pp.getSkills().clear();
            pp.setSummary(null);
            pp.setGeneratedAt(null);
            pp.setSharingEnabled(false);
            pp.setPublicLinkEnabled(false);
            passportRepository.save(pp);
        });
    }

    private GithubClient.Response fetchUser(String username) {
        try {
            GithubClient.Response r = github.getJson("/users/" + enc(username));
            if (r.status() == 404) throw new ApiException(HttpStatus.NOT_FOUND, "No GitHub profile found for \"" + username + "\".");
            if (!r.ok()) throw new ApiException(HttpStatus.BAD_GATEWAY, "GitHub returned an error (" + r.status() + "). Try again later.");
            if (!"User".equals(r.map().get("type"))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "\"" + username + "\" is an organisation, not a personal GitHub account.");
            }
            return r;
        } catch (RateLimitException ex) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "GitHub API rate limit reached. Please retry after " + ex.getResetAt() + ".");
        }
    }

    private void applyUser(GithubProfile p, Map<String, Object> u) {
        p.setUsername(str(u.get("login")));
        p.setGithubUserId(num(u.get("id")));
        p.setDisplayName(cut(str(u.get("name")), 200));
        p.setAvatarUrl(cut(str(u.get("avatar_url")), 500));
        p.setHtmlUrl(cut(str(u.get("html_url")), 500));
        p.setBio(cut(str(u.get("bio")), 1000));
        p.setLocation(cut(str(u.get("location")), 200));
        p.setBlog(cut(str(u.get("blog")), 500));
        p.setPublicRepos(num(u.get("public_repos")).intValue());
        p.setFollowers(num(u.get("followers")).intValue());
        p.setFollowing(num(u.get("following")).intValue());
        p.setAccountCreatedAt(date(u.get("created_at")));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> syncProfile(GithubProfile profile) {
        List<String> notes = new ArrayList<>();
        boolean partial = false;
        Map<Long, GithubRepository> existing = repoRepository.findByProfileIdOrderByRepoPushedAtDesc(profile.getId())
                .stream().collect(Collectors.toMap(GithubRepository::getGithubRepoId, r -> r, (a, b) -> a));
        List<GithubRepository> current = new ArrayList<>();
        try {
            for (int page = 1; page <= MAX_REPO_PAGES; page++) {
                GithubClient.Response r = github.getJson("/users/" + enc(profile.getUsername())
                        + "/repos?type=owner&sort=pushed&per_page=100&page=" + page);
                if (!r.ok()) throw new ApiException(HttpStatus.BAD_GATEWAY, "GitHub returned an error while listing repositories.");
                List<Object> list = r.list();
                for (Object o : list) {
                    Map<String, Object> m = (Map<String, Object>) o;
                    if (Boolean.TRUE.equals(m.get("private"))) continue;
                    Long repoId = num(m.get("id"));
                    GithubRepository repo = existing.getOrDefault(repoId, new GithubRepository());
                    repo.setProfile(profile);
                    repo.setGithubRepoId(repoId);
                    repo.setName(cut(str(m.get("name")), 200));
                    repo.setFullName(cut(str(m.get("full_name")), 300));
                    repo.setDescription(cut(str(m.get("description")), 1000));
                    repo.setHtmlUrl(cut(str(m.get("html_url")), 500));
                    repo.setHomepage(cut(str(m.get("homepage")), 500));
                    repo.setPrimaryLanguage(cut(str(m.get("language")), 60));
                    repo.setTopics(json.write(m.get("topics") instanceof List<?> t ? t : List.of()));
                    repo.setStars(num(m.get("stargazers_count")).intValue());
                    repo.setForks(num(m.get("forks_count")).intValue());
                    repo.setFork(Boolean.TRUE.equals(m.get("fork")));
                    repo.setArchived(Boolean.TRUE.equals(m.get("archived")));
                    repo.setSizeKb(num(m.get("size")).intValue());
                    repo.setRepoCreatedAt(date(m.get("created_at")));
                    repo.setRepoUpdatedAt(date(m.get("updated_at")));
                    LocalDateTime pushed = date(m.get("pushed_at"));
                    if (repo.getRepoPushedAt() == null || !Objects.equals(repo.getRepoPushedAt(), pushed)) {
                        repo.setDeepAnalyzed(false); // le dépôt a changé : nouvelle analyse
                    }
                    repo.setRepoPushedAt(pushed);
                    current.add(repo);
                }
                if (list.size() < 100) break;
                if (page == MAX_REPO_PAGES) {
                    notes.add("Only the " + (MAX_REPO_PAGES * 100) + " most recently pushed repositories were retrieved.");
                }
            }
        } catch (RateLimitException ex) {
            profile.setSyncStatus("FAILED");
            profile.setSyncMessage("GitHub rate limit reached. Retry after " + ex.getResetAt() + ".");
            profileRepository.save(profile);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, profile.getSyncMessage());
        }

        // Dépôts supprimés ou devenus privés : retirés du cache
        Set<Long> seen = current.stream().map(GithubRepository::getGithubRepoId).collect(Collectors.toSet());
        existing.values().stream().filter(r -> !seen.contains(r.getGithubRepoId())).forEach(repoRepository::delete);
        current = repoRepository.saveAll(current);

        // Analyse approfondie des dépôts les plus récents (hors forks / dépôts vides)
        List<GithubRepository> candidates = current.stream()
                .filter(r -> !r.isFork() && r.getSizeKb() > 0)
                .sorted(Comparator.comparing(GithubRepository::getRepoPushedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        int deepDone = 0;
        int budget = github.isAuthenticated() ? maxDeepRepos * 2 : maxDeepRepos;
        for (GithubRepository repo : candidates) {
            if (deepDone >= budget) break;
            if (repo.isDeepAnalyzed()) {
                deepDone++;
                continue;
            }
            if (github.remaining() < 8) {
                partial = true;
                notes.add("GitHub API quota is low: " + (candidates.size() - deepDone)
                        + " repositories were analysed from metadata only. Refresh later (after " + github.resetTime() + ") for a deeper analysis.");
                break;
            }
            try {
                deepAnalyze(repo);
                deepDone++;
            } catch (RateLimitException ex) {
                partial = true;
                notes.add("GitHub rate limit reached during analysis. Refresh after " + ex.getResetAt() + ".");
                break;
            }
        }
        for (GithubRepository repo : current) {
            if (!repo.isDeepAnalyzed()) repo.setDetectedTechnologies(json.write(shallowDetect(repo)));
        }
        repoRepository.saveAll(current);
        if (candidates.isEmpty()) notes.add(current.isEmpty()
                ? "This GitHub account has no public repositories yet."
                : "Only forks or empty repositories were found: they are not used as evidence.");
        if (!github.isAuthenticated()) {
            notes.add("Server runs without GITHUB_TOKEN (60 requests/hour): deep analysis is limited to " + maxDeepRepos + " repositories.");
        }

        profile.setSyncStatus(partial ? "PARTIAL" : "OK");
        profile.setSyncMessage(cut(String.join(" ", notes), 500));
        profile.setLastSyncedAt(LocalDateTime.now());
        profileRepository.save(profile);

        SkillPassport passport = generate(profile, current);
        Map<String, Object> view = ownerView();
        view.put("syncNotes", notes);
        view.put("passportId", passport.getId());
        return view;
    }

    @SuppressWarnings("unchecked")
    private void deepAnalyze(GithubRepository repo) {
        String base = "/repos/" + repo.getFullName();
        // 1) Langages (octets)
        GithubClient.Response langs = github.getJson(base + "/languages");
        Map<String, Object> languages = langs.ok() ? langs.map() : Map.of();
        repo.setLanguages(json.write(languages));
        // 2) README
        GithubClient.Response readme = github.getRaw(base + "/readme");
        String readmeText = readme.ok() && readme.text() != null ? readme.text() : "";
        repo.setHasReadme(readme.ok() && readmeText.trim().length() > 30);
        repo.setReadmeExcerpt(cut(readmeText.replaceAll("[#*`>\\[\\]()!_|-]+", " ").replaceAll("\\s+", " ").trim(), 600));
        // 3) Fichiers racine + fichiers de dépendances
        GithubClient.Response contents = github.getJson(base + "/contents");
        List<String> rootFiles = new ArrayList<>();
        if (contents.ok()) {
            for (Object o : contents.list()) {
                if (o instanceof Map<?, ?> m && m.get("name") != null) rootFiles.add(m.get("name").toString());
            }
        }
        Map<String, String> deps = new HashMap<>();
        int fetched = 0;
        for (String f : TechDetector.DEPENDENCY_FILES) {
            if (fetched >= 3) break;
            if (rootFiles.contains(f)) {
                GithubClient.Response file = github.getRaw(base + "/contents/" + f);
                if (file.ok() && file.text() != null) deps.put(f, file.text());
                fetched++;
            }
        }
        List<String> topics = json.readStrings(repo.getTopics());
        Map<String, List<Evidence>> techs = TechDetector.detect(repo.getDescription(), topics, readmeText, rootFiles, deps);
        addLanguageEvidence(techs, languages, repo.getPrimaryLanguage());
        repo.setDetectedTechnologies(json.write(serialize(techs)));
        repo.setDeepAnalyzed(true);
    }

    private List<Map<String, Object>> shallowDetect(GithubRepository repo) {
        Map<String, List<Evidence>> techs = TechDetector.detect(repo.getDescription(), json.readStrings(repo.getTopics()),
                "", List.of(), Map.of());
        addLanguageEvidence(techs, Map.of(), repo.getPrimaryLanguage());
        return serialize(techs);
    }

    private void addLanguageEvidence(Map<String, List<Evidence>> techs, Map<String, Object> languages, String primary) {
        double total = languages.values().stream().mapToDouble(v -> v instanceof Number n ? n.doubleValue() : 0).sum();
        if (total > 0) {
            for (var e : languages.entrySet()) {
                if (TechDetector.IGNORED_LANGUAGES.contains(e.getKey())) continue;
                double share = ((Number) e.getValue()).doubleValue() / total * 100;
                if (share < 1) continue;
                int strength = share >= 20 ? 3 : share >= 5 ? 2 : 1;
                String skill = TechDetector.LANGUAGE_ALIASES.getOrDefault(e.getKey(), e.getKey());
                techs.computeIfAbsent(skill, k -> new ArrayList<>())
                        .add(new Evidence("LANGUAGE_BYTES", strength, String.format(Locale.ROOT, "%.0f%% of the code (%s)", share, e.getKey())));
            }
        } else if (primary != null && !TechDetector.IGNORED_LANGUAGES.contains(primary)) {
            String skill = TechDetector.LANGUAGE_ALIASES.getOrDefault(primary, primary);
            techs.computeIfAbsent(skill, k -> new ArrayList<>()).add(new Evidence("PRIMARY_LANGUAGE", 2, "primary language reported by GitHub"));
        }
    }

    private List<Map<String, Object>> serialize(Map<String, List<Evidence>> techs) {
        List<Map<String, Object>> out = new ArrayList<>();
        techs.forEach((name, ev) -> out.add(Map.of("name", name,
                "sources", ev.stream().map(e -> Map.of("source", e.source(), "strength", e.strength(), "detail", e.detail())).toList())));
        return out;
    }

    // ==================================================================
    // Génération du passeport
    // ==================================================================

    @SuppressWarnings("unchecked")
    private SkillPassport generate(GithubProfile profile, List<GithubRepository> repos) {
        CandidateProfile candidate = profile.getCandidate();
        SkillPassport passport = passportRepository.findByCandidateId(candidate.getId()).orElseGet(() -> {
            SkillPassport p = new SkillPassport();
            p.setCandidate(candidate);
            p.setShareToken(newToken());
            return p;
        });

        record RepoEvidence(GithubRepository repo, double strength, List<Map<String, Object>> sources) {
        }
        Map<String, List<RepoEvidence>> byTech = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now();
        List<GithubRepository> owned = repos.stream().filter(r -> !r.isFork()).toList();
        for (GithubRepository repo : owned) {
            for (Object o : json.readList(repo.getDetectedTechnologies())) {
                Map<String, Object> t = (Map<String, Object>) o;
                List<Map<String, Object>> sources = (List<Map<String, Object>>) t.get("sources");
                double max = sources.stream().mapToDouble(s -> ((Number) s.get("strength")).doubleValue()).max().orElse(0);
                long distinct = sources.stream().map(s -> s.get("source")).distinct().count();
                double strength = Math.min(3.5, max + (distinct >= 2 ? 0.5 : 0));
                byTech.computeIfAbsent(t.get("name").toString(), k -> new ArrayList<>()).add(new RepoEvidence(repo, strength, sources));
            }
        }

        passport.getSkills().clear();
        if (passport.getId() != null) passportRepository.saveAndFlush(passport);
        for (var e : byTech.entrySet()) {
            List<RepoEvidence> ev = e.getValue();
            int projects = ev.size();
            double strengthSum = ev.stream().mapToDouble(RepoEvidence::strength).sum();
            double maxStrength = ev.stream().mapToDouble(RepoEvidence::strength).max().orElse(0);
            LocalDateTime last = ev.stream().map(x -> x.repo().getRepoPushedAt()).filter(Objects::nonNull)
                    .max(Comparator.naturalOrder()).orElse(null);
            boolean recent = last != null && last.isAfter(now.minusMonths(12));
            boolean documented = ev.stream().anyMatch(x -> x.repo().isHasReadme());
            double confidence = Math.min(100, 15 + Math.min(45, strengthSum * 7) + (projects >= 2 ? 10 : 0)
                    + (projects >= 3 ? 5 : 0) + (recent ? 15 : 0) + (documented ? 10 : 0));
            String level = projects >= 3 && maxStrength >= 3 && confidence >= 70 ? "STRONG_EVIDENCE"
                    : projects >= 2 ? "MULTIPLE_PROJECTS" : "DETECTED";

            PassportSkill ps = new PassportSkill();
            ps.setPassport(passport);
            Optional<Skill> dict = skillRepository.findByNameIgnoreCase(e.getKey());
            ps.setSkill(dict.orElse(null));
            ps.setName(dict.map(Skill::getName).orElse(cut(e.getKey(), 100)));
            ps.setCategory(dict.map(Skill::getCategory).filter(Objects::nonNull).orElse(TechDetector.categoryOf(e.getKey())));
            ps.setEvidenceLevel(level);
            ps.setConfidence(Math.round(confidence * 10) / 10.0);
            ps.setProjectCount(projects);
            ps.setLastUsedAt(last);
            ps.setEvidence(json.write(ev.stream()
                    .sorted(Comparator.comparingDouble(RepoEvidence::strength).reversed())
                    .limit(8)
                    .map(x -> Map.of("repo", x.repo().getName(), "url", x.repo().getHtmlUrl(),
                            "strength", x.strength(), "sources", x.sources()))
                    .toList()));
            passport.getSkills().add(ps);
        }
        // Fusion des doublons éventuels (ex. "Docker" via fichier et via langage Dockerfile)
        Map<String, PassportSkill> unique = new LinkedHashMap<>();
        for (PassportSkill ps : passport.getSkills()) {
            unique.merge(ps.getName().toLowerCase(), ps, (a, b) -> a.getConfidence() >= b.getConfidence() ? a : b);
        }
        passport.getSkills().retainAll(unique.values());

        // Indicateurs d'activité
        Map<String, Object> summary = new LinkedHashMap<>();
        long active6 = owned.stream().filter(r -> r.getRepoPushedAt() != null && r.getRepoPushedAt().isAfter(now.minusMonths(6))).count();
        long active12 = owned.stream().filter(r -> r.getRepoPushedAt() != null && r.getRepoPushedAt().isAfter(now.minusMonths(12))).count();
        long deep = owned.stream().filter(GithubRepository::isDeepAnalyzed).count();
        long documented = owned.stream().filter(r -> r.isDeepAnalyzed() && r.isHasReadme()).count();
        Map<String, Double> langBytes = new HashMap<>();
        Map<String, Integer> langRepos = new HashMap<>();
        for (GithubRepository r : owned) {
            Map<String, Object> l = json.readMap(r.getLanguages());
            if (l.isEmpty() && r.getPrimaryLanguage() != null) langRepos.merge(r.getPrimaryLanguage(), 1, Integer::sum);
            l.forEach((k, v) -> {
                langBytes.merge(k, ((Number) v).doubleValue(), Double::sum);
                langRepos.merge(k, 1, Integer::sum);
            });
        }
        double totalBytes = langBytes.values().stream().mapToDouble(Double::doubleValue).sum();
        List<Map<String, Object>> topLanguages = langRepos.keySet().stream()
                .filter(k -> !TechDetector.IGNORED_LANGUAGES.contains(k))
                .map(k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", k);
                    m.put("repositories", langRepos.get(k));
                    m.put("share", totalBytes > 0 ? Math.round(langBytes.getOrDefault(k, 0.0) / totalBytes * 1000) / 10.0 : null);
                    return m;
                })
                .sorted(Comparator.comparing((Map<String, Object> m) -> m.get("share") == null ? 0.0 : (Double) m.get("share")).reversed()
                        .thenComparing(m -> -(Integer) m.get("repositories")))
                .limit(8).toList();
        summary.put("publicRepositories", repos.size());
        summary.put("ownRepositories", owned.size());
        summary.put("forks", repos.size() - owned.size());
        summary.put("deepAnalyzed", deep);
        summary.put("activeLast6Months", active6);
        summary.put("activeLast12Months", active12);
        summary.put("documentedRepositories", documented);
        summary.put("documentationRate", deep == 0 ? null : Math.round(documented * 100.0 / deep));
        summary.put("totalStars", owned.stream().mapToInt(GithubRepository::getStars).sum());
        summary.put("languageDiversity", topLanguages.size());
        summary.put("topLanguages", topLanguages);
        summary.put("firstRepositoryYear", owned.stream().map(GithubRepository::getRepoCreatedAt).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).map(LocalDateTime::getYear).orElse(null));
        summary.put("lastPushAt", owned.stream().map(GithubRepository::getRepoPushedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).map(LocalDateTime::toString).orElse(null));
        summary.put("methodology", METHODOLOGY);
        passport.setSummary(json.write(summary));
        passport.setGeneratedAt(now);
        return passportRepository.save(passport);
    }

    // ==================================================================
    // Vues
    // ==================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> ownerView() {
        CandidateProfile candidate = profileService.currentCandidate();
        Map<String, Object> view = build(candidate, true, true);
        SkillPassport passport = passportRepository.findByCandidateId(candidate.getId()).orElse(null);
        if (passport != null) {
            Map<String, Object> sharing = new LinkedHashMap<>();
            sharing.put("sharingEnabled", passport.isSharingEnabled());
            sharing.put("publicLinkEnabled", passport.isPublicLinkEnabled());
            sharing.put("shareGithubStats", passport.isShareGithubStats());
            sharing.put("shareRepositories", passport.isShareRepositories());
            sharing.put("shareToken", passport.getShareToken());
            sharing.put("grants", grants(candidate));
            view.put("sharing", sharing);
        }
        view.put("eligibleCompanies", applicationRepository.findByCandidateIdOrderByIdDesc(candidate.getId()).stream()
                .map(a -> a.getJobOffer().getCompany())
                .collect(Collectors.toMap(Company::getId, c -> Map.of("id", c.getId(), "name", c.getName()), (a, b) -> a, LinkedHashMap::new))
                .values());
        return view;
    }

    /** Vue recruteur : uniquement si le candidat a activé le partage ET autorisé l'entreprise. */
    @Transactional(readOnly = true)
    public Map<String, Object> recruiterView(CandidateProfile candidate, Company company) {
        if (!canCompanyView(candidate, company)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This candidate has not shared their Digital Skill Passport with your company.");
        }
        SkillPassport p = passportRepository.findByCandidateId(candidate.getId()).orElseThrow();
        return build(candidate, p.isShareGithubStats(), p.isShareRepositories());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> publicView(String token) {
        SkillPassport p = passportRepository.findByShareToken(token == null ? "" : token)
                .filter(x -> x.isSharingEnabled() && x.isPublicLinkEnabled() && x.getGeneratedAt() != null)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "This passport is private or does not exist."));
        Map<String, Object> view = build(p.getCandidate(), p.isShareGithubStats(), p.isShareRepositories());
        @SuppressWarnings("unchecked")
        Map<String, Object> identity = (Map<String, Object>) view.get("identity");
        if (identity != null) {
            identity.remove("email");
            identity.remove("phone");
        }
        return view;
    }

    public boolean canCompanyView(CandidateProfile candidate, Company company) {
        return passportRepository.findByCandidateId(candidate.getId())
                .filter(p -> p.isSharingEnabled() && p.getGeneratedAt() != null)
                .isPresent()
                && sharingRepository.existsByCandidateIdAndCompanyIdAndResourceTypeAndRevokedAtIsNull(candidate.getId(), company.getId(), "PASSPORT");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> build(CandidateProfile candidate, boolean withStats, boolean withRepos) {
        Map<String, Object> view = new LinkedHashMap<>();
        GithubProfile gp = profileRepository.findByCandidateId(candidate.getId()).orElse(null);
        SkillPassport passport = passportRepository.findByCandidateId(candidate.getId()).orElse(null);

        Map<String, Object> identity = new LinkedHashMap<>();
        identity.put("fullName", candidate.getUser().getFullName());
        identity.put("headline", candidate.getHeadline());
        identity.put("city", candidate.getCity());
        identity.put("country", candidate.getCountry());
        identity.put("fieldOfStudy", candidate.getFieldOfStudy());
        view.put("identity", identity);
        view.put("connected", gp != null);
        view.put("methodology", METHODOLOGY);
        if (gp != null) {
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("username", gp.getUsername());
            g.put("profileUrl", gp.getHtmlUrl());
            g.put("avatarUrl", gp.getAvatarUrl());
            g.put("displayName", gp.getDisplayName());
            g.put("bio", gp.getBio());
            if (withStats) {
                g.put("publicRepos", gp.getPublicRepos());
                g.put("followers", gp.getFollowers());
                g.put("memberSince", gp.getAccountCreatedAt());
            }
            g.put("syncStatus", gp.getSyncStatus());
            g.put("syncMessage", gp.getSyncMessage());
            g.put("lastSyncedAt", gp.getLastSyncedAt());
            view.put("github", g);
        }
        if (passport == null || passport.getGeneratedAt() == null) {
            view.put("generated", false);
            return view;
        }
        view.put("generated", true);
        view.put("generatedAt", passport.getGeneratedAt());
        Map<String, Object> summary = new LinkedHashMap<>(json.readMap(passport.getSummary()));
        if (!withStats) {
            summary.remove("totalStars");
        }
        view.put("activity", summary);
        view.put("skills", passport.getSkills().stream()
                .sorted(Comparator.comparing(PassportSkill::getConfidence).reversed())
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", s.getName());
                    m.put("category", s.getCategory());
                    m.put("evidenceLevel", s.getEvidenceLevel());
                    m.put("confidence", s.getConfidence());
                    m.put("confidenceLabel", s.getConfidence() >= 70 ? "High" : s.getConfidence() >= 40 ? "Medium" : "Low");
                    m.put("projectCount", s.getProjectCount());
                    m.put("lastUsedAt", s.getLastUsedAt());
                    m.put("evidence", withRepos ? json.readList(s.getEvidence()) : List.of());
                    return m;
                }).toList());
        if (withRepos && gp != null) {
            List<GithubRepository> repos = repoRepository.findByProfileIdOrderByRepoPushedAtDesc(gp.getId());
            view.put("projects", repos.stream().filter(r -> !r.isFork())
                    .sorted(Comparator.comparingInt((GithubRepository r) -> -json.readList(r.getDetectedTechnologies()).size())
                            .thenComparing(GithubRepository::getRepoPushedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(12)
                    .map(r -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("name", r.getName());
                        m.put("description", r.getDescription());
                        m.put("url", r.getHtmlUrl());
                        m.put("primaryLanguage", r.getPrimaryLanguage());
                        m.put("technologies", json.readList(r.getDetectedTechnologies()).stream()
                                .map(o -> ((Map<String, Object>) o).get("name")).toList());
                        m.put("topics", json.readStrings(r.getTopics()));
                        m.put("stars", r.getStars());
                        m.put("hasReadme", r.isHasReadme());
                        m.put("deepAnalyzed", r.isDeepAnalyzed());
                        m.put("createdAt", r.getRepoCreatedAt());
                        m.put("pushedAt", r.getRepoPushedAt());
                        return m;
                    }).toList());
            view.put("repositoryCount", repos.size());
        }
        return view;
    }

    // ==================================================================
    // Partage
    // ==================================================================

    public record SharingSettings(Boolean sharingEnabled, Boolean publicLinkEnabled, Boolean shareGithubStats,
                                  Boolean shareRepositories, Boolean regenerateToken) {
    }

    @Transactional
    public Map<String, Object> updateSettings(SharingSettings s) {
        CandidateProfile candidate = profileService.currentCandidate();
        SkillPassport p = passportRepository.findByCandidateId(candidate.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Generate your passport first by connecting GitHub."));
        if (s.sharingEnabled() != null) p.setSharingEnabled(s.sharingEnabled());
        if (s.publicLinkEnabled() != null) p.setPublicLinkEnabled(s.publicLinkEnabled());
        if (!p.isSharingEnabled()) p.setPublicLinkEnabled(false);
        if (s.shareGithubStats() != null) p.setShareGithubStats(s.shareGithubStats());
        if (s.shareRepositories() != null) p.setShareRepositories(s.shareRepositories());
        if (Boolean.TRUE.equals(s.regenerateToken())) p.setShareToken(newToken());
        passportRepository.save(p);
        return ownerView();
    }

    /** Autorise / révoque une entreprise (PASSPORT ou ASSESSMENT). */
    @Transactional
    public void setGrant(CandidateProfile candidate, Long companyId, String resourceType, boolean granted) {
        if (!"PASSPORT".equals(resourceType) && !"ASSESSMENT".equals(resourceType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown resource type.");
        }
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Company not found."));
        if (granted && !applicationRepository.candidateAppliedToCompany(candidate.getId(), companyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only share with companies you have applied to.");
        }
        SharingPermission perm = sharingRepository.findByCandidateIdAndCompanyIdAndResourceType(candidate.getId(), companyId, resourceType)
                .orElse(null);
        if (granted) {
            if (perm == null) {
                perm = new SharingPermission();
                perm.setCandidate(candidate);
                perm.setCompany(company);
                perm.setResourceType(resourceType);
            }
            boolean wasActive = perm.getId() != null && perm.isActive();
            perm.setGrantedAt(LocalDateTime.now());
            perm.setRevokedAt(null);
            sharingRepository.save(perm);
            // Autoriser une entreprise = consentement explicite : l'interrupteur général est activé.
            // Le candidat peut toujours le désactiver pour masquer le passeport à tous.
            if ("PASSPORT".equals(resourceType)) {
                passportRepository.findByCandidateId(candidate.getId()).filter(p -> !p.isSharingEnabled()).ifPresent(p -> {
                    p.setSharingEnabled(true);
                    passportRepository.save(p);
                });
            }
            if (!wasActive) {
                notificationService.notifyCompany(company, "SHARED_" + resourceType,
                        candidate.getUser().getFullName() + " shared their " + ("PASSPORT".equals(resourceType) ? "Digital Skill Passport" : "self-assessment results"),
                        "You can now view it from the candidate's application.", "/recruiter/applications");
            }
        } else if (perm != null && perm.isActive()) {
            perm.setRevokedAt(LocalDateTime.now());
            sharingRepository.save(perm);
        }
    }

    @Transactional
    public Map<String, Object> grant(Long companyId, String resourceType, boolean granted) {
        setGrant(profileService.currentCandidate(), companyId, resourceType, granted);
        return Map.of("grants", grants(profileService.currentCandidate()));
    }

    public List<Map<String, Object>> grants(CandidateProfile candidate) {
        return sharingRepository.findByCandidateIdOrderByIdDesc(candidate.getId()).stream().map(g -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("companyId", g.getCompany().getId());
            m.put("companyName", g.getCompany().getName());
            m.put("resourceType", g.getResourceType());
            m.put("active", g.isActive());
            m.put("grantedAt", g.getGrantedAt());
            m.put("revokedAt", g.getRevokedAt());
            return m;
        }).toList();
    }

    // ==================================================================
    // Correspondance GitHub / offre (score séparé de l'ATS)
    // ==================================================================

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public Map<String, Object> jobMatch(CandidateProfile candidate, JobOffer job) {
        SkillPassport passport = passportRepository.findByCandidateId(candidate.getId())
                .filter(p -> p.getGeneratedAt() != null).orElse(null);
        if (passport == null) return null;
        List<String> required = job.getSkills().stream().map(Skill::getName).sorted().toList();
        Map<String, PassportSkill> bySkill = passport.getSkills().stream()
                .collect(Collectors.toMap(s -> s.getName().toLowerCase(), s -> s, (a, b) -> a));
        List<Map<String, Object>> matched = new ArrayList<>();
        List<String> notDetected = new ArrayList<>();
        double confSum = 0;
        for (String r : required) {
            PassportSkill ps = bySkill.get(r.toLowerCase());
            if (ps == null) {
                notDetected.add(r);
                continue;
            }
            confSum += ps.getConfidence();
            matched.add(Map.of("skill", r, "confidence", ps.getConfidence(), "evidenceLevel", ps.getEvidenceLevel(),
                    "projectCount", ps.getProjectCount(),
                    "projects", json.readList(ps.getEvidence()).stream().limit(4)
                            .map(o -> Map.of("name", ((Map<String, Object>) o).get("repo"), "url", ((Map<String, Object>) o).get("url"))).toList()));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        if (required.isEmpty()) {
            result.put("score", null);
            result.put("coverage", null);
            result.put("explanation", "The job offer lists no required skills to compare with GitHub evidence.");
        } else {
            double score = Math.round(confSum / required.size() * 10) / 10.0;
            double coverage = Math.round(matched.size() * 1000.0 / required.size()) / 10.0;
            result.put("score", score);
            result.put("coverage", coverage);
            result.put("explanation", String.format(Locale.ROOT,
                    "%d of %d required skills have public GitHub evidence (coverage %.0f%%). The GitHub score (%.0f/100) is the average "
                            + "evidence confidence over all required skills; undetected skills count 0. It complements, and is kept separate from, the CV ATS score.",
                    matched.size(), required.size(), coverage, score));
        }
        result.put("matched", matched);
        result.put("notDetected", notDetected);
        result.put("passportGeneratedAt", passport.getGeneratedAt());
        return result;
    }

    // ------------------------------------------------------------------

    private String newToken() {
        byte[] b = new byte[20];
        random.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

    private static Long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static LocalDateTime date(Object o) {
        if (o == null) return null;
        try {
            return OffsetDateTime.parse(o.toString()).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
