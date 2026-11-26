package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.Company;
import com.skillup.backend.model.Notification;
import com.skillup.backend.model.Role;
import com.skillup.backend.model.User;
import com.skillup.backend.repository.NotificationRepository;
import com.skillup.backend.repository.RecruiterProfileRepository;
import com.skillup.backend.repository.UserRepository;
import com.skillup.backend.security.CurrentUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserRepository userRepository;
    private final RecruiterProfileRepository recruiterRepository;

    public NotificationService(NotificationRepository repository, UserRepository userRepository,
                               RecruiterProfileRepository recruiterRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.recruiterRepository = recruiterRepository;
    }

    public record NotificationView(Long id, String type, String title, String message, String link,
                                   boolean read, LocalDateTime createdAt) {
        static NotificationView of(Notification n) {
            return new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(),
                    n.isRead(), n.getCreatedAt());
        }
    }

    @Transactional
    public void notify(User user, String type, String title, String message, String link) {
        if (user == null) return;
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setTitle(truncate(title, 200));
        n.setMessage(truncate(message, 1000));
        n.setLink(truncate(link, 300));
        repository.save(n);
    }

    @Transactional
    public void notifyCompany(Company company, String type, String title, String message, String link) {
        if (company == null) return;
        recruiterRepository.findByCompanyId(company.getId())
                .forEach(r -> notify(r.getUser(), type, title, message, link));
    }

    @Transactional
    public void notifyAdmins(String type, String title, String message, String link) {
        userRepository.findByRole(Role.ADMIN).forEach(a -> notify(a, type, title, message, link));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> mine(int page, int size) {
        Long userId = CurrentUser.id();
        var result = repository.findByUserIdOrderByIdDesc(userId, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        List<NotificationView> items = result.getContent().stream().map(NotificationView::of).toList();
        return Map.of("items", items, "total", result.getTotalElements(),
                "unread", repository.countByUserIdAndReadFalse(userId));
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return repository.countByUserIdAndReadFalse(CurrentUser.id());
    }

    @Transactional
    public void markRead(Long id) {
        Notification n = owned(id);
        n.setRead(true);
    }

    @Transactional
    public void markAllRead() {
        repository.markAllRead(CurrentUser.id());
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(owned(id));
    }

    private Notification owned(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification introuvable."));
        if (!n.getUser().getId().equals(CurrentUser.id())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Notification introuvable.");
        }
        return n;
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
