package org.example;

import org.example.application.TransferApplicationService;
import org.example.application.TransferStatistics;
import org.example.domain.AccountNumber;

public class ClientWorker implements Runnable {
    public static final int OPERATIONS = 500_000;

    private final TransferApplicationService transfers;
    private final TransferStatistics statistics;
    private final AccountNumber from;
    private final AccountNumber to;
    private final double amount;

    public ClientWorker(
            TransferApplicationService transfers,
            TransferStatistics statistics,
            AccountNumber from,
            AccountNumber to,
            double amount) {
        this.transfers = transfers;
        this.statistics = statistics;
        this.from = from;
        this.to = to;
        this.amount = amount;
    }

    @Override
    public void run() {
        for (int i = 0; i < OPERATIONS; i++) {
            try {
                transfers.transfer(from, to, amount);
                statistics.recordSuccess();
            } catch (RuntimeException e) {
                // ошибка одной операции не останавливает клиента, просто считаем ее неуспешной
                statistics.recordFailure();
            }
        }
    }
}
