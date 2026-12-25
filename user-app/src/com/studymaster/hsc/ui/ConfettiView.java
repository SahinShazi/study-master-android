package com.studymaster.hsc.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ConfettiView extends View {
    private static class Particle {
        float x, y, vx, vy, size, angle, vAngle;
        int color;
        float life;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final int[] colors = new int[] {
        Color.parseColor("#5fc5a4"), Color.parseColor("#72a5ff"),
        Color.parseColor("#e8b85f"), Color.parseColor("#e98991"),
        Color.parseColor("#b99aff"), Color.parseColor("#ffffff")
    };
    private long lastTime = 0;
    private boolean running = false;

    public ConfettiView(Context ctx) {
        super(ctx);
        setClickable(false);
        setFocusable(false);
    }

    public void burst() {
        int w = getWidth() > 0 ? getWidth() : 1080;
        int h = getHeight() > 0 ? getHeight() : 1920;
        if (System.currentTimeMillis() - lastTime < 3500 && running) return;
        lastTime = System.currentTimeMillis();
        particles.clear();
        for (int i = 0; i < 100; i++) {
            Particle p = new Particle();
            p.x = w * 0.5f;
            p.y = h * 0.65f;
            double ang = Math.toRadians(-90 + (rnd.nextFloat() * 120 - 60));
            float speed = 380f + rnd.nextFloat() * 680f;
            p.vx = (float) Math.cos(ang) * speed;
            p.vy = (float) Math.sin(ang) * speed;
            p.size = 10f + rnd.nextFloat() * 14f;
            p.angle = rnd.nextFloat() * 360f;
            p.vAngle = rnd.nextFloat() * 360f - 180f;
            p.color = colors[rnd.nextInt(colors.length)];
            p.life = 1.6f + rnd.nextFloat() * 1.2f;
            particles.add(p);
        }
        running = true;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!running || particles.isEmpty()) return;
        float dt = 0.016f;
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += 980f * dt;
            p.vx *= 0.99f;
            p.angle += p.vAngle * dt;
            p.life -= dt;
            if (p.life <= 0) {
                particles.remove(i);
                continue;
            }
            int alpha = (int) Math.min(255, Math.max(0, p.life * 200));
            paint.setColor(Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color)));
            canvas.save();
            canvas.translate(p.x, p.y);
            canvas.rotate(p.angle);
            canvas.drawRect(-p.size / 2f, -p.size / 3f, p.size / 2f, p.size / 3f, paint);
            canvas.restore();
        }
        if (!particles.isEmpty()) {
            postInvalidateOnAnimation();
        } else {
            running = false;
        }
    }
}
