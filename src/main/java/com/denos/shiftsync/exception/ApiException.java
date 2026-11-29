package com.denos.shiftsync.exception;

import org.springframework.http.HttpStatus;

/** Ожидаемая ошибка бизнес-логики с HTTP-статусом (409, 401, 404 и т. д.). */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
