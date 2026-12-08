package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.widget.FrameLayout;

/**
 * A live instrument surround. Text and status remain real child views supplied by the activity.
 * The activity supplies confirmation-gated progress; this view never advances its own timer.
 */
final class CockpitGauge extends FrameLayout {
    private static final int LIME = 0xffd5fa38;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();
    private Shader rimShader, faceShader, progressShader;
    private float radius, centerX, centerY;
    private float fraction;
    private boolean active;
    private boolean compact;

    CockpitGauge(Context context) {
        super(context);
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setMinimumHeight(dp(260));
    }

    void setCompact(boolean compact) {
        if(this.compact==compact) return;
        this.compact=compact;requestLayout();
    }

    /** Remaining fraction of the confirmed session, from zero to one. */
    void setProgress(float fraction, boolean active) {
        float safe = Float.isNaN(fraction) || Float.isInfinite(fraction) ? 0f
            : Math.max(0f, Math.min(1f, fraction));
        if (this.fraction == safe && this.active == active) return;
        this.fraction = safe;
        this.active = active;
        invalidate();
    }

    /** Optional single spoken summary; ordinary child TextViews remain readable by default. */
    void setAccessibilitySummary(CharSequence summary) {
        setContentDescription(summary);
        setImportantForAccessibility(summary == null || summary.length() == 0
            ? View.IMPORTANT_FOR_ACCESSIBILITY_NO : View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED) width = dp(340);
        int compactSize=getResources().getConfiguration().fontScale>=1.35f ? 270 : 230;
        int size = compact ? Math.min(width,dp(compactSize)) : width;
        if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED && height > 0) {
            size = Math.min(size, height);
        }
        for(int i=0;i<getChildCount();i++) {
            var child=getChildAt(i);var params=child.getLayoutParams();
            int contentWidth=Math.round(size*(compact ? .74f : .69f));
            if(params.width!=contentWidth) {params.width=contentWidth;child.setLayoutParams(params);}
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        centerX = width / 2f;
        centerY = height / 2f;
        radius = Math.max(1f, Math.min(width, height) / 2f - dp(5));
        rimShader = new LinearGradient(0, 0, width, height,
            new int[]{0xff53585a, 0xff141719, 0xff6a7071, 0xff232729, 0xff414648},
            new float[]{0f, 0.30f, 0.51f, 0.74f, 1f}, Shader.TileMode.CLAMP);
        faceShader = new RadialGradient(centerX - radius * .12f, centerY - radius * .35f,
            radius * 1.5f, new int[]{0xff202527, 0xff111517, 0xff0c1012},
            new float[]{0f, .52f, 1f}, Shader.TileMode.CLAMP);
        progressShader = new LinearGradient(0, 0, width, height,
            new int[]{0xffe6ff70, LIME, 0xffb7e323}, null, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (radius <= 0) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(0x70000000);
        canvas.drawCircle(centerX, centerY + dp(2), radius + dp(3), paint);

        // The narrow metal bezel is deliberately subtle, keeping the live numerals dominant.
        paint.setShader(rimShader);
        canvas.drawCircle(centerX, centerY, radius, paint);
        paint.setShader(null);
        paint.setColor(0xff080c0e);
        canvas.drawCircle(centerX, centerY, radius - dp(2), paint);
        paint.setShader(faceShader);
        canvas.drawCircle(centerX, centerY, radius - dp(5), paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(.65f));
        paint.setColor(0xff505658);
        canvas.drawCircle(centerX, centerY, radius - dp(5), paint);
        paint.setColor(0xff080c0e);
        paint.setStrokeWidth(dp(1.3f));
        canvas.drawCircle(centerX, centerY, radius - dp(9), paint);

        float trackRadius = radius - dp(15);
        paint.setStrokeWidth(dp(10));
        paint.setColor(0xff242b2c);
        arc.set(centerX - trackRadius, centerY - trackRadius, centerX + trackRadius, centerY + trackRadius);
        canvas.drawArc(arc, -90, 360, false, paint);
        if (active && fraction > 0) {
            paint.setShader(progressShader);
            paint.setStrokeCap(Paint.Cap.BUTT);
            canvas.drawArc(arc, -90, 360 * fraction, false, paint);
            paint.setShader(null);
        }

        // Instrument ticks: every fifth tick is longer, and cardinal points are distinct.
        for (int tick = 0; tick < 120; tick++) {
            double angle = Math.toRadians(tick * 3d - 90d);
            boolean cardinal = tick % 30 == 0;
            boolean major = tick % 5 == 0;
            float outer = radius - dp(11);
            float inner = outer - dp(cardinal ? 11 : major ? 8 : 4);
            boolean lit = active && tick / 120f < fraction;
            paint.setStrokeWidth(dp(cardinal ? 1.5f : .65f));
            paint.setColor(cardinal && !lit && active ? LIME
                : lit ? 0xff5d7019 : major ? 0xff899091 : 0xff575e60);
            canvas.drawLine(centerX + (float)Math.cos(angle) * inner,
                centerY + (float)Math.sin(angle) * inner,
                centerX + (float)Math.cos(angle) * outer,
                centerY + (float)Math.sin(angle) * outer, paint);
        }
        paint.setStrokeWidth(dp(.75f));
        paint.setColor(0xff596062);
        canvas.drawCircle(centerX, centerY, radius - dp(24), paint);
        paint.setColor(0xff0a0e10);
        canvas.drawCircle(centerX, centerY, radius - dp(25.5f), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
