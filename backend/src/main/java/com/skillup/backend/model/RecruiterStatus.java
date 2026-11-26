package com.skillup.backend.model;

/**
 * Statut du compte recruteur, calculé à partir des données existantes (aucune colonne ajoutée) :
 * le dernier document d'autorisation examiné par l'administrateur + users.is_active.
 *
 *  PENDING     : inscription en attente de validation par un administrateur (défaut)
 *  ACTIVE      : approuvé par un administrateur et compte actif
 *  REJECTED    : demande refusée par un administrateur
 *  DEACTIVATED : approuvé puis désactivé par un administrateur (fonction existante « Users »)
 */
public enum RecruiterStatus {
    PENDING, ACTIVE, REJECTED, DEACTIVATED;

    /**
     * @param latestDocument statut du dernier document d'autorisation (null si aucun document)
     * @param userActive     users.is_active
     */
    public static RecruiterStatus of(DocumentStatus latestDocument, boolean userActive) {
        if (latestDocument == null) {
            // Comptes historiques sans document : seul l'état actif fait foi
            return userActive ? ACTIVE : PENDING;
        }
        return switch (latestDocument) {
            // Demande non encore examinée : bloquée tant que le compte est inactif (cas de toute nouvelle inscription).
            // Un compte déjà actif avec un document jamais examiné provient d'une activation antérieure à l'écran
            // d'approbation (données existantes) : il reste actif pour ne bloquer personne. L'interface admin
            // n'autorise pas l'activation sans approbation.
            case PENDING -> userActive ? ACTIVE : PENDING;
            case REJECTED -> REJECTED;
            case APPROVED -> userActive ? ACTIVE : DEACTIVATED;
        };
    }
}
