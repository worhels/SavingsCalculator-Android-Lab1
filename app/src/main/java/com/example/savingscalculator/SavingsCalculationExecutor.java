package com.example.savingscalculator;

import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Runs savings calculations away from the UI thread and publishes them on the main thread. */
public final class SavingsCalculationExecutor {
    public static final String EXTRA_REQUEST_ID = "request_id";
    public static final String EXTRA_INCOME = "monthly_income";
    public static final String EXTRA_SHARE = "income_share";
    public static final String EXTRA_CURRENCY = "currency";

    private static final String TAG = "SavingsCalcExec";
    private static final AtomicInteger THREAD_NUMBER = new AtomicInteger();

    private final AssetManager assets;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor;
    private Future<?> activeTask;
    private long generation;
    private boolean closed;

    public SavingsCalculationExecutor(@NonNull AssetManager assets) {
        this.assets = assets;
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable,
                    "savings-calculation-" + THREAD_NUMBER.incrementAndGet());
            thread.setUncaughtExceptionHandler((failedThread, throwable) ->
                    Log.e(TAG, "Uncaught worker failure on " + failedThread.getName(), throwable));
            return thread;
        };
        executor = Executors.newSingleThreadExecutor(threadFactory);
        Log.d(TAG, "ExecutorService created");
    }

    public synchronized void calculate(@NonNull String requestId, @NonNull String currency,
                                       double income, double share,
                                       long repositoryGeneration,
                                       @NonNull CalculationRepository repository) {
        if (closed) throw new IllegalStateException("Calculation executor is closed");
        cancelActiveTaskLocked();
        long taskGeneration = ++generation;
        Log.d(TAG, "Task queued; requestId=" + requestId + ", generation=" + taskGeneration);
        activeTask = executor.submit(() -> {
            CalculationState completed;
            Log.d(TAG, "Calculation started on " + Thread.currentThread().getName());
            try (InputStreamReader source = new InputStreamReader(
                    assets.open("exchange_rates.txt"), StandardCharsets.UTF_8)) {
                Log.d(TAG, "Loading exchange rates from assets/exchange_rates.txt");
                ExchangeRates rates = ExchangeRates.read(source);
                DemoExchangeRates.Rates selected = rates.forCurrency(currency);
                SavingsCalculator.Result result = SavingsCalculator.calculate(
                        income, share, selected.start, selected.end);
                completed = CalculationState.success(requestId, currency, income, share,
                        selected.start, selected.end, result);
                Log.d(TAG, "Calculation succeeded; requestId=" + requestId);
            } catch (Exception exception) {
                String message = exception.getMessage();
                if (message == null || message.trim().isEmpty()) {
                    message = "Calculation failed";
                }
                completed = CalculationState.error(requestId, currency, income, share, message);
                Log.e(TAG, "Calculation failed; requestId=" + requestId, exception);
            }
            CalculationState result = completed;
            mainHandler.post(() -> publishIfCurrent(taskGeneration, repositoryGeneration,
                    result, repository));
        });
    }

    public synchronized void cancel() {
        generation++;
        cancelActiveTaskLocked();
    }

    public synchronized void shutdown() {
        if (closed) return;
        closed = true;
        generation++;
        cancelActiveTaskLocked();
        executor.shutdownNow();
        Log.d(TAG, "ExecutorService shut down");
    }

    private synchronized void publishIfCurrent(long taskGeneration, long repositoryGeneration,
                                               CalculationState result,
                                               CalculationRepository repository) {
        if (closed || taskGeneration != generation) {
            Log.d(TAG, "Ignoring stale calculation result; generation=" + taskGeneration);
            return;
        }
        activeTask = null;
        Log.d(TAG, "Publishing result on " + Thread.currentThread().getName());
        repository.complete(result, repositoryGeneration);
    }

    private void cancelActiveTaskLocked() {
        if (activeTask == null) return;
        Log.d(TAG, "Cancelling calculation Future");
        activeTask.cancel(true);
        activeTask = null;
    }
}
