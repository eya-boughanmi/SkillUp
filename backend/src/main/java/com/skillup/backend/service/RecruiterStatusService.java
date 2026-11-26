package com.skillup.backend.service;

import com.skillup.backend.model.CompanyAuthorizationDocument;
import com.skillup.backend.model.RecruiterStatus;
import com.skillup.backend.model.Role;
import com.skillup.backend.model.User;
import com.skillup.backend.repository.CompanyAuthorizationDocumentRepository;
import com.skillup.backend.repository.RecruiterProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Source unique du statut d'approbation d'un recruteur (connexion, filtre JWT, administration). */
@Service
public class RecruiterStatusService {

    private final RecruiterProfileRepository recruiterRepository;
    private final CompanyAuthorizationDocumentRepository documentRepository;

    public RecruiterStatusService(RecruiterProfileRepository recruiterRepository,
                                  CompanyAuthorizationDocumentRepository documentRepository) {
        this.recruiterRepository = recruiterRepository;
        this.documentRepository = documentRepository;
    }

    /** Dernier document d'autorisation du recruteur (celui que l'administrateur a examiné en dernier). */
    @Transactional(readOnly = true)
    public Optional<CompanyAuthorizationDocument> latestDocument(User user) {
        return recruiterRepository.findByUserId(user.getId())
                .flatMap(p -> documentRepository.findByRecruiterProfileIdOrderByIdDesc(p.getId()).stream().findFirst());
    }

    /** Statut du recruteur, ou null pour un candidat / administrateur. */
    @Transactional(readOnly = true)
    public RecruiterStatus status(User user) {
        if (user.getRole() != Role.RECRUITER) return null;
        return RecruiterStatus.of(latestDocument(user).map(CompanyAuthorizationDocument::getStatus).orElse(null), user.isActive());
    }
}
