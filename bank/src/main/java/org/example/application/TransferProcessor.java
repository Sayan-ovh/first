package org.example.application;

import org.example.domain.InsufficientFundsException;
import org.example.domain.RequestStatus;
import org.example.domain.TransferLimitExceededException;
import org.example.domain.TransferRequest;
import org.example.domain.TransferResult;

public class TransferProcessor {
    private final TransferApplicationService transfers;

    public TransferProcessor(TransferApplicationService transfers) {
        this.transfers = transfers;
    }

    public TransferResult process(TransferRequest request) {
        try {
            transfers.transfer(request.from(), request.to(), request.amount());
            return new TransferResult(request.id(), RequestStatus.SUCCESS, "OK");
        } catch (InsufficientFundsException
                 | TransferLimitExceededException
                 | IllegalArgumentException
                 | IllegalStateException e) {
            // банк не выполнил перевод по своим правилам: это бизнес-отказ
            return new TransferResult(request.id(), RequestStatus.REJECTED, e.getMessage());
        }
    }
}
