package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.Views.CompanyView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecruiterService {

    private final ProfileService profileService;
    private final CompanyRepository companyRepository;
    private final RecruiterProfileRepository recruiterRepository;
    private final UserRepository userRepository;
    private final JobOfferRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationService applicationService;

    public RecruiterService(ProfileService profileService, CompanyRepository companyRepository,
                            RecruiterProfileRepository recruiterRepository, UserRepository userRepository,
                            JobOfferRepository jobRepository, ApplicationRepository applicationRepository,
                            ApplicationService applicationService) {
        this.profileService = profileService;
        this.companyRepository = companyRepository;
        this.recruiterRepository = recruiterRepository;
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.applicationService = applicationService;
    }

    public record CompanyRequest(
            @NotBlank(message = "Le nom de l'entreprise est obligatoire.") @Size(max = 150) String name,
            @NotBlank(message = "L'adresse est obligatoire.") @Size(max = 255) String address,
            @Size(max = 255) @Pattern(regexp = "^$|^https?://.+", message = "Le site web doit commencer par http(s)://") String website,
            @Size(max = 5000) String description, @Size(max = 100) String industry,
            @Size(max = 500) @Pattern(regexp = "^$|^https?://.+", message = "Le logo doit être une URL http(s)://") String logoUrl,
            @Size(max = 100) String city, @Size(max = 100) String country, @Size(max = 30) String companySize) {
    }

    public record RecruiterProfileRequest(
            @NotBlank(message = "Le nom complet est obligatoire.") @Size(max = 200) String fullName,
            @NotBlank(message = "Le poste est obligatoire.") @Size(max = 100) String jobTitle,
            @NotBlank(message = "Le téléphone est obligatoire.") @Size(max = 30) String phone) {
    }

    @Transactional(readOnly = true)
    public Map<String, Object> profile() {
        RecruiterProfile r = profileService.currentRecruiter();
        return Map.of("fullName", r.getUser().getFullName(), "email", r.getUser().getEmail(),
                "jobTitle", r.getJobTitle(), "phone", r.getPhone(),
                "company", CompanyView.of(r.getCompany()),
                "colleagues", recruiterRepository.findByCompanyId(r.getCompany().getId()).stream()
                        .filter(x -> !x.getId().equals(r.getId()))
                        .map(x -> Map.of("fullName", x.getUser().getFullName(), "jobTitle", x.getJobTitle())).toList());
    }

    @Transactional
    public Map<String, Object> updateProfile(RecruiterProfileRequest req) {
        RecruiterProfile r = profileService.currentRecruiter();
        String fullName = com.skillup.backend.validation.Validators.personName(req.fullName());
        String phone = com.skillup.backend.validation.Validators.tunisianPhone(req.phone());
        r.getUser().setFullName(fullName);
        userRepository.save(r.getUser());
        r.setJobTitle(req.jobTitle().trim());
        r.setPhone(phone);
        recruiterRepository.save(r);
        return profile();
    }

    @Transactional
    public CompanyView updateCompany(CompanyRequest req) {
        Company c = profileService.currentRecruiter().getCompany();
        String name = req.name().trim();
        companyRepository.findByNameIgnoreCase(name).filter(other -> !other.getId().equals(c.getId())).ifPresent(x -> {
            throw new ApiException(HttpStatus.CONFLICT, "Une autre entreprise porte déjà ce nom.");
        });
        c.setName(name);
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

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        RecruiterProfile r = profileService.currentRecruiter();
        Long companyId = r.getCompany().getId();
        List<JobOffer> jobs = jobRepository.findByCompanyIdAndStatusNotOrderByIdDesc(companyId, JobStatus.ARCHIVED);
        List<Application> apps = applicationRepository.searchForCompany(companyId, null, null, null);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) byStatus.put(s.name(), 0L);
        apps.forEach(a -> byStatus.merge(a.getStatus().name(), 1L, Long::sum));
        double avgScore = apps.stream().filter(a -> a.getMatchScore() != null).mapToDouble(Application::getMatchScore).average().orElse(0);
        long newThisWeek = apps.stream().filter(a -> a.getAppliedAt() != null && a.getAppliedAt().isAfter(LocalDateTime.now().minusDays(7))).count();

        // Candidatures par semaine (8 dernières semaines)
        List<Map<String, Object>> weekly = new ArrayList<>();
        LocalDate monday = LocalDate.now().with(java.time.DayOfWeek.MONDAY);
        for (int i = 7; i >= 0; i--) {
            LocalDate start = monday.minusWeeks(i);
            LocalDate end = start.plusWeeks(1);
            long count = apps.stream().filter(a -> a.getAppliedAt() != null
                    && !a.getAppliedAt().toLocalDate().isBefore(start) && a.getAppliedAt().toLocalDate().isBefore(end)).count();
            weekly.add(Map.of("week", start.getDayOfMonth() + " " + start.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH), "count", count));
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("activeJobs", jobs.stream().filter(j -> j.getStatus() == JobStatus.PUBLISHED).count());
        stats.put("draftJobs", jobs.stream().filter(j -> j.getStatus() == JobStatus.DRAFT).count());
        stats.put("closedJobs", jobs.stream().filter(j -> j.getStatus() == JobStatus.CLOSED).count());
        stats.put("totalApplications", apps.size());
        stats.put("newThisWeek", newThisWeek);
        stats.put("interviews", byStatus.get("INTERVIEW"));
        stats.put("hired", byStatus.get("HIRED"));
        stats.put("averageMatch", Math.round(avgScore * 10) / 10.0);
        stats.put("byStatus", byStatus);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("company", CompanyView.of(r.getCompany()));
        result.put("stats", stats);
        result.put("weekly", weekly);
        result.put("jobs", jobs.stream().limit(6).map(j -> {
            long count = apps.stream().filter(a -> a.getJobOffer().getId().equals(j.getId())).count();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", j.getId());
            m.put("title", j.getTitle());
            m.put("status", j.getStatus().name());
            m.put("location", j.isRemote() ? "Remote" : j.getLocation());
            m.put("contractType", j.getContractType().name());
            m.put("applicants", count);
            m.put("publishedAt", j.getPublishedAt());
            return m;
        }).toList());
        result.put("recentApplications", apps.stream().limit(6).map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("candidateName", a.getCandidate().getUser().getFullName());
            m.put("jobTitle", a.getJobOffer().getTitle());
            m.put("status", a.getStatus().name());
            m.put("matchScore", a.getMatchScore());
            m.put("appliedAt", a.getAppliedAt());
            return m;
        }).toList());
        result.put("topCandidates", apps.stream().filter(a -> a.getMatchScore() != null && !a.getStatus().isFinal())
                .sorted(Comparator.comparing(Application::getMatchScore).reversed()).limit(5).map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("applicationId", a.getId());
                    m.put("candidateName", a.getCandidate().getUser().getFullName());
                    m.put("headline", a.getCandidate().getHeadline());
                    m.put("jobTitle", a.getJobOffer().getTitle());
                    m.put("matchScore", a.getMatchScore());
                    return m;
                }).toList());
        return result;
    }

    /**
     * Recherche de candidats parmi ceux qui ont postulé à l'entreprise
     * (les profils ne sont jamais exposés aux entreprises auxquelles le candidat n'a pas postulé).
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> candidates(String q, String skill) {
        RecruiterProfile r = profileService.currentRecruiter();
        List<Application> apps = applicationRepository.searchForCompany(r.getCompany().getId(), null, null, null);
        Map<Long, List<Application>> byCandidate = apps.stream().collect(Collectors.groupingBy(a -> a.getCandidate().getId(), LinkedHashMap::new, Collectors.toList()));
        String query = q == null ? "" : q.trim().toLowerCase();
        String sk = skill == null ? "" : skill.trim().toLowerCase();
        List<Map<String, Object>> out = new ArrayList<>();
        for (List<Application> list : byCandidate.values()) {
            CandidateProfile c = list.get(0).getCandidate();
            List<String> skills = c.getSkills().stream().map(Skill::getName).sorted().toList();
            String name = c.getUser().getFullName();
            if (!query.isEmpty() && !(name.toLowerCase().contains(query)
                    || (c.getHeadline() != null && c.getHeadline().toLowerCase().contains(query))
                    || (c.getFieldOfStudy() != null && c.getFieldOfStudy().toLowerCase().contains(query)))) continue;
            if (!sk.isEmpty() && skills.stream().noneMatch(s -> s.toLowerCase().contains(sk))) continue;
            Application best = list.stream().max(Comparator.comparing(a -> a.getMatchScore() == null ? -1 : a.getMatchScore())).orElse(list.get(0));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("candidateId", c.getId());
            m.put("fullName", name);
            m.put("headline", c.getHeadline());
            m.put("city", c.getCity());
            m.put("educationLevel", c.getEducationLevel() == null ? null : c.getEducationLevel().name());
            m.put("fieldOfStudy", c.getFieldOfStudy());
            m.put("skills", skills);
            m.put("applications", list.size());
            m.put("bestMatch", best.getMatchScore());
            m.put("bestApplicationId", best.getId());
            m.put("latestStatus", list.get(0).getStatus().name());
            m.put("jobs", list.stream().map(a -> a.getJobOffer().getTitle()).distinct().toList());
            out.add(m);
        }
        return out;
    }

    public ApplicationService applications() {
        return applicationService;
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
