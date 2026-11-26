package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.security.CurrentUser;
import com.skillup.backend.service.Views.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final CandidateProfileRepository candidateRepository;
    private final RecruiterProfileRepository recruiterRepository;
    private final CompanyRepository companyRepository;
    private final CompanyAuthorizationDocumentRepository documentRepository;
    private final JobOfferRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final JobCategoryRepository categoryRepository;
    private final SkillRepository skillRepository;
    private final CvAnalysisRepository analysisRepository;
    private final GithubProfileRepository githubRepository;
    private final PsychometricResultRepository resultRepository;
    private final JobService jobService;
    private final NotificationService notificationService;
    private final FileStorageService storage;
    private final ProfileService profileService;
    private final RecruiterStatusService recruiterStatusService;

    public AdminService(UserRepository userRepository, CandidateProfileRepository candidateRepository,
                        RecruiterProfileRepository recruiterRepository, CompanyRepository companyRepository,
                        CompanyAuthorizationDocumentRepository documentRepository, JobOfferRepository jobRepository,
                        ApplicationRepository applicationRepository, JobCategoryRepository categoryRepository,
                        SkillRepository skillRepository, CvAnalysisRepository analysisRepository,
                        GithubProfileRepository githubRepository, PsychometricResultRepository resultRepository,
                        JobService jobService, NotificationService notificationService, FileStorageService storage,
                        ProfileService profileService, RecruiterStatusService recruiterStatusService) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyRepository = companyRepository;
        this.documentRepository = documentRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.categoryRepository = categoryRepository;
        this.skillRepository = skillRepository;
        this.analysisRepository = analysisRepository;
        this.githubRepository = githubRepository;
        this.resultRepository = resultRepository;
        this.jobService = jobService;
        this.notificationService = notificationService;
        this.storage = storage;
        this.profileService = profileService;
        this.recruiterStatusService = recruiterStatusService;
    }


    public record NameRequest(@NotBlank(message = "Le nom est obligatoire.") @Size(max = 100) String name) {
    }

    public record SkillRequest(@NotBlank(message = "Le nom est obligatoire.") @Size(max = 100) String name,
                               @Size(max = 40) String category, @Size(max = 500) String aliases) {
    }

    public record ReviewRequest(boolean approve, @Size(max = 500) String reason) {
    }

    // ------------------------------------------------------------------ statistiques

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("candidates", userRepository.countByRole(Role.CANDIDATE));
        stats.put("recruiters", userRepository.countByRoleAndActive(Role.RECRUITER, true));
        stats.put("pendingRecruiters", documentRepository.countByStatus(DocumentStatus.PENDING));
        stats.put("companies", companyRepository.count());
        stats.put("publishedJobs", jobRepository.countByStatus(JobStatus.PUBLISHED));
        stats.put("totalJobs", jobRepository.count());
        stats.put("applications", applicationRepository.count());
        stats.put("cvAnalyses", analysisRepository.countByStatus("COMPLETED"));
        stats.put("githubProfiles", githubRepository.countBySyncStatusIn(List.of("OK", "PARTIAL")));
        stats.put("assessmentsCompleted", resultRepository.countByStatus("COMPLETED"));

        Map<String, Long> appsByStatus = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) appsByStatus.put(s.name(), 0L);
        applicationRepository.countByStatusGlobal().forEach(row -> appsByStatus.put(((ApplicationStatus) row[0]).name(), (Long) row[1]));
        Map<String, Long> jobsByStatus = new LinkedHashMap<>();
        for (JobStatus s : JobStatus.values()) jobsByStatus.put(s.name(), jobRepository.countByStatus(s));

        // Inscriptions et candidatures par mois (6 derniers mois)
        YearMonth now = YearMonth.now();
        LocalDateTime since = now.minusMonths(5).atDay(1).atStartOfDay();
        List<User> recentUsers = userRepository.findCreatedSince(since);
        List<Application> recentApps = applicationRepository.findAppliedSince(since);
        List<Map<String, Object>> monthly = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("month", ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            m.put("candidates", recentUsers.stream().filter(u -> u.getRole() == Role.CANDIDATE && u.getCreatedAt() != null && YearMonth.from(u.getCreatedAt()).equals(ym)).count());
            m.put("recruiters", recentUsers.stream().filter(u -> u.getRole() == Role.RECRUITER && u.getCreatedAt() != null && YearMonth.from(u.getCreatedAt()).equals(ym)).count());
            m.put("applications", recentApps.stream().filter(a -> a.getAppliedAt() != null && YearMonth.from(a.getAppliedAt()).equals(ym)).count());
            monthly.add(m);
        }
        List<Map<String, Object>> topSkills = jobRepository.topSkills(JobStatus.PUBLISHED, PageRequest.of(0, 8)).stream()
                .map(row -> Map.<String, Object>of("skill", row[0], "jobs", row[1])).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("applicationsByStatus", appsByStatus);
        result.put("jobsByStatus", jobsByStatus);
        result.put("monthly", monthly);
        result.put("topSkills", topSkills);
        result.put("pendingVerifications", pendingVerifications().stream().limit(5).toList());
        result.put("recentUsers", userRepository.search(null, null, null, PageRequest.of(0, 6)).getContent().stream()
                .map(u -> userView(u)).toList());
        return result;
    }

    // ------------------------------------------------------------------ utilisateurs

    @Transactional(readOnly = true)
    public Map<String, Object> users(String role, Boolean active, String q, int page, int size) {
        Role r = Role.fromInput(role);
        Page<User> result = userRepository.search(r, active, q == null || q.isBlank() ? null : q.trim(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return Map.of("items", result.getContent().stream().map(u -> userView(u)).toList(),
                "total", result.getTotalElements(), "totalPages", result.getTotalPages(), "page", result.getNumber());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> userDetail(Long id) {
        User u = findUser(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", userView(u));
        if (u.getRole() == Role.CANDIDATE) {
            candidateRepository.findByUserId(id).ifPresent(c -> {
                m.put("candidate", Map.of("headline", Objects.toString(c.getHeadline(), ""), "phone", c.getPhone(),
                        "educationLevel", c.getEducationLevel().name(), "fieldOfStudy", c.getFieldOfStudy(),
                        "university", c.getUniversity(), "skills", c.getSkills().stream().map(Skill::getName).sorted().toList()));
                m.put("applications", applicationRepository.countByCandidateId(c.getId()));
            });
        } else if (u.getRole() == Role.RECRUITER) {
            recruiterRepository.findByUserId(id).ifPresent(r -> {
                m.put("recruiter", Map.of("jobTitle", r.getJobTitle(), "phone", r.getPhone(), "company", CompanyView.of(r.getCompany())));
                m.put("documents", documentRepository.findByRecruiterProfileIdOrderByIdDesc(r.getId()).stream().map(this::documentView).toList());
            });
        }
        return m;
    }

    /** Activation / désactivation (suppression logique : aucune donnée n'est effacée). */
    @Transactional
    public UserView setActive(Long id, boolean active) {
        User u = findUser(id);
        if (u.getId().equals(CurrentUser.id())) throw new ApiException(HttpStatus.CONFLICT, "You cannot deactivate your own account.");
        if (u.getRole() == Role.ADMIN && !active && userRepository.countByRoleAndActive(Role.ADMIN, true) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "At least one active administrator is required.");
        }
        if (u.getRole() == Role.RECRUITER && active) {
            boolean approved = recruiterRepository.findByUserId(id)
                    .map(r -> documentRepository.findByRecruiterProfileIdOrderByIdDesc(r.getId()).stream()
                            .anyMatch(d -> d.getStatus() == DocumentStatus.APPROVED))
                    .orElse(false);
            if (!approved) throw new ApiException(HttpStatus.CONFLICT, "Approve this recruiter's authorization document first (Verifications).");
        }
        u.setActive(active);
        userRepository.save(u);
        return userView(u);
    }

    // ------------------------------------------------------------------ vérification des recruteurs

    @Transactional(readOnly = true)
    public List<Map<String, Object>> pendingVerifications() {
        return documentRepository.findByStatusOrderByIdDesc(DocumentStatus.PENDING).stream().map(this::documentView).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> verifications(String status) {
        if (status == null || status.isBlank()) {
            return documentRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream().map(this::documentView).toList();
        }
        DocumentStatus s;
        try {
            s = DocumentStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Statut inconnu.");
        }
        return documentRepository.findByStatusOrderByIdDesc(s).stream().map(this::documentView).toList();
    }

    private Map<String, Object> documentView(CompanyAuthorizationDocument d) {
        RecruiterProfile r = d.getRecruiterProfile();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("status", d.getStatus().name());
        m.put("originalFilename", d.getOriginalFilename());
        m.put("fileSizeBytes", d.getFileSizeBytes());
        m.put("uploadedAt", d.getUploadedAt());
        m.put("reviewedAt", d.getReviewedAt());
        m.put("reviewedBy", d.getReviewedBy() == null ? null : d.getReviewedBy().getFullName());
        m.put("rejectionReason", d.getRejectionReason());
        m.put("recruiter", Map.of("userId", r.getUser().getId(), "fullName", r.getUser().getFullName(),
                "email", r.getUser().getEmail(), "jobTitle", r.getJobTitle(), "phone", r.getPhone(), "active", r.getUser().isActive(),
                "status", String.valueOf(recruiterStatusService.status(r.getUser()))));
        m.put("company", CompanyView.of(r.getCompany()));
        return m;
    }

    @Transactional
    public Map<String, Object> review(Long documentId, ReviewRequest req) {
        CompanyAuthorizationDocument d = documentRepository.findById(documentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document introuvable."));
        if (!req.approve() && (req.reason() == null || req.reason().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please give a reason for the rejection.");
        }
        User recruiter = d.getRecruiterProfile().getUser();
        d.setStatus(req.approve() ? DocumentStatus.APPROVED : DocumentStatus.REJECTED);
        d.setReviewedBy(profileService.currentUser());
        d.setReviewedAt(LocalDateTime.now());
        d.setRejectionReason(req.approve() ? null : req.reason().trim());
        documentRepository.save(d);
        recruiter.setActive(req.approve());
        userRepository.save(recruiter);
        notificationService.notify(recruiter, req.approve() ? "RECRUITER_APPROVED" : "RECRUITER_REJECTED",
                req.approve() ? "Your recruiter account is verified" : "Recruiter verification declined",
                req.approve() ? "Welcome to SkillUp! You can now publish job offers." : "Reason: " + req.reason().trim(),
                "/recruiter/dashboard");
        return documentView(d);
    }

    @Transactional(readOnly = true)
    public CandidateService.FileDownload document(Long id) {
        CompanyAuthorizationDocument d = documentRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document introuvable."));
        return new CandidateService.FileDownload(d.getOriginalFilename(), storage.read(d.getStoragePath()));
    }

    // ------------------------------------------------------------------ entreprises

    @Transactional(readOnly = true)
    public Map<String, Object> companies(String q, int page) {
        Page<Company> result = companyRepository.search(q == null || q.isBlank() ? null : q.trim(), PageRequest.of(Math.max(page, 0), 25));
        return Map.of("total", result.getTotalElements(), "totalPages", result.getTotalPages(),
                "items", result.getContent().stream().map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("company", CompanyView.of(c));
                    m.put("recruiters", recruiterRepository.countByCompanyId(c.getId()));
                    m.put("publishedJobs", jobRepository.countByCompanyIdAndStatus(c.getId(), JobStatus.PUBLISHED));
                    m.put("applications", applicationRepository.countForCompany(c.getId()));
                    return m;
                }).toList());
    }

    @Transactional
    public CompanyView updateCompany(Long id, RecruiterService.CompanyRequest req) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Entreprise introuvable."));
        companyRepository.findByNameIgnoreCase(req.name().trim()).filter(o -> !o.getId().equals(id)).ifPresent(x -> {
            throw new ApiException(HttpStatus.CONFLICT, "Une autre entreprise porte déjà ce nom.");
        });
        c.setName(req.name().trim());
        c.setAddress(req.address().trim());
        c.setWebsite(com.skillup.backend.validation.Validators.optionalUrl(req.website(), "Le site web"));
        c.setDescription(blank(req.description()));
        c.setIndustry(blank(req.industry()));
        c.setLogoUrl(com.skillup.backend.validation.Validators.optionalUrl(req.logoUrl(), "Le logo"));
        c.setCity(blank(req.city()));
        c.setCountry(blank(req.country()));
        c.setCompanySize(blank(req.companySize()));
        return CompanyView.of(companyRepository.save(c));
    }

    // ------------------------------------------------------------------ offres & candidatures

    @Transactional(readOnly = true)
    public Map<String, Object> jobs(String status, String q, int page) {
        JobStatus st = null;
        if (status != null && !status.isBlank()) {
            try {
                st = JobStatus.valueOf(status.toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Statut inconnu.");
            }
        }
        final JobStatus fst = st;
        String query = q == null ? null : q.trim().toLowerCase();
        Specification<JobOffer> spec = (root, cq, cb) -> {
            var p = cb.conjunction();
            if (fst != null) p = cb.and(p, cb.equal(root.get("status"), fst));
            if (query != null && !query.isEmpty()) {
                p = cb.and(p, cb.or(cb.like(cb.lower(root.get("title")), "%" + query + "%"),
                        cb.like(cb.lower(root.get("company").get("name")), "%" + query + "%")));
            }
            return p;
        };
        Page<JobOffer> result = jobRepository.findAll(spec, PageRequest.of(Math.max(page, 0), 25, Sort.by(Sort.Direction.DESC, "id")));
        return Map.of("total", result.getTotalElements(), "totalPages", result.getTotalPages(),
                "items", result.getContent().stream().map(j -> JobView.of(j, applicationRepository.countByJobOfferId(j.getId()))).toList());
    }

    @Transactional
    public JobView moderateJob(Long id, String action) {
        JobOffer job = jobService.find(id);
        jobService.transition(job, action);
        jobRepository.save(job);
        if ("archive".equalsIgnoreCase(action) || "close".equalsIgnoreCase(action)) {
            notificationService.notifyCompany(job.getCompany(), "JOB_MODERATED", "Job offer updated by SkillUp",
                    "An administrator set \"" + job.getTitle() + "\" to " + job.getStatus() + ".", "/recruiter/jobs");
        }
        return JobView.of(job, applicationRepository.countByJobOfferId(id));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> applications(int page) {
        Page<Application> result = applicationRepository.findAllRecent(PageRequest.of(Math.max(page, 0), 25));
        return Map.of("total", result.getTotalElements(), "totalPages", result.getTotalPages(),
                "items", result.getContent().stream().map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", a.getId());
                    m.put("candidateName", a.getCandidate().getUser().getFullName());
                    m.put("jobTitle", a.getJobOffer().getTitle());
                    m.put("company", a.getJobOffer().getCompany().getName());
                    m.put("status", a.getStatus().name());
                    m.put("matchScore", a.getMatchScore());
                    m.put("appliedAt", a.getAppliedAt());
                    return m;
                }).toList());
    }

    // ------------------------------------------------------------------ catégories & compétences

    @Transactional(readOnly = true)
    public List<Map<String, Object>> categories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "name", c.getName(), "jobs", jobRepository.countByCategoryId(c.getId())))
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> saveCategory(Long id, NameRequest r) {
        String name = r.name().trim();
        categoryRepository.findByNameIgnoreCase(name).filter(c -> !c.getId().equals(id)).ifPresent(x -> {
            throw new ApiException(HttpStatus.CONFLICT, "Cette catégorie existe déjà.");
        });
        JobCategory c = id == null ? new JobCategory() : categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Catégorie introuvable."));
        c.setName(name);
        categoryRepository.save(c);
        return categories();
    }

    @Transactional
    public List<Map<String, Object>> deleteCategory(Long id) {
        JobCategory c = categoryRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Catégorie introuvable."));
        if (jobRepository.countByCategoryId(id) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "This category is used by job offers: rename it instead of deleting it.");
        }
        categoryRepository.delete(c);
        return categories();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> skills() {
        return skillRepository.findAllByOrderByNameAsc().stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("category", s.getCategory());
            m.put("aliases", s.getAliases());
            m.put("jobs", jobRepository.countUsingSkill(s.getId()));
            m.put("candidates", skillRepository.countCandidateUsage(s.getId()));
            return m;
        }).toList();
    }

    @Transactional
    public List<Map<String, Object>> saveSkill(Long id, SkillRequest r) {
        String name = com.skillup.backend.validation.Validators.skillName(r.name());
        String category = r.category() == null || r.category().isBlank() ? "OTHER" : r.category().trim().toUpperCase();
        if (!List.of("LANGUAGE", "FRAMEWORK", "DATABASE", "TOOL", "CLOUD", "SOFT", "OTHER").contains(category)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Catégorie inconnue : LANGUAGE, FRAMEWORK, DATABASE, TOOL, CLOUD, SOFT ou OTHER.");
        }
        skillRepository.findByNameIgnoreCase(name).filter(s -> !s.getId().equals(id)).ifPresent(x -> {
            throw new ApiException(HttpStatus.CONFLICT, "Cette compétence existe déjà.");
        });
        Skill s = id == null ? new Skill() : skillRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Compétence introuvable."));
        s.setName(name);
        s.setCategory(category);
        s.setAliases(blank(r.aliases()) == null ? null : r.aliases().toLowerCase().replaceAll("\\s*,\\s*", ","));
        skillRepository.save(s);
        return skills();
    }

    @Transactional
    public List<Map<String, Object>> deleteSkill(Long id) {
        Skill s = skillRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Compétence introuvable."));
        if (jobRepository.countUsingSkill(id) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "This skill is required by job offers and cannot be deleted.");
        }
        if (skillRepository.countCandidateUsage(id) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "This skill is listed on candidate profiles and cannot be deleted. Rename it or add aliases instead.");
        }
        skillRepository.delete(s);
        return skills();
    }

    // ------------------------------------------------------------------

    private User findUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
    }

    private UserView userView(User u) {
        return UserView.of(u, companyName(u), recruiterStatusService.status(u));
    }

    private String companyName(User u) {
        if (u.getRole() != Role.RECRUITER) return null;
        return recruiterRepository.findByUserId(u.getId()).map(r -> r.getCompany().getName()).orElse(null);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
