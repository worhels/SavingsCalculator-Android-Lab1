package com.example.savingscalculator;

import android.os.Handler;
import android.os.Looper;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class CalculationRepository {
    private static final String TAG = "SavingsCalcRepo";
    private static final CalculationRepository INSTANCE = new CalculationRepository();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<WeakReference<CalculationObserver>> observers = new ArrayList<>();
    private CalculationState current = CalculationState.idle();
    private SavingsCalculationExecutor calculationExecutor;
    private long activeGeneration;

    private CalculationRepository() { }

    public static CalculationRepository getInstance() { return INSTANCE; }

    public void observe(@NonNull CalculationObserver observer) {
        runOnMain(() -> {
            removeObserverNow(observer);
            observers.add(new WeakReference<>(observer));
            observer.onCalculationChanged(current);
        });
    }

    public void removeObserver(@NonNull CalculationObserver observer) {
        runOnMain(() -> removeObserverNow(observer));
    }

    public void begin(String requestId, String currency, double income, double share) {
        runOnMain(() -> {
            activeGeneration++;
            current = CalculationState.loading(requestId, currency, income, share);
            notifyObservers(current);
        });
    }

    public void calculate(Context context, String requestId, String currency,
                          double income, double share) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(() -> calculate(context, requestId, currency, income, share));
            return;
        }
        if (calculationExecutor == null) {
            calculationExecutor = new SavingsCalculationExecutor(
                    context.getApplicationContext().getAssets());
        }
        activeGeneration++;
        current = CalculationState.loading(requestId, currency, income, share);
        notifyObservers(current);
        calculationExecutor.calculate(requestId, currency, income, share, activeGeneration, this);
    }

    public void cancel(String requestId) {
        runOnMain(() -> {
            if (current.requestId == null || !current.requestId.equals(requestId)
                    || current.status != CalculationState.Status.LOADING) return;
            if (calculationExecutor != null) calculationExecutor.cancel();
            activeGeneration++;
            current = CalculationState.cancelled(requestId, current.currency,
                    current.monthlyIncome, current.share);
            notifyObservers(current);
        });
    }

    void succeed(CalculationState state) {
        complete(state, activeGeneration);
    }

    void fail(String requestId, String currency, double income, double share, String message) {
        complete(CalculationState.error(requestId, currency, income, share, message), activeGeneration);
    }

    public CalculationState getCurrent() { return current; }

    void complete(CalculationState state, long generation) {
        runOnMain(() -> {
            if (current.status != CalculationState.Status.LOADING
                    || current.requestId == null
                    || !current.requestId.equals(state.requestId)
                    || generation != activeGeneration) {
                Log.d(TAG, "Ignoring stale result for requestId=" + state.requestId);
                return;
            }
            current = state;
            notifyObservers(state);
        });
    }

    public void shutdown() {
        runOnMain(() -> {
            if (calculationExecutor != null) {
                calculationExecutor.shutdown();
                calculationExecutor = null;
            }
        });
    }

    private void notifyObservers(CalculationState state) {
        Iterator<WeakReference<CalculationObserver>> iterator = observers.iterator();
        while (iterator.hasNext()) {
            CalculationObserver observer = iterator.next().get();
            if (observer == null) iterator.remove();
            else observer.onCalculationChanged(state);
        }
    }

    private void removeObserverNow(CalculationObserver observer) {
        Iterator<WeakReference<CalculationObserver>> iterator = observers.iterator();
        while (iterator.hasNext()) {
            CalculationObserver value = iterator.next().get();
            if (value == null || value == observer) iterator.remove();
        }
    }

    private void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) action.run();
        else mainHandler.post(action);
    }
}
