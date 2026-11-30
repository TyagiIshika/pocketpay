package com.ishika.pocketpay;

import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.ledger.ReconciliationService;
import com.ishika.pocketpay.transaction.Category;
import com.ishika.pocketpay.transaction.TransferDtos.TransferRequest;
import com.ishika.pocketpay.transaction.TransferDtos.TransferResponse;
import com.ishika.pocketpay.transaction.TransferService;
import com.ishika.pocketpay.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sabse important test: double-spend.
 * Rs 100 wale wallet se 20 threads EK SAATH Rs 10 bhejte hai.
 * Sahi locking hai to exactly 10 pass honge, 10 fail, aur balance kabhi negative nahi jayega.
 * Bina lock ke ye test fail hota hai (kai threads ek saath "balance 100 hai" padh lete hai).
 */
class ConcurrentTransferTest extends IntegrationTestBase {

    private static final int THREADS = 20;

    @Autowired
    private TransferService transferService;

    @Autowired
    private ReconciliationService reconciliationService;

    @Test
    void parallelTransfersNeverOverspend() throws Exception {
        Account sender = registerParent();
        Account receiver = registerParent();
        topUp(sender, "100");
        AuthUser senderUser = new AuthUser(sender.id(), sender.phone(), Role.PARENT);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();
        List<Callable<Void>> jobs = new ArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < THREADS; i++) {
            String key = "parallel-" + i;
            jobs.add(() -> {
                start.await(); // sab threads ek saath chhootenge
                try {
                    transferService.transfer(senderUser, key,
                            new TransferRequest(receiver.phone(), new BigDecimal("10"), Category.OTHER, null));
                    success.incrementAndGet();
                } catch (BusinessException e) {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.INSUFFICIENT_BALANCE);
                    insufficient.incrementAndGet();
                }
                return null;
            });
        }
        runAll(jobs, start);

        assertThat(success.get()).isEqualTo(10);
        assertThat(insufficient.get()).isEqualTo(10);
        assertThat(balance(sender)).isEqualByComparingTo("0");
        assertThat(balance(receiver)).isEqualByComparingTo("100");
        assertThat(reconciliationService.run().healthy()).isTrue();
    }

    @Test
    void parallelRequestsWithSameIdempotencyKeyChargeOnce() throws Exception {
        Account sender = registerParent();
        Account receiver = registerParent();
        topUp(sender, "100");
        AuthUser senderUser = new AuthUser(sender.id(), sender.phone(), Role.PARENT);

        Set<String> txnIds = ConcurrentHashMap.newKeySet();
        List<Callable<Void>> jobs = new ArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 10; i++) {
            jobs.add(() -> {
                start.await();
                TransferResponse res = transferService.transfer(senderUser, "same-key",
                        new TransferRequest(receiver.phone(), new BigDecimal("30"), Category.OTHER, null));
                txnIds.add(res.transactionId());
                return null;
            });
        }
        runAll(jobs, start);

        assertThat(txnIds).hasSize(1);
        assertThat(balance(sender)).isEqualByComparingTo("70");
        assertThat(balance(receiver)).isEqualByComparingTo("30");
    }

    @Test
    void opposingTransfersDoNotDeadlock() throws Exception {
        // A->B aur B->A ek saath. Lock order fixed na ho to yaha deadlock hota.
        Account a = registerParent();
        Account b = registerParent();
        topUp(a, "1000");
        topUp(b, "1000");
        AuthUser userA = new AuthUser(a.id(), a.phone(), Role.PARENT);
        AuthUser userB = new AuthUser(b.id(), b.phone(), Role.PARENT);

        List<Callable<Void>> jobs = new ArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < THREADS; i++) {
            boolean aToB = i % 2 == 0;
            String key = "swap-" + i;
            jobs.add(() -> {
                start.await();
                transferService.transfer(aToB ? userA : userB, key,
                        new TransferRequest(aToB ? b.phone() : a.phone(), new BigDecimal("5"), Category.OTHER, null));
                return null;
            });
        }
        runAll(jobs, start);

        // Dono taraf 10-10 transfer of Rs 5 = net zero
        assertThat(balance(a)).isEqualByComparingTo("1000");
        assertThat(balance(b)).isEqualByComparingTo("1000");
        assertThat(reconciliationService.run().healthy()).isTrue();
    }

    private static void runAll(List<Callable<Void>> jobs, CountDownLatch start) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(jobs.size());
        try {
            List<Future<Void>> futures = new ArrayList<>();
            for (Callable<Void> job : jobs) {
                futures.add(pool.submit(job));
            }
            start.countDown();
            for (Future<Void> f : futures) {
                f.get(); // kisi thread me unexpected exception aaya to test yahi fail hoga
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
