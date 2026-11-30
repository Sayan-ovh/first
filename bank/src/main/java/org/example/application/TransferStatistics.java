package org.example.application;

public class TransferStatistics {
    private int successfulTransfers = 0;
    private int failedTransfers = 0;

    public void recordSuccess() {
        successfulTransfers++;
    }

    public void recordFailure() {
        failedTransfers++;
    }

    public int successfulTransfers() {
        return successfulTransfers;
    }

    public int failedTransfers() {
        return failedTransfers;
    }
}
