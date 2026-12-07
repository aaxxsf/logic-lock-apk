package com.mahmoud.wameed;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;

import java.util.ArrayList;
import java.util.Random;

public class Main extends Activity {
    private GameView gameView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        gameView = new GameView(this);
        setContentView(gameView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gameView != null) gameView.pause();
    }

    static class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
        private Thread gameThread;
        private SurfaceHolder holder;
        private volatile boolean running = false;
        private volatile boolean surfaceReady = false;

        private int screenW, screenH;
        private Paint paint;
        private Paint textPaint;
        private Random random = new Random();

        private static final int MENU = 0;
        private static final int PLAYING = 1;
        private static final int PAUSED = 2;
        private static final int GAMEOVER = 3;
        private static final int SHOP = 4;
        private static final int SETTINGS = 5;
        private static final int HIGHSCORES = 6;
        private int currentScreen = MENU;

        private float ballX, ballY;
        private int ballRadius = 30;
        private int ballColor = Color.parseColor("#00FFFF");
        private float ballTargetX, ballTargetY;

        private int score = 0;
        private int coins = 0;
        private int highScore = 0;
        private float spawnTimer = 0f;
        private float spawnInterval = 1.2f;
        private float obstacleSpeed = 400f;
        private float starTimer = 0f;
        private long lastTime = 0L;

        private ArrayList<Obstacle> obstacles = new ArrayList<>();
        private ArrayList<Star> stars = new ArrayList<>();
        private ArrayList<Particle> particles = new ArrayList<>();

        private RectF btnStart = new RectF();
        private RectF btnShop = new RectF();
        private RectF btnScores = new RectF();
        private RectF btnSettings = new RectF();
        private RectF btnRetry = new RectF();
        private RectF btnMenu = new RectF();
        private RectF btnResume = new RectF();
        private RectF btnPause = new RectF();

        private SharedPreferences prefs;

        public GameView(Context context) {
            super(context);
            holder = getHolder();
            holder.addCallback(this);
            paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setTextSize(48f);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER);
            prefs = context.getSharedPreferences("wameed", Context.MODE_PRIVATE);
            setFocusable(true);
            setWillNotDraw(false);
        }

        public void resume() {
            running = true;
            if (!surfaceReady) return;
            if (gameThread == null || !gameThread.isAlive()) {
                gameThread = new Thread(this);
                gameThread.start();
            }
        }

        public void pause() {
            running = false;
            if (gameThread != null) {
                try { gameThread.join(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                gameThread = null;
            }
        }

        @Override
        public void surfaceCreated(SurfaceHolder h) {
            surfaceReady = true;
            if (screenW == 0) { screenW = getWidth(); screenH = getHeight(); }
            if (screenW == 0) { screenW = 1080; screenH = 1920; }
            ballX = screenW / 2f;
            ballY = screenH - 140 - ballRadius;
            ballTargetX = ballX;
            ballTargetY = ballY;
            loadPrefs();
            running = true;
            gameThread = new Thread(this);
            gameThread.start();
        }

        @Override
        public void surfaceChanged(SurfaceHolder h, int format, int w, int hh) {
            screenW = w;
            screenH = hh;
            setupButtons();
            if (ballY > screenH - 140 - ballRadius) ballY = screenH - 140 - ballRadius;
        }

        @Override
        public void surfaceDestroyed(SurfaceHolder h) {
            surfaceReady = false;
            running = false;
            if (gameThread != null) {
                try { gameThread.join(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                gameThread = null;
            }
        }

        @Override
        public void run() {
            long lastFrame = System.nanoTime();
            double nsPerFrame = 1_000_000_000.0 / 60.0;
            while (running) {
                long now = System.nanoTime();
                if (now - lastFrame >= nsPerFrame) {
                    if (surfaceReady && holder.getSurface().isValid()) {
                        update();
                        Canvas c = null;
                        try {
                            c = holder.lockCanvas();
                            if (c != null) {
                                synchronized (holder) { render(c); }
                            }
                        } catch (Exception ignored) {
                        } finally {
                            if (c != null) {
                                try { holder.unlockCanvasAndPost(c); } catch (Exception ignored) {}
                            }
                        }
                    }
                    lastFrame = now;
                } else {
                    try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
                }
            }
        }

        private void setupButtons() {
            float bw = 300f, bh = 80f, cx = screenW / 2f;
            btnStart.set(cx - bw / 2, screenH / 2f - 60, cx + bw / 2, screenH / 2f - 60 + bh);
            btnShop.set(cx - bw / 2, screenH / 2f + 40, cx + bw / 2, screenH / 2f + 40 + bh);
            btnScores.set(cx - bw / 2, screenH / 2f + 140, cx + bw / 2, screenH / 2f + 140 + bh);
            btnSettings.set(cx - bw / 2, screenH / 2f + 240, cx + bw / 2, screenH / 2f + 240 + bh);
            btnRetry.set(cx - bw / 2, screenH / 2f + 60, cx + bw / 2, screenH / 2f + 60 + bh);
            btnMenu.set(cx - bw / 2, screenH / 2f + 160, cx + bw / 2, screenH / 2f + 160 + bh);
            btnResume.set(cx - bw / 2, screenH / 2f - 100, cx + bw / 2, screenH / 2f - 100 + bh);
            btnPause.set(screenW - 100f, 30f, screenW - 20f, 90f);
        }

        private void loadPrefs() {
            highScore = prefs.getInt("high", 0);
            coins = prefs.getInt("coins", 0);
            ballColor = prefs.getInt("ballColor", Color.parseColor("#00FFFF"));
        }

        private void savePrefs() {
            prefs.edit().putInt("high", highScore).putInt("coins", coins).putInt("ballColor", ballColor).apply();
        }

        private void startGame() {
            score = 0;
            coins = prefs.getInt("coins", 0);
            obstacles.clear();
            stars.clear();
            particles.clear();
            spawnInterval = 1.2f;
            obstacleSpeed = 400f;
            spawnTimer = 0f;
            starTimer = 0f;
            ballX = screenW / 2f;
            ballY = screenH - 140 - ballRadius;
            ballTargetX = ballX;
            ballTargetY = ballY;
            currentScreen = PLAYING;
            lastTime = System.nanoTime();
        }

        private void gameOver() {
            if (score > highScore) {
                highScore = score;
                savePrefs();
            }
            currentScreen = GAMEOVER;
        }

        private void update() {
            if (currentScreen != PLAYING) return;

            long now = System.nanoTime();
            float dt = (now - lastTime) / 1_000_000_000f;
            lastTime = now;

            ballX += (ballTargetX - ballX) * 0.22f;
            ballY += (ballTargetY - ballY) * 0.22f;
            ballX = Math.max(ballRadius, Math.min(screenW - ballRadius, ballX));
            ballY = Math.max(ballRadius, Math.min(screenH - ballRadius, ballY));

            spawnTimer += dt;
            if (spawnTimer >= spawnInterval) {
                spawnObstacle();
                spawnTimer = 0f;
                spawnInterval = Math.max(0.35f, spawnInterval * 0.94f);
                obstacleSpeed += 12f;
            }

            starTimer += dt;
            if (starTimer >= 2.2f) {
                spawnStar();
                starTimer = 0f;
            }

            for (int i = obstacles.size() - 1; i >= 0; i--) {
                Obstacle o = obstacles.get(i);
                o.y += obstacleSpeed * dt;
                if (o.y > screenH) {
                    obstacles.remove(i);
                    score += 10;
                } else if (collidesRect(ballX, ballY, ballRadius, o.x, o.y, o.w, o.h)) {
                    gameOver();
                }
            }

            for (int i = stars.size() - 1; i >= 0; i--) {
                Star s = stars.get(i);
                s.y += 320f * dt;
                if (s.y > screenH) stars.remove(i);
                else if (collidesCircle(ballX, ballY, ballRadius, s.x, s.y, s.r)) {
                    score += 25;
                    coins += 5;
                    spawnParticles(s.x, s.y, s.color);
                    stars.remove(i);
                }
            }

            for (int i = particles.size() - 1; i >= 0; i--) {
                Particle p = particles.get(i);
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                p.life -= dt;
                p.alpha = (int) Math.max(0, Math.min(255, 255 * (p.life / 0.6f)));
                if (p.life <= 0) particles.remove(i);
            }

            score += (int) (dt * 4);
        }

        private void spawnObstacle() {
            int type = random.nextInt(3);
            float w, h;
            if (type == 0) { w = 110f; h = 40f; }
            else if (type == 1) { w = 70f; h = 90f; }
            else { w = 140f; h = 28f; }
            float maxX = Math.max(0f, screenW - w);
            float x = random.nextFloat() * maxX;
            obstacles.add(new Obstacle(x, -h, w, h, type));
        }

        private void spawnStar() {
            float maxX = Math.max(1f, screenW - 2 * ballRadius);
            float x = ballRadius + random.nextFloat() * maxX;
            stars.add(new Star(x, -30f, 14f, Color.YELLOW));
        }

        private void spawnParticles(float x, float y, int color) {
            for (int i = 0; i < 14; i++) {
                float angle = random.nextFloat() * (float) (Math.PI * 2);
                float speed = 120f + random.nextFloat() * 300f;
                particles.add(new Particle(x, y, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed, color, 0.7f));
            }
        }

        private boolean collidesRect(float cx, float cy, float r, float ox, float oy, float ow, float oh) {
            float closestX = Math.max(ox, Math.min(cx, ox + ow));
            float closestY = Math.max(oy, Math.min(cy, oy + oh));
            float dx = cx - closestX;
            float dy = cy - closestY;
            return dx * dx + dy * dy <= r * r;
        }

        private boolean collidesCircle(float cx, float cy, float r, float sx, float sy, float sr) {
            float dx = cx - sx;
            float dy = cy - sy;
            return dx * dx + dy * dy <= (r + sr) * (r + sr);
        }

        private void render(Canvas canvas) {
            if (canvas == null) return;
            int w = screenW > 0 ? screenW : canvas.getWidth();
            int h = screenH > 0 ? screenH : canvas.getHeight();
            if (w == 0 || h == 0) return;

            canvas.drawColor(Color.parseColor("#0A0A12"));

            paint.setColor(Color.parseColor("#121224"));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            float grid = 60f;
            for (float i = 0; i < w; i += grid) canvas.drawLine(i, 0, i, h, paint);
            for (float i = 0; i < h; i += grid) canvas.drawLine(0, i, w, i, paint);

            switch (currentScreen) {
                case MENU: drawMenu(canvas, w, h); break;
                case PLAYING: drawGame(canvas, w, h); break;
                case PAUSED: drawGame(canvas, w, h); drawOverlay(canvas, w, h, "إيقاف مؤقت"); break;
                case GAMEOVER: drawGameOver(canvas, w, h); break;
                case SHOP: drawShop(canvas, w, h); break;
                case SETTINGS: drawSettings(canvas, w, h); break;
                case HIGHSCORES: drawHighScores(canvas, w, h); break;
            }
        }

        private void drawGame(Canvas canvas, int w, int h) {
            paint.setStyle(Paint.Style.FILL);
            for (Star s : stars) {
                paint.setColor(s.color);
                canvas.drawCircle(s.x, s.y, s.r, paint);
                paint.setColor(Color.WHITE);
                canvas.drawCircle(s.x, s.y, s.r * 0.4f, paint);
            }

            for (Obstacle o : obstacles) {
                if (o.type == 0) paint.setColor(Color.parseColor("#FF3B30"));
                else if (o.type == 1) paint.setColor(Color.parseColor("#FF9500"));
                else paint.setColor(Color.parseColor("#AF52DE"));
                canvas.drawRoundRect(o.x, o.y, o.x + o.w, o.y + o.h, 12f, 12f, paint);
                paint.setAlpha(70);
                canvas.drawRoundRect(o.x - 4, o.y - 4, o.x + o.w + 4, o.y + o.h + 4, 16f, 16f, paint);
                paint.setAlpha(255);
            }

            Shader shader = new RadialGradient(ballX, ballY, ballRadius * 2.2f,
                    new int[]{ballColor, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP);
            paint.setShader(shader);
            canvas.drawCircle(ballX, ballY, ballRadius * 2.2f, paint);
            paint.setShader(null);

            paint.setColor(ballColor);
            canvas.drawCircle(ballX, ballY, ballRadius, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(ballX - ballRadius * 0.3f, ballY - ballRadius * 0.3f, ballRadius * 0.25f, paint);

            drawButton(canvas, btnPause, "||");

            textPaint.setTextSize(40f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText("النقاط: " + score, w * 0.12f, 70f, textPaint);
            canvas.drawText("العملات: " + coins, w * 0.72f, 70f, textPaint);
        }

        private void drawMenu(Canvas canvas, int w, int h) {
            textPaint.setTextSize(96f);
            textPaint.setColor(Color.parseColor("#00FFFF"));
            canvas.drawText("وميض", w / 2f, h * 0.26f, textPaint);

            textPaint.setTextSize(34f);
            textPaint.setColor(Color.WHITE);
            drawButton(canvas, btnStart, "ابدأ اللعب");
            drawButton(canvas, btnShop, "المتجر");
            drawButton(canvas, btnScores, "أفضل النتائج");
            drawButton(canvas, btnSettings, "الإعدادات");
        }

        private void drawButton(Canvas canvas, RectF rect, String text) {
            paint.setColor(Color.parseColor("#121224"));
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(rect, 18f, 18f, paint);
            paint.setColor(Color.parseColor("#00FFFF"));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4f);
            canvas.drawRoundRect(rect, 18f, 18f, paint);
            paint.setStyle(Paint.Style.FILL);
            textPaint.setTextSize(34f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText(text, rect.centerX(), rect.centerY() + 12f, textPaint);
        }

        private void drawGameOver(Canvas canvas, int w, int h) {
            textPaint.setTextSize(68f);
            textPaint.setColor(Color.RED);
            canvas.drawText("انتهت الجولة", w / 2f, h * 0.36f, textPaint);

            textPaint.setTextSize(42f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText("النقاط: " + score, w / 2f, h * 0.46f, textPaint);
            canvas.drawText("الأفضل: " + highScore, w / 2f, h * 0.53f, textPaint);

            drawButton(canvas, btnRetry, "إعادة المحاولة");
            drawButton(canvas, btnMenu, "القائمة الرئيسية");
        }

        private void drawOverlay(Canvas canvas, int w, int h, String title) {
            paint.setColor(Color.argb(160, 0, 0, 0));
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(0, 0, w, h, paint);

            textPaint.setTextSize(64f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText(title, w / 2f, h / 2f - 70f, textPaint);

            drawButton(canvas, btnResume, "استئناف");
            drawButton(canvas, btnRetry, "إعادة المحاولة");
            drawButton(canvas, btnMenu, "القائمة الرئيسية");
        }

        private void drawShop(Canvas canvas, int w, int h) {
            textPaint.setTextSize(56f);
            textPaint.setColor(Color.parseColor("#00FFFF"));
            canvas.drawText("المتجر", w / 2f, 100f, textPaint);

            textPaint.setTextSize(36f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText("عملاتك: " + coins, w / 2f, 180f, textPaint);

            int[] colors = {
                Color.parseColor("#00FFFF"),
                Color.parseColor("#AF52DE"),
                Color.parseColor("#00FF88"),
                Color.parseColor("#FF9500"),
                Color.parseColor("#FF3B30"),
                Color.parseColor("#FF69B4")
            };
            String[] names = {"أزرق نيون", "أرجواني", "أخضر نيون", "برتقالي", "أحمر", "وردي"};

            float startY = 260f;
            float gap = 100f;
            float cx = w / 2f;
            for (int i = 0; i < colors.length; i++) {
                float y = startY + i * gap;
                paint.setColor(colors[i]);
                canvas.drawCircle(cx, y, 38f, paint);
                paint.setColor(Color.WHITE);
                canvas.drawText(names[i], cx, y + 62f, textPaint);
                if (ballColor == colors[i]) {
                    paint.setColor(Color.parseColor("#00FFFF"));
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(6f);
                    canvas.drawCircle(cx, y, 48f, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }

            textPaint.setTextSize(28f);
            canvas.drawText("اضغط على اللون لاختياره", w / 2f, h - 70f, textPaint);
            drawButton(canvas, btnMenu, "الرجوع");
        }

        private void drawSettings(Canvas canvas, int w, int h) {
            textPaint.setTextSize(56f);
            textPaint.setColor(Color.parseColor("#00FFFF"));
            canvas.drawText("الإعدادات", w / 2f, 100f, textPaint);
            textPaint.setTextSize(36f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText("اللعبة تعمل دون إنترنت", w / 2f, 220f, textPaint);
            drawButton(canvas, btnMenu, "الرجوع");
        }

        private void drawHighScores(Canvas canvas, int w, int h) {
            textPaint.setTextSize(56f);
            textPaint.setColor(Color.parseColor("#00FFFF"));
            canvas.drawText("أفضل النتائج", w / 2f, 100f, textPaint);
            textPaint.setTextSize(44f);
            textPaint.setColor(Color.WHITE);
            canvas.drawText("الأفضل: " + highScore, w / 2f, 220f, textPaint);
            drawButton(canvas, btnMenu, "الرجوع");
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    if (currentScreen == PLAYING) {
                        ballTargetX = x;
                        ballTargetY = y;
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (currentScreen == PLAYING) {
                        if (btnPause.contains(x, y)) {
                            currentScreen = PAUSED;
                        }
                    } else {
                        handleMenuTouch(x, y);
                    }
                    return true;
            }
            return super.onTouchEvent(event);
        }

        private void handleMenuTouch(float x, float y) {
            switch (currentScreen) {
                case MENU:
                    if (btnStart.contains(x, y)) startGame();
                    else if (btnShop.contains(x, y)) currentScreen = SHOP;
                    else if (btnScores.contains(x, y)) currentScreen = HIGHSCORES;
                    else if (btnSettings.contains(x, y)) currentScreen = SETTINGS;
                    break;
                case GAMEOVER:
                    if (btnRetry.contains(x, y)) startGame();
                    else if (btnMenu.contains(x, y)) currentScreen = MENU;
                    break;
                case PAUSED:
                    if (btnResume.contains(x, y)) currentScreen = PLAYING;
                    else if (btnRetry.contains(x, y)) startGame();
                    else if (btnMenu.contains(x, y)) currentScreen = MENU;
                    break;
                case SHOP:
                    if (btnMenu.contains(x, y)) {
                        currentScreen = MENU;
                    } else {
                        int[] colors = {
                            Color.parseColor("#00FFFF"),
                            Color.parseColor("#AF52DE"),
                            Color.parseColor("#00FF88"),
                            Color.parseColor("#FF9500"),
                            Color.parseColor("#FF3B30"),
                            Color.parseColor("#FF69B4")
                        };
                        float startY = 260f;
                        float gap = 100f;
                        float cx = screenW / 2f;
                        for (int i = 0; i < colors.length; i++) {
                            float yPos = startY + i * gap;
                            float dx = x - cx;
                            float dy = y - yPos;
                            if ((float) Math.sqrt(dx * dx + dy * dy) < 48f) {
                                ballColor = colors[i];
                                savePrefs();
                            }
                        }
                    }
                    break;
                case SETTINGS:
                    if (btnMenu.contains(x, y)) currentScreen = MENU;
                    break;
                case HIGHSCORES:
                    if (btnMenu.contains(x, y)) currentScreen = MENU;
                    break;
            }
        }

        private static class Obstacle {
            float x, y;
            float w, h;
            int type;
            Obstacle(float x, float y, float w, float h, int type) {
                this.x = x; this.y = y; this.w = w; this.h = h; this.type = type;
            }
        }

        private static class Star {
            float x, y;
            float r;
            int color;
            Star(float x, float y, float r, int color) {
                this.x = x; this.y = y; this.r = r; this.color = color;
            }
        }

        private static class Particle {
            float x, y;
            float vx, vy;
            int color;
            float life;
            int alpha;
            Particle(float x, float y, float vx, float vy, int color, float life) {
                this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.color = color; this.life = life;
            }
        }
    }
}