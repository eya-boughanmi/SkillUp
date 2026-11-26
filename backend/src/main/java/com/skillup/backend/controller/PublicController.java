package com.skillup.backend.controller;

import com.skillup.backend.github.PassportService;
import com.skillup.backend.model.JobStatus;
import com.skillup.backend.model.Role;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.JobService;
import com.skillup.backend.service.SkillService;
import com.skillup.backend.service.Views.IdName;
import com.skillup.backend.service.Views.JobView;
import com.skillup.backend.service.Views.SkillView;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Données publiques : offres publiées, référentiels, statistiques, passeport partagé par lien. */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final JobService jobService;
    private final SkillService skillService;
    private final JobCategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final JobOfferRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final PassportService passportService;

    public PublicController(JobService jobService, SkillService skillService, JobCategoryRepository categoryRepository,
                            UserRepository userRepository, CompanyRepository companyRepository,
                            JobOfferRepository jobRepository, ApplicationRepository applicationRepository,
                            PassportService passportService) {
        this.jobService = jobService;
        this.skillService = skillService;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.passportService = passportService;
    }

    @GetMapping("/jobs")
    public Map<String, Object> jobs(@RequestParam(required = false) String q,
                                    @RequestParam(required = false) Long categoryId,
                                    @RequestParam(required = false) String contractType,
                                    @RequestParam(required = false) String experienceLevel,
                                    @RequestParam(required = false) Boolean remote,
                                    @RequestParam(required = false) String location,
                                    @RequestParam(required = false) String skill,
                                    @RequestParam(required = false) String sort,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "12") int size) {
        return jobService.searchPublished(q, categoryId, contractType, experienceLevel, remote, location, skill, sort, page, size);
    }

    @GetMapping("/jobs/featured")
    public List<JobView> featured() {
        return jobService.featured();
    }

    @GetMapping("/jobs/{id}")
    public JobView job(@PathVariable Long id) {
        return jobService.publishedJob(id);
    }

    @GetMapping("/categories")
    @Transactional(readOnly = true)
    public List<IdName> categories() {
        return categoryRepository.findAllByOrderByNameAsc().stream().map(c -> new IdName(c.getId(), c.getName())).toList();
    }

    @GetMapping("/skills")
    public List<SkillView> skills() {
        return skillService.all().stream().map(SkillView::of).toList();
    }

    @GetMapping("/stats")
    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        return Map.of(
                "candidates", userRepository.countByRoleAndActive(Role.CANDIDATE, true),
                "companies", companyRepository.count(),
                "publishedJobs", jobRepository.countByStatus(JobStatus.PUBLISHED),
                "applications", applicationRepository.count());
    }

    @GetMapping("/passports/{token}")
    public Map<String, Object> passport(@PathVariable String token) {
        return passportService.publicView(token);
    }
}
