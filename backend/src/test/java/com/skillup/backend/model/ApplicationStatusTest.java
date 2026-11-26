package com.skillup.backend.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationStatusTest {

    @Test
    void pipelineMovesForwardStepByStep() {
        assertThat(ApplicationStatus.APPLIED.recruiterTransitions()).contains(ApplicationStatus.IN_REVIEW).doesNotContain(ApplicationStatus.HIRED);
        assertThat(ApplicationStatus.OFFERED.recruiterTransitions()).containsExactlyInAnyOrder(ApplicationStatus.HIRED, ApplicationStatus.REJECTED);
    }

    @Test
    void finalStatusesAreLocked() {
        for (ApplicationStatus s : new ApplicationStatus[]{ApplicationStatus.HIRED, ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN}) {
            assertThat(s.isFinal()).isTrue();
            assertThat(s.recruiterTransitions()).isEmpty();
        }
    }

    @Test
    void recruiterCannotWithdrawForTheCandidate() {
        for (ApplicationStatus s : ApplicationStatus.values()) {
            assertThat(s.recruiterTransitions()).doesNotContain(ApplicationStatus.WITHDRAWN);
        }
    }
}
