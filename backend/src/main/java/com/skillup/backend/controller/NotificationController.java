package com.skillup.backend.controller;

import com.skillup.backend.service.NotificationService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Notifications de l'utilisateur connecté (tous rôles). */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.mine(page, size);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unread() {
        return Map.of("unread", service.unreadCount());
    }

    @PutMapping("/{id}/read")
    public Map<String, Long> read(@PathVariable Long id) {
        service.markRead(id);
        return Map.of("unread", service.unreadCount());
    }

    @PutMapping("/read-all")
    public Map<String, Long> readAll() {
        service.markAllRead();
        return Map.of("unread", 0L);
    }

    @DeleteMapping("/{id}")
    public Map<String, Long> delete(@PathVariable Long id) {
        service.delete(id);
        return Map.of("unread", service.unreadCount());
    }
}
