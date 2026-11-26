package com.skillup.backend.github;

import com.skillup.backend.ats.CvParser;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Règles de détection de technologies dans un dépôt GitHub.
 * Chaque détection est associée à une SOURCE et à une FORCE de preuve :
 *  3 = fichier de configuration / dépendance déclarée, ou part importante du code
 *  2 = langage principal, topic GitHub
 *  1 = simple mention dans le README ou la description
 * Une mention n'est jamais présentée comme une maîtrise.
 */
public final class TechDetector {

    private TechDetector() {
    }

    public record Rule(String name, String category, List<String> textTerms, List<String> rootFiles,
                       Map<String, List<String>> fileContains) {
    }

    public record Evidence(String source, int strength, String detail) {
    }

    /** Fichiers de dépendances lus (si présents à la racine). */
    public static final List<String> DEPENDENCY_FILES = List.of("package.json", "pom.xml", "build.gradle",
            "build.gradle.kts", "composer.json", "requirements.txt", "pubspec.yaml", "pyproject.toml");

    public static final List<Rule> RULES = List.of(
            rule("React", "FRAMEWORK", List.of("react", "reactjs", "react.js"), List.of(), Map.of("package.json", List.of("\"react\""))),
            rule("React Native", "FRAMEWORK", List.of("react native", "react-native"), List.of(), Map.of("package.json", List.of("\"react-native\""))),
            rule("Angular", "FRAMEWORK", List.of("angular"), List.of("angular.json"), Map.of("package.json", List.of("@angular/core"))),
            rule("Vue.js", "FRAMEWORK", List.of("vue.js", "vuejs", "vue 3"), List.of("vue.config.js"), Map.of("package.json", List.of("\"vue\""))),
            rule("Next.js", "FRAMEWORK", List.of("next.js", "nextjs"), List.of("next.config.js", "next.config.mjs", "next.config.ts"), Map.of("package.json", List.of("\"next\""))),
            rule("Node.js", "FRAMEWORK", List.of("node.js", "nodejs"), List.of(), Map.of("package.json", List.of("\"express\"", "\"koa\"", "\"@nestjs/core\"", "\"fastify\""))),
            rule("Express", "FRAMEWORK", List.of("express.js", "expressjs"), List.of(), Map.of("package.json", List.of("\"express\""))),
            rule("Spring Boot", "FRAMEWORK", List.of("spring boot", "spring-boot", "springboot"), List.of(),
                    Map.of("pom.xml", List.of("spring-boot"), "build.gradle", List.of("org.springframework.boot"), "build.gradle.kts", List.of("org.springframework.boot"))),
            rule("Hibernate", "FRAMEWORK", List.of("hibernate", "jpa"), List.of(), Map.of("pom.xml", List.of("hibernate", "spring-boot-starter-data-jpa"))),
            rule("Maven", "TOOL", List.of(), List.of("pom.xml"), Map.of()),
            rule("Laravel", "FRAMEWORK", List.of("laravel"), List.of("artisan"), Map.of("composer.json", List.of("laravel/framework"))),
            rule("Symfony", "FRAMEWORK", List.of("symfony"), List.of("symfony.lock"), Map.of("composer.json", List.of("symfony/framework-bundle", "symfony/"))),
            rule("Flutter", "FRAMEWORK", List.of("flutter"), List.of(), Map.of("pubspec.yaml", List.of("flutter"))),
            rule("Django", "FRAMEWORK", List.of("django"), List.of("manage.py"), Map.of("requirements.txt", List.of("django"), "pyproject.toml", List.of("django"))),
            rule("Flask", "FRAMEWORK", List.of("flask"), List.of(), Map.of("requirements.txt", List.of("flask"), "pyproject.toml", List.of("flask"))),
            rule("FastAPI", "FRAMEWORK", List.of("fastapi"), List.of(), Map.of("requirements.txt", List.of("fastapi"), "pyproject.toml", List.of("fastapi"))),
            rule("Tailwind CSS", "FRAMEWORK", List.of("tailwind", "tailwindcss"), List.of("tailwind.config.js", "tailwind.config.ts"), Map.of("package.json", List.of("tailwindcss"))),
            rule("Bootstrap", "FRAMEWORK", List.of("bootstrap"), List.of(), Map.of("package.json", List.of("\"bootstrap\""))),
            rule("TensorFlow", "FRAMEWORK", List.of("tensorflow"), List.of(), Map.of("requirements.txt", List.of("tensorflow"))),
            rule("PyTorch", "FRAMEWORK", List.of("pytorch"), List.of(), Map.of("requirements.txt", List.of("torch"))),
            rule("Pandas", "FRAMEWORK", List.of("pandas"), List.of(), Map.of("requirements.txt", List.of("pandas"))),
            rule("Scikit-learn", "FRAMEWORK", List.of("scikit-learn", "sklearn"), List.of(), Map.of("requirements.txt", List.of("scikit-learn", "sklearn"))),
            rule(".NET", "FRAMEWORK", List.of(".net", "asp.net", "dotnet"), List.of("*.csproj", "*.sln"), Map.of()),
            rule("MySQL", "DATABASE", List.of("mysql", "mariadb"), List.of(),
                    Map.of("pom.xml", List.of("mysql-connector", "mariadb"), "package.json", List.of("\"mysql", "\"mysql2\""), "requirements.txt", List.of("mysql"), "composer.json", List.of("mysql"))),
            rule("PostgreSQL", "DATABASE", List.of("postgresql", "postgres"), List.of(),
                    Map.of("pom.xml", List.of("postgresql"), "package.json", List.of("\"pg\""), "requirements.txt", List.of("psycopg"))),
            rule("MongoDB", "DATABASE", List.of("mongodb", "mongoose"), List.of(),
                    Map.of("package.json", List.of("mongoose", "\"mongodb\""), "requirements.txt", List.of("pymongo"), "pom.xml", List.of("mongodb"))),
            rule("Redis", "DATABASE", List.of("redis"), List.of(), Map.of("package.json", List.of("\"redis\"", "ioredis"), "requirements.txt", List.of("redis"))),
            rule("Firebase", "DATABASE", List.of("firebase", "firestore"), List.of("firebase.json"), Map.of("package.json", List.of("firebase"), "pubspec.yaml", List.of("firebase"))),
            rule("SQLite", "DATABASE", List.of("sqlite"), List.of(), Map.of("pubspec.yaml", List.of("sqflite"), "package.json", List.of("sqlite"))),
            rule("Docker", "TOOL", List.of("docker", "docker-compose"), List.of("Dockerfile", "docker-compose.yml", "docker-compose.yaml", "compose.yaml"), Map.of()),
            rule("Kubernetes", "TOOL", List.of("kubernetes", "k8s"), List.of("k8s", "helm"), Map.of()),
            rule("CI/CD", "TOOL", List.of("github actions", "ci/cd"), List.of(".github", ".gitlab-ci.yml", "Jenkinsfile", ".travis.yml"), Map.of()),
            rule("GraphQL", "TOOL", List.of("graphql"), List.of(), Map.of("package.json", List.of("graphql"))),
            rule("REST API", "TOOL", List.of("rest api", "restful"), List.of(), Map.of()),
            rule("TypeScript", "LANGUAGE", List.of("typescript"), List.of("tsconfig.json"), Map.of("package.json", List.of("\"typescript\"")))
    );

    /** Langage GitHub -> nom de compétence SkillUp. */
    public static final Map<String, String> LANGUAGE_ALIASES = Map.ofEntries(
            Map.entry("SCSS", "CSS"), Map.entry("Sass", "CSS"), Map.entry("Less", "CSS"),
            Map.entry("Vue", "Vue.js"), Map.entry("Dockerfile", "Docker"), Map.entry("Jupyter Notebook", "Python"),
            Map.entry("Blade", "Laravel"), Map.entry("TSQL", "SQL"), Map.entry("PLpgSQL", "SQL"), Map.entry("PLSQL", "SQL"));

    /** Langages ignorés (balisage / scripts de build trop génériques pour constituer une compétence). */
    public static final Set<String> IGNORED_LANGUAGES = Set.of("Makefile", "Batchfile", "Procfile", "CMake", "Roff", "Hack", "Smarty");

    private static Rule rule(String name, String cat, List<String> text, List<String> files, Map<String, List<String>> contains) {
        return new Rule(name, cat, text, files, contains);
    }

    /** Détecte les technologies d'un dépôt (hors langages). */
    public static Map<String, List<Evidence>> detect(String description, List<String> topics, String readme,
                                                     List<String> rootFiles, Map<String, String> dependencyFiles) {
        Map<String, List<Evidence>> out = new LinkedHashMap<>();
        String desc = CvParser.normalize(description);
        String read = CvParser.normalize(readme);
        Set<String> topicSet = new HashSet<>();
        topics.forEach(t -> topicSet.add(CvParser.normalize(t)));
        Set<String> files = new HashSet<>(rootFiles);

        for (Rule r : RULES) {
            List<Evidence> ev = new ArrayList<>();
            for (var e : r.fileContains().entrySet()) {
                String content = dependencyFiles.get(e.getKey());
                if (content == null) continue;
                String lc = content.toLowerCase(Locale.ROOT);
                for (String marker : e.getValue()) {
                    if (lc.contains(marker.toLowerCase(Locale.ROOT))) {
                        ev.add(new Evidence("DEPENDENCY", 3, e.getKey() + " declares " + marker.replace("\"", "")));
                        break;
                    }
                }
            }
            for (String f : r.rootFiles()) {
                boolean present = f.startsWith("*.")
                        ? rootFiles.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).endsWith(f.substring(1)))
                        : files.contains(f);
                if (present) {
                    ev.add(new Evidence("CONFIG_FILE", 3, f + " found at repository root"));
                    break;
                }
            }
            for (String term : r.textTerms()) {
                String t = CvParser.normalize(term);
                if (topicSet.contains(t.replace(' ', '-')) || topicSet.contains(t)) {
                    ev.add(new Evidence("TOPIC", 2, "GitHub topic \"" + term + "\""));
                    break;
                }
            }
            for (String term : r.textTerms()) {
                Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(CvParser.normalize(term)) + "(?![a-z0-9])");
                if (!read.isEmpty() && p.matcher(read).find()) {
                    ev.add(new Evidence("README", 1, "mentioned in README"));
                    break;
                }
            }
            for (String term : r.textTerms()) {
                Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(CvParser.normalize(term)) + "(?![a-z0-9])");
                if (!desc.isEmpty() && p.matcher(desc).find()) {
                    ev.add(new Evidence("DESCRIPTION", 1, "mentioned in description"));
                    break;
                }
            }
            if (!ev.isEmpty()) out.put(r.name(), ev);
        }
        return out;
    }

    public static String categoryOf(String tech) {
        return RULES.stream().filter(r -> r.name().equals(tech)).map(Rule::category).findFirst().orElse("LANGUAGE");
    }
}
