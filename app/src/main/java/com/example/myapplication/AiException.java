package com.example.myapplication;

/** Why an AI request failed, in terms the UI can explain to the user. */
final class AiException extends Exception {
    enum Kind {
        /** No API key has been set. */
        NOT_CONFIGURED,
        /** The key was rejected (HTTP 401). */
        AUTH,
        /** The account is out of balance (HTTP 402). */
        BALANCE,
        /** Too many requests (HTTP 429). */
        RATE_LIMIT,
        /** The service had a problem (HTTP 5xx). */
        SERVER,
        /** The request itself was refused, for example an unknown model (HTTP 400 or 422). */
        BAD_REQUEST,
        /** The phone could not reach the service. */
        NETWORK,
        /** The service answered with something unexpected. */
        BAD_RESPONSE
    }

    final Kind kind;

    AiException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    AiException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }
}
