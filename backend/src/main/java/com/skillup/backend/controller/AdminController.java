package com.skillup.backend.controller;

import com.skillup.backend.assessment.AssessmentService;
import com.skillup.backend.service.AdminService;
import com.skillup.backend.service.RecruiterService;
import com.skillup.backend.service.Views.CompanyView;
import com.skillup.backend.service.Views.JobView;
import com.skillup.backend.service.Views.UserView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Administration — réservée au rôle ADMIN. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService admin;
    private final AssessmentService assessments;

    public AdminController(AdminService admin, AssessmentService assessments) {
        this.admin = admin;
        this.assessments = assessments;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return admin.dashboard();
    }

    // ---------------------------------------------------------------- comptes

    @GetMapping("/users")
    public Map<String, Object> users(@RequestParam(required = false) String role,
                                     @RequestParam(required = false) Boolean active,
                                     @RequestParam(required = false) String q,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return admin.users(role, active, q, page, size);
    }

    @GetMapping("/users/{id}")
    public Map<String, Object> user(@PathVariable Long id) {
        return admin.userDetail(id);
    }

    public record ActiveBody(boolean active) {
    }

    @PutMapping("/users/{id}/active")
    public UserView setActive(@PathVariable Long id, @RequestBody ActiveBody body) {
        return admin.setActive(id, body.active());
    }

    // ---------------------------------------------------------------- vérification recruteurs

    @GetMapping("/verifications")
    public List<Map<String, Object>> verifications(@RequestParam(required = false) String status) {
        return admin.verifications(status);
    }

    @PostMapping("/verifications/{id}/review")
    public Map<String, Object> review(@PathVariable Long id, @Valid @RequestBody AdminService.ReviewRequest body) {
        return admin.review(id, body);
    }

    @GetMapping("/verifications/{id}/document")
    public ResponseEntity<byte[]> document(@PathVariable Long id) {
        return Downloads.pdf(admin.document(id));
    }

    // ---------------------------------------------------------------- entreprises, offres, candidatures

    @GetMapping("/companies")
    public Map<String, Object> companies(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page) {
        return admin.companies(q, page);
    }

    @PutMapping("/companies/{id}")
    public CompanyView updateCompany(@PathVariable Long id, @Valid @RequestBody RecruiterService.CompanyRequest body) {
        return admin.updateCompany(id, body);
    }

    @GetMapping("/jobs")
    public Map<String, Object> jobs(@RequestParam(required = false) String status, @RequestParam(required = false) String q,
                                    @RequestParam(defaultValue = "0") int page) {
        return admin.jobs(status, q, page);
    }

    public record ActionBody(String action) {
    }

    @PostMapping("/jobs/{id}/status")
    public JobView moderate(@PathVariable Long id, @RequestBody ActionBody body) {
        return admin.moderateJob(id, body.action());
    }

    @GetMapping("/applications")
    public Map<String, Object> applications(@RequestParam(defaultValue = "0") int page) {
        return admin.applications(page);
    }

    // ---------------------------------------------------------------- référentiels

    @GetMapping("/categories")
    public List<Map<String, Object>> categories() {
        return admin.categories();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Map<String, Object>> createCategory(@Valid @RequestBody AdminService.NameRequest body) {
        return admin.saveCategory(null, body);
    }

    @PutMapping("/categories/{id}")
    public List<Map<String, Object>> updateCategory(@PathVariable Long id, @Valid @RequestBody AdminService.NameRequest body) {
        return admin.saveCategory(id, body);
    }

    @DeleteMapping("/categories/{id}")
    public List<Map<String, Object>> deleteCategory(@PathVariable Long id) {
        return admin.deleteCategory(id);
    }

    @GetMapping("/skills")
    public List<Map<String, Object>> skills() {
        return admin.skills();
    }

    @PostMapping("/skills")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Map<String, Object>> createSkill(@Valid @RequestBody AdminService.SkillRequest body) {
        return admin.saveSkill(null, body);
    }

    @PutMapping("/skills/{id}")
    public List<Map<String, Object>> updateSkill(@PathVariable Long id, @Valid @RequestBody AdminService.SkillRequest body) {
        return admin.saveSkill(id, body);
    }

    @DeleteMapping("/skills/{id}")
    public List<Map<String, Object>> deleteSkill(@PathVariable Long id) {
        return admin.deleteSkill(id);
    }

    // ---------------------------------------------------------------- auto-évaluation

    @GetMapping("/assessment")
    public Map<String, Object> assessment() {
        return assessments.adminOverview();
    }

    @PutMapping("/assessment/tests/{id}")
    public Map<String, Object> updateTest(@PathVariable Long id, @Valid @RequestBody AssessmentService.TestRequest body) {
        return assessments.updateTest(id, body);
    }

    @PostMapping("/assessment/tests/{testId}/dimensions")
    public Map<String, Object> createDimension(@PathVariable Long testId, @Valid @RequestBody AssessmentService.DimensionRequest body) {
        return assessments.saveDimension(testId, null, body);
    }

    @PutMapping("/assessment/tests/{testId}/dimensions/{id}")
    public Map<String, Object> updateDimension(@PathVariable Long testId, @PathVariable Long id,
                                               @Valid @RequestBody AssessmentService.DimensionRequest body) {
        return assessments.saveDimension(testId, id, body);
    }

    @PostMapping("/assessment/tests/{testId}/questions")
    public Map<String, Object> createQuestion(@PathVariable Long testId, @Valid @RequestBody AssessmentService.QuestionRequest body) {
        return assessments.saveQuestion(testId, null, body);
    }

    @PutMapping("/assessment/tests/{testId}/questions/{id}")
    public Map<String, Object> updateQuestion(@PathVariable Long testId, @PathVariable Long id,
                                              @Valid @RequestBody AssessmentService.QuestionRequest body) {
        return assessments.saveQuestion(testId, id, body);
    }

    @PutMapping("/assessment/questions/{id}/active")
    public Map<String, Object> questionActive(@PathVariable Long id, @RequestBody ActiveBody body) {
        return assessments.setQuestionActive(id, body.active());
    }

    @GetMapping("/assessment/results")
    public Map<String, Object> results(@RequestParam(defaultValue = "0") int page) {
        return assessments.adminResults(page);
    }

    @DeleteMapping("/assessment/results/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResult(@PathVariable Long id) {
        assessments.adminDeleteResult(id);
    }
}
