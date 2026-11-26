package com.skillup.backend.exception;

import org.springframework.http.HttpStatus;

/** Erreur métier renvoyée au client avec un code HTTP clair (et un code applicatif optionnel). */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String message) {
        this(status, message, null);
    }

    public ApiException(HttpStatus status, String message, String code) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    /** Ex. EMAIL_NOT_VERIFIED : permet au frontend d'afficher l'action adaptée. */
    public String getCode() {
        return code;
    }
}
