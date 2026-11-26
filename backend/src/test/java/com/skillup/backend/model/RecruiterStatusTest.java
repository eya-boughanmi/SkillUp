package com.skillup.backend.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecruiterStatusTest {

    @Test
    void newRegistrationIsPending() {
        assertThat(RecruiterStatus.of(DocumentStatus.PENDING, false)).isEqualTo(RecruiterStatus.PENDING);
    }

    @Test
    void legacyActiveRecruiterWithUnreviewedDocumentKeepsAccess() {
        // Comptes activés avant l'existence de l'écran d'approbation : on ne les bloque pas
        assertThat(RecruiterStatus.of(DocumentStatus.PENDING, true)).isEqualTo(RecruiterStatus.ACTIVE);
    }

    @Test
    void rejectionAlwaysWinsEvenIfAccountFlagIsActive() {
        assertThat(RecruiterStatus.of(DocumentStatus.REJECTED, true)).isEqualTo(RecruiterStatus.REJECTED);
    }

    @Test
    void approvalAndRejection() {
        assertThat(RecruiterStatus.of(DocumentStatus.APPROVED, true)).isEqualTo(RecruiterStatus.ACTIVE);
        assertThat(RecruiterStatus.of(DocumentStatus.REJECTED, false)).isEqualTo(RecruiterStatus.REJECTED);
        assertThat(RecruiterStatus.of(DocumentStatus.APPROVED, false)).isEqualTo(RecruiterStatus.DEACTIVATED);
    }

    @Test
    void legacyRecruiterWithoutDocumentFollowsAccountFlag() {
        assertThat(RecruiterStatus.of(null, true)).isEqualTo(RecruiterStatus.ACTIVE);
        assertThat(RecruiterStatus.of(null, false)).isEqualTo(RecruiterStatus.PENDING);
    }
}
