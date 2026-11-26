package com.skillup.backend.security;

import com.skillup.backend.model.Role;

/** Utilisateur authentifié extrait du JWT (principal Spring Security). */
public record AuthUser(Long id, String email, Role role) {
}
