
package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;

    private final Path uploadDir;
    private final String storageType;
    private final String bucketName;
    private final S3Client s3Client;

    public FileStorageService(
            @Value("${skillup.upload-dir:uploads}") String uploadDir,
            @Value("${skillup.storage.type:local}") String storageType,
            @Value("${skillup.storage.s3.endpoint:}") String endpoint,
            @Value("${skillup.storage.s3.region:auto}") String region,
            @Value("${skillup.storage.s3.bucket:}") String bucketName,
            @Value("${skillup.storage.s3.access-key:}") String accessKey,
            @Value("${skillup.storage.s3.secret-key:}") String secretKey,
            @Value("${skillup.storage.s3.url-style:virtual}") String urlStyle
    ) {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.storageType = storageType.toLowerCase().trim();
        this.bucketName = bucketName;

        if ("s3".equals(this.storageType)) {
            if (endpoint.isBlank() || region.isBlank()
                    || bucketName.isBlank() || accessKey.isBlank()
                    || secretKey.isBlank()) {
                throw new IllegalStateException(
                        "S3 storage is enabled but required bucket configuration is missing."
                );
            }

            this.s3Client = S3Client.builder()
                    .endpointOverride(URI.create(endpoint))
                    .region(Region.of(region))
                    .credentialsProvider(
                            StaticCredentialsProvider.create(
                                    AwsBasicCredentials.create(accessKey, secretKey)
                            )
                    )
                    .serviceConfiguration(
                            S3Configuration.builder()
                                    .pathStyleAccessEnabled("path".equalsIgnoreCase(urlStyle))
                                    .build()
                    )
                    .build();
        } else if ("local".equals(this.storageType)) {
            this.s3Client = null;
        } else {
            throw new IllegalStateException(
                    "Unsupported storage type: " + storageType
            );
        }
    }

    public void validatePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Le document PDF est obligatoire.");
        }

        if (file.getSize() > MAX_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Le fichier ne doit pas dépasser 5 Mo.");
        }

        String name = file.getOriginalFilename() == null
                ? "" : file.getOriginalFilename().toLowerCase();

        String type = file.getContentType() == null
                ? "" : file.getContentType();

        boolean pdf = name.endsWith(".pdf")
                || "application/pdf".equals(type);

        if (!pdf || !hasPdfSignature(file)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Le document doit être un fichier PDF valide.");
        }
    }

    private boolean hasPdfSignature(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(5);
            return head.length >= 4
                    && head[0] == '%'
                    && head[1] == 'P'
                    && head[2] == 'D'
                    && head[3] == 'F';
        } catch (IOException ex) {
            return false;
        }
    }

    public StoredFile storePdf(MultipartFile file) {
        return storePdf(file, "authorizations");
    }

    public StoredFile storePdf(MultipartFile file, String folder) {
        validatePdf(file);

        String safeFolder = validateKey(folder);
        YearMonth now = YearMonth.now();

        String relativePath = safeFolder + "/"
                + now.getYear() + "/"
                + String.format("%02d", now.getMonthValue()) + "/"
                + UUID.randomUUID() + ".pdf";

        try {
            if ("s3".equals(storageType)) {
                PutObjectRequest request = PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(relativePath)
                        .contentType("application/pdf")
                        .build();

                try (InputStream in = file.getInputStream()) {
                    s3Client.putObject(
                            request,
                            RequestBody.fromInputStream(in, file.getSize())
                    );
                }
            } else {
                Path target = resolveSafe(relativePath);
                Files.createDirectories(target.getParent());

                try (InputStream in = file.getInputStream()) {
                    Files.copy(in, target);
                }
            }
        } catch (IOException | RuntimeException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible d'enregistrer le PDF.");
        }

        String original = file.getOriginalFilename() == null
                ? "document.pdf"
                : file.getOriginalFilename().replace("\\", "/");

        original = original.substring(original.lastIndexOf('/') + 1);

        if (original.length() > 200) {
            original = original.substring(original.length() - 200);
        }

        return new StoredFile(
                original,
                relativePath,
                "application/pdf",
                file.getSize()
        );
    }

    public byte[] read(String relativePath) {
        String safeKey = validateKey(relativePath);

        try {
            if ("s3".equals(storageType)) {
                GetObjectRequest request = GetObjectRequest.builder()
                        .bucket(bucketName)
                        .key(safeKey)
                        .build();

                return s3Client.getObjectAsBytes(request).asByteArray();
            }

            return Files.readAllBytes(resolveSafe(safeKey));

        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                throw new ApiException(HttpStatus.NOT_FOUND,
                        "Fichier introuvable sur le serveur.");
            }

            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible de lire le fichier.");

        } catch (IOException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND,
                    "Fichier introuvable sur le serveur.");

        } catch (RuntimeException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible de lire le fichier.");
        }
    }

    
public void delete(String relativePath) {
    try {
        String safeKey = validateKey(relativePath);

        if ("s3".equals(storageType)) {
            s3Client.deleteObject(
                    DeleteObjectRequest.builder()
                            .bucket(bucketName)
                            .key(safeKey)
                            .build()
            );
        } else {
            Files.deleteIfExists(resolveSafe(safeKey));
        }

    } catch (IOException | RuntimeException ignored) {
        // Un fichier orphelin ne bloque pas l'opération principale.
    }
}


    private String validateKey(String key) {
        if (key == null || key.isBlank()
                || key.startsWith("/")
                || key.startsWith("\\")
                || key.contains("\\")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Chemin de fichier invalide.");
        }

        for (String segment : key.split("/")) {
            if (segment.isBlank()
                    || ".".equals(segment)
                    || "..".equals(segment)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Chemin de fichier invalide.");
            }
        }

        return key;
    }

    private Path resolveSafe(String relativePath) {
        Path p = uploadDir.resolve(relativePath).normalize();

        if (!p.startsWith(uploadDir)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Chemin de fichier invalide.");
        }

        return p;
    }

    @PreDestroy
    public void close() {
        if (s3Client != null) {
            s3Client.close();
        }
    }

    public record StoredFile(
            String originalFilename,
            String storagePath,
            String contentType,
            long size
    ) {
    }
}
