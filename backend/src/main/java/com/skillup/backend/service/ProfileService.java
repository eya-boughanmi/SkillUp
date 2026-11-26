package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.CandidateProfile;
import com.skillup.backend.model.RecruiterProfile;
import com.skillup.backend.model.User;
import com.skillup.backend.repository.CandidateProfileRepository;
import com.skillup.backend.repository.RecruiterProfileRepository;
import com.skillup.backend.repository.UserRepository;
import com.skillup.backend.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Retrouve le profil métier de l'utilisateur connecté. */
@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final CandidateProfileRepository candidateRepository;
    private final RecruiterProfileRepository recruiterRepository;

    public ProfileService(UserRepository userRepository,
                          CandidateProfileRepository candidateRepository,
                          RecruiterProfileRepository recruiterRepository) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.recruiterRepository = recruiterRepository;
    }

    public User currentUser() {
        return userRepository.findById(CurrentUser.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Compte introuvable."));
    }

    public CandidateProfile currentCandidate() {
        return candidateRepository.findByUserId(CurrentUser.id())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Profil candidat introuvable."));
    }

    public RecruiterProfile currentRecruiter() {
        return recruiterRepository.findByUserId(CurrentUser.id())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Profil recruteur introuvable."));
    }
}
