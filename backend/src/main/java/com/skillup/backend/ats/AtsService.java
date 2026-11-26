package com.skillup.backend.ats;

import com.skillup.backend.ats.CvParser.DetectedSkill;
import com.skillup.backend.ats.CvParser.ParsedCv;
import com.skillup.backend.config.Json;
import com.skillup.backend.model.*;
import com.skillup.backend.repository.*;
import com.skillup.backend.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * ATS SkillUp.
 *  1. analyzeCv : extraction PDF + structuration + qualité générale du CV (indépendante d'une offre).
 *  2. match     : score de correspondance candidat / offre, entièrement explicable
 *                 (critères, poids, éléments trouvés / manquants).
 * Le score est une AIDE à la décision : il ne rejette jamais une candidature automatiquement.
 */
@Service
public class AtsService {

    private static final Logger log = LoggerFactory.getLogger(AtsService.class);

    public static final String DISCLAIMER = "This score is a decision-support indicator computed from the CV and profile. "
            + "It never rejects a candidate automatically: final decisions are always made by a recruiter.";

    private static final Set<String> STOPWORDS = Set.copyOf(Arrays.asList(
            "the", "and", "for", "with", "you", "our", "are", "will", "your", "this", "that", "have", "from", "who",
            "all", "can", "able", "work", "working", "team", "role", "job", "years", "year", "experience", "knowledge",
            "strong", "good", "skills", "skill", "must", "should", "into", "about", "join", "help", "using", "use",
            "looking", "we're", "were", "new", "plus", "etc", "such", "within", "across", "also", "other", "more",
            "les", "des", "une", "pour", "avec", "dans", "sur", "par", "est", "sont", "vous", "nous", "notre", "votre",
            "qui", "que", "aux", "ans", "plus", "bonne", "bonnes", "connaissance", "connaissances", "competences",
            "experience", "poste", "equipe", "profil", "mission", "missions", "etre", "avoir", "ainsi", "tout", "tous"));

    private final CvParser parser;
    private final FileStorageService storage;
    private final SkillRepository skillRepository;
    private final CvAnalysisRepository analysisRepository;
    private final CvAnalysisSkillRepository analysisSkillRepository;
    private final JobMatchRepository matchRepository;
    private final CandidateExperienceRepository experienceRepository;
    private final Json json;

    public AtsService(CvParser parser, FileStorageService storage, SkillRepository skillRepository,
                      CvAnalysisRepository analysisRepository, CvAnalysisSkillRepository analysisSkillRepository,
                      JobMatchRepository matchRepository, CandidateExperienceRepository experienceRepository, Json json) {
        this.parser = parser;
        this.storage = storage;
        this.skillRepository = skillRepository;
        this.analysisRepository = analysisRepository;
        this.analysisSkillRepository = analysisSkillRepository;
        this.matchRepository = matchRepository;
        this.experienceRepository = experienceRepository;
        this.json = json;
    }

    // ==================================================================
    // 1. Analyse d'un CV
    // ==================================================================

    @Transactional
    public CvAnalysis analyzeCv(Cv cv) {
        CvAnalysis analysis = new CvAnalysis();
        analysis.setCv(cv);
        analysis.setStatus("PENDING");
        analysis = analysisRepository.save(analysis);
        try {
            CvParser.Extracted extracted = parser.extract(storage.read(cv.getStoragePath()));
            List<Skill> dictionary = skillRepository.findAll();
            ParsedCv parsed = parser.parse(extracted.text(), extracted.pages(), dictionary);
            fillAnalysis(analysis, parsed);
            for (DetectedSkill ds : parsed.skills()) {
                CvAnalysisSkill row = new CvAnalysisSkill();
                row.setCvAnalysis(analysis);
                row.setSkill(skillRepository.getReferenceById(ds.skillId()));
                row.setConfidenceScore(ds.confidence());
                analysisSkillRepository.save(row);
            }
            analysis.setStatus("COMPLETED");
        } catch (IOException | RuntimeException ex) {
            log.warn("Analyse ATS impossible pour le CV {} : {}", cv.getId(), ex.getMessage());
            analysis.setStatus("FAILED");
            analysis.setErrorMessage("The PDF could not be read (it may be encrypted, corrupted or image-only).");
        }
        analysis.setAnalyzedAt(LocalDateTime.now());
        return analysisRepository.save(analysis);
    }

    private void fillAnalysis(CvAnalysis a, ParsedCv p) {
        List<String> tips = new ArrayList<>();
        boolean readable = p.wordCount() >= 40;

        // Mise en forme / lisibilité ATS
        double formatting = 0;
        formatting += p.emails().isEmpty() ? 0 : 15;
        formatting += p.phones().isEmpty() ? 0 : 10;
        formatting += Boolean.TRUE.equals(p.sections().get("experience")) ? 15 : 0;
        formatting += Boolean.TRUE.equals(p.sections().get("education")) ? 15 : 0;
        formatting += Boolean.TRUE.equals(p.sections().get("skills")) ? 15 : 0;
        formatting += Boolean.TRUE.equals(p.sections().get("summary")) ? 5 : 0;
        formatting += Boolean.TRUE.equals(p.sections().get("languages")) ? 5 : 0;
        formatting += Boolean.TRUE.equals(p.sections().get("projects")) ? 5 : 0;
        int w = p.wordCount();
        formatting += (w >= 200 && w <= 1200) ? 15 : (w >= 100 && w <= 1800) ? 8 : 0;

        double skills = Math.min(100, p.skills().size() * 8.0);
        double experience = p.yearsOfExperience() > 0 || !p.experiences().isEmpty()
                ? Math.min(100, 25 + p.yearsOfExperience() * 15 + p.experiences().size() * 5) : 10;
        double keywords = Math.min(100, p.actionVerbs() * 7.0 + p.quantifiedAchievements() * 6.0);

        if (!readable) {
            tips.add("Very little text could be extracted. If your CV is a scanned image, export it as a text-based PDF so ATS tools can read it.");
        }
        if (p.emails().isEmpty()) tips.add("Add a professional email address.");
        if (p.phones().isEmpty()) tips.add("Add a phone number.");
        p.sections().forEach((k, present) -> {
            if (!present && List.of("experience", "education", "skills").contains(k)) {
                tips.add("Add a clearly titled \"" + capitalize(k) + "\" section so it can be identified automatically.");
            }
        });
        if (w > 0 && w < 200) tips.add("Your CV is short (" + w + " words). Describe your projects and responsibilities in more detail.");
        if (w > 1800) tips.add("Your CV is long (" + w + " words). Keep the most relevant information.");
        if (p.skills().size() < 5) tips.add("List your technical skills explicitly (languages, frameworks, tools).");
        if (p.quantifiedAchievements() == 0) tips.add("Quantify achievements (e.g. \"reduced load time by 30%\").");
        if (p.actionVerbs() < 3) tips.add("Start bullet points with action verbs (developed, designed, led...).");
        if (p.links().stream().noneMatch(l -> l.toLowerCase().contains("github"))) {
            tips.add("Add your GitHub profile link: it can strengthen your SkillUp Digital Skill Passport.");
        }

        double ats = readable ? formatting * 0.35 + skills * 0.25 + experience * 0.2 + keywords * 0.2 : formatting * 0.2;

        a.setFormattingScore(round(formatting));
        a.setSkillsScore(round(skills));
        a.setExperienceScore(round(experience));
        a.setKeywordsScore(round(keywords));
        a.setAtsScore(round(ats));
        a.setPageCount(p.pages());
        a.setExtractedText(p.text().length() > 200_000 ? p.text().substring(0, 200_000) : p.text());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("wordCount", p.wordCount());
        data.put("emails", p.emails());
        data.put("phones", p.phones());
        data.put("links", p.links());
        data.put("sections", p.sections());
        data.put("skills", p.skills().stream().map(s -> Map.of("name", s.name(), "category", s.category() == null ? "OTHER" : s.category(),
                "occurrences", s.occurrences(), "inSkillsSection", s.inSkillsSection(), "confidence", s.confidence())).toList());
        data.put("highestEducation", p.highestEducation() == null ? null : p.highestEducation().name());
        data.put("educationLines", p.educationLines());
        data.put("experiences", p.experiences().stream().map(e -> Map.of("context", e.context(), "period", e.period(), "months", e.months())).toList());
        data.put("yearsOfExperience", p.yearsOfExperience());
        data.put("yearsSource", p.yearsSource());
        data.put("actionVerbs", p.actionVerbs());
        data.put("quantifiedAchievements", p.quantifiedAchievements());
        a.setExtractedData(json.write(data));
        a.setRecommendations(json.write(tips));
        a.setSummary(String.format(Locale.ROOT, "%d page(s), %d words, %d skills detected, ~%.1f years of dated experience, highest education: %s.",
                p.pages(), p.wordCount(), p.skills().size(), p.yearsOfExperience(),
                p.highestEducation() == null ? "not detected" : p.highestEducation().name().replace('_', ' ').toLowerCase()));
    }

    // ==================================================================
    // 2. Correspondance candidat / offre (explicable)
    // ==================================================================

    public record MatchResult(double score, int matched, int missing, List<String> matchedSkills,
                              List<String> missingSkills, Map<String, Object> breakdown, String summary,
                              CvAnalysis analysis) {
    }

    /** Calcule sans enregistrer (aperçu candidat). */
    @Transactional(readOnly = true)
    public MatchResult compute(CandidateProfile candidate, JobOffer job, Cv cv) {
        CvAnalysis analysis = null;
        if (cv != null) {
            analysis = analysisRepository.findFirstByCvIdOrderByIdDesc(cv.getId())
                    .filter(a -> "COMPLETED".equals(a.getStatus())).orElse(null);
        }
        if (analysis == null) {
            analysis = analysisRepository.findCompletedForCandidate(candidate.getId(), PageRequest.of(0, 1))
                    .stream().findFirst().orElse(null);
        }
        Map<String, Object> cvData = analysis == null ? Map.of() : json.readMap(analysis.getExtractedData());
        String cvText = analysis == null || analysis.getExtractedText() == null ? "" : analysis.getExtractedText();

        // Compétences du candidat : CV (preuve) et profil (déclaratif)
        Set<String> cvSkills = new HashSet<>();
        Object rawSkills = cvData.get("skills");
        if (rawSkills instanceof List<?> list) {
            for (Object o : list) if (o instanceof Map<?, ?> m && m.get("name") != null) cvSkills.add(m.get("name").toString().toLowerCase());
        }
        Set<String> profileSkills = candidate.getSkills().stream().map(s -> s.getName().toLowerCase()).collect(Collectors.toSet());

        List<Map<String, Object>> components = new ArrayList<>();

        // --- Critère 1 : compétences requises (50) ---
        List<String> required = job.getSkills().stream().map(Skill::getName).sorted().toList();
        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        List<Map<String, Object>> skillDetails = new ArrayList<>();
        double skillPoints = 0;
        for (String s : required) {
            boolean inCv = cvSkills.contains(s.toLowerCase());
            boolean inProfile = profileSkills.contains(s.toLowerCase());
            double credit = inCv ? 1.0 : inProfile ? 0.75 : 0;
            skillPoints += credit;
            List<String> sources = new ArrayList<>();
            if (inCv) sources.add("CV");
            if (inProfile) sources.add("PROFILE");
            if (credit > 0) matchedSkills.add(s); else missingSkills.add(s);
            skillDetails.add(Map.of("skill", s, "found", credit > 0, "sources", sources, "credit", credit));
        }
        Double skillScore = required.isEmpty() ? null : skillPoints / required.size() * 100;
        components.add(component("skills", "Required skills", 50, skillScore,
                required.isEmpty() ? "The job offer lists no required skills: criterion not applied."
                        : String.format(Locale.ROOT, "%d of %d required skills found. Skills found in the CV count 100%%; skills only declared in the profile count 75%%.",
                        matchedSkills.size(), required.size()),
                Map.of("skills", skillDetails)));

        // --- Critère 2 : mots-clés de l'offre (20) ---
        String candidateText = CvParser.normalize(cvText + " " + nz(candidate.getHeadline()) + " " + nz(candidate.getSummary())
                + " " + experienceRepository.findByCandidateIdOrderByStartDateDesc(candidate.getId()).stream()
                .map(e -> e.getJobTitle() + " " + nz(e.getDescription())).collect(Collectors.joining(" ")));
        List<String> keywords = keywords(job);
        List<String> foundKw = new ArrayList<>();
        List<String> missingKw = new ArrayList<>();
        for (String k : keywords) {
            if (Pattern.compile("(?<![a-z0-9])" + Pattern.quote(k) + "(?![a-z0-9])").matcher(candidateText).find()) foundKw.add(k);
            else missingKw.add(k);
        }
        Double kwScore = keywords.isEmpty() ? null : foundKw.size() * 100.0 / keywords.size();
        components.add(component("keywords", "Job description keywords", 20, kwScore,
                keywords.isEmpty() ? "Not enough descriptive text in the offer."
                        : String.format(Locale.ROOT, "%d of %d key terms from the job title and description appear in the CV or profile.", foundKw.size(), keywords.size()),
                Map.of("found", foundKw, "missing", missingKw)));

        // --- Critère 3 : expérience (20) ---
        Integer requiredYears = job.getMinYearsExperience() != null ? job.getMinYearsExperience()
                : job.getExperienceLevel() != null ? job.getExperienceLevel().impliedYears() : null;
        double cvYears = cvData.get("yearsOfExperience") instanceof Number n ? n.doubleValue() : 0;
        double profileYears = candidate.getYearsOfExperience() == null ? 0 : candidate.getYearsOfExperience();
        double dated = experienceRepository.findByCandidateIdOrderByStartDateDesc(candidate.getId()).stream()
                .mapToDouble(e -> ChronoUnit.MONTHS.between(e.getStartDate(), e.getEndDate() == null ? LocalDate.now() : e.getEndDate()) / 12.0)
                .sum();
        double candidateYears = Math.max(cvYears, Math.max(profileYears, dated));
        Double expScore;
        String expText;
        if (requiredYears == null || requiredYears == 0) {
            expScore = 100.0;
            expText = "No minimum experience required for this offer.";
        } else {
            expScore = Math.min(100, candidateYears / requiredYears * 100);
            expText = String.format(Locale.ROOT, "About %.1f year(s) of experience identified for %d year(s) expected.", candidateYears, requiredYears);
        }
        components.add(component("experience", "Experience", 20, expScore, expText,
                Map.of("requiredYears", requiredYears == null ? 0 : requiredYears, "candidateYears", round(candidateYears),
                        "sources", Map.of("cv", round(cvYears), "profileDeclared", profileYears, "profileEntries", round(dated)))));

        // --- Critère 4 : formation (10) ---
        EducationLevel cvEdu = EducationLevel.fromInput(cvData.get("highestEducation") == null ? null : cvData.get("highestEducation").toString());
        EducationLevel candEdu = CvParser.rank(cvEdu) >= CvParser.rank(candidate.getEducationLevel()) ? cvEdu : candidate.getEducationLevel();
        Double eduScore;
        String eduText;
        if (job.getEducationLevel() == null) {
            eduScore = 100.0;
            eduText = "No education requirement for this offer.";
        } else {
            int gap = CvParser.rank(job.getEducationLevel()) - CvParser.rank(candEdu);
            eduScore = gap <= 0 ? 100.0 : gap == 1 ? 60.0 : 30.0;
            eduText = "Expected: " + label(job.getEducationLevel()) + " — identified: " + (candEdu == null ? "not identified" : label(candEdu)) + ".";
        }
        components.add(component("education", "Education", 10, eduScore, eduText,
                Map.of("required", job.getEducationLevel() == null ? "NONE" : job.getEducationLevel().name(),
                        "candidate", candEdu == null ? "UNKNOWN" : candEdu.name())));

        // --- Score final (poids redistribués si un critère n'est pas applicable) ---
        double weightSum = 0, total = 0;
        for (Map<String, Object> c : components) {
            if (c.get("score") instanceof Double sc) {
                double wgt = ((Number) c.get("weight")).doubleValue();
                weightSum += wgt;
                total += wgt * sc;
            }
        }
        double score = weightSum == 0 ? 0 : round(total / weightSum);
        for (Map<String, Object> c : components) {
            if (c.get("score") instanceof Double sc && weightSum > 0) {
                c.put("effectiveWeight", round(((Number) c.get("weight")).doubleValue() * 100 / weightSum));
                c.put("points", round(((Number) c.get("weight")).doubleValue() * sc / weightSum));
            } else {
                c.put("effectiveWeight", 0.0);
                c.put("points", 0.0);
            }
        }

        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("components", components);
        breakdown.put("dataSources", Map.of(
                "cvAnalyzed", analysis != null,
                "cvAnalysisId", analysis == null ? 0 : analysis.getId(),
                "profileSkills", profileSkills.size()));
        breakdown.put("disclaimer", DISCLAIMER);

        String level = score >= 75 ? "Strong match" : score >= 50 ? "Partial match" : "Limited match";
        String summary = level + String.format(Locale.ROOT, " (%.0f/100): %d/%d required skills", score, matchedSkills.size(), required.size())
                + (missingSkills.isEmpty() ? "." : ", missing " + String.join(", ", missingSkills.stream().limit(5).toList()) + ".")
                + (analysis == null ? " No analysed CV available: score based on the profile only." : "");
        return new MatchResult(score, matchedSkills.size(), missingSkills.size(), matchedSkills, missingSkills,
                breakdown, summary, analysis);
    }

    /** Calcule et enregistre dans job_matches (une ligne par couple candidat / offre). */
    @Transactional
    public JobMatch match(Application application) {
        MatchResult r = compute(application.getCandidate(), application.getJobOffer(), application.getCv());
        JobMatch m = matchRepository.findByCandidateIdAndJobOfferId(application.getCandidate().getId(), application.getJobOffer().getId())
                .orElseGet(JobMatch::new);
        m.setCandidate(application.getCandidate());
        m.setJobOffer(application.getJobOffer());
        m.setCvAnalysis(r.analysis());
        m.setMatchScore(r.score());
        m.setMatchedSkillsCount(r.matched());
        m.setMissingSkillsCount(r.missing());
        m.setMatchedSkills(json.write(r.matchedSkills()));
        m.setMissingSkills(json.write(r.missingSkills()));
        m.setAtsBreakdown(json.write(r.breakdown()));
        m.setSummary(r.summary());
        m.setCalculatedAt(LocalDateTime.now());
        application.setMatchScore(r.score());
        return matchRepository.save(m);
    }

    /** Mots-clés significatifs de l'offre (titre pondéré x2), hors mots vides et compétences déjà évaluées. */
    private List<String> keywords(JobOffer job) {
        Set<String> skillNames = job.getSkills().stream().map(s -> CvParser.normalize(s.getName())).collect(Collectors.toSet());
        Map<String, Integer> freq = new HashMap<>();
        addTokens(freq, job.getTitle(), 2);
        addTokens(freq, job.getDescription(), 1);
        addTokens(freq, job.getRequirements(), 1);
        return freq.entrySet().stream()
                .filter(e -> !skillNames.contains(e.getKey()))
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(12).map(Map.Entry::getKey).toList();
    }

    private void addTokens(Map<String, Integer> freq, String text, int weight) {
        if (text == null) return;
        for (String t : CvParser.normalize(text).split("[^a-z0-9+#.]+")) {
            String token = t.replaceAll("^[.]+|[.]+$", "");
            if (token.length() < 4 || STOPWORDS.contains(token) || token.chars().allMatch(Character::isDigit)) continue;
            freq.merge(token, weight, Integer::sum);
        }
    }

    private static Map<String, Object> component(String key, String label, int weight, Double score, String explanation,
                                                 Map<String, Object> details) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("key", key);
        c.put("label", label);
        c.put("weight", weight);
        c.put("score", score == null ? null : round(score));
        c.put("applicable", score != null);
        c.put("explanation", explanation);
        c.put("details", details);
        return c;
    }

    private static String label(EducationLevel e) {
        return capitalize(e.name().replace('_', ' ').toLowerCase());
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    public static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
