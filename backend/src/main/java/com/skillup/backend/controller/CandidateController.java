package com.skillup.backend.controller;

import com.skillup.backend.assessment.AssessmentService;
import com.skillup.backend.github.PassportService;
import com.skillup.backend.service.ApplicationService;
import com.skillup.backend.service.CandidateService;
import com.skillup.backend.service.Views.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/** Espace candidat — réservé au rôle CANDIDATE (SecurityConfig). */
@RestController
@RequestMapping("/api/candidate")
public class CandidateController {

    private final CandidateService candidates;
    private final ApplicationService applications;
    private final PassportService passports;
    private final AssessmentService assessments;

    public CandidateController(CandidateService candidates, ApplicationService applications,
                               PassportService passports, AssessmentService assessments) {
        this.candidates = candidates;
        this.applications = applications;
        this.passports = passports;
        this.assessments = assessments;
    }

    // ---------------------------------------------------------------- tableau de bord & profil

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return candidates.dashboard();
    }

    @GetMapping("/profile")
    public CandidateProfileView profile() {
        return candidates.profile();
    }

    @PutMapping("/profile")
    public CandidateProfileView updateProfile(@Valid @RequestBody CandidateService.ProfileUpdate body) {
        return candidates.updateProfile(body);
    }

    public record SkillsBody(List<String> skills) {
    }

    @PutMapping("/profile/skills")
    public List<String> skills(@RequestBody SkillsBody body) {
        return candidates.setSkills(body.skills());
    }

    @PostMapping("/profile/experiences")
    @ResponseStatus(HttpStatus.CREATED)
    public ExperienceView addExperience(@Valid @RequestBody CandidateService.ExperienceRequest body) {
        return candidates.addExperience(body);
    }

    @PutMapping("/profile/experiences/{id}")
    public ExperienceView updateExperience(@PathVariable Long id, @Valid @RequestBody CandidateService.ExperienceRequest body) {
        return candidates.updateExperience(id, body);
    }

    @DeleteMapping("/profile/experiences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExperience(@PathVariable Long id) {
        candidates.deleteExperience(id);
    }

    @PostMapping("/profile/educations")
    @ResponseStatus(HttpStatus.CREATED)
    public EducationView addEducation(@Valid @RequestBody CandidateService.EducationRequest body) {
        return candidates.addEducation(body);
    }

    @PutMapping("/profile/educations/{id}")
    public EducationView updateEducation(@PathVariable Long id, @Valid @RequestBody CandidateService.EducationRequest body) {
        return candidates.updateEducation(id, body);
    }

    @DeleteMapping("/profile/educations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEducation(@PathVariable Long id) {
        candidates.deleteEducation(id);
    }

    @PostMapping("/profile/languages")
    @ResponseStatus(HttpStatus.CREATED)
    public LanguageView addLanguage(@Valid @RequestBody CandidateService.LanguageRequest body) {
        return candidates.addLanguage(body);
    }

    @PutMapping("/profile/languages/{id}")
    public LanguageView updateLanguage(@PathVariable Long id, @Valid @RequestBody CandidateService.LanguageRequest body) {
        return candidates.updateLanguage(id, body);
    }

    @DeleteMapping("/profile/languages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLanguage(@PathVariable Long id) {
        candidates.deleteLanguage(id);
    }

    // ---------------------------------------------------------------- CV & ATS

    @GetMapping("/cvs")
    public List<CvView> cvs() {
        return candidates.cvs();
    }

    @PostMapping(value = "/cvs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CvView upload(@RequestParam("file") MultipartFile file, @RequestParam(required = false) Long replaceId) {
        return candidates.uploadCv(file, replaceId);
    }

    @PutMapping("/cvs/{id}/primary")
    public List<CvView> primary(@PathVariable Long id) {
        return candidates.setPrimaryCv(id);
    }

    @PostMapping("/cvs/{id}/analyze")
    public CvView analyze(@PathVariable Long id) {
        return candidates.reanalyzeCv(id);
    }

    @DeleteMapping("/cvs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCv(@PathVariable Long id) {
        candidates.deleteCv(id);
    }

    @GetMapping("/cvs/{id}/file")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        return Downloads.pdf(candidates.downloadCv(id));
    }

    // ---------------------------------------------------------------- offres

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
                                    @RequestParam(defaultValue = "10") int size) {
        return candidates.jobs(q, categoryId, contractType, experienceLevel, remote, location, skill, sort, page, size);
    }

    @GetMapping("/jobs/{id}")
    public Map<String, Object> job(@PathVariable Long id) {
        return candidates.jobDetail(id);
    }

    @PostMapping("/jobs/{id}/save")
    public Map<String, Boolean> toggleSave(@PathVariable Long id) {
        return Map.of("saved", candidates.toggleSaved(id));
    }

    @GetMapping("/saved-jobs")
    public List<Map<String, Object>> savedJobs() {
        return candidates.savedJobs();
    }

    @GetMapping("/recommendations")
    public List<Map<String, Object>> recommendations(@RequestParam(defaultValue = "6") int limit) {
        return candidates.recommendations(Math.min(Math.max(limit, 1), 20));
    }

    @PostMapping("/jobs/{id}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> apply(@PathVariable Long id, @Valid @RequestBody(required = false) ApplicationService.ApplyRequest body) {
        return applications.apply(id, body);
    }

    // ---------------------------------------------------------------- candidatures

    @GetMapping("/applications")
    public List<Map<String, Object>> myApplications() {
        return applications.mine();
    }

    @GetMapping("/applications/{id}")
    public Map<String, Object> application(@PathVariable Long id) {
        return applications.mineDetail(id);
    }

    @PostMapping("/applications/{id}/withdraw")
    public Map<String, Object> withdraw(@PathVariable Long id) {
        return applications.withdraw(id);
    }

    // ---------------------------------------------------------------- GitHub & Digital Skill Passport

    public record GithubConnect(String username) {
    }

    @PostMapping("/github/connect")
    public Map<String, Object> connect(@RequestBody GithubConnect body) {
        return passports.connect(body.username());
    }

    @PostMapping("/github/sync")
    public Map<String, Object> sync() {
        return passports.sync();
    }

    @DeleteMapping("/github")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect() {
        passports.disconnect();
    }

    @GetMapping("/passport")
    public Map<String, Object> passport() {
        return passports.ownerView();
    }

    @PutMapping("/passport/settings")
    public Map<String, Object> passportSettings(@RequestBody PassportService.SharingSettings body) {
        return passports.updateSettings(body);
    }

    public record GrantBody(Long companyId, boolean granted) {
    }

    @PostMapping("/passport/grants")
    public Map<String, Object> passportGrant(@RequestBody GrantBody body) {
        return passports.grant(body.companyId(), "PASSPORT", body.granted());
    }

    // ---------------------------------------------------------------- auto-évaluation

    @GetMapping("/assessment")
    public Map<String, Object> assessment() {
        return assessments.overview();
    }

    public record StartBody(boolean consent) {
    }

    @PostMapping("/assessment/start")
    public Map<String, Object> start(@RequestBody StartBody body) {
        return assessments.start(body.consent());
    }

    @GetMapping("/assessment/{id}")
    public Map<String, Object> attempt(@PathVariable Long id) {
        return assessments.result(id);
    }

    @PutMapping("/assessment/{id}/progress")
    public Map<String, Object> progress(@PathVariable Long id, @Valid @RequestBody AssessmentService.AnswersRequest body) {
        return assessments.saveProgress(id, body);
    }

    @PostMapping("/assessment/{id}/submit")
    public Map<String, Object> submit(@PathVariable Long id, @Valid @RequestBody AssessmentService.AnswersRequest body) {
        return assessments.submit(id, body);
    }

    @DeleteMapping("/assessment/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssessment(@PathVariable Long id) {
        assessments.delete(id);
    }

    @PostMapping("/assessment/grants")
    public Map<String, Object> assessmentGrant(@RequestBody GrantBody body) {
        return assessments.share(body.companyId(), body.granted());
    }
}
