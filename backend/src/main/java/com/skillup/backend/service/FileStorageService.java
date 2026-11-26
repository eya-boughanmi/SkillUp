package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Stockage des PDF sur disque (MySQL ne garde que le chemin relatif).
 * Les fichiers ne sont jamais servis statiquement : ils passent par des
 * endpoints qui vérifient les droits d'accès.
 */
@Service
public class FileStorageService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;

    private final Path uploadDir;

    public FileStorageService(@Value("${skillup.upload-dir}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public void validatePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le document PDF est obligatoire.");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le fichier ne doit pas dépasser 5 Mo.");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        String type = file.getContentType() == null ? "" : file.getContentType();
        boolean pdf = name.endsWith(".pdf") || "application/pdf".equals(type);
        if (!pdf || !hasPdfSignature(file)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le document doit être un fichier PDF valide.");
        }
    }

    /** Vérifie la signature binaire "%PDF" : un fichier renommé en .pdf est refusé. */
    private boolean hasPdfSignature(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(5);
            return head.length >= 4 && head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F';
        } catch (IOException ex) {
            return false;
        }
    }

    /** Enregistre le PDF d'autorisation recruteur (authorizations/2026/11/uuid.pdf). */
    public StoredFile storePdf(MultipartFile file) {
        return storePdf(file, "authorizations");
    }

    /** Enregistre un PDF dans un dossier logique (authorizations, cvs...). */
    public StoredFile storePdf(MultipartFile file, String folder) {
        validatePdf(file);

        YearMonth now = YearMonth.now();
        String relativePath = folder + "/" + now.getYear() + "/"
                + String.format("%02d", now.getMonthValue()) + "/"
                + UUID.randomUUID() + ".pdf";

        Path target = resolveSafe(relativePath);
        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Impossible d'enregistrer le PDF.");
        }

        String original = file.getOriginalFilename() == null
                ? "document.pdf"
                : Path.of(file.getOriginalFilename()).getFileName().toString();
        if (original.length() > 200) original = original.substring(original.length() - 200);
        return new StoredFile(original, relativePath, "application/pdf", file.getSize());
    }

    public byte[] read(String relativePath) {
        try {
            return Files.readAllBytes(resolveSafe(relativePath));
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Fichier introuvable sur le serveur.");
        }
    }

    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(resolveSafe(relativePath));
        } catch (IOException | ApiException ignored) {
            // Le fichier orphelin n'empêche pas de renvoyer l'erreur principale.
        }
    }

    /** Empêche toute sortie du dossier d'upload (path traversal). */
    private Path resolveSafe(String relativePath) {
        Path p = uploadDir.resolve(relativePath).normalize();
        if (!p.startsWith(uploadDir)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chemin de fichier invalide.");
        }
        return p;
    }

    public record StoredFile(String originalFilename, String storagePath, String contentType, long size) {
    }
}
