package com.skillup.backend.model;

/** Niveau d'expérience (candidat et offre). */
public enum ExperienceLevel {
    JUNIOR, MID, SENIOR, LEAD;

    public static ExperienceLevel fromInput(String v) {
        if (v == null || v.isBlank()) return null;
        try { return valueOf(v.trim().toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }

    /** Années minimales implicites quand l'offre ne précise pas de nombre. */
    public int impliedYears() {
        return switch (this) { case JUNIOR -> 0; case MID -> 2; case SENIOR -> 5; case LEAD -> 7; };
    }
}
