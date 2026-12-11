package com.moai.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Ambient drifting particles — the "moai atmosphere" behind the UI. */
public class ParticleView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Particle> particles = new ArrayList<Particle>();
    private final Random rnd = new Random();

    private static final int COUNT = 46;
    private static final int[] COLORS = {0xFF22E0C8, 0xFF7C5CFF, 0xFF2E6BE6, 0xFFFFC857};

    private boolean running = true;
    private long lastFrame = 0;

    private class Particle {
        float x, y, r, vx, vy;
        int color;
        float alpha;
    }

    public ParticleView(Context context) {
        super(context);
        init();
    }

    public ParticleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setBackgroundColor(0x00000000);
        for (int i = 0; i < COUNT; i++) particles.add(new Particle());
    }

    public void setRunning(boolean r) {
        running = r;
        if (r) postInvalidateOnAnimation();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        for (Particle p : particles) {
            if (p.x == 0 && p.y == 0) {
                p.x = rnd.nextFloat() * w;
                p.y = rnd.nextFloat() * h;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 16f : Math.min(50f, now - lastFrame);
        lastFrame = now;
        float step = dt / 16.7f;

        for (Particle p : particles) {
            if (p.color == 0) {
                p.r = 1.2f + rnd.nextFloat() * 2.6f;
                p.vx = (rnd.nextFloat() - 0.5f) * 0.35f;
                p.vy = -(0.15f + rnd.nextFloat() * 0.5f);
                p.color = COLORS[rnd.nextInt(COLORS.length)];
                p.alpha = 0.25f + rnd.nextFloat() * 0.6f;
                p.x = rnd.nextFloat() * w;
                p.y = rnd.nextFloat() * h;
            }
            p.x += p.vx * step;
            p.y += p.vy * step;

            if (p.y < -10) {
                p.y = h + 10;
                p.x = rnd.nextFloat() * w;
            }
            if (p.x < -10) p.x = w + 10;
            if (p.x > w + 10) p.x = -10;

            paint.setColor(p.color);
            paint.setAlpha((int) (p.alpha * 255));
            canvas.drawCircle(p.x, p.y, p.r, paint);

            paint.setAlpha((int) (p.alpha * 70));
            canvas.drawCircle(p.x, p.y, p.r * 2.6f, paint);
        }

        if (running) postInvalidateOnAnimation();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postInvalidateOnAnimation();
    }
}
