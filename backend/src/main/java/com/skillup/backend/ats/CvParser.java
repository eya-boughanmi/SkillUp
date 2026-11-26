package com.skillup.backend.ats;

import com.skillup.backend.model.EducationLevel;
import com.skillup.backend.model.Skill;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extraction et structuration d'un CV PDF (français / anglais).
 * Approche transparente à base de règles : chaque information extraite est
 * traçable (section, ligne, motif), ce qui rend le score ATS explicable.
 */
@Component
public class CvParser {

    public static final int MAX_PAGES = 10;

    /** Termes trop ambigus en langage courant : comptés seulement dans la section Compétences. */
    private static final Set<String> AMBIGUOUS = Set.of("express", "rest", "spring", "go", "ml", "ts", "node", "r",
            "c", "communication", "bootstrap", "agile", "flask", "swift", "rust", "dart", "oracle", "linux", "bash",
            "mongo", "teamwork", "jira", "maven", "next.js", "vue", "aws", "azure", "pandas");

    private static final Map<String, List<String>> SECTION_HEADINGS = new LinkedHashMap<>();

    static {
        SECTION_HEADINGS.put("summary", List.of("summary", "profile", "profil", "about me", "a propos", "objective", "objectif", "resume"));
        SECTION_HEADINGS.put("experience", List.of("experience", "experiences", "work experience", "professional experience",
                "experience professionnelle", "experiences professionnelles", "employment", "employment history",
                "parcours professionnel", "stages", "internships", "work history"));
        SECTION_HEADINGS.put("education", List.of("education", "formation", "formations", "etudes", "academic background",
                "parcours academique", "diplomes", "cursus", "education and training"));
        SECTION_HEADINGS.put("skills", List.of("skills", "competences", "technical skills", "competences techniques",
                "hard skills", "soft skills", "technologies", "outils", "tools", "competences informatiques", "key skills"));
        SECTION_HEADINGS.put("languages", List.of("languages", "langues", "language skills", "competences linguistiques"));
        SECTION_HEADINGS.put("projects", List.of("projects", "projets", "academic projects", "projets academiques", "personal projects", "projets personnels"));
        SECTION_HEADINGS.put("certifications", List.of("certifications", "certificats", "certificates", "licenses & certifications"));
    }

    private static final String MONTHS = "jan(?:uary|vier)?|feb(?:ruary)?|f[eé]v(?:rier)?|mar(?:ch|s)?|apr(?:il)?|avr(?:il)?"
            + "|may|mai|jun(?:e)?|juin|jul(?:y)?|juil(?:let)?|aug(?:ust)?|ao[uû]t?|sep(?:t(?:ember|embre)?)?"
            + "|oct(?:ober|obre)?|nov(?:ember|embre)?|dec(?:ember)?|d[eé]c(?:embre)?";
    private static final String DATE = "(?:(?:" + MONTHS + ")\\.?\\s+|\\d{1,2}\\s*/\\s*)?(?:19|20)\\d{2}";
    private static final String PRESENT = "present|current|now|today|aujourd'hui|aujourd’hui|pr[eé]sent|actuel(?:lement)?|en cours|ce jour|ongoing";
    private static final Pattern RANGE = Pattern.compile("(" + DATE + ")\\s*(?:-|–|—|to|à|a|au|until|jusqu'?à|›|>)\\s*(" + DATE + "|" + PRESENT + ")",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern YEARS_STATED = Pattern.compile("(\\d{1,2})\\+?\\s*(?:years?|yrs?|ans|années)\\s+(?:of\\s+)?(?:d['’]\\s*)?(?:experience|exp[eé]rience)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(?:\\+\\d{1,3}[\\s.-]?)?(?:\\(?\\d{2,3}\\)?[\\s.-]?){2,4}\\d{2,4}");
    private static final Pattern LINK = Pattern.compile("(?:https?://)?(?:www\\.)?(?:github\\.com|linkedin\\.com|gitlab\\.com)/[A-Za-z0-9_./-]+",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BAC_PLUS = Pattern.compile("bac\\s*\\+\\s*(\\d)", Pattern.CASE_INSENSITIVE);

    private static final Map<EducationLevel, List<String>> DEGREES = new LinkedHashMap<>();

    static {
        DEGREES.put(EducationLevel.DOCTORATE, List.of("phd", "ph.d", "doctorat", "doctorate", "doctoral"));
        DEGREES.put(EducationLevel.ENGINEERING, List.of("ingenieur", "engineering degree", "diplome d'ingenieur", "cycle ingenieur", "cycle d'ingenieur", "master of engineering"));
        DEGREES.put(EducationLevel.MASTER, List.of("master", "mastere", "msc", "m.sc", "mba", "master's"));
        DEGREES.put(EducationLevel.BACHELOR, List.of("bachelor", "licence", "bsc", "b.sc", "license", "bachelor's", "undergraduate"));
        DEGREES.put(EducationLevel.ASSOCIATE, List.of("bts", "dut", "associate degree", "technicien superieur"));
        DEGREES.put(EducationLevel.HIGH_SCHOOL, List.of("baccalaureat", "high school", "lycee", "bac "));
    }

    private static final List<String> ACTION_VERBS = List.of("developed", "built", "designed", "implemented", "led", "managed",
            "created", "improved", "optimized", "optimised", "delivered", "launched", "automated", "deployed", "integrated",
            "reduced", "increased", "achieved", "coordinated", "maintained", "migrated", "analyzed", "analysed",
            "developpe", "concu", "realise", "gere", "mis en place", "optimise", "ameliore", "deploye", "integre",
            "automatise", "encadre", "pilote", "cree", "participe", "contribue");

    public record DetectedSkill(Long skillId, String name, String category, int occurrences, boolean inSkillsSection,
                                double confidence) {
    }

    public record ExperienceEntry(String context, String period, int months) {
    }

    public record ParsedCv(String text, int pages, int wordCount, List<String> emails, List<String> phones,
                           List<String> links, Map<String, Boolean> sections, List<DetectedSkill> skills,
                           EducationLevel highestEducation, List<String> educationLines,
                           List<ExperienceEntry> experiences, double yearsOfExperience, String yearsSource,
                           int actionVerbs, int quantifiedAchievements) {
    }

    /** Texte brut + nombre de pages. Lève IOException si le PDF est illisible / chiffré. */
    public record Extracted(String text, int pages) {
    }

    public Extracted extract(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            if (document.isEncrypted()) {
                throw new IOException("PDF protégé par mot de passe");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setStartPage(1);
            stripper.setEndPage(Math.min(document.getNumberOfPages(), MAX_PAGES));
            String text = stripper.getText(document);
            return new Extracted(text == null ? "" : text.replace(' ', ' '), document.getNumberOfPages());
        }
    }

    public ParsedCv parse(String rawText, int pages, List<Skill> dictionary) {
        String text = rawText == null ? "" : rawText;
        List<String> lines = Arrays.stream(text.split("\\R")).map(String::trim).toList();
        Map<String, String> sectionText = splitSections(lines);
        Map<String, Boolean> sections = new LinkedHashMap<>();
        SECTION_HEADINGS.keySet().forEach(k -> sections.put(k, sectionText.containsKey(k)));

        String normalized = normalize(text);
        int wordCount = normalized.isBlank() ? 0 : normalized.split("\\s+").length;

        List<String> emails = distinct(EMAIL.matcher(text), 3);
        List<String> phones = distinct(PHONE.matcher(text), 3).stream()
                .filter(p -> p.replaceAll("\\D", "").length() >= 8).toList();
        List<String> links = distinct(LINK.matcher(text), 5);

        List<DetectedSkill> skills = detectSkills(text, sectionText.getOrDefault("skills", ""), dictionary);

        // Formation
        String eduSource = sectionText.getOrDefault("education", text);
        EducationLevel highest = detectEducation(normalize(eduSource));
        if (highest == null) highest = detectEducation(normalized);
        List<String> educationLines = sectionText.containsKey("education")
                ? Arrays.stream(sectionText.get("education").split("\\R")).map(String::trim)
                .filter(l -> l.length() > 3).limit(8).toList()
                : List.of();

        // Expérience
        String expSource = sectionText.containsKey("experience") ? sectionText.get("experience") : text;
        String eduBlock = sectionText.getOrDefault("education", "");
        List<ExperienceEntry> experiences = new ArrayList<>();
        List<int[]> intervals = new ArrayList<>();
        List<String> expLines = Arrays.stream(expSource.split("\\R")).map(String::trim).toList();
        for (int i = 0; i < expLines.size(); i++) {
            String line = expLines.get(i);
            Matcher m = RANGE.matcher(line);
            while (m.find()) {
                if (!sectionText.containsKey("experience") && !eduBlock.isEmpty() && eduBlock.contains(line)) continue;
                YearMonth start = parseDate(m.group(1), false);
                YearMonth end = parseDate(m.group(2), true);
                if (start == null || end == null || end.isBefore(start)) continue;
                int startIdx = start.getYear() * 12 + start.getMonthValue();
                int endIdx = end.getYear() * 12 + end.getMonthValue();
                intervals.add(new int[]{startIdx, endIdx});
                String context = line.replace(m.group(), "").replaceAll("[|•·,–-]+\\s*$", "").trim();
                if (context.length() < 4 && i > 0) context = expLines.get(i - 1);
                if (context.length() > 140) context = context.substring(0, 140) + "…";
                experiences.add(new ExperienceEntry(context, m.group().trim(), endIdx - startIdx + 1));
            }
        }
        double yearsFromRanges = mergedMonths(intervals) / 12.0;
        double yearsStated = 0;
        Matcher ys = YEARS_STATED.matcher(text);
        while (ys.find()) yearsStated = Math.max(yearsStated, Integer.parseInt(ys.group(1)));
        double years = Math.max(yearsFromRanges, yearsStated);
        String yearsSource = years == 0 ? "none" : (yearsStated > yearsFromRanges ? "stated" : "date ranges");

        int verbs = 0;
        for (String v : ACTION_VERBS) {
            Matcher vm = Pattern.compile("\\b" + Pattern.quote(v) + "\\w*").matcher(normalized);
            while (vm.find()) verbs++;
        }
        int quantified = 0;
        Matcher q = Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s?(?:%|k\\b|\\+|x\\b|users|utilisateurs|clients|projects|projets)",
                Pattern.CASE_INSENSITIVE).matcher(text);
        while (q.find()) quantified++;

        return new ParsedCv(text, pages, wordCount, emails, phones, links, sections, skills, highest, educationLines,
                experiences.stream().limit(15).toList(), Math.round(years * 10) / 10.0, yearsSource, verbs, quantified);
    }

    // ------------------------------------------------------------------

    private Map<String, String> splitSections(List<String> lines) {
        Map<String, StringBuilder> out = new LinkedHashMap<>();
        String current = null;
        for (String line : lines) {
            String key = headingKey(line);
            if (key != null) {
                current = key;
                out.computeIfAbsent(key, k -> new StringBuilder());
                continue;
            }
            if (current != null) out.get(current).append(line).append('\n');
        }
        Map<String, String> result = new LinkedHashMap<>();
        out.forEach((k, v) -> result.put(k, v.toString()));
        return result;
    }

    private String headingKey(String line) {
        if (line.isEmpty() || line.length() > 45) return null;
        String n = normalize(line).replaceAll("[^a-z' &]", " ").replaceAll("\\s+", " ").trim();
        if (n.isEmpty() || n.split(" ").length > 5) return null;
        for (var e : SECTION_HEADINGS.entrySet()) {
            for (String h : e.getValue()) {
                if (n.equals(h) || n.startsWith(h + " ") && n.length() <= h.length() + 15) return e.getKey();
            }
        }
        return null;
    }

    private List<DetectedSkill> detectSkills(String text, String skillsSection, List<Skill> dictionary) {
        List<DetectedSkill> found = new ArrayList<>();
        for (Skill skill : dictionary) {
            Set<String> terms = new LinkedHashSet<>();
            terms.add(skill.getName().toLowerCase());
            if (skill.getAliases() != null) {
                for (String a : skill.getAliases().split(",")) if (!a.isBlank()) terms.add(a.trim().toLowerCase());
            }
            int occurrences = 0;
            boolean inSection = false;
            for (String term : terms) {
                boolean ambiguous = AMBIGUOUS.contains(term);
                Pattern p = Pattern.compile("(?<![\\p{L}\\d+#.])" + Pattern.quote(term) + "(?![\\p{L}\\d+#])",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                int inSkills = count(p, skillsSection);
                int total = ambiguous ? inSkills : count(p, text);
                occurrences += total;
                inSection |= inSkills > 0;
            }
            if (occurrences > 0) {
                double confidence = Math.min(100, 55 + (inSection ? 20 : 0) + Math.min(25, (occurrences - 1) * 8));
                found.add(new DetectedSkill(skill.getId(), skill.getName(), skill.getCategory(), occurrences, inSection, confidence));
            }
        }
        found.sort(Comparator.comparingDouble(DetectedSkill::confidence).reversed().thenComparing(DetectedSkill::name));
        return found;
    }

    private EducationLevel detectEducation(String normalized) {
        EducationLevel best = null;
        Matcher bac = BAC_PLUS.matcher(normalized);
        while (bac.find()) {
            int n = Integer.parseInt(bac.group(1));
            EducationLevel lvl = n >= 8 ? EducationLevel.DOCTORATE : n >= 5 ? EducationLevel.MASTER
                    : n >= 3 ? EducationLevel.BACHELOR : EducationLevel.ASSOCIATE;
            best = higher(best, lvl);
        }
        for (var e : DEGREES.entrySet()) {
            for (String kw : e.getValue()) {
                if (Pattern.compile("(?<![a-z])" + Pattern.quote(kw.trim()) + "(?![a-z])").matcher(normalized).find()) {
                    best = higher(best, e.getKey());
                }
            }
        }
        return best;
    }

    public static int rank(EducationLevel level) {
        if (level == null) return 0;
        return switch (level) {
            case HIGH_SCHOOL -> 1;
            case ASSOCIATE -> 2;
            case BACHELOR -> 3;
            case MASTER, ENGINEERING -> 4;
            case DOCTORATE -> 5;
            case OTHER -> 0;
        };
    }

    private static EducationLevel higher(EducationLevel a, EducationLevel b) {
        if (a == null) return b;
        return rank(b) > rank(a) ? b : a;
    }

    private YearMonth parseDate(String raw, boolean isEnd) {
        String s = normalize(raw).trim();
        if (s.matches("(?i)(" + normalize(PRESENT) + ").*")) {
            return YearMonth.from(LocalDate.now());
        }
        Matcher y = Pattern.compile("(19|20)\\d{2}").matcher(s);
        if (!y.find()) return null;
        int year = Integer.parseInt(y.group());
        if (year > LocalDate.now().getYear() + 1) return null;
        int month = isEnd ? 12 : 1;
        Matcher num = Pattern.compile("(\\d{1,2})\\s*/").matcher(s);
        if (num.find()) {
            int mm = Integer.parseInt(num.group(1));
            if (mm >= 1 && mm <= 12) month = mm;
        } else {
            String[][] names = {{"jan"}, {"feb", "fev"}, {"mar"}, {"apr", "avr"}, {"may", "mai"}, {"jun", "juin"},
                    {"jul", "juil"}, {"aug", "aou"}, {"sep"}, {"oct"}, {"nov"}, {"dec"}};
            outer:
            for (int i = 0; i < names.length; i++) {
                for (String n : names[i]) {
                    if (s.startsWith(n)) {
                        month = i + 1;
                        break outer;
                    }
                }
            }
        }
        YearMonth ym = YearMonth.of(year, month);
        YearMonth now = YearMonth.from(LocalDate.now());
        return ym.isAfter(now) ? now : ym;
    }

    private static int mergedMonths(List<int[]> intervals) {
        if (intervals.isEmpty()) return 0;
        intervals.sort(Comparator.comparingInt(a -> a[0]));
        int total = 0;
        int curStart = intervals.get(0)[0];
        int curEnd = intervals.get(0)[1];
        for (int[] iv : intervals.subList(1, intervals.size())) {
            if (iv[0] <= curEnd + 1) {
                curEnd = Math.max(curEnd, iv[1]);
            } else {
                total += curEnd - curStart + 1;
                curStart = iv[0];
                curEnd = iv[1];
            }
        }
        total += curEnd - curStart + 1;
        return total;
    }

    private static int count(Pattern p, String text) {
        if (text == null || text.isEmpty()) return 0;
        Matcher m = p.matcher(text);
        int c = 0;
        while (m.find()) c++;
        return c;
    }

    private static List<String> distinct(Matcher m, int limit) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        while (m.find() && set.size() < limit) set.add(m.group().trim());
        return new ArrayList<>(set);
    }

    /** minuscules sans accents, pour comparer FR/EN. */
    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT);
    }
}
