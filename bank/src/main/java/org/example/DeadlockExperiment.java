package org.example;

import org.example.application.TransferService;
import org.example.domain.AccountNumber;
import org.example.domain.DebitAccount;
import org.example.domain.NoCommission;
import org.example.domain.BlockedAccountRegistry;
import org.example.domain.TransactionJournal;

public class DeadlockExperiment {
    private static final int OPERATIONS = 100_000;

    public static void main(String[] args) throws InterruptedException {
        DebitAccount accountA = new DebitAccount(new AccountNumber("1111111111"), "Ivan", 100_000);
        DebitAccount accountB = new DebitAccount(new AccountNumber("2222222222"), "Anna", 100_000);

        TransferService transferService = new TransferService(
                new NoCommission(),
                message -> { },
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );

        // один поток переводит A -> B, другой B -> A, оба много раз
        Thread thread1 = new Thread(() -> {
            for (int i = 0; i < OPERATIONS; i++) {
                transferService.transfer(accountA, accountB, 1);
            }
        }, "thread-1 (A -> B)");

        Thread thread2 = new Thread(() -> {
            for (int i = 0; i < OPERATIONS; i++) {
                transferService.transfer(accountB, accountA, 1);
            }
        }, "thread-2 (B -> A)");

        thread1.start();
        thread2.start();
        thread1.join();
        thread2.join();

        System.out.println("Experiment finished, no deadlock");
        System.out.println(accountA);
        System.out.println(accountB);
    }
}
