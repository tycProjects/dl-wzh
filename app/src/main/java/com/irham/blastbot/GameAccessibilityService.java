package com.irham.blastbot;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

public class GameAccessibilityService extends AccessibilityService {
    private static volatile GameAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        BotController.status = "Aksesibilitas aktif.";
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { /* Gesture-only service. */ }

    @Override
    public void onInterrupt() {
        BotController.stop("Aksesibilitas terputus.");
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
            if (BotController.running) BotController.stop("Aksesibilitas terputus.");
        }
        super.onDestroy();
    }

    public static boolean performDrag(float sourceX, float sourceY, float targetX, float targetY,
                                      int generation) {
        synchronized (BotController.class) {
            GameAccessibilityService service = instance;
            if (service == null || !BotController.running
                    || generation != BotController.runGeneration) return false;
            if (!Float.isFinite(sourceX) || !Float.isFinite(sourceY)
                    || !Float.isFinite(targetX) || !Float.isFinite(targetY)) return false;

            final float pressX = sourceX + 0.25f;
            final float pressY = sourceY;
            final long pressMs = 240L;
            final long dragMs = 900L;
            try {
                Path pressPath = new Path();
                pressPath.moveTo(sourceX, sourceY);
                pressPath.lineTo(pressX, pressY);
                GestureDescription.StrokeDescription press =
                        new GestureDescription.StrokeDescription(pressPath, 0L, pressMs, true);
                GestureDescription firstGesture = new GestureDescription.Builder()
                        .addStroke(press).build();

                BotController.status = "Menahan kepingan di tray sebelum digeser…";
                return service.dispatchGesture(firstGesture, new GestureResultCallback() {
                    @Override public void onCompleted(GestureDescription completedGesture) {
                        synchronized (BotController.class) {
                            GameAccessibilityService current = instance;
                            if (current == null) return;
                            boolean stillCurrent = BotController.running
                                    && generation == BotController.runGeneration;
                            if (stillCurrent) BotController.status = "Menggeser kepingan perlahan ke papan…";
                            float endX = stillCurrent ? targetX : pressX;
                            float endY = stillCurrent ? targetY : pressY;
                            try {
                                Path continuationPath = new Path();
                                continuationPath.moveTo(pressX, pressY);
                                continuationPath.lineTo(endX, endY);
                                GestureDescription.StrokeDescription continuation =
                                        press.continueStroke(continuationPath, 0L,
                                                stillCurrent ? dragMs : 80L, false);
                                GestureDescription secondGesture = new GestureDescription.Builder()
                                        .addStroke(continuation).build();
                                boolean accepted = current.dispatchGesture(secondGesture,
                                        new GestureResultCallback() {
                                            @Override public void onCompleted(GestureDescription g) {
                                                if (stillCurrent) BotController.onGestureFinished(generation, true);
                                            }
                                            @Override public void onCancelled(GestureDescription g) {
                                                if (stillCurrent) BotController.onGestureFinished(generation, false);
                                            }
                                        }, new Handler(Looper.getMainLooper()));
                                if (!accepted && stillCurrent) BotController.onGestureFinished(generation, false);
                            } catch (RuntimeException error) {
                                if (stillCurrent) BotController.onGestureFinished(generation, false);
                            }
                        }
                    }
                    @Override public void onCancelled(GestureDescription cancelledGesture) {
                        BotController.onGestureFinished(generation, false);
                    }
                }, new Handler(Looper.getMainLooper()));
            } catch (RuntimeException error) {
                return false;
            }
        }
    }
}
