package com.example.savingscalculator;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class SavingsCalculationExecutorInstrumentedTest {
    @Test
    public void resultIsPublishedOnMainThreadAndOlderRequestCannotReplaceIt() throws Exception {
        CalculationRepository repository = CalculationRepository.getInstance();
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String oldRequest = UUID.randomUUID().toString();
        String currentRequest = UUID.randomUUID().toString();
        CountDownLatch completed = new CountDownLatch(1);
        AtomicBoolean callbackOnMain = new AtomicBoolean();
        AtomicReference<CalculationState> received = new AtomicReference<>();

        CalculationObserver observer = state -> {
            if (currentRequest.equals(state.requestId)
                    && (state.status == CalculationState.Status.SUCCESS
                    || state.status == CalculationState.Status.ERROR)) {
                received.set(state);
                callbackOnMain.set(android.os.Looper.myLooper() == android.os.Looper.getMainLooper());
                completed.countDown();
            }
        };
        repository.observe(observer);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            repository.calculate(context, oldRequest, "USD", 11111, 0.11);
            repository.calculate(context, currentRequest, "EUR", 11111, 0.11);
        });

        assertTrue("The current calculation should complete", completed.await(10, TimeUnit.SECONDS));
        assertNotNull(received.get());
        assertEquals(currentRequest, received.get().requestId);
        assertEquals("EUR", received.get().currency);
        assertEquals(CalculationState.Status.SUCCESS, received.get().status);
        assertTrue("Repository observers must be called on the main thread", callbackOnMain.get());
        assertEquals(133332.00, received.get().result.annualIncome, 0.01);
        repository.removeObserver(observer);
    }

    @Test
    public void cancellationPublishesCancelledAndSuppressesCompletion() throws Exception {
        CalculationRepository repository = CalculationRepository.getInstance();
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String requestId = UUID.randomUUID().toString();
        CountDownLatch cancelled = new CountDownLatch(1);
        AtomicReference<CalculationState> received = new AtomicReference<>();
        CalculationObserver observer = state -> {
            if (state.status == CalculationState.Status.CANCELLED) {
                received.set(state);
                cancelled.countDown();
            }
        };
        repository.observe(observer);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            repository.calculate(context, requestId, "USD", 11111, 0.11);
            repository.cancel(requestId);
        });

        assertTrue("Cancellation should update repository state", cancelled.await(5, TimeUnit.SECONDS));
        assertEquals(CalculationState.Status.CANCELLED, received.get().status);
        android.os.SystemClock.sleep(500);
        assertEquals(CalculationState.Status.CANCELLED, repository.getCurrent().status);
        repository.removeObserver(observer);
    }
}
