package com.skillup.backend.validation;

import com.skillup.backend.exception.ApiException;
import org.springframework.http.HttpStatus;

import java.util.regex.Pattern;

/**
 * Règles de validation communes (mêmes règles que frontend/src/utils/validation.js).
 * Toujours appliquées côté serveur : le frontend ne fait qu'aider l'utilisateur.
 */
public final class Validators {

    private Validators() {
    }

    /** +216 suivi d'exactement 8 chiffres (espaces, points et tirets tolérés à la saisie). */
    private static final Pattern PHONE_TN = Pattern.compile("^\\+216\\d{8}$");
    private static final Pattern EMAIL = Pattern.compile(
            "^[a-z0-9](?:[a-z0-9._%+-]{0,62}[a-z0-9_%+-])?@[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\\.[a-z]{2,24}$");
    private static final Pattern PERSON_NAME = Pattern.compile("^[\\p{L}][\\p{L}\\p{M} '’.-]*[\\p{L}.]$");
    private static final Pattern URL = Pattern.compile("^https?://[^\\s/$.?#][^\\s]*\\.[^\\s]{2,}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SKILL = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} .+#/&()'-]*$");
    private static final Pattern LANGUAGE = Pattern.compile("^[\\p{L}][\\p{L} '()-]*$");

    public static final String PHONE_MESSAGE = "Le numéro de téléphone doit être au format tunisien : +216 suivi de 8 chiffres (ex. +216 22 333 444).";
    public static final String PASSWORD_RULES = "8 à 72 caractères, avec au moins une majuscule, une minuscule, un chiffre et un caractère spécial.";

    public static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    /** Normalise et valide un numéro tunisien. Retourne la forme canonique "+216XXXXXXXX". */
    public static String tunisianPhone(String raw) {
        if (raw == null || raw.isBlank()) throw bad("Le numéro de téléphone est obligatoire.");
        String compact = raw.trim().replaceAll("[\\s.\\-()]", "");
        if (compact.startsWith("00216")) compact = "+" + compact.substring(2);
        if (!PHONE_TN.matcher(compact).matches()) throw bad(PHONE_MESSAGE);
        return compact;
    }

    public static boolean isTunisianPhone(String raw) {
        try {
            tunisianPhone(raw);
            return true;
        } catch (ApiException ex) {
            return false;
        }
    }

    public static String email(String raw) {
        if (raw == null || raw.isBlank()) throw bad("L'email est obligatoire.");
        String cleaned = raw.trim().toLowerCase();
        if (cleaned.length() > 254 || cleaned.contains("..") || !EMAIL.matcher(cleaned).matches()) {
            throw bad("L'adresse email n'est pas valide.");
        }
        return cleaned;
    }

    /**
     * Mot de passe robuste : 8–72 caractères (limite de BCrypt), majuscule, minuscule, chiffre,
     * caractère spécial, pas d'espace en début/fin et ne contenant pas l'identifiant de l'email.
     */
    public static String password(String password, String confirm, String email) {
        if (password == null || password.isEmpty()) throw bad("Le mot de passe est obligatoire.");
        if (password.length() < 8 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw bad("Le mot de passe doit contenir " + PASSWORD_RULES);
        }
        if (!password.equals(password.strip())) throw bad("Le mot de passe ne doit pas commencer ni finir par un espace.");
        boolean upper = password.chars().anyMatch(Character::isUpperCase);
        boolean lower = password.chars().anyMatch(Character::isLowerCase);
        boolean digit = password.chars().anyMatch(Character::isDigit);
        boolean special = password.chars().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c));
        if (!upper || !lower || !digit || !special) throw bad("Le mot de passe doit contenir " + PASSWORD_RULES);
        if (email != null && email.contains("@")) {
            String local = email.substring(0, email.indexOf('@')).toLowerCase();
            if (local.length() >= 4 && password.toLowerCase().contains(local)) {
                throw bad("Le mot de passe ne doit pas contenir votre adresse email.");
            }
        }
        if (confirm == null || !password.equals(confirm)) throw bad("Les deux mots de passe ne correspondent pas.");
        return password;
    }

    public static String personName(String raw) {
        String v = text(raw, "Le nom complet est obligatoire.", 200);
        v = v.replaceAll("\\s+", " ");
        if (v.length() < 2 || !PERSON_NAME.matcher(v).matches()) {
            throw bad("Le nom ne doit contenir que des lettres, espaces, apostrophes ou tirets.");
        }
        return v;
    }

    public static String text(String raw, String requiredMessage, int max) {
        if (raw == null || raw.isBlank()) throw bad(requiredMessage);
        String v = raw.trim();
        if (v.length() > max) throw bad("Ce champ ne doit pas dépasser " + max + " caractères.");
        return v;
    }

    /** URL http(s) facultative ; null si vide. */
    public static String optionalUrl(String raw, String label) {
        if (raw == null || raw.isBlank()) return null;
        String v = raw.trim();
        if (v.length() > 255 || !URL.matcher(v).matches()) throw bad(label + " doit être une URL valide commençant par http:// ou https://.");
        return v;
    }

    public static String requiredUrl(String raw, String requiredMessage, String label) {
        if (raw == null || raw.isBlank()) throw bad(requiredMessage);
        return optionalUrl(raw, label);
    }

    public static String linkedin(String raw) {
        String v = optionalUrl(raw, "Le lien LinkedIn");
        if (v != null && !v.toLowerCase().matches("^https?://([a-z]{2,3}\\.)?linkedin\\.com/.+")) {
            throw bad("Le lien LinkedIn doit pointer vers linkedin.com.");
        }
        return v;
    }

    public static String skillName(String raw) {
        String v = text(raw, "Le nom de la compétence est obligatoire.", 100).replaceAll("\\s+", " ");
        if (!SKILL.matcher(v).matches()) throw bad("Compétence invalide : \"" + v + "\".");
        return v;
    }

    public static String languageName(String raw) {
        String v = text(raw, "La langue est obligatoire.", 60).replaceAll("\\s+", " ");
        if (!LANGUAGE.matcher(v).matches()) throw bad("Le nom de la langue ne doit contenir que des lettres.");
        return v;
    }
}
