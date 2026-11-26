package com.skillup.backend.security;

import com.skillup.backend.model.RecruiterStatus;
import com.skillup.backend.model.Role;
import com.skillup.backend.repository.UserRepository;
import com.skillup.backend.service.RecruiterStatusService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Lit "Authorization: Bearer <jwt>" et vérifie que le compte est toujours actif. */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final RecruiterStatusService recruiterStatusService;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository, RecruiterStatusService recruiterStatusService) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.recruiterStatusService = recruiterStatusService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            AuthUser authUser = jwtService.parse(header.substring(7).trim());
            if (authUser != null) {
                boolean stillValid = userRepository.findById(authUser.id())
                        .filter(u -> u.isActive() && u.getRole() == authUser.role())
                        // Défense en profondeur : un recruteur doit être APPROUVÉ (pas seulement is_active)
                        .filter(u -> u.getRole() != Role.RECRUITER || recruiterStatusService.status(u) == RecruiterStatus.ACTIVE)
                        .isPresent();
                if (stillValid) {
                    var auth = new UsernamePasswordAuthenticationToken(authUser, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + authUser.role().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
