package com.skillup.backend.assessment;

import com.skillup.backend.config.Json;
import com.skillup.backend.exception.ApiException;
import com.skillup.backend.github.PassportService;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.ProfileService;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Auto-évaluation comportementale et professionnelle (NON CLINIQUE).
 * - consentement explicite avant de commencer ;
 * - aucun score global, aucun classement, aucun rejet automatique ;
 * - résultats descriptifs (spectres sans pôle négatif) ;
 * - partage optionnel, par entreprise, révocable ; suppression à tout moment.
 */
@Service
public class AssessmentService {

    public static final String NOTICE = "This is a non-clinical professional self-assessment of working preferences. "
            + "It is not a psychological test, has not been scientifically validated, does not diagnose anything and "
            + "has no right or wrong answers. It is never used to rank or reject candidates. Results are private "
            + "unless you choose to share them, and you can delete them at any time.";

    private final PsychometricTestRepository testRepository;
    private final PsychometricDimensionRepository dimensionRepository;
    private final PsychometricQuestionRepository questionRepository;
    private final PsychometricResultRepository resultRepository;
    private final SharingPermissionRepository sharingRepository;
    private final ApplicationRepository applicationRepository;
    private final ProfileService profileService;
    private final PassportService passportService;
    private final Json json;

    public AssessmentService(PsychometricTestRepository testRepository, PsychometricDimensionRepository dimensionRepository,
                             PsychometricQuestionRepository questionRepository, PsychometricResultRepository resultRepository,
                             SharingPermissionRepository sharingRepository, ApplicationRepository applicationRepository,
                             ProfileService profileService, PassportService passportService, Json json) {
        this.testRepository = testRepository;
        this.dimensionRepository = dimensionRepository;
        this.questionRepository = questionRepository;
        this.resultRepository = resultRepository;
        this.sharingRepository = sharingRepository;
        this.applicationRepository = applicationRepository;
        this.profileService = profileService;
        this.passportService = passportService;
        this.json = json;
    }

    private PsychometricTest activeTest() {
        return testRepository.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No active self-assessment is available yet."));
    }

    // ==================================================================
    // Parcours candidat
    // ==================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        CandidateProfile c = profileService.currentCandidate();
        PsychometricTest test = activeTest();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("test", Map.of("id", test.getId(), "title", test.getTitle(), "description", nz(test.getDescription())));
        m.put("notice", NOTICE);
        m.put("questionCount", questionRepository.findByTestIdAndActiveTrueOrderByDisplayOrderAsc(test.getId()).size());
        m.put("dimensions", dimensionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId()).stream()
                .filter(PsychometricDimension::isActive)
                .map(d -> Map.of("code", d.getCode(), "name", d.getName(), "description", nz(d.getDescription()))).toList());
        m.put("attempts", resultRepository.findByCandidateIdOrderByIdDesc(c.getId()).stream().map(r -> {
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("id", r.getId());
            a.put("status", r.getStatus());
            a.put("testTitle", r.getTest().getTitle());
            a.put("startedAt", r.getStartedAt());
            a.put("completedAt", r.getCompletedAt());
            a.put("progress", r.getCurrentIndex());
            return a;
        }).toList());
        m.put("grants", passportService.grants(c).stream().filter(g -> "ASSESSMENT".equals(g.get("resourceType"))).toList());
        m.put("eligibleCompanies", applicationRepository.findByCandidateIdOrderByIdDesc(c.getId()).stream()
                .map(a -> a.getJobOffer().getCompany())
                .collect(Collectors.toMap(Company::getId, co -> Map.of("id", co.getId(), "name", co.getName()), (a, b) -> a, LinkedHashMap::new))
                .values());
        return m;
    }

    /** Démarre (ou reprend) une tentative. Le consentement est obligatoire. */
    @Transactional
    public Map<String, Object> start(boolean consent) {
        if (!consent) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please read the notice and give your consent before starting.");
        }
        CandidateProfile c = profileService.currentCandidate();
        PsychometricTest test = activeTest();
        PsychometricResult attempt = resultRepository.findFirstByCandidateIdAndStatusOrderByIdDesc(c.getId(), "IN_PROGRESS")
                .filter(r -> r.getTest().getId().equals(test.getId()))
                .orElseGet(() -> {
                    PsychometricResult r = new PsychometricResult();
                    r.setCandidate(c);
                    r.setTest(test);
                    r.setStatus("IN_PROGRESS");
                    r.setConsentGivenAt(LocalDateTime.now());
                    r.setStartedAt(LocalDateTime.now());
                    r.setAnswers(json.write(Map.of()));
                    return resultRepository.save(r);
                });
        return attemptView(attempt);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> attempt(Long id) {
        return attemptView(owned(id));
    }

    private Map<String, Object> attemptView(PsychometricResult r) {
        List<PsychometricQuestion> questions = questionRepository.findByTestIdAndActiveTrueOrderByDisplayOrderAsc(r.getTest().getId());
        Map<String, String> dimNames = dimensionRepository.findByTestIdOrderByDisplayOrderAsc(r.getTest().getId()).stream()
                .collect(Collectors.toMap(PsychometricDimension::getCode, PsychometricDimension::getName, (a, b) -> a));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("status", r.getStatus());
        m.put("currentIndex", r.getCurrentIndex());
        m.put("answers", json.readMap(r.getAnswers()));
        m.put("questions", questions.stream().map(q -> Map.of(
                "id", q.getId(), "text", q.getQuestionText(),
                "dimension", dimNames.getOrDefault(nz(q.getDimension()), nz(q.getDimension())),
                "options", q.getOptions().stream().map(o -> Map.of("id", o.getId(), "label", o.getLabel())).toList())).toList());
        return m;
    }

    public record AnswersRequest(@NotNull Map<String, Long> answers, @Min(0) Integer currentIndex) {
    }

    @Transactional
    public Map<String, Object> saveProgress(Long id, AnswersRequest req) {
        PsychometricResult r = ownedInProgress(id);
        Map<Long, PsychometricQuestion> questions = activeQuestions(r);
        Map<String, Object> clean = validateAnswers(req.answers(), questions, false);
        r.setAnswers(json.write(clean));
        if (req.currentIndex() != null) r.setCurrentIndex(Math.min(req.currentIndex(), Math.max(0, questions.size() - 1)));
        resultRepository.save(r);
        return Map.of("saved", clean.size(), "total", questions.size());
    }

    @Transactional
    public Map<String, Object> submit(Long id, AnswersRequest req) {
        PsychometricResult r = ownedInProgress(id);
        Map<Long, PsychometricQuestion> questions = activeQuestions(r);
        Map<String, Object> clean = validateAnswers(req.answers(), questions, true);

        // Scores par dimension (1..5, inversés si nécessaire) -> 0..100
        Map<String, List<Integer>> perDim = new LinkedHashMap<>();
        for (var e : clean.entrySet()) {
            PsychometricQuestion q = questions.get(Long.valueOf(e.getKey()));
            Long optionId = ((Number) e.getValue()).longValue();
            int score = q.getOptions().stream().filter(o -> o.getId().equals(optionId)).findFirst().orElseThrow().getScore();
            if (q.isReverseScored()) score = 6 - score;
            perDim.computeIfAbsent(nz(q.getDimension()), k -> new ArrayList<>()).add(score);
        }
        List<PsychometricDimension> dims = dimensionRepository.findByTestIdOrderByDisplayOrderAsc(r.getTest().getId());
        Map<String, Double> dimensionScores = new LinkedHashMap<>();
        List<Map<String, Object>> dimensionReports = new ArrayList<>();
        for (PsychometricDimension d : dims) {
            List<Integer> scores = perDim.get(d.getCode());
            if (scores == null || scores.isEmpty() || !d.isActive()) continue;
            double avg = scores.stream().mapToInt(Integer::intValue).average().orElse(3);
            double score = Math.round((avg - 1) / 4 * 1000) / 10.0;
            dimensionScores.put(d.getCode(), score);
            String band = score >= 67 ? "HIGH" : score <= 33 ? "LOW" : "BALANCED";
            String text = switch (band) {
                case "HIGH" -> nz(d.getHighText());
                case "LOW" -> nz(d.getLowText());
                default -> "You report a balanced preference between \"" + nz(d.getLowLabel()) + "\" and \"" + nz(d.getHighLabel()) + "\".";
            };
            Map<String, Object> rep = new LinkedHashMap<>();
            rep.put("code", d.getCode());
            rep.put("name", d.getName());
            rep.put("score", score);
            rep.put("band", band);
            rep.put("lowLabel", d.getLowLabel());
            rep.put("highLabel", d.getHighLabel());
            rep.put("interpretation", text);
            rep.put("environment", "HIGH".equals(band) ? d.getEnvironmentHigh() : "LOW".equals(band) ? d.getEnvironmentLow() : null);
            rep.put("developmentTip", d.getDevelopmentTip());
            dimensionReports.add(rep);
        }

        // Préférences les plus marquées (distance au centre), forces auto-déclarées, environnements, pistes
        List<Map<String, Object>> byIntensity = dimensionReports.stream()
                .sorted(Comparator.comparingDouble((Map<String, Object> m) -> -Math.abs((Double) m.get("score") - 50)))
                .toList();
        List<Map<String, Object>> strengths = dimensionReports.stream()
                .sorted(Comparator.comparingDouble((Map<String, Object> m) -> -(Double) m.get("score")))
                .limit(3)
                .map(m -> Map.<String, Object>of("dimension", m.get("name"), "statement", Objects.toString(m.get("highLabel"), ""), "score", m.get("score")))
                .toList();
        List<String> environments = byIntensity.stream().map(m -> (String) m.get("environment"))
                .filter(Objects::nonNull).distinct().limit(4).toList();
        List<Map<String, Object>> suggestions = dimensionReports.stream()
                .sorted(Comparator.comparingDouble((Map<String, Object> m) -> (Double) m.get("score")))
                .limit(2)
                .filter(m -> m.get("developmentTip") != null)
                .map(m -> Map.<String, Object>of("dimension", m.get("name"), "tip", m.get("developmentTip")))
                .toList();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("dimensions", dimensionReports);
        report.put("keyPreferences", byIntensity.stream().limit(3).map(m -> Map.of("dimension", m.get("name"),
                "leaning", Objects.toString((Double) m.get("score") >= 50 ? m.get("highLabel") : m.get("lowLabel"), ""))).toList());
        report.put("strengths", strengths);
        report.put("environments", environments);
        report.put("developmentSuggestions", suggestions);
        report.put("notice", NOTICE);

        r.setAnswers(json.write(clean));
        r.setDimensionScores(json.write(dimensionScores));
        r.setReport(json.write(report));
        r.setSummary("Self-reported working preferences across " + dimensionReports.size() + " dimensions.");
        r.setOverallScore(null);   // volontairement : pas de score global ni de classement
        r.setProfileType(null);    // volontairement : pas d'étiquette de personnalité
        r.setStatus("COMPLETED");
        r.setCompletedAt(LocalDateTime.now());
        r.setCurrentIndex(questions.size());
        resultRepository.save(r);
        return resultView(r);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> result(Long id) {
        PsychometricResult r = owned(id);
        if (!"COMPLETED".equals(r.getStatus())) return attemptView(r);
        return resultView(r);
    }

    private Map<String, Object> resultView(PsychometricResult r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("status", r.getStatus());
        m.put("testTitle", r.getTest().getTitle());
        m.put("completedAt", r.getCompletedAt());
        m.put("consentGivenAt", r.getConsentGivenAt());
        m.put("report", json.readMap(r.getReport()));
        return m;
    }

    /** Le candidat peut supprimer à tout moment une tentative ou un résultat. */
    @Transactional
    public void delete(Long id) {
        resultRepository.delete(owned(id));
    }

    @Transactional
    public Map<String, Object> share(Long companyId, boolean granted) {
        passportService.setGrant(profileService.currentCandidate(), companyId, "ASSESSMENT", granted);
        return overview();
    }

    /** Vue recruteur : uniquement si le candidat a autorisé l'entreprise. Réponses brutes jamais exposées. */
    @Transactional(readOnly = true)
    public Map<String, Object> recruiterView(CandidateProfile candidate, Company company) {
        if (!canCompanyView(candidate, company)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This candidate has not shared self-assessment results with your company.");
        }
        PsychometricResult r = resultRepository.findFirstByCandidateIdAndStatusOrderByIdDesc(candidate.getId(), "COMPLETED").orElseThrow();
        Map<String, Object> view = resultView(r);
        view.put("recruiterNotice", "Shared voluntarily by the candidate. Self-reported preferences only: do not use them to rank, "
                + "screen out or make automated decisions about this candidate.");
        return view;
    }

    public boolean canCompanyView(CandidateProfile candidate, Company company) {
        return sharingRepository.existsByCandidateIdAndCompanyIdAndResourceTypeAndRevokedAtIsNull(candidate.getId(), company.getId(), "ASSESSMENT")
                && resultRepository.findFirstByCandidateIdAndStatusOrderByIdDesc(candidate.getId(), "COMPLETED").isPresent();
    }

    private Map<Long, PsychometricQuestion> activeQuestions(PsychometricResult r) {
        return questionRepository.findByTestIdAndActiveTrueOrderByDisplayOrderAsc(r.getTest().getId()).stream()
                .collect(Collectors.toMap(PsychometricQuestion::getId, q -> q, (a, b) -> a, LinkedHashMap::new));
    }

    private Map<String, Object> validateAnswers(Map<String, Long> answers, Map<Long, PsychometricQuestion> questions, boolean requireAll) {
        Map<String, Object> clean = new LinkedHashMap<>();
        if (answers != null) {
            for (var e : answers.entrySet()) {
                Long qid;
                try {
                    qid = Long.valueOf(e.getKey());
                } catch (NumberFormatException ex) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid question identifier.");
                }
                PsychometricQuestion q = questions.get(qid);
                if (q == null || e.getValue() == null) continue; // question désactivée entre-temps : ignorée
                boolean valid = q.getOptions().stream().anyMatch(o -> o.getId().equals(e.getValue()));
                if (!valid) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid answer for question " + qid + ".");
                clean.put(String.valueOf(qid), e.getValue());
            }
        }
        if (requireAll && clean.size() < questions.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please answer all " + questions.size() + " questions ("
                    + (questions.size() - clean.size()) + " remaining).");
        }
        return clean;
    }

    private PsychometricResult owned(Long id) {
        Long me = profileService.currentCandidate().getId();
        return resultRepository.findById(id).filter(r -> r.getCandidate().getId().equals(me))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assessment not found."));
    }

    private PsychometricResult ownedInProgress(Long id) {
        PsychometricResult r = owned(id);
        if (!"IN_PROGRESS".equals(r.getStatus())) throw new ApiException(HttpStatus.CONFLICT, "This assessment is already completed.");
        return r;
    }

    // ==================================================================
    // Administration du questionnaire
    // ==================================================================

    public record TestRequest(@NotBlank @Size(max = 150) String title, @Size(max = 5000) String description, Boolean active) {
    }

    public record DimensionRequest(@NotBlank @Size(max = 50) @Pattern(regexp = "^[A-Z0-9_]+$", message = "Code : majuscules, chiffres et _ uniquement.") String code,
                                   @NotBlank @Size(max = 100) String name, String description,
                                   @Size(max = 100) String lowLabel, @Size(max = 100) String highLabel,
                                   String highText, String lowText,
                                   @Size(max = 300) String environmentHigh, @Size(max = 300) String environmentLow,
                                   String developmentTip, Integer displayOrder, Boolean active) {
    }

    public record OptionRequest(@NotBlank @Size(max = 200) String label, @Min(1) @Max(5) int score) {
    }

    public record QuestionRequest(@NotBlank(message = "Le texte de la question est obligatoire.") @Size(max = 500) String text,
                                  @NotBlank(message = "La dimension est obligatoire.") String dimension,
                                  Integer displayOrder, Boolean active, Boolean reverseScored,
                                  @Size(max = 7) List<@jakarta.validation.Valid OptionRequest> options) {
    }

    @Transactional(readOnly = true)
    public Map<String, Object> adminOverview() {
        List<PsychometricTest> tests = testRepository.findAll();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tests", tests.stream().map(t -> Map.of("id", t.getId(), "title", t.getTitle(),
                "description", nz(t.getDescription()), "active", t.isActive())).toList());
        PsychometricTest test = tests.stream().filter(PsychometricTest::isActive).findFirst().orElse(tests.isEmpty() ? null : tests.get(0));
        if (test != null) {
            m.put("testId", test.getId());
            m.put("dimensions", dimensionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId()).stream().map(this::dimensionView).toList());
            m.put("questions", questionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId()).stream().map(this::questionView).toList());
        }
        m.put("stats", Map.of("completed", resultRepository.countByStatus("COMPLETED"), "inProgress", resultRepository.countByStatus("IN_PROGRESS")));
        return m;
    }

    private Map<String, Object> dimensionView(PsychometricDimension d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("code", d.getCode());
        m.put("name", d.getName());
        m.put("description", d.getDescription());
        m.put("lowLabel", d.getLowLabel());
        m.put("highLabel", d.getHighLabel());
        m.put("highText", d.getHighText());
        m.put("lowText", d.getLowText());
        m.put("environmentHigh", d.getEnvironmentHigh());
        m.put("environmentLow", d.getEnvironmentLow());
        m.put("developmentTip", d.getDevelopmentTip());
        m.put("displayOrder", d.getDisplayOrder());
        m.put("active", d.isActive());
        return m;
    }

    private Map<String, Object> questionView(PsychometricQuestion q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("text", q.getQuestionText());
        m.put("dimension", q.getDimension());
        m.put("displayOrder", q.getDisplayOrder());
        m.put("active", q.isActive());
        m.put("reverseScored", q.isReverseScored());
        m.put("options", q.getOptions().stream().map(o -> Map.of("id", o.getId(), "label", o.getLabel(), "score", o.getScore())).toList());
        return m;
    }

    @Transactional
    public Map<String, Object> updateTest(Long id, TestRequest r) {
        PsychometricTest t = testRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Test introuvable."));
        t.setTitle(r.title().trim());
        t.setDescription(r.description());
        if (r.active() != null) t.setActive(r.active());
        testRepository.save(t);
        return adminOverview();
    }

    @Transactional
    public Map<String, Object> saveDimension(Long testId, Long id, DimensionRequest r) {
        PsychometricTest test = testRepository.findById(testId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Test introuvable."));
        PsychometricDimension d;
        if (id == null) {
            if (dimensionRepository.existsByTestIdAndCodeIgnoreCase(testId, r.code())) {
                throw new ApiException(HttpStatus.CONFLICT, "Ce code de dimension existe déjà.");
            }
            d = new PsychometricDimension();
            d.setTest(test);
            d.setCode(r.code());
        } else {
            d = dimensionRepository.findById(id).filter(x -> x.getTest().getId().equals(testId))
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dimension introuvable."));
        }
        d.setName(r.name().trim());
        d.setDescription(r.description());
        d.setLowLabel(r.lowLabel());
        d.setHighLabel(r.highLabel());
        d.setHighText(r.highText());
        d.setLowText(r.lowText());
        d.setEnvironmentHigh(r.environmentHigh());
        d.setEnvironmentLow(r.environmentLow());
        d.setDevelopmentTip(r.developmentTip());
        d.setDisplayOrder(r.displayOrder() == null ? 0 : r.displayOrder());
        d.setActive(r.active() == null || r.active());
        dimensionRepository.save(d);
        return adminOverview();
    }

    @Transactional
    public Map<String, Object> saveQuestion(Long testId, Long id, QuestionRequest r) {
        PsychometricTest test = testRepository.findById(testId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Test introuvable."));
        if (!dimensionRepository.existsByTestIdAndCodeIgnoreCase(testId, r.dimension())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Dimension inconnue : créez-la d'abord.");
        }
        PsychometricQuestion q;
        if (id == null) {
            q = new PsychometricQuestion();
            q.setTest(test);
        } else {
            q = questionRepository.findById(id).filter(x -> x.getTest().getId().equals(testId))
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question introuvable."));
        }
        q.setQuestionText(r.text().trim());
        q.setDimension(r.dimension().trim().toUpperCase());
        q.setDisplayOrder(r.displayOrder() == null ? questionRepository.findByTestIdOrderByDisplayOrderAsc(testId).size() + 1 : r.displayOrder());
        q.setActive(r.active() == null || r.active());
        q.setReverseScored(Boolean.TRUE.equals(r.reverseScored()));
        List<OptionRequest> options = r.options() == null || r.options().isEmpty() ? defaultLikert() : r.options();
        if (options.size() < 2 || options.size() > 7) throw new ApiException(HttpStatus.BAD_REQUEST, "Entre 2 et 7 options de réponse.");
        q.getOptions().clear();
        if (q.getId() != null) questionRepository.saveAndFlush(q);
        int order = 1;
        for (OptionRequest o : options) {
            PsychometricAnswerOption opt = new PsychometricAnswerOption();
            opt.setQuestion(q);
            opt.setLabel(o.label().trim());
            opt.setScore(o.score());
            opt.setDisplayOrder(order++);
            q.getOptions().add(opt);
        }
        questionRepository.save(q);
        return adminOverview();
    }

    /** Désactivation plutôt que suppression si des réponses existent (historique préservé). */
    @Transactional
    public Map<String, Object> setQuestionActive(Long id, boolean active) {
        PsychometricQuestion q = questionRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question introuvable."));
        q.setActive(active);
        questionRepository.save(q);
        return adminOverview();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> adminResults(int page) {
        var result = resultRepository.findAllByOrderByIdDesc(PageRequest.of(Math.max(page, 0), 25));
        return Map.of("total", result.getTotalElements(), "items", result.getContent().stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("candidate", r.getCandidate().getUser().getFullName());
            m.put("status", r.getStatus());
            m.put("testTitle", r.getTest().getTitle());
            m.put("startedAt", r.getStartedAt());
            m.put("completedAt", r.getCompletedAt());
            m.put("consentGivenAt", r.getConsentGivenAt());
            return m;
        }).toList());
    }

    @Transactional
    public void adminDeleteResult(Long id) {
        resultRepository.delete(resultRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Résultat introuvable.")));
    }

    private static List<OptionRequest> defaultLikert() {
        return List.of(new OptionRequest("Strongly disagree", 1), new OptionRequest("Disagree", 2),
                new OptionRequest("Neutral", 3), new OptionRequest("Agree", 4), new OptionRequest("Strongly agree", 5));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
