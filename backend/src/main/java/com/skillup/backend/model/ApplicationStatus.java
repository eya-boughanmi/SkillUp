package com.skillup.backend.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Pipeline de candidature et transitions autorisées :
 * APPLIED -> IN_REVIEW -> SHORTLISTED -> INTERVIEW -> OFFERED -> HIRED
 * REJECTED possible depuis toute étape non finale (décision humaine du recruteur).
 * WITHDRAWN : uniquement par le candidat, depuis une étape non finale.
 */
public enum ApplicationStatus {
    APPLIED, IN_REVIEW, SHORTLISTED, INTERVIEW, OFFERED, HIRED, REJECTED, WITHDRAWN;

    public boolean isFinal() {
        return this == HIRED || this == REJECTED || this == WITHDRAWN;
    }

    public Set<ApplicationStatus> recruiterTransitions() {
        return switch (this) {
            case APPLIED -> EnumSet.of(IN_REVIEW, SHORTLISTED, REJECTED);
            case IN_REVIEW -> EnumSet.of(SHORTLISTED, INTERVIEW, REJECTED);
            case SHORTLISTED -> EnumSet.of(IN_REVIEW, INTERVIEW, REJECTED);
            case INTERVIEW -> EnumSet.of(SHORTLISTED, OFFERED, REJECTED);
            case OFFERED -> EnumSet.of(HIRED, REJECTED);
            default -> EnumSet.noneOf(ApplicationStatus.class);
        };
    }

    public static ApplicationStatus fromInput(String v) {
        if (v == null || v.isBlank()) return null;
        try { return valueOf(v.trim().toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }
}
