package com.skillup.backend.controller;

import com.skillup.backend.service.ApplicationService;
import com.skillup.backend.service.JobService;
import com.skillup.backend.service.RecruiterService;
import com.skillup.backend.service.Views.CompanyView;
import com.skillup.backend.service.Views.JobView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Espace recruteur — réservé au rôle RECRUITER ; tout est filtré sur l'entreprise du recruteur. */
@RestController
@RequestMapping("/api/recruiter")
public class RecruiterController {

    private final RecruiterService recruiters;
    private final JobService jobs;
    private final ApplicationService applications;

    public RecruiterController(RecruiterService recruiters, JobService jobs, ApplicationService applications) {
        this.recruiters = recruiters;
        this.jobs = jobs;
        this.applications = applications;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return recruiters.dashboard();
    }

    @GetMapping("/profile")
    public Map<String, Object> profile() {
        return recruiters.profile();
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@Valid @RequestBody RecruiterService.RecruiterProfileRequest body) {
        return recruiters.updateProfile(body);
    }

    @PutMapping("/company")
    public CompanyView updateCompany(@Valid @RequestBody RecruiterService.CompanyRequest body) {
        return recruiters.updateCompany(body);
    }

    // ---------------------------------------------------------------- offres

    @GetMapping("/jobs")
    public List<JobView> jobs(@RequestParam(defaultValue = "false") boolean includeArchived) {
        return jobs.recruiterJobs(includeArchived);
    }

    @GetMapping("/jobs/{id}")
    public JobView job(@PathVariable Long id) {
        return jobs.recruiterJob(id);
    }

    @PostMapping("/jobs")
    @ResponseStatus(HttpStatus.CREATED)
    public JobView create(@Valid @RequestBody JobService.JobRequest body) {
        return jobs.create(body);
    }

    @PutMapping("/jobs/{id}")
    public JobView update(@PathVariable Long id, @Valid @RequestBody JobService.JobRequest body) {
        return jobs.update(id, body);
    }

    public record ActionBody(String action) {
    }

    @PostMapping("/jobs/{id}/status")
    public JobView status(@PathVariable Long id, @RequestBody ActionBody body) {
        return jobs.changeStatus(id, body.action());
    }

    @DeleteMapping("/jobs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        jobs.delete(id);
    }

    // ---------------------------------------------------------------- candidatures

    @GetMapping("/applications")
    public List<Map<String, Object>> applications(@RequestParam(required = false) Long jobId,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(required = false) Double minScore) {
        return applications.companyApplications(jobId, status, q, minScore);
    }

    @GetMapping("/applications/{id}")
    public Map<String, Object> application(@PathVariable Long id) {
        return applications.recruiterDetail(id);
    }

    @PostMapping("/applications/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @Valid @RequestBody ApplicationService.StatusRequest body) {
        return applications.changeStatus(id, body);
    }

    @PutMapping("/applications/{id}/notes")
    public Map<String, Object> notes(@PathVariable Long id, @Valid @RequestBody ApplicationService.NotesRequest body) {
        return applications.updateNotes(id, body);
    }

    @PostMapping("/applications/{id}/analyze")
    public Map<String, Object> analyze(@PathVariable Long id) {
        return applications.reanalyze(id);
    }

    @GetMapping("/applications/{id}/cv")
    public ResponseEntity<byte[]> cv(@PathVariable Long id) {
        return Downloads.pdf(applications.recruiterCv(id));
    }

    @GetMapping("/applications/{id}/passport")
    public Map<String, Object> passport(@PathVariable Long id) {
        return applications.recruiterPassport(id);
    }

    @GetMapping("/applications/{id}/assessment")
    public Map<String, Object> assessment(@PathVariable Long id) {
        return applications.recruiterAssessment(id);
    }

    @GetMapping("/candidates")
    public List<Map<String, Object>> candidates(@RequestParam(required = false) String q,
                                                @RequestParam(required = false) String skill) {
        return recruiters.candidates(q, skill);
    }
}
