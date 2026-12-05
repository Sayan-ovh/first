package org.example.domain;

public record TransferResult(
        long requestId,
        RequestStatus status,
        String message) {
}
