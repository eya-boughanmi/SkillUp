package com.skillup.backend.service;

import com.skillup.backend.ats.AtsService;
import com.skillup.backend.config.Json;
import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.Views.*;
import com.skillup.backend.validation.Validators;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CandidateService {

    private static final int MAX_ACTIVE_CVS = 5;

    private final ProfileService profileService;
    private final CandidateProfileRepository candidateRepository;
    private final UserRepository userRepository;
    private final CandidateExperienceRepository experienceRepository;
    private final CandidateEducationRepository educationRepository;
    private final CandidateLanguageRepository languageRepository;
    private final CvRepository cvRepository;
    private final CvAnalysisRepository analysisRepository;
    private final ApplicationRepository applicationRepository;
    private final JobOfferRepository jobRepository;
    private final SkillPassportRepository passportRepository;
    private final GithubProfileRepository githubRepository;
    private final PsychometricResultRepository resultRepository;
    private final NotificationRepository notificationRepository;
    private final SkillService skillService;
    private final JobService jobService;
    private final FileStorageService storage;
    private final AtsService atsService;
    private final Json json;

    public CandidateService(ProfileService profileService, CandidateProfileRepository candidateRepository,
                            UserRepository userRepository, CandidateExperienceRepository experienceRepository,
                            CandidateEducationRepository educationRepository, CandidateLanguageRepository languageRepository,
                            CvRepository cvRepository, CvAnalysisRepository analysisRepository,
                            ApplicationRepository applicationRepository, JobOfferRepository jobRepository,
                            SkillPassportRepository passportRepository, GithubProfileRepository githubRepository,
                            PsychometricResultRepository resultRepository, NotificationRepository notificationRepository,
                            SkillService skillService, JobService jobService, FileStorageService storage,
                            AtsService atsService, Json json) {
        this.profileService = profileService;
        this.candidateRepository = candidateRepository;
        this.userRepository = userRepository;
        this.experienceRepository = experienceRepository;
        this.educationRepository = educationRepository;
        this.languageRepository = languageRepository;
        this.cvRepository = cvRepository;
        this.analysisRepository = analysisRepository;
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
        this.passportRepository = passportRepository;
        this.githubRepository = githubRepository;
        this.resultRepository = resultRepository;
        this.notificationRepository = notificationRepository;
        this.skillService = skillService;
        this.jobService = jobService;
        this.storage = storage;
        this.atsService = atsService;
        this.json = json;
    }

    // ------------------------------------------------------------------ requêtes

    public record ProfileUpdate(
            @NotBlank(message = "Le nom complet est obligatoire.") @Size(max = 200) String fullName,
            @NotBlank(message = "Le téléphone est obligatoire.") @Size(max = 30) String phone,
            @Size(max = 255) String address, @Size(max = 100) String city, @Size(max = 100) String country,
            @Size(max = 150, message = "Titre : 150 caractères maximum.") String headline,
            @Size(max = 5000) String summary,
            @NotBlank(message = "Le niveau d'études est obligatoire.") String educationLevel,
            @NotBlank(message = "Le domaine d'études est obligatoire.") @Size(max = 150) String fieldOfStudy,
            @NotBlank(message = "L'établissement est obligatoire.") @Size(max = 200) String university,
            String experienceLevel,
            @Min(value = 0, message = "Années d'expérience invalides.") @Max(60) Integer yearsOfExperience,
            @Size(max = 255) @Pattern(regexp = "^$|^https?://.+", message = "Le lien LinkedIn doit commencer par http(s)://") String linkedinUrl) {
    }

    public record ExperienceRequest(
            @NotBlank(message = "Le poste est obligatoire.") @Size(max = 150) String jobTitle,
            @NotBlank(message = "L'entreprise est obligatoire.") @Size(max = 150) String companyName,
            @Size(max = 150) String location,
            @NotNull(message = "La date de début est obligatoire.") @PastOrPresent(message = "La date de début ne peut pas être dans le futur.") LocalDate startDate,
            LocalDate endDate, Boolean current, @Size(max = 5000) String description) {
    }

    public record EducationRequest(
            @NotBlank(message = "Le diplôme est obligatoire.") @Size(max = 150) String degree,
            @NotBlank(message = "L'établissement est obligatoire.") @Size(max = 200) String institution,
            @Size(max = 150) String fieldOfStudy, LocalDate startDate, LocalDate endDate,
            @Size(max = 5000) String description) {
    }

    public record LanguageRequest(
            @NotBlank(message = "La langue est obligatoire.") @Size(max = 60) String name,
            @NotBlank(message = "Le niveau est obligatoire.") String level) {
    }

    // ------------------------------------------------------------------ profil

    @Transactional(readOnly = true)
    public CandidateProfileView profile() {
        return view(profileService.currentCandidate());
    }

    public CandidateProfileView view(CandidateProfile p) {
        return CandidateProfileView.of(p,
                experienceRepository.findByCandidateIdOrderByStartDateDesc(p.getId()),
                educationRepository.findByCandidateIdOrderByStartDateDesc(p.getId()),
                languageRepository.findByCandidateIdOrderByNameAsc(p.getId()));
    }

    @Transactional
    public CandidateProfileView updateProfile(ProfileUpdate r) {
        CandidateProfile p = profileService.currentCandidate();
        EducationLevel level = EducationLevel.fromInput(r.educationLevel());
        if (level == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Niveau d'études invalide.");
        String fullName = Validators.personName(r.fullName());
        String phone = Validators.tunisianPhone(r.phone());
        String linkedin = Validators.linkedin(r.linkedinUrl());
        User u = p.getUser();
        u.setFullName(fullName);
        userRepository.save(u);
        p.setPhone(phone);
        p.setAddress(r.address() == null || r.address().isBlank() ? "Non renseigné" : r.address().trim());
        p.setCity(blank(r.city()));
        p.setCountry(blank(r.country()));
        p.setHeadline(blank(r.headline()));
        p.setSummary(blank(r.summary()));
        p.setEducationLevel(level);
        p.setFieldOfStudy(r.fieldOfStudy().trim());
        p.setUniversity(r.university().trim());
        p.setExperienceLevel(ExperienceLevel.fromInput(r.experienceLevel()));
        p.setYearsOfExperience(r.yearsOfExperience());
        p.setLinkedinUrl(linkedin);
        return view(candidateRepository.save(p));
    }

    @Transactional
    public List<String> setSkills(List<String> names) {
        CandidateProfile p = profileService.currentCandidate();
        p.getSkills().clear();
        p.getSkills().addAll(skillService.resolve(names));
        candidateRepository.save(p);
        return p.getSkills().stream().map(Skill::getName).sorted().toList();
    }

    // ------------------------------------------------------------------ expériences

    @Transactional
    public ExperienceView addExperience(ExperienceRequest r) {
        CandidateExperience e = new CandidateExperience();
        e.setCandidate(profileService.currentCandidate());
        fill(e, r);
        return ExperienceView.of(experienceRepository.save(e));
    }

    @Transactional
    public ExperienceView updateExperience(Long id, ExperienceRequest r) {
        CandidateExperience e = experienceRepository.findById(id).filter(this::owns)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Expérience introuvable."));
        fill(e, r);
        return ExperienceView.of(experienceRepository.save(e));
    }

    @Transactional
    public void deleteExperience(Long id) {
        experienceRepository.delete(experienceRepository.findById(id).filter(this::owns)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Expérience introuvable.")));
    }

    private void fill(CandidateExperience e, ExperienceRequest r) {
        boolean current = Boolean.TRUE.equals(r.current());
        if (!current && r.endDate() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Indiquez la date de fin, ou cochez « poste actuel ».");
        }
        if (!current && r.endDate().isBefore(r.startDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La date de fin doit être postérieure à la date de début.");
        }
        if (!current && r.endDate().isAfter(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La date de fin ne peut pas être dans le futur : cochez « poste actuel ».");
        }
        e.setJobTitle(r.jobTitle().trim());
        e.setCompanyName(r.companyName().trim());
        e.setLocation(blank(r.location()));
        e.setStartDate(r.startDate());
        e.setCurrent(current);
        e.setEndDate(current ? null : r.endDate());
        e.setDescription(blank(r.description()));
    }

    private boolean owns(CandidateExperience e) {
        return e.getCandidate().getId().equals(profileService.currentCandidate().getId());
    }

    // ------------------------------------------------------------------ formations

    @Transactional
    public EducationView addEducation(EducationRequest r) {
        CandidateEducation e = new CandidateEducation();
        e.setCandidate(profileService.currentCandidate());
        fill(e, r);
        return EducationView.of(educationRepository.save(e));
    }

    @Transactional
    public EducationView updateEducation(Long id, EducationRequest r) {
        CandidateEducation e = ownedEducation(id);
        fill(e, r);
        return EducationView.of(educationRepository.save(e));
    }

    @Transactional
    public void deleteEducation(Long id) {
        educationRepository.delete(ownedEducation(id));
    }

    private CandidateEducation ownedEducation(Long id) {
        Long me = profileService.currentCandidate().getId();
        return educationRepository.findById(id).filter(e -> e.getCandidate().getId().equals(me))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Formation introuvable."));
    }

    private void fill(CandidateEducation e, EducationRequest r) {
        if (r.startDate() != null && r.endDate() != null && r.endDate().isBefore(r.startDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La date de fin doit être postérieure à la date de début.");
        }
        if (r.startDate() != null && r.startDate().isAfter(LocalDate.now().plusYears(1))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La date de début de formation est trop lointaine.");
        }
        e.setDegree(r.degree().trim());
        e.setInstitution(r.institution().trim());
        e.setFieldOfStudy(blank(r.fieldOfStudy()));
        e.setStartDate(r.startDate());
        e.setEndDate(r.endDate());
        e.setDescription(blank(r.description()));
    }

    // ------------------------------------------------------------------ langues

    @Transactional
    public LanguageView addLanguage(LanguageRequest r) {
        CandidateProfile p = profileService.currentCandidate();
        LanguageLevel level = parseLevel(r.level());
        String name = Validators.languageName(r.name());
        name = name.substring(0, 1).toUpperCase() + name.substring(1);
        if (languageRepository.existsByCandidateIdAndNameIgnoreCase(p.getId(), name)) {
            throw new ApiException(HttpStatus.CONFLICT, "Cette langue est déjà dans votre profil.");
        }
        CandidateLanguage l = new CandidateLanguage();
        l.setCandidate(p);
        l.setName(name);
        l.setLevel(level);
        return LanguageView.of(languageRepository.save(l));
    }

    @Transactional
    public LanguageView updateLanguage(Long id, LanguageRequest r) {
        CandidateLanguage l = ownedLanguage(id);
        l.setLevel(parseLevel(r.level()));
        return LanguageView.of(languageRepository.save(l));
    }

    @Transactional
    public void deleteLanguage(Long id) {
        languageRepository.delete(ownedLanguage(id));
    }

    private CandidateLanguage ownedLanguage(Long id) {
        Long me = profileService.currentCandidate().getId();
        return languageRepository.findById(id).filter(l -> l.getCandidate().getId().equals(me))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Langue introuvable."));
    }

    private LanguageLevel parseLevel(String v) {
        try {
            return LanguageLevel.valueOf(v.trim().toUpperCase());
        } catch (RuntimeException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Niveau : BASIC, CONVERSATIONAL, PROFESSIONAL, FLUENT ou NATIVE.");
        }
    }

    // ------------------------------------------------------------------ CV

    @Transactional(readOnly = true)
    public List<CvView> cvs() {
        CandidateProfile p = profileService.currentCandidate();
        return cvRepository.findByCandidateIdAndArchivedFalseOrderByIdDesc(p.getId()).stream().map(this::cvView).toList();
    }

    public CvView cvView(Cv cv) {
        CvAnalysisView analysis = analysisRepository.findFirstByCvIdOrderByIdDesc(cv.getId()).map(this::analysisView).orElse(null);
        return new CvView(cv.getId(), cv.getOriginalFilename(), cv.getFileSizeBytes(), cv.isPrimary(), cv.getCreatedAt(), analysis);
    }

    public CvAnalysisView analysisView(CvAnalysis a) {
        return new CvAnalysisView(a.getId(), a.getStatus(), a.getAtsScore(), a.getKeywordsScore(), a.getExperienceScore(),
                a.getFormattingScore(), a.getSkillsScore(), a.getSummary(), json.readStrings(a.getRecommendations()),
                json.readMap(a.getExtractedData()), a.getPageCount(), a.getAnalyzedAt(), a.getErrorMessage());
    }

    /** Upload d'un CV PDF : stockage sécurisé + analyse ATS immédiate. replaceId remplace un CV existant. */
    @Transactional
    public CvView uploadCv(MultipartFile file, Long replaceId) {
        CandidateProfile p = profileService.currentCandidate();
        List<Cv> active = cvRepository.findByCandidateIdAndArchivedFalseOrderByIdDesc(p.getId());
        Cv replaced = null;
        if (replaceId != null) {
            replaced = active.stream().filter(c -> c.getId().equals(replaceId)).findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CV à remplacer introuvable."));
        } else if (active.size() >= MAX_ACTIVE_CVS) {
            throw new ApiException(HttpStatus.CONFLICT, "Vous avez déjà " + MAX_ACTIVE_CVS + " CV. Supprimez ou remplacez-en un.");
        }
        FileStorageService.StoredFile stored = storage.storePdf(file, "cvs");
        Cv cv = new Cv();
        try {
            cv.setCandidate(p);
            cv.setOriginalFilename(stored.originalFilename());
            cv.setStoragePath(stored.storagePath());
            cv.setContentType(stored.contentType());
            cv.setFileSizeBytes(stored.size());
            cv.setPrimary(active.isEmpty() || (replaced != null && replaced.isPrimary()));
            cv = cvRepository.save(cv);
        } catch (RuntimeException ex) {
            storage.delete(stored.storagePath());
            throw ex;
        }
        if (replaced != null) removeCv(replaced);
        atsService.analyzeCv(cv);
        return cvView(cv);
    }

    @Transactional
    public CvView reanalyzeCv(Long id) {
        Cv cv = ownedCv(id);
        atsService.analyzeCv(cv);
        return cvView(cv);
    }

    @Transactional
    public List<CvView> setPrimaryCv(Long id) {
        Cv target = ownedCv(id);
        cvRepository.findByCandidateIdAndArchivedFalseOrderByIdDesc(target.getCandidate().getId())
                .forEach(c -> c.setPrimary(c.getId().equals(id)));
        return cvs();
    }

    @Transactional
    public void deleteCv(Long id) {
        Cv cv = ownedCv(id);
        boolean wasPrimary = cv.isPrimary();
        Long candidateId = cv.getCandidate().getId();
        removeCv(cv);
        if (wasPrimary) {
            cvRepository.findByCandidateIdAndArchivedFalseOrderByIdDesc(candidateId).stream().findFirst()
                    .ifPresent(c -> c.setPrimary(true));
        }
    }

    /** Un CV lié à une candidature est archivé (le recruteur garde l'accès), sinon supprimé. */
    private void removeCv(Cv cv) {
        if (applicationRepository.existsByCvId(cv.getId())) {
            cv.setArchived(true);
            cv.setPrimary(false);
            cvRepository.save(cv);
        } else {
            String path = cv.getStoragePath();
            cvRepository.delete(cv);
            cvRepository.flush();
            storage.delete(path);
        }
    }

    public Cv ownedCv(Long id) {
        Long me = profileService.currentCandidate().getId();
        return cvRepository.findById(id).filter(c -> c.getCandidate().getId().equals(me) && !c.isArchived())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CV introuvable."));
    }

    @Transactional(readOnly = true)
    public FileDownload downloadCv(Long id) {
        Cv cv = ownedCv(id);
        return new FileDownload(cv.getOriginalFilename(), storage.read(cv.getStoragePath()));
    }

    public record FileDownload(String filename, byte[] content) {
    }

    // ------------------------------------------------------------------ offres & favoris

    /** Toutes les compétences connues du candidat : profil, dernier CV analysé, passeport GitHub. */
    @Transactional(readOnly = true)
    public Set<String> knownSkills(CandidateProfile p) {
        Set<String> names = p.getSkills().stream().map(s -> s.getName().toLowerCase()).collect(Collectors.toCollection(HashSet::new));
        analysisRepository.findCompletedForCandidate(p.getId(), PageRequest.of(0, 1)).stream().findFirst().ifPresent(a -> {
            Object list = json.readMap(a.getExtractedData()).get("skills");
            if (list instanceof List<?> l) l.forEach(o -> {
                if (o instanceof Map<?, ?> m && m.get("name") != null) names.add(m.get("name").toString().toLowerCase());
            });
        });
        passportRepository.findByCandidateId(p.getId())
                .ifPresent(pp -> pp.getSkills().forEach(s -> names.add(s.getName().toLowerCase())));
        return names;
    }

    private Integer skillMatch(JobView job, Set<String> known) {
        if (job.skills().isEmpty()) return null;
        long hit = job.skills().stream().filter(s -> known.contains(s.toLowerCase())).count();
        return (int) Math.round(hit * 100.0 / job.skills().size());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> jobs(String q, Long categoryId, String contractType, String experienceLevel, Boolean remote,
                                    String location, String skill, String sort, int page, int size) {
        CandidateProfile p = profileService.currentCandidate();
        Map<String, Object> result = new LinkedHashMap<>(jobService.searchPublished(q, categoryId, contractType,
                experienceLevel, remote, location, skill, sort, page, size));
        Set<String> known = knownSkills(p);
        Set<Long> saved = p.getSavedJobs().stream().map(JobOffer::getId).collect(Collectors.toSet());
        Map<Long, String> applied = applicationRepository.findByCandidateIdOrderByIdDesc(p.getId()).stream()
                .collect(Collectors.toMap(a -> a.getJobOffer().getId(), a -> a.getStatus().name(), (a, b) -> a));
        @SuppressWarnings("unchecked")
        List<JobView> items = (List<JobView>) result.get("items");
        result.put("items", items.stream().map(j -> enrich(j, known, saved, applied)).toList());
        return result;
    }

    private Map<String, Object> enrich(JobView j, Set<String> known, Set<Long> saved, Map<Long, String> applied) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("job", j);
        m.put("skillMatch", skillMatch(j, known));
        m.put("matchedSkills", j.skills().stream().filter(s -> known.contains(s.toLowerCase())).toList());
        m.put("saved", saved.contains(j.id()));
        m.put("applicationStatus", applied.get(j.id()));
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> jobDetail(Long id) {
        CandidateProfile p = profileService.currentCandidate();
        JobView job = jobService.publishedJob(id);
        Map<String, Object> m = enrich(job, knownSkills(p),
                p.getSavedJobs().stream().map(JobOffer::getId).collect(Collectors.toSet()),
                applicationRepository.findByJobOfferIdAndCandidateId(id, p.getId())
                        .map(a -> Map.of(id, a.getStatus().name())).orElse(Map.of()));
        Cv primary = cvRepository.findFirstByCandidateIdAndPrimaryTrueAndArchivedFalse(p.getId()).orElse(null);
        AtsService.MatchResult preview = atsService.compute(p, jobService.find(id), primary);
        m.put("matchPreview", Map.of("score", preview.score(), "summary", preview.summary(), "breakdown", preview.breakdown(),
                "matchedSkills", preview.matchedSkills(), "missingSkills", preview.missingSkills()));
        return m;
    }

    @Transactional
    public boolean toggleSaved(Long jobId) {
        CandidateProfile p = profileService.currentCandidate();
        JobOffer job = jobService.find(jobId);
        boolean nowSaved;
        if (p.getSavedJobs().removeIf(j -> j.getId().equals(jobId))) {
            nowSaved = false;
        } else {
            if (job.getStatus() != JobStatus.PUBLISHED) throw new ApiException(HttpStatus.CONFLICT, "Cette offre n'est plus disponible.");
            p.getSavedJobs().add(job);
            nowSaved = true;
        }
        candidateRepository.save(p);
        return nowSaved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> savedJobs() {
        CandidateProfile p = profileService.currentCandidate();
        Set<String> known = knownSkills(p);
        Map<Long, String> applied = applicationRepository.findByCandidateIdOrderByIdDesc(p.getId()).stream()
                .collect(Collectors.toMap(a -> a.getJobOffer().getId(), a -> a.getStatus().name(), (a, b) -> a));
        Set<Long> saved = p.getSavedJobs().stream().map(JobOffer::getId).collect(Collectors.toSet());
        return p.getSavedJobs().stream()
                .sorted(Comparator.comparing(JobOffer::getId).reversed())
                .map(j -> enrich(JobView.of(j, applicationRepository.countByJobOfferId(j.getId())), known, saved, applied))
                .toList();
    }

    /** Offres publiées classées par recouvrement de compétences (explicable : compétences communes). */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> recommendations(int limit) {
        CandidateProfile p = profileService.currentCandidate();
        Set<String> known = knownSkills(p);
        Set<Long> saved = p.getSavedJobs().stream().map(JobOffer::getId).collect(Collectors.toSet());
        Map<Long, String> applied = applicationRepository.findByCandidateIdOrderByIdDesc(p.getId()).stream()
                .collect(Collectors.toMap(a -> a.getJobOffer().getId(), a -> a.getStatus().name(), (a, b) -> a));
        return jobRepository.findAll().stream()
                .filter(j -> j.getStatus() == JobStatus.PUBLISHED && !applied.containsKey(j.getId()))
                .map(j -> enrich(JobView.of(j, applicationRepository.countByJobOfferId(j.getId())), known, saved, applied))
                .sorted(Comparator.comparing((Map<String, Object> m) -> m.get("skillMatch") == null ? -1 : (Integer) m.get("skillMatch")).reversed())
                .limit(limit)
                .toList();
    }

    // ------------------------------------------------------------------ tableau de bord

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        CandidateProfile p = profileService.currentCandidate();
        List<Application> apps = applicationRepository.findByCandidateIdOrderByIdDesc(p.getId());
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) byStatus.put(s.name(), 0L);
        apps.forEach(a -> byStatus.merge(a.getStatus().name(), 1L, Long::sum));
        long active = apps.stream().filter(a -> !a.getStatus().isFinal()).count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("applications", apps.size());
        stats.put("activeApplications", active);
        stats.put("interviews", byStatus.get("INTERVIEW") + byStatus.get("OFFERED"));
        stats.put("savedJobs", p.getSavedJobs().size());
        stats.put("unreadNotifications", notificationRepository.countByUserIdAndReadFalse(p.getUser().getId()));
        stats.put("byStatus", byStatus);

        CvAnalysis lastAnalysis = analysisRepository.findCompletedForCandidate(p.getId(), PageRequest.of(0, 1)).stream().findFirst().orElse(null);
        List<Cv> cvs = cvRepository.findByCandidateIdAndArchivedFalseOrderByIdDesc(p.getId());
        var passport = passportRepository.findByCandidateId(p.getId()).orElse(null);
        var github = githubRepository.findByCandidateId(p.getId()).orElse(null);
        var assessment = resultRepository.findByCandidateIdOrderByIdDesc(p.getId()).stream().findFirst().orElse(null);

        List<Map<String, Object>> checklist = new ArrayList<>();
        checklist.add(item("headline", "Add a professional headline", p.getHeadline() != null));
        checklist.add(item("summary", "Write a short summary", p.getSummary() != null));
        checklist.add(item("skills", "Add at least 3 skills", p.getSkills().size() >= 3));
        checklist.add(item("experience", "Add an experience", !experienceRepository.findByCandidateIdOrderByStartDateDesc(p.getId()).isEmpty()));
        checklist.add(item("education", "Add your education", !educationRepository.findByCandidateIdOrderByStartDateDesc(p.getId()).isEmpty()));
        checklist.add(item("languages", "Add a language", !languageRepository.findByCandidateIdOrderByNameAsc(p.getId()).isEmpty()));
        checklist.add(item("cv", "Upload your CV (PDF)", !cvs.isEmpty()));
        checklist.add(item("github", "Connect GitHub for your Skill Passport", github != null && github.getLastSyncedAt() != null));
        checklist.add(item("assessment", "Complete the working-styles self-assessment", assessment != null && "COMPLETED".equals(assessment.getStatus())));
        long done = checklist.stream().filter(c -> (Boolean) c.get("done")).count();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("profileCompletion", Math.round(done * 100.0 / checklist.size()));
        result.put("checklist", checklist);
        result.put("recentApplications", apps.stream().limit(5).map(a -> Map.of(
                "id", a.getId(), "status", a.getStatus().name(), "appliedAt", a.getAppliedAt(),
                "jobId", a.getJobOffer().getId(), "jobTitle", a.getJobOffer().getTitle(),
                "company", a.getJobOffer().getCompany().getName(),
                "matchScore", a.getMatchScore() == null ? -1 : a.getMatchScore())).toList());
        result.put("recommendations", recommendations(4));
        result.put("cv", lastAnalysis == null ? null : Map.of("atsScore", lastAnalysis.getAtsScore(),
                "analyzedAt", lastAnalysis.getAnalyzedAt(), "filename", lastAnalysis.getCv().getOriginalFilename()));
        result.put("passport", passport == null ? null : Map.of("skills", passport.getSkills().size(),
                "generatedAt", passport.getGeneratedAt() == null ? "" : passport.getGeneratedAt().toString(),
                "sharingEnabled", passport.isSharingEnabled(),
                "username", github == null ? "" : github.getUsername()));
        result.put("assessment", assessment == null ? null : Map.of("status", assessment.getStatus(),
                "completedAt", assessment.getCompletedAt() == null ? "" : assessment.getCompletedAt().toString()));
        return result;
    }

    private static Map<String, Object> item(String key, String label, boolean done) {
        return Map.of("key", key, "label", label, "done", done);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
