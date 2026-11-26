package com.skillup.backend.config;

import com.skillup.backend.model.Role;
import com.skillup.backend.model.User;
import com.skillup.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Crée le premier compte ADMIN à partir des variables SKILLUP_ADMIN_EMAIL /
 * SKILLUP_ADMIN_PASSWORD, uniquement si aucun administrateur n'existe.
 * Aucun identifiant n'est codé en dur.
 */
@Component
@Order(10)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String fullName;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder,
                          @Value("${skillup.admin.email:}") String email,
                          @Value("${skillup.admin.password:}") String password,
                          @Value("${skillup.admin.full-name:SkillUp Administrator}") String fullName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.countByRole(Role.ADMIN) > 0) return;
        if (email == null || email.isBlank() || password == null || password.length() < 8) {
            log.warn("Aucun compte ADMIN. Définissez SKILLUP_ADMIN_EMAIL et SKILLUP_ADMIN_PASSWORD (8+ caractères) "
                    + "puis redémarrez pour créer l'administrateur initial.");
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            log.warn("SKILLUP_ADMIN_EMAIL est déjà utilisé par un autre compte : administrateur non créé.");
            return;
        }
        User admin = new User();
        admin.setFullName(fullName);
        admin.setEmail(email.trim().toLowerCase());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setTermsAccepted(true);
        admin.setTermsAcceptedAt(LocalDateTime.now());
        admin.setActive(true);
        userRepository.save(admin);
        log.info("Compte administrateur initial créé : {}", admin.getEmail());
    }
}
