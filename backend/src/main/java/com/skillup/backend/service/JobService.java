package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.ApplicationRepository;
import com.skillup.backend.repository.JobCategoryRepository;
import com.skillup.backend.repository.JobOfferRepository;
import com.skillup.backend.service.Views.JobView;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class JobService {

    private final JobOfferRepository jobRepository;
    private final JobCategoryRepository categoryRepository;
    private final ApplicationRepository applicationRepository;
    private final SkillService skillService;
    private final ProfileService profileService;

    public JobService(JobOfferRepository jobRepository, JobCategoryRepository categoryRepository,
                      ApplicationRepository applicationRepository, SkillService skillService,
                      ProfileService profileService) {
        this.jobRepository = jobRepository;
        this.categoryRepository = categoryRepository;
        this.applicationRepository = applicationRepository;
        this.skillService = skillService;
        this.profileService = profileService;
    }

    public record JobRequest(
            @NotBlank(message = "Le titre est obligatoire.") @Size(max = 200, message = "Titre : 200 caractères maximum.") String title,
            @NotBlank(message = "La description est obligatoire.") @Size(max = 20000) String description,
            @Size(max = 20000) String requirements,
            @Size(max = 100, message = "Lieu : 100 caractères maximum.") String location,
            Boolean remote,
            @NotBlank(message = "Le type de contrat est obligatoire.") String contractType,
            String experienceLevel,
            @Min(value = 0, message = "Les années d'expérience doivent être positives.") @Max(50) Integer minYearsExperience,
            String educationLevel,
            @PositiveOrZero(message = "Salaire minimum invalide.") Double salaryMin,
            @PositiveOrZero(message = "Salaire maximum invalide.") Double salaryMax,
            @Size(max = 3) String salaryCurrency,
            String salaryPeriod,
            Long categoryId,
            LocalDate applicationDeadline,
            List<String> skills,
            Boolean publish) {
    }

    // ------------------------------------------------------------------
    // Public / candidat : recherche des offres publiées
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> searchPublished(String q, Long categoryId, String contractType, String experienceLevel,
                                               Boolean remote, String location, String skill, String sort,
                                               int page, int size) {
        Specification<JobOffer> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("status"), JobStatus.PUBLISHED));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                var company = root.join("company", JoinType.LEFT);
                p.add(cb.or(cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like),
                        cb.like(cb.lower(company.get("name")), like)));
            }
            if (categoryId != null) p.add(cb.equal(root.get("category").get("id"), categoryId));
            ContractType ct = ContractType.fromInput(contractType);
            if (ct != null) p.add(cb.equal(root.get("contractType"), ct));
            ExperienceLevel el = ExperienceLevel.fromInput(experienceLevel);
            if (el != null) p.add(cb.equal(root.get("experienceLevel"), el));
            if (remote != null) p.add(cb.equal(root.get("remote"), remote));
            if (location != null && !location.isBlank()) {
                p.add(cb.like(cb.lower(root.get("location")), "%" + location.trim().toLowerCase() + "%"));
            }
            if (skill != null && !skill.isBlank()) {
                var skills = root.join("skills", JoinType.INNER);
                p.add(cb.equal(cb.lower(skills.get("name")), skill.trim().toLowerCase()));
                query.distinct(true);
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Sort order = switch (sort == null ? "" : sort) {
            case "salary" -> Sort.by(Sort.Direction.DESC, "salaryMax");
            case "deadline" -> Sort.by(Sort.Direction.ASC, "applicationDeadline");
            default -> Sort.by(Sort.Direction.DESC, "publishedAt").and(Sort.by(Sort.Direction.DESC, "id"));
        };
        Page<JobOffer> result = jobRepository.findAll(spec,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), order));
        List<JobView> items = result.getContent().stream()
                .map(j -> JobView.of(j, applicationRepository.countByJobOfferId(j.getId())))
                .toList();
        return Map.of("items", items, "total", result.getTotalElements(), "page", result.getNumber(),
                "totalPages", result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public JobView publishedJob(Long id) {
        JobOffer job = find(id);
        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Cette offre n'est pas disponible.");
        }
        return JobView.of(job, applicationRepository.countByJobOfferId(id));
    }

    @Transactional(readOnly = true)
    public List<JobView> featured() {
        return jobRepository.findTop6ByStatusOrderByPublishedAtDesc(JobStatus.PUBLISHED).stream()
                .map(j -> JobView.of(j, applicationRepository.countByJobOfferId(j.getId())))
                .toList();
    }

    public JobOffer find(Long id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable."));
    }

    // ------------------------------------------------------------------
    // Recruteur : offres de SON entreprise uniquement
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<JobView> recruiterJobs(boolean includeArchived) {
        RecruiterProfile recruiter = profileService.currentRecruiter();
        Long companyId = recruiter.getCompany().getId();
        Specification<JobOffer> byCompany = (r, q, cb) -> cb.equal(r.get("company").get("id"), companyId);
        List<JobOffer> jobs = includeArchived
                ? jobRepository.findAll(byCompany, Sort.by(Sort.Direction.DESC, "id"))
                : jobRepository.findByCompanyIdAndStatusNotOrderByIdDesc(companyId, JobStatus.ARCHIVED);
        return jobs.stream().map(j -> JobView.of(j, applicationRepository.countByJobOfferId(j.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public JobView recruiterJob(Long id) {
        JobOffer job = ownedJob(id);
        return JobView.of(job, applicationRepository.countByJobOfferId(id));
    }

    @Transactional
    public JobView create(JobRequest request) {
        RecruiterProfile recruiter = profileService.currentRecruiter();
        JobOffer job = new JobOffer();
        job.setCompany(recruiter.getCompany());
        job.setPostedBy(recruiter);
        apply(job, request);
        job.setStatus(JobStatus.DRAFT);
        if (Boolean.TRUE.equals(request.publish())) {
            publish(job);
        }
        job = jobRepository.save(job);
        return JobView.of(job, 0L);
    }

    @Transactional
    public JobView update(Long id, JobRequest request) {
        JobOffer job = ownedJob(id);
        if (job.getStatus() == JobStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, "Une offre archivée ne peut plus être modifiée.");
        }
        apply(job, request);
        return JobView.of(jobRepository.save(job), applicationRepository.countByJobOfferId(id));
    }

    /** Actions : publish | close | reopen | archive | draft */
    @Transactional
    public JobView changeStatus(Long id, String action) {
        JobOffer job = ownedJob(id);
        transition(job, action);
        return JobView.of(jobRepository.save(job), applicationRepository.countByJobOfferId(id));
    }

    /** Transition contrôlée, partagée avec l'administration. */
    public void transition(JobOffer job, String action) {
        JobStatus current = job.getStatus();
        switch (action == null ? "" : action.toLowerCase()) {
            case "publish", "reopen" -> {
                if (current == JobStatus.ARCHIVED) {
                    throw new ApiException(HttpStatus.CONFLICT, "Une offre archivée ne peut pas être republiée.");
                }
                publish(job);
            }
            case "close" -> {
                if (current != JobStatus.PUBLISHED) {
                    throw new ApiException(HttpStatus.CONFLICT, "Seule une offre publiée peut être clôturée.");
                }
                job.setStatus(JobStatus.CLOSED);
            }
            case "archive" -> job.setStatus(JobStatus.ARCHIVED);
            case "draft" -> {
                if (current != JobStatus.PUBLISHED && current != JobStatus.CLOSED) {
                    throw new ApiException(HttpStatus.CONFLICT, "Transition impossible.");
                }
                job.setStatus(JobStatus.DRAFT);
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Action inconnue : publish, close, reopen, archive ou draft.");
        }
    }

    /** Suppression définitive : uniquement un brouillon sans candidature. Sinon -> archivage. */
    @Transactional
    public void delete(Long id) {
        JobOffer job = ownedJob(id);
        if (job.getStatus() != JobStatus.DRAFT || applicationRepository.countByJobOfferId(id) > 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Seul un brouillon sans candidature peut être supprimé. Archivez cette offre à la place.");
        }
        jobRepository.delete(job);
    }

    public JobOffer ownedJob(Long id) {
        RecruiterProfile recruiter = profileService.currentRecruiter();
        JobOffer job = find(id);
        if (!job.getCompany().getId().equals(recruiter.getCompany().getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Offre introuvable.");
        }
        return job;
    }

    private void publish(JobOffer job) {
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La date limite est déjà passée : modifiez-la avant de publier.");
        }
        job.setStatus(JobStatus.PUBLISHED);
        if (job.getPublishedAt() == null) job.setPublishedAt(LocalDateTime.now());
    }

    private void apply(JobOffer job, JobRequest r) {
        ContractType contract = ContractType.fromInput(r.contractType());
        if (contract == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Type de contrat invalide : FULL_TIME, PART_TIME, CONTRACT ou INTERNSHIP.");
        }
        if (r.salaryMin() != null && r.salaryMax() != null && r.salaryMax() < r.salaryMin()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le salaire maximum doit être supérieur au minimum.");
        }
        boolean remote = Boolean.TRUE.equals(r.remote());
        if (!remote && (r.location() == null || r.location().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Indiquez un lieu ou cochez « Remote ».");
        }
        if (r.salaryCurrency() != null && !r.salaryCurrency().isBlank() && !r.salaryCurrency().trim().matches("(?i)^[a-z]{3}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La devise doit être un code de 3 lettres (TND, EUR, USD...).");
        }
        if ((r.salaryMin() != null || r.salaryMax() != null) && (r.salaryCurrency() == null || r.salaryCurrency().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Indiquez la devise du salaire.");
        }
        boolean deadlineChanged = !java.util.Objects.equals(r.applicationDeadline(), job.getApplicationDeadline());
        if (deadlineChanged && r.applicationDeadline() != null && r.applicationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La date limite de candidature ne peut pas être dans le passé.");
        }
        String period = r.salaryPeriod() == null || r.salaryPeriod().isBlank() ? null : r.salaryPeriod().trim().toUpperCase();
        if (period != null && !period.equals("MONTH") && !period.equals("YEAR")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Période de salaire : MONTH ou YEAR.");
        }
        job.setTitle(r.title().trim());
        job.setDescription(r.description().trim());
        job.setRequirements(blankToNull(r.requirements()));
        job.setLocation(blankToNull(r.location()));
        job.setRemote(remote);
        job.setContractType(contract);
        job.setExperienceLevel(ExperienceLevel.fromInput(r.experienceLevel()));
        job.setMinYearsExperience(r.minYearsExperience());
        job.setEducationLevel(EducationLevel.fromInput(r.educationLevel()));
        job.setSalaryMin(r.salaryMin());
        job.setSalaryMax(r.salaryMax());
        job.setSalaryCurrency(r.salaryCurrency() == null || r.salaryCurrency().isBlank() ? null : r.salaryCurrency().trim().toUpperCase());
        job.setSalaryPeriod(period);
        job.setApplicationDeadline(r.applicationDeadline());
        job.setCategory(r.categoryId() == null ? null : categoryRepository.findById(r.categoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Catégorie inconnue.")));
        job.getSkills().clear();
        job.getSkills().addAll(skillService.resolve(r.skills()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
