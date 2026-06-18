package cz.postpepek.praskacibalonky;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class BalloonGameView extends View {
    private static final int MAX_BALLOONS = 11;
    private static final int[] COLORS = {
            Color.rgb(255, 79, 139),
            Color.rgb(255, 156, 62),
            Color.rgb(255, 221, 71),
            Color.rgb(68, 201, 127),
            Color.rgb(67, 148, 255),
            Color.rgb(139, 92, 246),
            Color.rgb(239, 78, 78)
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final List<Balloon> balloons = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final RectF oval = new RectF();
    private final Path path = new Path();

    private SoundPool soundPool;
    private int[] popSounds;
    private long lastFrameTime;
    private long lastSpawnTime;
    private long gameStartedAt;
    private int poppedCount;
    private Shader backgroundShader;

    public BalloonGameView(Context context) {
        super(context);
        setFocusable(true);
        initPaints();
        initSounds();
        gameStartedAt = SystemClock.elapsedRealtime();
    }

    private void initPaints() {
        linePaint.setColor(Color.argb(150, 105, 82, 82));
        linePaint.setStrokeWidth(dp(1.3f));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    }

    private void initSounds() {
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(attributes)
                .build();
        popSounds = new int[] {
                soundPool.load(getContext(), R.raw.pop_bright, 1),
                soundPool.load(getContext(), R.raw.pop_bubble, 1),
                soundPool.load(getContext(), R.raw.pop_low, 1),
                soundPool.load(getContext(), R.raw.pop_sparkle, 1)
        };
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        backgroundShader = new LinearGradient(
                0, 0, 0, height,
                Color.rgb(100, 211, 245),
                Color.rgb(236, 250, 203),
                Shader.TileMode.CLAMP);
        balloons.clear();
        int firstBalloons = Math.min(8, MAX_BALLOONS);
        for (int i = 0; i < firstBalloons; i++) {
            Balloon balloon = createBalloon();
            balloon.y = height * (0.18f + random.nextFloat() * 0.82f);
            balloons.add(balloon);
        }
        lastFrameTime = SystemClock.elapsedRealtime();
        lastSpawnTime = lastFrameTime;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = SystemClock.elapsedRealtime();
        float dt = Math.min(0.04f, Math.max(0.001f, (now - lastFrameTime) / 1000f));
        lastFrameTime = now;

        updateGame(dt, now);
        drawBackground(canvas);
        drawDecorations(canvas, now);
        drawBalloons(canvas, now);
        drawParticles(canvas);
        drawScore(canvas);
        drawStartHint(canvas, now);

        postInvalidateOnAnimation();
    }

    private void updateGame(float dt, long now) {
        for (Balloon balloon : balloons) {
            balloon.y -= balloon.speed * dt;
            balloon.phase += balloon.wobbleSpeed * dt;
            balloon.x += (float) Math.sin(balloon.phase) * balloon.drift * dt;
            if (balloon.x < balloon.radiusX + dp(4)) {
                balloon.x = balloon.radiusX + dp(4);
            } else if (balloon.x > getWidth() - balloon.radiusX - dp(4)) {
                balloon.x = getWidth() - balloon.radiusX - dp(4);
            }
        }

        Iterator<Balloon> balloonIterator = balloons.iterator();
        while (balloonIterator.hasNext()) {
            Balloon balloon = balloonIterator.next();
            if (balloon.y + balloon.radiusY + dp(80) < 0) {
                balloonIterator.remove();
            }
        }

        if (now - lastSpawnTime > 620 && balloons.size() < MAX_BALLOONS) {
            balloons.add(createBalloon());
            lastSpawnTime = now;
        }

        Iterator<Particle> particleIterator = particles.iterator();
        while (particleIterator.hasNext()) {
            Particle particle = particleIterator.next();
            particle.life -= dt;
            if (particle.life <= 0) {
                particleIterator.remove();
                continue;
            }
            particle.x += particle.vx * dt;
            particle.y += particle.vy * dt;
            particle.vy += dp(180) * dt;
            particle.rotation += particle.spin * dt;
        }
    }

    private void drawBackground(Canvas canvas) {
        paint.setShader(backgroundShader);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        paint.setShader(null);
    }

    private void drawDecorations(Canvas canvas, long now) {
        paint.setColor(Color.argb(70, 255, 255, 255));
        float cloudShift = (now % 24000L) / 24000f * getWidth();
        drawCloud(canvas, getWidth() * 0.18f + cloudShift * 0.25f, getHeight() * 0.18f, dp(35));
        drawCloud(canvas, getWidth() * 0.74f - cloudShift * 0.18f, getHeight() * 0.34f, dp(27));

        paint.setColor(Color.argb(80, 255, 255, 255));
        for (int i = 0; i < 12; i++) {
            float x = (i * 97f + now * 0.015f) % Math.max(1, getWidth());
            float y = (i * 151f) % Math.max(1, getHeight());
            canvas.drawCircle(x, y, dp(2 + (i % 3)), paint);
        }
    }

    private void drawCloud(Canvas canvas, float x, float y, float size) {
        canvas.drawCircle(x - size * 0.5f, y, size * 0.45f, paint);
        canvas.drawCircle(x, y - size * 0.18f, size * 0.62f, paint);
        canvas.drawCircle(x + size * 0.55f, y, size * 0.42f, paint);
        canvas.drawOval(x - size, y, x + size, y + size * 0.65f, paint);
    }

    private void drawBalloons(Canvas canvas, long now) {
        for (Balloon balloon : balloons) {
            drawBalloon(canvas, balloon, now);
        }
    }

    private void drawBalloon(Canvas canvas, Balloon balloon, long now) {
        float sway = (float) Math.sin(balloon.phase) * balloon.radiusX * 0.15f;
        float knotY = balloon.y + balloon.radiusY;

        path.reset();
        path.moveTo(balloon.x, knotY + dp(5));
        path.cubicTo(
                balloon.x + sway * 0.5f, knotY + dp(30),
                balloon.x - sway, knotY + dp(55),
                balloon.x + sway * 0.4f, knotY + dp(85));
        canvas.drawPath(path, linePaint);

        paint.setColor(darken(balloon.color, 0.16f));
        oval.set(
                balloon.x - balloon.radiusX,
                balloon.y - balloon.radiusY,
                balloon.x + balloon.radiusX,
                balloon.y + balloon.radiusY);
        canvas.drawOval(oval, paint);

        paint.setColor(balloon.color);
        oval.set(
                balloon.x - balloon.radiusX + dp(2),
                balloon.y - balloon.radiusY + dp(2),
                balloon.x + balloon.radiusX - dp(2),
                balloon.y + balloon.radiusY - dp(5));
        canvas.drawOval(oval, paint);

        paint.setColor(Color.argb(150, 255, 255, 255));
        oval.set(
                balloon.x - balloon.radiusX * 0.58f,
                balloon.y - balloon.radiusY * 0.62f,
                balloon.x - balloon.radiusX * 0.18f,
                balloon.y - balloon.radiusY * 0.12f);
        canvas.drawOval(oval, paint);

        paint.setColor(darken(balloon.color, 0.14f));
        path.reset();
        path.moveTo(balloon.x, knotY - dp(1));
        path.lineTo(balloon.x - dp(7), knotY + dp(10));
        path.lineTo(balloon.x + dp(7), knotY + dp(10));
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawParticles(Canvas canvas) {
        for (Particle particle : particles) {
            float alpha = Math.min(1f, particle.life / particle.maxLife);
            paint.setColor(withAlpha(particle.color, (int) (255 * alpha)));
            canvas.save();
            canvas.rotate(particle.rotation, particle.x, particle.y);
            if (particle.square) {
                canvas.drawRect(
                        particle.x - particle.size,
                        particle.y - particle.size,
                        particle.x + particle.size,
                        particle.y + particle.size,
                        paint);
            } else {
                canvas.drawCircle(particle.x, particle.y, particle.size, paint);
            }
            canvas.restore();
        }
    }

    private void drawScore(Canvas canvas) {
        float badgeWidth = dp(126);
        float badgeHeight = dp(44);
        float left = dp(14);
        float top = dp(14);
        paint.setColor(Color.argb(125, 25, 48, 78));
        canvas.drawRoundRect(left, top, left + badgeWidth, top + badgeHeight, dp(16), dp(16), paint);

        textPaint.setTextSize(dp(17));
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Prasknuto: " + poppedCount, left + dp(14), top + dp(29), textPaint);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void drawStartHint(Canvas canvas, long now) {
        long elapsed = now - gameStartedAt;
        if (elapsed > 5000) {
            return;
        }
        float alpha = elapsed < 3300 ? 1f : Math.max(0f, 1f - (elapsed - 3300) / 1700f);
        paint.setColor(Color.argb((int) (165 * alpha), 25, 48, 78));
        float centerX = getWidth() / 2f;
        float centerY = getHeight() * 0.52f;
        float width = Math.min(getWidth() - dp(36), dp(300));
        canvas.drawRoundRect(
                centerX - width / 2,
                centerY - dp(34),
                centerX + width / 2,
                centerY + dp(34),
                dp(18), dp(18), paint);

        textPaint.setTextSize(dp(24));
        textPaint.setColor(Color.argb((int) (255 * alpha), 255, 255, 255));
        canvas.drawText("Ťukni do balónku!", centerX, centerY + dp(9), textPaint);
        textPaint.setColor(Color.WHITE);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_DOWN) {
            return true;
        }

        float touchX = event.getX();
        float touchY = event.getY();
        for (int i = balloons.size() - 1; i >= 0; i--) {
            Balloon balloon = balloons.get(i);
            float dx = (touchX - balloon.x) / balloon.radiusX;
            float dy = (touchY - balloon.y) / balloon.radiusY;
            if (dx * dx + dy * dy <= 1.08f) {
                balloons.remove(i);
                popBalloon(balloon);
                return true;
            }
        }
        return true;
    }

    private void popBalloon(Balloon balloon) {
        poppedCount++;
        int particleCount = 24 + random.nextInt(9);
        for (int i = 0; i < particleCount; i++) {
            float angle = (float) (Math.PI * 2 * i / particleCount + random.nextFloat() * 0.3f);
            float speed = dp(95 + random.nextInt(185));
            Particle particle = new Particle();
            particle.x = balloon.x;
            particle.y = balloon.y;
            particle.vx = (float) Math.cos(angle) * speed;
            particle.vy = (float) Math.sin(angle) * speed - dp(35);
            particle.color = random.nextBoolean() ? balloon.color : COLORS[random.nextInt(COLORS.length)];
            particle.size = dp(3 + random.nextInt(5));
            particle.maxLife = 0.65f + random.nextFloat() * 0.45f;
            particle.life = particle.maxLife;
            particle.square = random.nextBoolean();
            particle.rotation = random.nextInt(360);
            particle.spin = -220 + random.nextInt(441);
            particles.add(particle);
        }

        int sound = popSounds[random.nextInt(popSounds.length)];
        float pitch = 0.92f + random.nextFloat() * 0.22f;
        soundPool.play(sound, 0.9f, 0.9f, 1, 0, pitch);

        if (balloons.size() < MAX_BALLOONS - 2) {
            balloons.add(createBalloon());
        }
    }

    private Balloon createBalloon() {
        Balloon balloon = new Balloon();
        float base = dp(34 + random.nextInt(24));
        balloon.radiusX = base;
        balloon.radiusY = base * (1.2f + random.nextFloat() * 0.18f);
        float available = Math.max(dp(1), getWidth() - balloon.radiusX * 2 - dp(12));
        balloon.x = balloon.radiusX + dp(6) + random.nextFloat() * available;
        balloon.y = getHeight() + balloon.radiusY + dp(20 + random.nextInt(130));
        balloon.speed = dp(42 + random.nextInt(58));
        balloon.drift = dp(9 + random.nextInt(18));
        balloon.phase = random.nextFloat() * (float) Math.PI * 2;
        balloon.wobbleSpeed = 0.7f + random.nextFloat() * 1.4f;
        balloon.color = COLORS[random.nextInt(COLORS.length)];
        return balloon;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        super.onDetachedFromWindow();
    }

    private int darken(int color, float amount) {
        return Color.rgb(
                Math.max(0, (int) (Color.red(color) * (1f - amount))),
                Math.max(0, (int) (Color.green(color) * (1f - amount))),
                Math.max(0, (int) (Color.blue(color) * (1f - amount))));
    }

    private int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private static class Balloon {
        float x;
        float y;
        float radiusX;
        float radiusY;
        float speed;
        float drift;
        float phase;
        float wobbleSpeed;
        int color;
    }

    private static class Particle {
        float x;
        float y;
        float vx;
        float vy;
        float size;
        float life;
        float maxLife;
        float rotation;
        float spin;
        int color;
        boolean square;
    }
}
