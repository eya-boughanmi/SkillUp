package com.skillup.backend.service;

import com.skillup.backend.model.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Objets renvoyés par l'API (jamais les entités JPA directement). */
public final class Views {

    private Views() {
    }

    public record IdName(Long id, String name) {
    }

    public record SkillView(Long id, String name, String category, String aliases) {
        public static SkillView of(Skill s) {
            return new SkillView(s.getId(), s.getName(), s.getCategory(), s.getAliases());
        }
    }

    public record CompanyView(Long id, String name, String address, String website, String description,
                              String industry, String logoUrl, String city, String country, String companySize) {
        public static CompanyView of(Company c) {
            if (c == null) return null;
            return new CompanyView(c.getId(), c.getName(), c.getAddress(), c.getWebsite(), c.getDescription(),
                    c.getIndustry(), c.getLogoUrl(), c.getCity(), c.getCountry(), c.getCompanySize());
        }
    }

    public record JobView(Long id, String title, String description, String requirements, String location,
                          boolean remote, String contractType, String experienceLevel, Integer minYearsExperience,
                          String educationLevel, Double salaryMin, Double salaryMax, String salaryCurrency,
                          String salaryPeriod, String status, LocalDateTime publishedAt, LocalDate applicationDeadline,
                          LocalDateTime createdAt, CompanyView company, IdName category, List<String> skills,
                          Long applicantsCount, String postedBy) {
        public static JobView of(JobOffer j, Long applicantsCount) {
            return new JobView(j.getId(), j.getTitle(), j.getDescription(), j.getRequirements(), j.getLocation(),
                    j.isRemote(), name(j.getContractType()), name(j.getExperienceLevel()), j.getMinYearsExperience(),
                    name(j.getEducationLevel()), j.getSalaryMin(), j.getSalaryMax(), j.getSalaryCurrency(),
                    j.getSalaryPeriod(), name(j.getStatus()), j.getPublishedAt(), j.getApplicationDeadline(),
                    j.getCreatedAt(), CompanyView.of(j.getCompany()),
                    j.getCategory() == null ? null : new IdName(j.getCategory().getId(), j.getCategory().getName()),
                    j.getSkills().stream().map(Skill::getName).sorted().toList(), applicantsCount,
                    j.getPostedBy() == null ? null : j.getPostedBy().getUser().getFullName());
        }
    }

    public record CvAnalysisView(Long id, String status, Double atsScore, Double keywordsScore, Double experienceScore,
                                 Double formattingScore, Double skillsScore, String summary, List<String> recommendations,
                                 Map<String, Object> extracted, Integer pageCount, LocalDateTime analyzedAt,
                                 String errorMessage) {
    }

    public record CvView(Long id, String originalFilename, Long fileSizeBytes, boolean primary,
                         LocalDateTime createdAt, CvAnalysisView analysis) {
    }

    public record HistoryView(String fromStatus, String toStatus, String note, String changedBy, LocalDateTime changedAt) {
        public static HistoryView of(ApplicationStatusHistory h, boolean showNote) {
            return new HistoryView(name(h.getFromStatus()), name(h.getToStatus()), showNote ? h.getNote() : null,
                    h.getChangedBy() == null ? null : h.getChangedBy().getFullName(), h.getChangedAt());
        }
    }

    public record ExperienceView(Long id, String jobTitle, String companyName, String location, LocalDate startDate,
                                 LocalDate endDate, boolean current, String description) {
        public static ExperienceView of(CandidateExperience e) {
            return new ExperienceView(e.getId(), e.getJobTitle(), e.getCompanyName(), e.getLocation(),
                    e.getStartDate(), e.getEndDate(), e.isCurrent(), e.getDescription());
        }
    }

    public record EducationView(Long id, String degree, String institution, String fieldOfStudy, LocalDate startDate,
                                LocalDate endDate, String description) {
        public static EducationView of(CandidateEducation e) {
            return new EducationView(e.getId(), e.getDegree(), e.getInstitution(), e.getFieldOfStudy(),
                    e.getStartDate(), e.getEndDate(), e.getDescription());
        }
    }

    public record LanguageView(Long id, String name, String level) {
        public static LanguageView of(CandidateLanguage l) {
            return new LanguageView(l.getId(), l.getName(), Views.name(l.getLevel()));
        }
    }

    /** Profil candidat complet (visible par le candidat lui-même et par les recruteurs concernés). */
    public record CandidateProfileView(Long id, Long userId, String fullName, String email, String phone,
                                       String address, String city, String country, String headline, String summary,
                                       String educationLevel, String fieldOfStudy, String university,
                                       String experienceLevel, Integer yearsOfExperience, String linkedinUrl,
                                       List<String> skills, List<ExperienceView> experiences,
                                       List<EducationView> educations, List<LanguageView> languages,
                                       LocalDateTime memberSince) {
        public static CandidateProfileView of(CandidateProfile p, List<CandidateExperience> exp,
                                              List<CandidateEducation> edu, List<CandidateLanguage> langs) {
            User u = p.getUser();
            return new CandidateProfileView(p.getId(), u.getId(), u.getFullName(), u.getEmail(), p.getPhone(),
                    p.getAddress(), p.getCity(), p.getCountry(), p.getHeadline(), p.getSummary(),
                    name(p.getEducationLevel()), p.getFieldOfStudy(), p.getUniversity(), name(p.getExperienceLevel()),
                    p.getYearsOfExperience(), p.getLinkedinUrl(),
                    p.getSkills().stream().map(Skill::getName).sorted(Comparator.naturalOrder()).toList(),
                    exp.stream().map(ExperienceView::of).toList(), edu.stream().map(EducationView::of).toList(),
                    langs.stream().map(LanguageView::of).toList(), u.getCreatedAt());
        }
    }

    public record UserView(Long id, String fullName, String email, String role, boolean active,
                           LocalDateTime createdAt, LocalDateTime lastLoginAt, String companyName, String recruiterStatus) {
        public static UserView of(User u, String companyName) {
            return of(u, companyName, null);
        }

        /** recruiterStatus : PENDING / ACTIVE / REJECTED / DEACTIVATED pour un recruteur, null sinon. */
        public static UserView of(User u, String companyName, RecruiterStatus recruiterStatus) {
            return new UserView(u.getId(), u.getFullName(), u.getEmail(), name(u.getRole()), u.isActive(),
                    u.getCreatedAt(), u.getLastLoginAt(), companyName, name(recruiterStatus));
        }
    }

    public static String name(Enum<?> e) {
        return e == null ? null : e.name();
    }
}
