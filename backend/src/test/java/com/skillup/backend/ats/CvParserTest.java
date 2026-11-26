package com.skillup.backend.ats;

import com.skillup.backend.model.EducationLevel;
import com.skillup.backend.model.Skill;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests unitaires de l'extraction ATS (sans base de données). */
class CvParserTest {

    private final CvParser parser = new CvParser();

    private static Skill skill(String name, String aliases) {
        Skill s = new Skill();
        s.setName(name);
        s.setAliases(aliases);
        s.setCategory("OTHER");
        return s;
    }

    private final List<Skill> dictionary = List.of(
            skill("Java", "java"), skill("React", "react,reactjs"), skill("Spring Boot", "spring boot,spring"),
            skill("Express", "express,expressjs"), skill("Docker", "docker"), skill("Python", "python"));

    private static final String CV = """
            Amira Ben Salah
            amira@example.com | +216 22 333 444
            EXPÉRIENCE PROFESSIONNELLE
            Développeuse Full Stack - TechNova   Janv 2021 - Déc 2022
            Développé des API Spring Boot et des interfaces React, réduit le temps de chargement de 30%.
            Ingénieure logiciel - CodeCraft   2023 - Présent
            FORMATION
            Diplôme d'ingénieur en informatique   2016 - 2021
            COMPÉTENCES
            Java, React, Docker, Express
            """;

    @Test
    void detectsContactSectionsAndSkills() {
        CvParser.ParsedCv p = parser.parse(CV, 1, dictionary);
        assertThat(p.emails()).containsExactly("amira@example.com");
        assertThat(p.phones()).isNotEmpty();
        assertThat(p.sections()).containsEntry("experience", true).containsEntry("education", true).containsEntry("skills", true);
        assertThat(p.skills()).extracting(CvParser.DetectedSkill::name).contains("Java", "React", "Spring Boot", "Docker", "Express");
        assertThat(p.skills()).extracting(CvParser.DetectedSkill::name).doesNotContain("Python");
    }

    @Test
    void ambiguousWordsOnlyCountInSkillsSection() {
        String text = "SUMMARY\nI express ideas clearly and love working in spring.\n";
        CvParser.ParsedCv p = parser.parse(text, 1, dictionary);
        assertThat(p.skills()).extracting(CvParser.DetectedSkill::name).doesNotContain("Express");
    }

    @Test
    void computesExperienceFromExperienceSectionOnly() {
        CvParser.ParsedCv p = parser.parse(CV, 1, dictionary);
        // 2021-01..2022-12 (24 mois) + 2023-01..aujourd'hui ; la formation 2016-2021 est ignorée
        assertThat(p.yearsOfExperience()).isGreaterThanOrEqualTo(5.0);
        assertThat(p.experiences()).hasSize(2);
    }

    @Test
    void detectsHighestEducationInFrenchAndBacPlus() {
        assertThat(parser.parse(CV, 1, dictionary).highestEducation()).isEqualTo(EducationLevel.ENGINEERING);
        assertThat(parser.parse("EDUCATION\nBac+3 en gestion\n", 1, dictionary).highestEducation()).isEqualTo(EducationLevel.BACHELOR);
        assertThat(parser.parse("EDUCATION\nPhD in Computer Science\nMaster in AI\n", 1, dictionary).highestEducation()).isEqualTo(EducationLevel.DOCTORATE);
    }
}
