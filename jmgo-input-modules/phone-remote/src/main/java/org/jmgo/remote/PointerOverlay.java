package org.jmgo.remote;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * The cursor drawn over every app and the touches made where it points. The projector has no
 * touchscreen, so this is how a phone operates touch-only apps such as a mobile browser.
 */
final class PointerOverlay {
    private static final long HIDE_AFTER_MS = 8000;
    private static final long TAP_MS = 60;
    private static final long SWIPE_MS = 180;
    private static final long GESTURE_TIMEOUT_MS = 1500;

    private final AccessibilityService service;
    private final WindowManager windowManager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PointerState state;
    private CursorView view;

    private final Runnable hide = new Runnable() {
        @Override public void run() { removeView(); }
    };

    PointerOverlay(AccessibilityService service) {
        this.service = service;
        this.windowManager = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
        Point size = new Point();
        windowManager.getDefaultDisplay().getRealSize(size);
        this.state = new PointerState(size.x, size.y);
    }

    boolean move(int dx, int dy) {
        state.move(dx, dy);
        showCursor();
        return true;
    }

    int x() { return state.x(); }
    int y() { return state.y(); }
    void show() { showCursor(); }

    boolean tap() {
        Path path = new Path();
        path.moveTo(state.x(), state.y());
        return dispatch(path, TAP_MS);
    }

    boolean scroll(int dx, int dy) {
        int[] end = state.swipeEnd(dx, dy);
        if (end[0] == state.x() && end[1] == state.y()) return true;
        Path path = new Path();
        path.moveTo(state.x(), state.y());
        path.lineTo(end[0], end[1]);
        return dispatch(path, SWIPE_MS);
    }

    void destroy() {
        main.post(hide);
    }

    /** Waits for the gesture to finish so the phone cannot start the next one on top of it. */
    private boolean dispatch(Path path, long durationMs) {
        showCursor();
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, durationMs))
                .build();
        final CountDownLatch finished = new CountDownLatch(1);
        final boolean[] completed = {false};
        boolean accepted = service.dispatchGesture(gesture,
                new AccessibilityService.GestureResultCallback() {
                    @Override public void onCompleted(GestureDescription description) {
                        completed[0] = true;
                        finished.countDown();
                    }

                    @Override public void onCancelled(GestureDescription description) {
                        finished.countDown();
                    }
                }, main);
        if (!accepted) return false;
        try {
            finished.await(GESTURE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return completed[0];
    }

    private void showCursor() {
        main.post(new Runnable() {
            @Override public void run() {
                if (view == null) addView();
                if (view != null) view.moveTo(state.x(), state.y());
                main.removeCallbacks(hide);
                main.postDelayed(hide, HIDE_AFTER_MS);
            }
        });
    }

    private void addView() {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        CursorView created = new CursorView(service);
        try {
            windowManager.addView(created, params);
            view = created;
        } catch (RuntimeException ignored) {
            // Without the overlay the gestures still work; the cursor is just invisible.
        }
    }

    private void removeView() {
        if (view == null) return;
        try {
            windowManager.removeView(view);
        } catch (RuntimeException ignored) { }
        view = null;
    }

    private static final class CursorView extends View {
        private static final float RADIUS = 14f;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float x;
        private float y;

        CursorView(Context context) {
            super(context);
            fill.setColor(Color.WHITE);
            outline.setColor(Color.rgb(47, 111, 214));
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeWidth(5f);
        }

        void moveTo(float newX, float newY) {
            x = newX;
            y = newY;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawCircle(x, y, RADIUS, fill);
            canvas.drawCircle(x, y, RADIUS, outline);
        }
    }
}
