package org.example;

import org.example.application.RequestDispatcher;
import org.example.domain.RequestStatus;
import org.example.domain.TransferRequest;
import org.example.domain.TransferResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

public class RequestDispatcherTest {

    private void finish(ExecutorService executor) throws InterruptedException {
        executor.shutdown();
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
    }

    // ----------этап 1 - диспетчер заявок
    @Test
    void totalBalanceIsTheSameAfterAllTransfers() throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(1000);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers());

        for (TransferRequest request : requests) {
            dispatcher.submit(request);
        }
        finish(executor);

        assertEquals(bank.initialTotal(), bank.reports().totalBalance());
    }

    @Test
    void countersAreCorrectWhenRequestsComeFromManyThreads() throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(2000);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers());

        // четыре потока одновременно отправляют по 500 заявок
        List<Thread> producers = new ArrayList<>();
        for (int part = 0; part < 4; part++) {
            List<TransferRequest> chunk = requests.subList(part * 500, (part + 1) * 500);
            Thread producer = new Thread(() -> {
                for (TransferRequest request : chunk) {
                    dispatcher.submit(request);
                }
            });
            producers.add(producer);
            producer.start();
        }
        for (Thread producer : producers) {
            producer.join();
        }
        finish(executor);

        assertEquals(2000, dispatcher.received());
        assertEquals(2000, dispatcher.submitted());
        assertEquals(2000, dispatcher.completed());
    }

    // ----------этап 3 - согласованная проверка суммы
    @Test
    void totalIsAlwaysCorrectWhileTransfersAreRunning() throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(3000);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers(), 1);

        for (TransferRequest request : requests) {
            dispatcher.submit(request);
        }
        executor.shutdown();

        // пока идут переводы, сумма все время должна быть равна начальной
        int checks = 0;
        while (!executor.isTerminated()) {
            assertEquals(bank.initialTotal(), bank.reports().totalBalance());
            checks++;
            Thread.sleep(1);
        }
        assertTrue(checks > 0);
    }

    // ----------этап 4 - результат каждой заявки
    @Test
    void everyAcceptedRequestHasExactlyOneResult() throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        List<TransferRequest> requests = new RequestGenerator(bank.accountNumbers()).generate(1000);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers());

        Set<Long> expectedIds = new HashSet<>();
        for (TransferRequest request : requests) {
            dispatcher.submit(request);
            expectedIds.add(request.id());
        }
        dispatcher.submitTask(2000, () -> {
            throw new IllegalStateException("boom");
        });
        expectedIds.add(2000L);

        List<TransferResult> results = dispatcher.collectResults(10_000);
        finish(executor);

        Set<Long> resultIds = new HashSet<>();
        for (TransferResult result : results) {
            resultIds.add(result.requestId());
        }
        assertEquals(dispatcher.submitted(), results.size());
        assertEquals(expectedIds, resultIds);
    }

    @Test
    void exceptionInsideTaskIsNotLost() throws InterruptedException {
        SimulatedBank bank = new SimulatedBank();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        RequestDispatcher dispatcher = new RequestDispatcher(executor, bank.transfers());

        dispatcher.submitTask(1, () -> {
            throw new IllegalStateException("boom");
        });
        List<TransferResult> results = dispatcher.collectResults(5000);
        finish(executor);

        assertEquals(1, results.size());
        assertEquals(RequestStatus.ERROR, results.get(0).status());
        assertTrue(results.get(0).message().contains("boom"));
    }
}
