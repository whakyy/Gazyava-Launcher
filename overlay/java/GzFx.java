package net.kdt.pojavlaunch.fragments;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import net.kdt.pojavlaunch.R;

/** Main screen animations. */
final class GzFx {
    static void menu(View root) {
        root.setBackground(new GzBackground());
        int[] tiles = {R.id.gz_mods_button, R.id.gz_version_button, R.id.gz_settings_button, R.id.custom_control_button,
                R.id.install_jar_button, R.id.open_files_button, R.id.share_logs_button};
        for (int i = 0; i < tiles.length; i++) {
            View tile = root.findViewById(tiles[i]);
            appear(tile, 80 + i * 70);
            press(tile);
        }
        View play = root.findViewById(R.id.play_button);
        press(play);
        ObjectAnimator glow = ObjectAnimator.ofPropertyValuesHolder(play,
                PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.82f));
        glow.setDuration(900);
        loop(play, glow, ValueAnimator.REVERSE);
        shine(root.findViewById(R.id.gz_logo));
    }

    static void appear(View view, int delay) {
        view.setAlpha(0);
        view.setTranslationY(GzUi.dp(view.getContext(), 40));
        view.setScaleX(0.85f);
        view.setScaleY(0.85f);
        view.animate().alpha(1).translationY(0).scaleX(1).scaleY(1).setStartDelay(delay)
                .setDuration(420).setInterpolator(new OvershootInterpolator()).start();
    }

    @SuppressLint("ClickableViewAccessibility")
    static void press(View view) {
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.94f).scaleY(0.94f).setStartDelay(0).setDuration(80).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().alpha(1).translationY(0).scaleX(1).scaleY(1).setStartDelay(0).setDuration(160).start();
            }
            return false;
        });
    }

    /** A light stripe running across the logo. */
    private static void shine(TextView logo) {
        logo.post(() -> {
            int width = logo.getWidth();
            if (width == 0) return;
            Shader shader = new LinearGradient(0, 0, width, 0,
                    new int[]{0xFF8C8C94, 0xFFFFFFFF, 0xFF8C8C94}, new float[]{0.3f, 0.5f, 0.7f}, Shader.TileMode.CLAMP);
            logo.getPaint().setShader(shader);
            Matrix matrix = new Matrix();
            ValueAnimator animator = ValueAnimator.ofFloat(-width, width);
            animator.setDuration(2600);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                matrix.setTranslate((float) a.getAnimatedValue(), 0);
                shader.setLocalMatrix(matrix);
                logo.invalidate();
            });
            loop(logo, animator, ValueAnimator.RESTART);
        });
    }

    /** Repeats while the view is attached, so nothing keeps running after the screen is gone. */
    private static void loop(View view, ValueAnimator animator, int mode) {
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(mode);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { animator.start(); }
            @Override public void onViewDetachedFromWindow(View v) { animator.cancel(); }
        });
        if (view.isAttachedToWindow()) animator.start();
    }
}
