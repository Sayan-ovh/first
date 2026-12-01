package org.example;

import org.example.application.TransferStatistics;

public class StatisticsMonitor implements Runnable {
    private static final long PERIOD_MILLIS = 300;

    private final TransferStatistics statistics;
    private volatile boolean running = true;

    public StatisticsMonitor(TransferStatistics statistics) {
        this.statistics = statistics;
    }

    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        long start = System.nanoTime();
        while (running) {
            try {
                Thread.sleep(PERIOD_MILLIS);
            } catch (InterruptedException e) {
                break;
            }
            int success = statistics.successfulTransfers();
            int failed = statistics.failedTransfers();
            double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
            System.out.println("[STATISTICS]");
            System.out.println("success = " + success);
            System.out.println("failed = " + failed);
            System.out.println("operations/sec ~= " + Math.round((success + failed) / seconds));
        }
    }
}
