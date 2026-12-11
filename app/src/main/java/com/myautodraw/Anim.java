package com.myautodraw;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Hieu ung: hien dan khi vao man hinh + nhan nut co "nay" nhe. */
public final class Anim {
    private Anim() {}

    public static void stagger(ViewGroup g) {
        float d = g.getResources().getDisplayMetrics().density;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(28f * d);
            v.animate().alpha(1f).translationY(0f)
                    .setStartDelay(80L + i * 70L)
                    .setDuration(420)
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .start();
        }
    }

    /** Nut thu nho khi nhan, bung lai khi tha (khong chan onClick). */
    public static void press(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(new OvershootInterpolator(2.4f)).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    /** Ap dung press() cho moi view co the bam trong 1 nhom. */
    public static void pressAll(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup && !v.isClickable()) pressAll((ViewGroup) v);
            else if (v.isClickable() && v.getId() != View.NO_ID && !(v instanceof android.widget.EditText)) press(v);
        }
    }
}
