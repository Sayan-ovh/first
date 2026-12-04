package org.example.domain;

public record TransferRequest(
        long id,
        AccountNumber from,
        AccountNumber to,
        double amount) {
}
