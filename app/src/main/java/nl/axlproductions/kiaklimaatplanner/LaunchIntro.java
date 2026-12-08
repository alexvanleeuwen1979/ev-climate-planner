package nl.axlproductions.kiaklimaatplanner;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;

final class LaunchIntro extends FrameLayout {
    private static final long INTRO_HOLD_MS = 1_300;
    private static final long SHEEN_DURATION_MS = 860;
    private static final long AFTER_SHEEN_MS = 300;
    private ValueAnimator sweep;

    private LaunchIntro(Context context) {
        super(context);
        setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setBackgroundColor(0xff101315);
        var artwork = new android.widget.ImageView(context);
        artwork.setImageResource(R.drawable.cockpit_intro);
        artwork.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        addView(artwork, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    static void showIn(FrameLayout root) {
        if (!ValueAnimator.areAnimatorsEnabled() || root.getChildAt(root.getChildCount() - 1) instanceof LaunchIntro) return;
        LaunchIntro intro = new LaunchIntro(root.getContext());
        Sheen sheen = new Sheen(root.getContext());
        intro.addView(sheen, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        root.addView(intro, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        intro.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                intro.getViewTreeObserver().removeOnPreDrawListener(this);
                intro.startSweep(root, sheen);
                return true;
            }
        });
    }

    private void startSweep(FrameLayout root, Sheen sheen) {
        sweep = ValueAnimator.ofFloat(0f, 1f);
        sweep.setStartDelay(INTRO_HOLD_MS);
        sweep.setDuration(SHEEN_DURATION_MS);
        sweep.setInterpolator(new AccelerateDecelerateInterpolator());
        sweep.addUpdateListener(animation -> sheen.move((float) animation.getAnimatedValue()));
        sweep.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                animate().alpha(0f).setStartDelay(AFTER_SHEEN_MS).setDuration(220)
                    .withEndAction(() -> root.removeView(LaunchIntro.this)).start();
            }
        });
        sweep.start();
    }

    static void removeFrom(FrameLayout root) {
        if (root.getChildAt(root.getChildCount() - 1) instanceof LaunchIntro intro) root.removeView(intro);
    }

    @Override protected void onDetachedFromWindow() {
        if (sweep != null) {
            sweep.removeAllListeners();
            sweep.cancel();
        }
        animate().cancel();
        super.onDetachedFromWindow();
    }

    private static final class Sheen extends View {
        private final Paint paint = new Paint();
        private final Matrix movement = new Matrix();
        private Shader gradient;
        private float progress;

        Sheen(Context context) {
            super(context);
        }

        void move(float value) {
            progress = value;
            invalidate();
        }

        @Override protected void onSizeChanged(int width, int height, int previousWidth, int previousHeight) {
            if (width == 0 || height == 0) return;
            float band = width * 0.38f;
            gradient = new LinearGradient(-band, -band * 0.22f, band, band * 0.22f,
                new int[]{0x00d5fa38, 0x09d5fa38, 0x30f7ffe2, 0x09d5fa38, 0x00d5fa38},
                new float[]{0f, 0.34f, 0.5f, 0.66f, 1f}, Shader.TileMode.CLAMP);
            paint.setShader(gradient);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (gradient == null) return;
            float width = getWidth();
            float margin = width * 0.48f + getHeight() * 0.12f;
            movement.setTranslate(-margin + (width + margin * 2) * progress, getHeight() / 2f);
            gradient.setLocalMatrix(movement);
            canvas.drawRect(0, 0, width, getHeight(), paint);
        }
    }
}
