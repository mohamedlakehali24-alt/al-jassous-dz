package dz.spygame.aljassous;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Custom neon UI components, Canvas views, and drawable builders for الجاسوس DZ.
 */
public final class NeonViews {

    public static final int BG_DEEP = 0xFF070913;
    public static final int BG_CARD = 0xE6101628;
    public static final int BG_CARD_SOLID = 0xFF101628;
    public static final int BG_CARD_ELEVATED = 0xFF161F38;
    public static final int BG_INPUT = 0xFF0C1222;
    public static final int NEON_CYAN = 0xFF00F0FF;
    public static final int NEON_EMERALD = 0xFF00FF88;
    public static final int NEON_MAGENTA = 0xFFFF2E63;
    public static final int NEON_GOLD = 0xFFFFD166;
    public static final int NEON_PURPLE = 0xFFA855F7;
    public static final int TEXT_PRIMARY = 0xFFF8FAFC;
    public static final int TEXT_SECONDARY = 0xFF94A3B8;
    public static final int BORDER_SUBTLE = 0x334B6B9E;

    private NeonViews() {}

    public static int dp(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)),
                Color.red(color), Color.green(color), Color.blue(color));
    }

    public static GradientDrawable cardDrawable(Context ctx, int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(ctx, strokeDp), strokeColor);
        }
        return d;
    }

    public static GradientDrawable gradientCardDrawable(Context ctx, int startColor, int endColor, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{startColor, endColor});
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(ctx, strokeDp), strokeColor);
        }
        return d;
    }

    public static RippleDrawable rippleCard(Context ctx, int fillColor, int strokeColor, float strokeDp, float radiusDp, int rippleColor) {
        GradientDrawable content = cardDrawable(ctx, fillColor, strokeColor, strokeDp, radiusDp);
        GradientDrawable mask = cardDrawable(ctx, Color.WHITE, Color.WHITE, 0, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(rippleColor, 85)), content, mask);
    }

    public static RippleDrawable neonGradientButtonBg(Context ctx, int startColor, int endColor, float radiusDp) {
        GradientDrawable content = new GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, new int[]{startColor, endColor});
        content.setCornerRadius(dp(ctx, radiusDp));
        GradientDrawable mask = cardDrawable(ctx, Color.WHITE, Color.WHITE, 0, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), content, mask);
    }

    public static TextView label(Context ctx, String text, float sp, int color, android.graphics.Typeface tf) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(tf);
        tv.setTextDirection(View.TEXT_DIRECTION_RTL);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    public static TextView pillBadge(Context ctx, String text, int accentColor) {
        TextView tv = label(ctx, text, 13f, accentColor, Fonts.bold());
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6));
        tv.setBackground(cardDrawable(ctx, withAlpha(accentColor, 28), withAlpha(accentColor, 140), 1.2f, 20));
        return tv;
    }

    public static TextView primaryButton(Context ctx, String text, int startColor, int endColor, int textColor) {
        TextView btn = label(ctx, text, 18.5f, textColor, Fonts.extraBold());
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(ctx, 58));
        btn.setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 14));
        btn.setBackground(neonGradientButtonBg(ctx, startColor, endColor, 18));
        btn.setElevation(dp(ctx, 8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            btn.setOutlineSpotShadowColor(withAlpha(startColor, 180));
            btn.setOutlineAmbientShadowColor(withAlpha(endColor, 140));
        }
        btn.setClickable(true);
        btn.setFocusable(true);
        attachBounce(btn);
        return btn;
    }

    public static TextView outlineButton(Context ctx, String text, int accentColor) {
        TextView btn = label(ctx, text, 16.5f, accentColor, Fonts.bold());
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(ctx, 52));
        btn.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 12));
        btn.setBackground(rippleCard(ctx, withAlpha(accentColor, 20), withAlpha(accentColor, 175), 1.6f, 16, accentColor));
        btn.setClickable(true);
        btn.setFocusable(true);
        attachBounce(btn);
        return btn;
    }

    public static TextView iconCircleButton(Context ctx, String iconText, int accentColor, int sizeDp) {
        TextView btn = label(ctx, iconText, 18f, accentColor, Fonts.bold());
        btn.setGravity(Gravity.CENTER);
        int px = dp(ctx, sizeDp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px, px);
        btn.setLayoutParams(lp);
        btn.setBackground(rippleCard(ctx, withAlpha(BG_CARD_ELEVATED, 230), withAlpha(accentColor, 130), 1.3f, sizeDp / 2f, accentColor));
        btn.setClickable(true);
        btn.setFocusable(true);
        attachBounce(btn);
        return btn;
    }

    public static void attachBounce(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start();
                } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(140).setInterpolator(new AccelerateDecelerateInterpolator()).start();
                }
                return false;
            }
        });
    }

    /** Deep dark atmospheric backdrop with soft neon radial glows & subtle grid lines. */
    public static final class AmbientBackgroundView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int accentColor = NEON_CYAN;
        private int secondaryColor = NEON_EMERALD;

        public AmbientBackgroundView(Context ctx) {
            super(ctx);
            gridPaint.setColor(0x0D00F0FF);
            gridPaint.setStrokeWidth(dp(ctx, 0.8f));
        }

        public void setAccentColors(int primary, int secondary) {
            this.accentColor = primary;
            this.secondaryColor = secondary;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            // Base gradient
            paint.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{0xFF050710, 0xFF090D1C, 0xFF060812},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);

            // Subtle tactical dot/grid pattern
            int step = dp(getContext(), 38);
            for (int x = step; x < w; x += step) {
                canvas.drawLine(x, 0, x, h, gridPaint);
            }
            for (int y = step; y < h; y += step) {
                canvas.drawLine(0, y, w, y, gridPaint);
            }

            // Top-right soft neon glow
            float r1 = w * 0.72f;
            paint.setShader(new RadialGradient(w * 0.85f, h * 0.10f, r1,
                    withAlpha(accentColor, 42), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawCircle(w * 0.85f, h * 0.10f, r1, paint);

            // Bottom-left secondary neon glow
            float r2 = w * 0.68f;
            paint.setShader(new RadialGradient(w * 0.12f, h * 0.86f, r2,
                    withAlpha(secondaryColor, 34), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawCircle(w * 0.12f, h * 0.86f, r2, paint);

            // Center faint vignette pulse
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, w * 0.55f,
                    withAlpha(NEON_PURPLE, 18), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawCircle(w * 0.5f, h * 0.45f, w * 0.55f, paint);

            paint.setShader(null);
        }
    }

    /** Animated pulsing radar rings rendered behind the app emblem on Home screen. */
    public static final class RadarPulseView extends View {
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float phase = 0f;
        private ValueAnimator animator;

        public RadarPulseView(Context ctx) {
            super(ctx);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(dp(ctx, 1.5f));
            sweepPaint.setStyle(Paint.Style.STROKE);
            sweepPaint.setStrokeWidth(dp(ctx, 2.5f));
            sweepPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (animator == null) {
                animator = ValueAnimator.ofFloat(0f, 1f);
                animator.setDuration(2800);
                animator.setRepeatCount(ValueAnimator.INFINITE);
                animator.setInterpolator(new LinearInterpolator());
                animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator animation) {
                        phase = (float) animation.getAnimatedValue();
                        invalidate();
                    }
                });
            }
            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float maxR = Math.min(cx, cy) - dp(getContext(), 6);
            if (maxR <= 0) return;

            for (int i = 0; i < 3; i++) {
                float p = (phase + i / 3f) % 1f;
                float r = maxR * (0.48f + 0.52f * p);
                int alpha = (int) ((1f - p) * 145);
                ringPaint.setColor(withAlpha(i % 2 == 0 ? NEON_CYAN : NEON_EMERALD, alpha));
                canvas.drawCircle(cx, cy, r, ringPaint);
            }

            // Rotating arc accents
            float arcR = maxR * 0.72f;
            RectF oval = new RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR);
            sweepPaint.setColor(withAlpha(NEON_CYAN, 175));
            canvas.drawArc(oval, phase * 360f, 52f, false, sweepPaint);
            sweepPaint.setColor(withAlpha(NEON_EMERALD, 155));
            canvas.drawArc(oval, (phase * 360f + 180f) % 360f, 44f, false, sweepPaint);
        }
    }

    /** Glowing neon circular countdown timer used on the Discussion screen. */
    public static final class CircularTimerView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private float progress = 1f;
        private String timeText = "03:00";
        private String subText = "اضغط ابدأ";
        private int accentColor = NEON_CYAN;

        public CircularTimerView(Context ctx) {
            super(ctx);
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(dp(ctx, 11));
            trackPaint.setColor(0x2864748B);

            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(dp(ctx, 20));
            glowPaint.setStrokeCap(Paint.Cap.ROUND);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(dp(ctx, 11));
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            textPaint.setTypeface(Fonts.extraBold());
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(TEXT_PRIMARY);
            textPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 44, ctx.getResources().getDisplayMetrics()));

            subPaint.setTypeface(Fonts.medium());
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setColor(TEXT_SECONDARY);
            subPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 14, ctx.getResources().getDisplayMetrics()));
        }

        public void update(int remainingSeconds, int totalSeconds, boolean running, boolean disabled) {
            if (disabled) {
                timeText = "∞";
                subText = "بلا مؤقت";
                progress = 1f;
                accentColor = NEON_EMERALD;
            } else {
                int m = Math.max(0, remainingSeconds) / 60;
                int s = Math.max(0, remainingSeconds) % 60;
                timeText = String.format(java.util.Locale.US, "%02d:%02d", m, s);
                progress = totalSeconds <= 0 ? 0f : Math.max(0f, Math.min(1f, remainingSeconds / (float) totalSeconds));
                if (remainingSeconds <= 0) {
                    subText = "خلاص الوقت!";
                    accentColor = NEON_MAGENTA;
                } else if (remainingSeconds <= 10) {
                    subText = running ? "بسرعة!" : "متوقف";
                    accentColor = NEON_MAGENTA;
                } else if (remainingSeconds <= 30) {
                    subText = running ? "قرّب الوقت" : "متوقف";
                    accentColor = NEON_GOLD;
                } else {
                    subText = running ? "المناقشة شغّالة" : "اضغط ابدأ";
                    accentColor = NEON_CYAN;
                }
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - dp(getContext(), 20);
            if (r <= 0) return;

            oval.set(cx - r, cy - r, cx + r, cy + r);

            // Inner subtle dark fill
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(0xBB0D1324);
            canvas.drawCircle(cx, cy, r - dp(getContext(), 6), bg);

            canvas.drawOval(oval, trackPaint);

            float sweep = 360f * progress;
            if (sweep > 0.5f) {
                glowPaint.setColor(withAlpha(accentColor, 48));
                canvas.drawArc(oval, -90f, sweep, false, glowPaint);

                arcPaint.setColor(accentColor);
                canvas.drawArc(oval, -90f, sweep, false, arcPaint);
            }

            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float textY = cy - (fm.ascent + fm.descent) / 2f - dp(getContext(), 8);
            textPaint.setColor(accentColor == NEON_MAGENTA && progress == 0f ? NEON_MAGENTA : TEXT_PRIMARY);
            canvas.drawText(timeText, cx, textY, textPaint);

            subPaint.setColor(accentColor);
            canvas.drawText(subText, cx, cy + dp(getContext(), 32), subPaint);
        }
    }
}
