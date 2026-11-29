package com.skillup.backend.service;

import com.skillup.backend.assessment.AssessmentService;
import com.skillup.backend.ats.AtsService;
import com.skillup.backend.config.Json;
import com.skillup.backend.exception.ApiException;
import com.skillup.backend.github.PassportService;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.Views.HistoryView;
import com.skillup.backend.service.Views.JobView;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class ApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationService.class);

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final JobMatchRepository matchRepository;
    private final CvRepository cvRepository;
    private final CvAnalysisRepository analysisRepository;
    private final ProfileService profileService;
    private final JobService jobService;
    private final CandidateService candidateService;
    private final AtsService atsService;
    private final PassportService passportService;
    private final AssessmentService assessmentService;
    private final NotificationService notificationService;
    private final FileStorageService storage;
    private final Json json;

    public ApplicationService(ApplicationRepository applicationRepository, ApplicationStatusHistoryRepository historyRepository,
                              JobMatchRepository matchRepository, CvRepository cvRepository, CvAnalysisRepository analysisRepository,
                              ProfileService profileService, JobService jobService, CandidateService candidateService,
                              AtsService atsService, PassportService passportService, AssessmentService assessmentService,
                              NotificationService notificationService, FileStorageService storage, Json json) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.matchRepository = matchRepository;
        this.cvRepository = cvRepository;
        this.analysisRepository = analysisRepository;
        this.profileService = profileService;
        this.jobService = jobService;
        this.candidateService = candidateService;
        this.atsService = atsService;
        this.passportService = passportService;
        this.assessmentService = assessmentService;
        this.notificationService = notificationService;
        this.storage = storage;
        this.json = json;
    }

    public record ApplyRequest(Long cvId, @Size(max = 5000, message = "Lettre de motivation : 5000 caractères maximum.") String coverLetter,
                               Boolean sharePassport, Boolean shareAssessment) {
    }

    public record StatusRequest(String status, @Size(max = 500) String note) {
    }

    public record NotesRequest(@Size(max = 10000) String notes) {
    }

    // ==================================================================
    // Candidat
    // ==================================================================

    @Transactional
    public Map<String, Object> apply(Long jobId, ApplyRequest r) {
        CandidateProfile candidate = profileService.currentCandidate();
        JobOffer job = jobService.find(jobId);
        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, "This job offer is no longer accepting applications.");
        }
        if (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "The application deadline for this offer has passed.");
        }
        if (applicationRepository.existsByJobOfferIdAndCandidateId(jobId, candidate.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "You have already applied to this job.");
        }
        Cv cv = r != null && r.cvId() != null ? candidateService.ownedCv(r.cvId())
                : cvRepository.findFirstByCandidateIdAndPrimaryTrueAndArchivedFalse(candidate.getId()).orElse(null);

        Application a = new Application();
        a.setJobOffer(job);
        a.setCandidate(candidate);
        a.setCv(cv);
        a.setCoverLetter(r == null || r.coverLetter() == null || r.coverLetter().isBlank() ? null : r.coverLetter().trim());
        a.setStatus(ApplicationStatus.APPLIED);
        a = applicationRepository.save(a);
        record(a, null, ApplicationStatus.APPLIED, profileService.currentUser(), "Application submitted");

        // Consentements optionnels donnés au moment de postuler
        if (r != null && Boolean.TRUE.equals(r.sharePassport())) {
            passportService.setGrant(candidate, job.getCompany().getId(), "PASSPORT", true);
        }
        if (r != null && Boolean.TRUE.equals(r.shareAssessment())) {
            passportService.setGrant(candidate, job.getCompany().getId(), "ASSESSMENT", true);
        }

        // L'analyse ATS ne doit jamais empêcher une candidature
        try {
            JobMatch m = atsService.match(a);
            Map<String, Object> gh = passportService.jobMatch(candidate, job);
            if (gh != null) {
                m.setGithubMatchScore(gh.get("score") instanceof Double d ? d : null);
                m.setGithubBreakdown(json.write(gh));
                matchRepository.save(m);
            }
            applicationRepository.save(a);
        } catch (RuntimeException ex) {
            log.warn("Analyse ATS impossible pour la candidature {} : {}", a.getId(), ex.getMessage());
        }

        notificationService.notifyCompany(job.getCompany(), "APPLICATION_RECEIVED", "New application: " + job.getTitle(),
                candidate.getUser().getFullName() + " applied to \"" + job.getTitle() + "\".", "/recruiter/applications/" + a.getId());
        notificationService.notify(candidate.getUser(), "APPLICATION_SENT", "Application sent",
                "Your application to \"" + job.getTitle() + "\" at " + job.getCompany().getName() + " was sent.",
                "/candidate/applications");
        return candidateView(a);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> mine() {
        CandidateProfile candidate = profileService.currentCandidate();
        return applicationRepository.findByCandidateIdOrderByIdDesc(candidate.getId()).stream().map(this::candidateView).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> mineDetail(Long id) {
        return candidateView(ownedByCandidate(id));
    }

    @Transactional
    public Map<String, Object> withdraw(Long id) {
        Application a = ownedByCandidate(id);
        if (a.getStatus().isFinal()) {
            throw new ApiException(HttpStatus.CONFLICT, "This application can no longer be withdrawn.");
        }
        ApplicationStatus from = a.getStatus();
        a.setStatus(ApplicationStatus.WITHDRAWN);
        applicationRepository.save(a);
        record(a, from, ApplicationStatus.WITHDRAWN, profileService.currentUser(), "Withdrawn by the candidate");
        notificationService.notifyCompany(a.getJobOffer().getCompany(), "APPLICATION_WITHDRAWN", "Application withdrawn",
                a.getCandidate().getUser().getFullName() + " withdrew their application to \"" + a.getJobOffer().getTitle() + "\".",
                "/recruiter/applications/" + a.getId());
        return candidateView(a);
    }

    private Map<String, Object> candidateView(Application a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("status", a.getStatus().name());
        m.put("appliedAt", a.getAppliedAt());
        m.put("updatedAt", a.getUpdatedAt());
        m.put("matchScore", a.getMatchScore());
        m.put("coverLetter", a.getCoverLetter());
        m.put("cv", a.getCv() == null ? null : Map.of("id", a.getCv().getId(), "filename", a.getCv().getOriginalFilename()));
        m.put("job", JobView.of(a.getJobOffer(), null));
        m.put("canWithdraw", !a.getStatus().isFinal());
        // Les notes internes du recruteur ne sont jamais montrées au candidat
        m.put("history", historyRepository.findByApplicationIdOrderByIdAsc(a.getId()).stream()
                .map(h -> HistoryView.of(h, false)).toList());
        matchRepository.findByCandidateIdAndJobOfferId(a.getCandidate().getId(), a.getJobOffer().getId()).ifPresent(jm -> {
            m.put("matchSummary", jm.getSummary());
            m.put("matchedSkills", json.readStrings(jm.getMatchedSkills()));
            m.put("missingSkills", json.readStrings(jm.getMissingSkills()));
        });
        return m;
    }

    private Application ownedByCandidate(Long id) {
        Long me = profileService.currentCandidate().getId();
        return applicationRepository.findById(id).filter(a -> a.getCandidate().getId().equals(me))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Application not found."));
    }

    // ==================================================================
    // Recruteur (candidatures de SON entreprise uniquement)
    // ==================================================================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> companyApplications(Long jobId, String status, String q, Double minScore) {
        RecruiterProfile recruiter = profileService.currentRecruiter();
        ApplicationStatus st = ApplicationStatus.fromInput(status);
        String query = q == null || q.isBlank() ? null : q.trim();
        return applicationRepository.searchForCompany(recruiter.getCompany().getId(), jobId, st,
        query == null ? "" : query.trim()).stream()
                .filter(a -> minScore == null || (a.getMatchScore() != null && a.getMatchScore() >= minScore))
                .map(this::recruiterRow).toList();
    }

    private Map<String, Object> recruiterRow(Application a) {
        CandidateProfile c = a.getCandidate();
        Company company = a.getJobOffer().getCompany();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("status", a.getStatus().name());
        m.put("appliedAt", a.getAppliedAt());
        m.put("matchScore", a.getMatchScore());
        m.put("jobId", a.getJobOffer().getId());
        m.put("jobTitle", a.getJobOffer().getTitle());
        m.put("candidateId", c.getId());
        m.put("candidateName", c.getUser().getFullName());
        m.put("headline", c.getHeadline());
        m.put("skills", c.getSkills().stream().map(Skill::getName).sorted().limit(6).toList());
        m.put("hasCv", a.getCv() != null);
        m.put("passportShared", passportService.canCompanyView(c, company));
        m.put("assessmentShared", assessmentService.canCompanyView(c, company));
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> recruiterDetail(Long id) {
        Application a = ownedByCompany(id);
        CandidateProfile c = a.getCandidate();
        Company company = a.getJobOffer().getCompany();
        Map<String, Object> m = new LinkedHashMap<>(recruiterRow(a));
        m.put("coverLetter", a.getCoverLetter());
        m.put("recruiterNotes", a.getRecruiterNotes());
        m.put("job", JobView.of(a.getJobOffer(), null));
        m.put("candidate", candidateService.view(c));
        m.put("allowedTransitions", a.getStatus().recruiterTransitions().stream().map(Enum::name).sorted().toList());
        m.put("history", historyRepository.findByApplicationIdOrderByIdAsc(a.getId()).stream().map(h -> HistoryView.of(h, true)).toList());
        if (a.getCv() != null) {
            m.put("cv", Map.of("id", a.getCv().getId(), "filename", a.getCv().getOriginalFilename(),
                    "archivedByCandidate", a.getCv().isArchived()));
            analysisRepository.findFirstByCvIdOrderByIdDesc(a.getCv().getId())
                    .ifPresent(an -> m.put("cvAnalysis", candidateService.analysisView(an)));
        }
        boolean passportShared = passportService.canCompanyView(c, company);
        matchRepository.findByCandidateIdAndJobOfferId(c.getId(), a.getJobOffer().getId()).ifPresent(jm -> {
            Map<String, Object> ats = new LinkedHashMap<>();
            ats.put("score", jm.getMatchScore());
            ats.put("summary", jm.getSummary());
            ats.put("matchedSkills", json.readStrings(jm.getMatchedSkills()));
            ats.put("missingSkills", json.readStrings(jm.getMissingSkills()));
            ats.put("breakdown", json.readMap(jm.getAtsBreakdown()));
            ats.put("calculatedAt", jm.getCalculatedAt());
            m.put("ats", ats);
        });
        // Score GitHub : visible seulement si le passeport est partagé avec l'entreprise
        if (passportShared) {
            m.put("github", passportService.jobMatch(c, a.getJobOffer()));
        }
        return m;
    }

    @Transactional
    public Map<String, Object> changeStatus(Long id, StatusRequest r) {
        Application a = ownedByCompany(id);
        ApplicationStatus target = ApplicationStatus.fromInput(r.status());
        if (target == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown status.");
        if (!a.getStatus().recruiterTransitions().contains(target)) {
            throw new ApiException(HttpStatus.CONFLICT, "Transition " + a.getStatus() + " → " + target + " is not allowed.");
        }
        ApplicationStatus from = a.getStatus();
        a.setStatus(target);
        applicationRepository.save(a);
        record(a, from, target, profileService.currentUser(), r.note());
        String jobTitle = a.getJobOffer().getTitle();
        String company = a.getJobOffer().getCompany().getName();
        String message = switch (target) {
            case IN_REVIEW -> "Your application to \"" + jobTitle + "\" is being reviewed by " + company + ".";
            case SHORTLISTED -> "Good news! You have been shortlisted for \"" + jobTitle + "\" at " + company + ".";
            case INTERVIEW -> company + " would like to meet you for \"" + jobTitle + "\".";
            case OFFERED -> company + " has made you an offer for \"" + jobTitle + "\".";
            case HIRED -> "Congratulations! You have been hired for \"" + jobTitle + "\" at " + company + ".";
            case REJECTED -> company + " decided not to move forward with your application to \"" + jobTitle + "\". Keep going!";
            default -> "Your application status changed to " + target + ".";
        };
        notificationService.notify(a.getCandidate().getUser(), "STATUS_" + target.name(), "Application update", message, "/candidate/applications");
        return recruiterDetail(id);
    }

    @Transactional
    public Map<String, Object> updateNotes(Long id, NotesRequest r) {
        Application a = ownedByCompany(id);
        a.setRecruiterNotes(r.notes() == null || r.notes().isBlank() ? null : r.notes().trim());
        applicationRepository.save(a);
        return recruiterDetail(id);
    }

    @Transactional
    public Map<String, Object> reanalyze(Long id) {
        Application a = ownedByCompany(id);
        if (a.getCv() != null && analysisRepository.findFirstByCvIdOrderByIdDesc(a.getCv().getId())
                .map(an -> !"COMPLETED".equals(an.getStatus())).orElse(true)) {
            atsService.analyzeCv(a.getCv());
        }
        JobMatch m = atsService.match(a);
        Map<String, Object> gh = passportService.jobMatch(a.getCandidate(), a.getJobOffer());
        m.setGithubMatchScore(gh != null && gh.get("score") instanceof Double d ? d : null);
        m.setGithubBreakdown(gh == null ? null : json.write(gh));
        matchRepository.save(m);
        applicationRepository.save(a);
        return recruiterDetail(id);
    }

    @Transactional(readOnly = true)
    public CandidateService.FileDownload recruiterCv(Long applicationId) {
        Application a = ownedByCompany(applicationId);
        if (a.getCv() == null) throw new ApiException(HttpStatus.NOT_FOUND, "No CV attached to this application.");
        return new CandidateService.FileDownload(a.getCv().getOriginalFilename(), storage.read(a.getCv().getStoragePath()));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> recruiterPassport(Long applicationId) {
        Application a = ownedByCompany(applicationId);
        return passportService.recruiterView(a.getCandidate(), a.getJobOffer().getCompany());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> recruiterAssessment(Long applicationId) {
        Application a = ownedByCompany(applicationId);
        return assessmentService.recruiterView(a.getCandidate(), a.getJobOffer().getCompany());
    }

    private Application ownedByCompany(Long id) {
        RecruiterProfile recruiter = profileService.currentRecruiter();
        return applicationRepository.findById(id)
                .filter(a -> a.getJobOffer().getCompany().getId().equals(recruiter.getCompany().getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Application not found."));
    }

    private void record(Application a, ApplicationStatus from, ApplicationStatus to, User by, String note) {
        ApplicationStatusHistory h = new ApplicationStatusHistory();
        h.setApplication(a);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedBy(by);
        h.setNote(note == null || note.isBlank() ? null : note.trim());
        historyRepository.save(h);
    }
}
