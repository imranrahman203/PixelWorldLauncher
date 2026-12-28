package com.pixelworld.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.widget.OverScroller;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen 60fps retro pixel launcher canvas rendering both the animated Home World
 * (hero physics, ? blocks, clock marquee, favorite app dock, warp pipe, bonus star, 1-UP easter egg)
 * and the scrollable Bonus Stage App Drawer with seamless iris/pipe transitions.
 */
public final class LauncherView extends View {

    public interface Callbacks {
        void onLaunchApp(AppEntry app);
        void onAppLongPress(AppEntry app);
        void onRequestSearch();
        void onToggleTorch();
        void onCycleWorld();
        void onToggleSfx();
        void onOpenSettings();
        void onStatsChanged(int score, int coins, int oneUps);
        void onPinAppToSlot(AppEntry app, int slot);
    }

    private static final float VW = 180f;

    private final LauncherPrefs prefs;
    private final SoundEngine sound;
    private final Callbacks cb;

    private final Paint paint = new Paint();
    private final Paint iconPaint = new Paint();
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final Path irisPath = new Path();
    private final OverScroller scroller;
    private VelocityTracker velocityTracker;

    // Virtual height dynamically matches phone aspect ratio (no black bars!)
    private float px = 1f;
    private float vh = 380f;
    private float safeTopV = 12f;
    private float safeBotV = 10f;
    private float groundY = 318f;
    private float blockRowY = 182f;
    private float dockY = 242f;
    private float clockY = 58f;

    // World & state
    private int worldIdx = 0;
    private int score = 0;
    private int coins = 0;
    private int oneUps = 0;
    private boolean pixelIcons = true;
    private boolean torchOn = false;
    private int batteryPct = 100;
    private boolean charging = false;

    private boolean inDrawer = false;
    private boolean transitionActive = false;
    private int transitionPhase = 0;
    private float transitionProgress = 0f;
    private boolean transitionTargetDrawer = false;

    private List<AppEntry> allApps = new ArrayList<>();
    private List<AppEntry> filteredApps = new ArrayList<>();
    private final AppEntry[] pinnedApps = new AppEntry[4];
    private String searchQuery = "";

    private boolean pinMode = false;
    private int pinSlot = 0;

    // Hero physics
    private float heroX = 42f;
    private float heroY = 306f;
    private float heroVx = 0f;
    private float heroVy = 0f;
    private Float heroTargetX = null;
    private boolean heroFacingRight = true;
    private boolean heroOnGround = true;
    private float heroRunFrame = 0f;
    private Runnable pendingHeroAction = null;
    private boolean heroEnteringPipe = false;
    private float heroPipeOffsetY = 0f;

    // Interactive ? blocks
    private static final class QBlock {
        final String id;
        final String label;
        float x, y, w = 28f, h = 24f;
        float bump = 0f;
        boolean bumped = false;
        float usedTimer = 0f;

        QBlock(String id, String label, float x, float y) {
            this.id = id;
            this.label = label;
            this.x = x;
            this.y = y;
        }
    }

    private final QBlock[] blocks = new QBlock[] {
            new QBlock("drawer", "APPS", 16f, 182f),
            new QBlock("torch", "TORCH", 56f, 182f),
            new QBlock("world", "WORLD", 96f, 182f),
            new QBlock("sound", "SFX", 136f, 182f)
    };
    private final float[] dockBump = new float[4];

    private boolean hiddenBlockRevealed = false;
    private float hiddenBlockBump = 0f;

    // Parallax & FX
    private final float[] cloudX = { 18f, 112f, 150f };
    private final float[] cloudY = { 46f, 34f, 72f };
    private final float[] cloudS = { 1.0f, 1.2f, 0.9f };
    private final float[] cloudSpd = { 6f, 4.5f, 5.5f };

    private final float[] starX = new float[28];
    private final float[] starY = new float[28];
    private final float[] starPhase = new float[28];

    private static final class Particle {
        boolean isCoin;
        float x, y, vx, vy, g, life;
        int color;
    }

    private static final class Popup {
        String text;
        float x, y, vy, life;
        int color;
    }

    private static final class Mushroom {
        float x, y, vy, life;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final List<Popup> popups = new ArrayList<>();
    private final List<Mushroom> mushrooms = new ArrayList<>();

    private boolean bonusStarActive = false;
    private float bonusStarX = -12f;
    private float bonusStarY = 120f;
    private float bonusStarPhase = 0f;
    private float nextStarTimer = 14f;

    private float animTime = 0f;
    private long lastFrameMs = 0L;
    private boolean paused = false;

    // Drawer touch/scroll
    private float drawerScroll = 0f;
    private float touchDownX = 0f;
    private float touchDownY = 0f;
    private float lastTouchY = 0f;
    private boolean dragging = false;
    private boolean longPressHandled = false;
    private Runnable longPressRunnable = null;
    private int pressedDockIdx = -1;

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.US);
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE MMM d", Locale.US);
    private final Date nowDate = new Date();

    public LauncherView(Context context, LauncherPrefs prefs, SoundEngine sound, Callbacks cb) {
        super(context);
        this.prefs = prefs;
        this.sound = sound;
        this.cb = cb;
        this.scroller = new OverScroller(context);

        paint.setAntiAlias(false);
        paint.setDither(false);
        iconPaint.setAntiAlias(false);
        iconPaint.setFilterBitmap(false);

        this.worldIdx = prefs.getWorldIdx();
        this.score = prefs.getScore();
        this.coins = prefs.getCoins();
        this.oneUps = prefs.getOneUps();
        this.pixelIcons = prefs.isPixelIcons();

        for (int i = 0; i < starX.length; i++) {
            starX[i] = (i * 47f + 13f) % VW;
            starY[i] = 22f + ((i * 29f) % 150f);
            starPhase[i] = i * 1.1f;
        }
        setFocusable(true);
        setClickable(true);
    }

    public void setSafeInsets(int topPx, int bottomPx) {
        if (px > 0f) {
            this.safeTopV = Math.max(2f, topPx / px);
            this.safeBotV = Math.max(2f, bottomPx / px);
            recomputeLayout();
        }
    }

    public void setApps(List<AppEntry> apps, AppEntry[] pinned) {
        this.allApps = apps;
        for (int i = 0; i < 4; i++) {
            this.pinnedApps[i] = pinned[i];
        }
        applyFilter();
        invalidate();
    }

    public void setPinnedSlot(int slot, AppEntry app) {
        if (slot >= 0 && slot < 4) {
            pinnedApps[slot] = app;
            invalidate();
        }
    }

    public void setSearchQuery(String q) {
        this.searchQuery = q != null ? q : "";
        this.drawerScroll = 0f;
        applyFilter();
        invalidate();
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public void setWorldIdx(int idx) {
        this.worldIdx = ((idx % WorldTheme.WORLDS.length) + WorldTheme.WORLDS.length) % WorldTheme.WORLDS.length;
        spawnBurst(VW / 2f, clockY + 40f, WorldTheme.get(worldIdx).accent, 14);
        invalidate();
    }

    public void setPixelIcons(boolean on) {
        this.pixelIcons = on;
        invalidate();
    }

    public void setTorchOn(boolean on) {
        this.torchOn = on;
        invalidate();
    }

    public void setBattery(int pct, boolean isCharging) {
        this.batteryPct = Math.max(0, Math.min(100, pct));
        this.charging = isCharging;
    }

    public void resetStats() {
        score = 0;
        coins = 0;
        oneUps = 0;
        hiddenBlockRevealed = false;
        sound.playBump();
        invalidate();
    }

    public boolean isInDrawer() {
        return inDrawer;
    }

    public void openDrawer() {
        if (!inDrawer) startTransition(true);
    }

    public void closeDrawer() {
        if (inDrawer) startTransition(false);
    }

    public void onPauseView() {
        paused = true;
    }

    public void onResumeView() {
        paused = false;
        lastFrameMs = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    private void applyFilter() {
        filteredApps.clear();
        String q = searchQuery.trim().toUpperCase(Locale.US);
        if (q.isEmpty()) {
            filteredApps.addAll(allApps);
        } else {
            for (AppEntry a : allApps) {
                if (a.label.toUpperCase(Locale.US).contains(q)
                        || a.packageName.toUpperCase(Locale.US).contains(q)) {
                    filteredApps.add(a);
                }
            }
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        px = w / VW;
        vh = h / px;
        recomputeLayout();
    }

    private void recomputeLayout() {
        groundY = vh - safeBotV - 44f;
        float topHudBottom = safeTopV + 24f;
        float usable = groundY - topHudBottom;
        clockY = topHudBottom + usable * 0.08f;
        blockRowY = topHudBottom + usable * 0.40f;
        dockY = groundY - 84f;
        for (QBlock b : blocks) b.y = blockRowY;
        heroY = groundY - 12f;
    }

    private void startTransition(boolean toDrawer) {
        if (transitionActive) return;
        sound.playPipe();
        if (toDrawer && !inDrawer) {
            heroEnteringPipe = true;
            heroPipeOffsetY = 0f;
        }
        transitionActive = true;
        transitionPhase = 0;
        transitionProgress = 0f;
        transitionTargetDrawer = toDrawer;
        invalidate();
    }

    private void spawnCoin(float x, float y) {
        coins++;
        score += 200;
        cb.onStatsChanged(score, coins, oneUps);
        sound.playCoin();

        Particle coin = new Particle();
        coin.isCoin = true;
        coin.x = x;
        coin.y = y - 4f;
        coin.vx = 0f;
        coin.vy = -120f;
        coin.g = 320f;
        coin.life = 0.65f;
        coin.color = Color.parseColor("#FBD000");
        particles.add(coin);

        spawnBurst(x, y, Color.parseColor("#FBD000"), 6);
        addPopup("+200", x, y - 10f, Color.parseColor("#FFF599"));
    }

    private void spawnBurst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            double ang = Math.random() * Math.PI * 2;
            float spd = 18f + (float) (Math.random() * 44f);
            Particle p = new Particle();
            p.x = x;
            p.y = y;
            p.vx = (float) Math.cos(ang) * spd;
            p.vy = (float) Math.sin(ang) * spd - 16f;
            p.g = 95f;
            p.life = 0.35f + (float) (Math.random() * 0.25f);
            p.color = color;
            particles.add(p);
        }
    }

    private void addPopup(String text, float x, float y, int color) {
        Popup pop = new Popup();
        pop.text = text;
        pop.x = x;
        pop.y = y;
        pop.vy = -26f;
        pop.life = 0.9f;
        pop.color = color;
        popups.add(pop);
    }

    private void trigger1Up() {
        hiddenBlockRevealed = true;
        hiddenBlockBump = 1f;
        oneUps++;
        score += 1000;
        cb.onStatsChanged(score, coins, oneUps);
        sound.playOneUp();
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);

        Mushroom m = new Mushroom();
        m.x = 85f;
        m.y = clockY + 58f;
        m.vy = -80f;
        m.life = 1.5f;
        mushrooms.add(m);

        addPopup("1-UP!", 90f, clockY + 52f, Color.parseColor("#78FF6B"));
        spawnBurst(90f, clockY + 60f, Color.parseColor("#78FF6B"), 12);
    }

    private void activateBlock(QBlock b) {
        b.bump = 1f;
        b.bumped = true;
        b.usedTimer = 2.0f;
        spawnCoin(b.x + b.w / 2f, b.y);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);

        if ("drawer".equals(b.id)) {
            postDelayed(() -> startTransition(true), 170);
        } else if ("torch".equals(b.id)) {
            cb.onToggleTorch();
        } else if ("world".equals(b.id)) {
            cb.onCycleWorld();
        } else if ("sound".equals(b.id)) {
            cb.onToggleSfx();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long nowMs = SystemClock.uptimeMillis();
        if (lastFrameMs == 0L) lastFrameMs = nowMs;
        float dt = Math.min(0.05f, (nowMs - lastFrameMs) / 1000f);
        lastFrameMs = nowMs;

        update(dt);

        canvas.save();
        canvas.scale(px, px);
        WorldTheme wld = WorldTheme.get(worldIdx);

        if (!inDrawer) {
            drawHome(canvas, wld);
        } else {
            drawDrawer(canvas, wld);
        }

        // Particles & popups
        for (Particle p : particles) {
            if (p.isCoin) {
                float cw = Math.max(2f, Math.abs((float) Math.cos(animTime * 24f) * 8f));
                paint.setColor(Color.parseColor("#FBD000"));
                canvas.drawRect(p.x - cw / 2f, p.y - 5f, p.x + cw / 2f, p.y + 5f, paint);
                if (cw >= 4f) {
                    paint.setColor(Color.parseColor("#FFF9B0"));
                    canvas.drawRect(p.x - cw / 2f + 1f, p.y - 3f, p.x - cw / 2f + 2f, p.y + 3f, paint);
                }
            } else {
                paint.setColor(p.color);
                canvas.drawRect(p.x, p.y, p.x + 2f, p.y + 2f, paint);
            }
        }
        for (Popup pop : popups) {
            PixelFont.draw(canvas, paint, pop.text, pop.x, pop.y, pop.color, 1, 1, Color.BLACK);
        }

        // Warp pipe iris wipe transition
        if (transitionActive) {
            float maxR = (float) Math.hypot(VW / 2f, vh / 2f) + 8f;
            float r = transitionPhase == 0
                    ? (1f - transitionProgress) * maxR
                    : transitionProgress * maxR;
            irisPath.reset();
            irisPath.addRect(0, 0, VW, vh, Path.Direction.CW);
            if (r > 1f) {
                irisPath.addCircle(VW / 2f, vh / 2f, r, Path.Direction.CCW);
            }
            paint.setColor(Color.BLACK);
            canvas.drawPath(irisPath, paint);
        }

        canvas.restore();

        if (!paused) {
            postInvalidateOnAnimation();
        }
    }

    private void update(float dt) {
        animTime += dt;

        // Drawer smooth fling scrolling
        if (inDrawer && scroller.computeScrollOffset()) {
            drawerScroll = scroller.getCurrY();
        }

        for (int i = 0; i < cloudX.length; i++) {
            cloudX[i] += cloudSpd[i] * dt;
            if (cloudX[i] > VW + 16f) cloudX[i] = -46f;
        }

        for (QBlock b : blocks) {
            if (b.bump > 0f) b.bump = Math.max(0f, b.bump - dt * 4.5f);
            if (b.usedTimer > 0f) {
                b.usedTimer -= dt;
                if (b.usedTimer <= 0f) b.bumped = false;
            }
        }
        if (hiddenBlockBump > 0f) hiddenBlockBump = Math.max(0f, hiddenBlockBump - dt * 4f);
        for (int i = 0; i < 4; i++) {
            if (dockBump[i] > 0f) dockBump[i] = Math.max(0f, dockBump[i] - dt * 5f);
        }

        // Bonus drifting star
        if (!inDrawer) {
            if (!bonusStarActive) {
                nextStarTimer -= dt;
                if (nextStarTimer <= 0f) {
                    bonusStarActive = true;
                    bonusStarX = -14f;
                    bonusStarY = clockY + 62f + (float) (Math.random() * 24f);
                    nextStarTimer = 20f + (float) (Math.random() * 14f);
                }
            } else {
                bonusStarPhase += dt * 5f;
                bonusStarX += 42f * dt;
                bonusStarY += (float) Math.sin(bonusStarPhase) * 24f * dt;
                if (bonusStarX > VW + 18f) bonusStarActive = false;
            }
        }

        // Mushrooms
        for (int i = mushrooms.size() - 1; i >= 0; i--) {
            Mushroom m = mushrooms.get(i);
            m.y += m.vy * dt;
            m.vy += 200f * dt;
            m.life -= dt;
            if (m.life <= 0f) mushrooms.remove(i);
        }

        // Hero physics
        if (heroEnteringPipe) {
            heroPipeOffsetY += 44f * dt;
        } else if (!inDrawer) {
            if (heroTargetX != null) {
                float diff = heroTargetX - heroX;
                if (Math.abs(diff) > 3f) {
                    heroVx = Math.signum(diff) * 112f;
                    heroFacingRight = diff > 0f;
                } else {
                    heroX = heroTargetX;
                    heroVx = 0f;
                    heroTargetX = null;
                    if (pendingHeroAction != null) {
                        Runnable act = pendingHeroAction;
                        pendingHeroAction = null;
                        heroVy = -175f;
                        heroOnGround = false;
                        sound.playJump();
                        act.run();
                    }
                }
            } else {
                heroVx = 0f;
            }
            heroX = Math.max(8f, Math.min(VW - 8f, heroX + heroVx * dt));
            if (!heroOnGround) {
                heroY += heroVy * dt;
                heroVy += 520f * dt;
                if (heroY >= groundY - 12f) {
                    heroY = groundY - 12f;
                    heroVy = 0f;
                    heroOnGround = true;
                }
            }
            if (Math.abs(heroVx) > 4f && heroOnGround) heroRunFrame += dt * 11f;
        }

        // Particles & popups
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.life -= dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += p.g * dt;
            if (p.life <= 0f) particles.remove(i);
        }
        for (int i = popups.size() - 1; i >= 0; i--) {
            Popup pop = popups.get(i);
            pop.life -= dt;
            pop.y += pop.vy * dt;
            if (pop.life <= 0f) popups.remove(i);
        }

        // Pipe iris transition
        if (transitionActive) {
            transitionProgress += dt * 3.4f;
            if (transitionPhase == 0 && transitionProgress >= 1f) {
                transitionPhase = 1;
                transitionProgress = 0f;
                inDrawer = transitionTargetDrawer;
                heroEnteringPipe = false;
                heroPipeOffsetY = 0f;
            } else if (transitionPhase == 1 && transitionProgress >= 1f) {
                transitionActive = false;
            }
        }
    }

    private void drawHome(Canvas c, WorldTheme wld) {
        // Stepped sky gradient
        paint.setColor(wld.skyTop);
        c.drawRect(0, 0, VW, vh, paint);
        paint.setColor(wld.skyBot);
        c.drawRect(0, vh * 0.34f, VW, vh, paint);

        if (wld.isNight) {
            for (int i = 0; i < starX.length; i++) {
                float b = (float) Math.sin(animTime * 2.5f + starPhase[i]);
                if (b > -0.2f) {
                    paint.setColor(b > 0.65f ? Color.WHITE : Color.parseColor("#9AA0E8"));
                    float sz = b > 0.8f ? 2f : 1f;
                    c.drawRect(starX[i], safeTopV + starY[i], starX[i] + sz, safeTopV + starY[i] + sz, paint);
                }
            }
            // Crescent moon
            paint.setColor(Color.parseColor("#FFF5B8"));
            c.drawRect(142, safeTopV + 28, 156, safeTopV + 42, paint);
            c.drawRect(140, safeTopV + 30, 158, safeTopV + 40, paint);
            paint.setColor(wld.skyTop);
            c.drawRect(147, safeTopV + 28, 158, safeTopV + 40, paint);
        } else if (wld.isUnderground) {
            for (float x = 0; x < VW; x += 18f) drawBrick(c, x, safeTopV + 22f, 18f, 10f, wld);
            paint.setColor(Color.argb(120, 107, 240, 255));
            for (int i = 0; i < 12; i++) {
                float dy = (float) Math.sin(animTime * 1.4f + starPhase[i]) * 4f;
                c.drawRect(starX[i], safeTopV + starY[i] + dy, starX[i] + 1f, safeTopV + starY[i] + dy + 1f, paint);
            }
        } else if (wld.isCastle) {
            float[] txs = { 20f, 154f };
            int f = ((int) (animTime * 10f)) % 2;
            for (float tx : txs) {
                paint.setColor(Color.parseColor("#3A2D2D"));
                c.drawRect(tx, blockRowY - 34f, tx + 5f, blockRowY - 16f, paint);
                paint.setColor(Color.parseColor("#FF5500"));
                c.drawRect(tx - 1f, blockRowY - 44f - f, tx + 6f, blockRowY - 34f, paint);
                paint.setColor(Color.parseColor("#FFD93B"));
                c.drawRect(tx + 1f, blockRowY - 41f - f, tx + 4f, blockRowY - 35f, paint);
            }
        }

        // Clouds
        for (int i = 0; i < cloudX.length; i++) {
            drawCloud(c, cloudX[i], safeTopV + cloudY[i], cloudS[i], wld);
        }

        // Hills & Bushes
        drawHill(c, 34f, 56f, 30f, wld);
        drawHill(c, 138f, 72f, 38f, wld);
        paint.setColor(wld.bush);
        c.drawRect(10, groundY - 8, 32, groundY, paint);
        c.drawRect(14, groundY - 12, 28, groundY - 8, paint);
        c.drawRect(140, groundY - 8, 168, groundY, paint);
        c.drawRect(146, groundY - 12, 162, groundY - 8, paint);

        // Top HUD (below status bar inset!)
        paint.setColor(Color.argb(82, 0, 0, 0));
        c.drawRect(0, 0, VW, safeTopV + 22f, paint);
        float hy = safeTopV + 3f;
        PixelFont.draw(c, paint, String.format(Locale.US, "%06d", score), 6f, hy, wld.hudText, 1, 0, Color.BLACK);
        float coinW = Math.max(2f, Math.abs((float) Math.cos(animTime * 5f) * 6f));
        paint.setColor(Color.parseColor("#FBD000"));
        c.drawRect(58f - coinW / 2f, hy, 58f + coinW / 2f, hy + 7f, paint);
        PixelFont.draw(c, paint, String.format(Locale.US, "X%02d", coins), 64f, hy, wld.hudSub, 1, 0, Color.BLACK);
        PixelFont.draw(c, paint, wld.code, 108f, hy, wld.hudSub, 1, 1, Color.BLACK);

        int filledHearts = Math.max(1, (int) Math.ceil(batteryPct / 20f));
        for (int i = 0; i < 5; i++) {
            PixelSprites.drawHeart(c, paint, 132f + i * 9f, hy, 1f, i < filledHearts);
        }
        PixelFont.draw(c, paint, "PWR", 6f, hy + 9f, wld.hudSub, 1, 0, 0);
        PixelFont.draw(c, paint, "WORLD", 108f, hy + 9f, wld.hudText, 1, 1, 0);
        PixelFont.draw(c, paint, (charging ? "+" : "") + batteryPct + "%", 174f, hy + 9f, wld.hudText, 1, 2, 0);

        // Clock Marquee Board
        nowDate.setTime(System.currentTimeMillis());
        String rawTime = timeFmt.format(nowDate);
        String dispTime = ((int) (animTime * 2f) % 2 == 0) ? rawTime : rawTime.replace(':', ' ');
        String dispDate = dateFmt.format(nowDate).toUpperCase(Locale.US);

        float bx = 26f, bw = 128f, bh = 54f;
        paint.setColor(Color.argb(95, 0, 0, 0));
        c.drawRect(bx + 3f, clockY + 3f, bx + bw + 3f, clockY + bh + 3f, paint);
        paint.setColor(Color.parseColor("#111111"));
        c.drawRect(bx, clockY, bx + bw, clockY + bh, paint);
        paint.setColor(wld.brick);
        c.drawRect(bx + 2f, clockY + 2f, bx + bw - 2f, clockY + bh - 2f, paint);
        paint.setColor(wld.brickLight);
        c.drawRect(bx + 2f, clockY + 2f, bx + bw - 2f, clockY + 4f, paint);
        paint.setColor(Color.argb(120, 0, 0, 0));
        c.drawRect(bx + 5f, clockY + 5f, bx + bw - 5f, clockY + bh - 5f, paint);
        paint.setColor(wld.accent);
        c.drawRect(bx + 4f, clockY + 4f, bx + 6f, clockY + 6f, paint);
        c.drawRect(bx + bw - 6f, clockY + 4f, bx + bw - 4f, clockY + 6f, paint);
        c.drawRect(bx + 4f, clockY + bh - 6f, bx + 6f, clockY + bh - 4f, paint);
        c.drawRect(bx + bw - 6f, clockY + bh - 6f, bx + bw - 4f, clockY + bh - 4f, paint);
        PixelFont.draw(c, paint, dispTime, VW / 2f, clockY + 13f, Color.WHITE, 3, 1, Color.parseColor("#1B1400"));
        PixelFont.draw(c, paint, dispDate, VW / 2f, clockY + 39f, wld.hudSub, 1, 1, Color.BLACK);

        // Hidden 1-UP block
        if (hiddenBlockRevealed) {
            float hby = (clockY + 60f) - (float) Math.sin(hiddenBlockBump * Math.PI) * 6f;
            paint.setColor(Color.BLACK);
            c.drawRect(80, hby, 100, hby + 16, paint);
            paint.setColor(Color.parseColor("#2EA836"));
            c.drawRect(81, hby + 1, 99, hby + 15, paint);
            PixelFont.draw(c, paint, "1U", 90f, hby + 5f, Color.WHITE, 1, 1, Color.parseColor("#0B4D12"));
        }

        // Drifting Bonus Star
        if (bonusStarActive) {
            PixelSprites.drawStar(c, paint, bonusStarX, bonusStarY, 2f, ((int) (animTime * 14f) % 2) == 0);
        }

        // ? Question Blocks
        for (QBlock b : blocks) {
            drawQBlock(c, b, wld);
        }

        // Favorite Apps Dock on Brick Pedestals
        float startX = 10f;
        float slotW = 40f;
        for (int i = 0; i < 4; i++) {
            AppEntry app = pinnedApps[i];
            float sx = startX + i * slotW;
            float bump = (float) Math.sin(dockBump[i] * Math.PI) * 6f;
            drawAppSlot(c, app, sx + 5f, dockY - bump, 30f, pressedDockIdx == i, wld);
            drawBrick(c, sx + 2f, dockY + 32f, 36f, 9f, wld);
            String lbl = app != null ? app.shortLabel : "EMPTY";
            if (lbl.length() > 6) lbl = lbl.substring(0, 6);
            PixelFont.draw(c, paint, lbl, sx + 20f, dockY + 43f, wld.hudText, 1, 1, Color.BLACK);
        }

        // Hero Sprite
        String[] spr = PixelSprites.HERO_IDLE;
        if (!heroOnGround) spr = PixelSprites.HERO_JUMP;
        else if (Math.abs(heroVx) > 4f || heroTargetX != null) {
            spr = (((int) heroRunFrame) % 2 == 0) ? PixelSprites.HERO_RUN1 : PixelSprites.HERO_RUN2;
        }
        if (heroEnteringPipe) {
            c.save();
            c.clipRect(0, 0, VW, groundY - 12f);
            PixelSprites.drawHero(c, paint, spr, heroX - 6f, heroY + heroPipeOffsetY, 1f, !heroFacingRight, wld.heroTint);
            c.restore();
        } else {
            PixelSprites.drawHero(c, paint, spr, heroX - 6f, heroY - 2f, 1f, !heroFacingRight, wld.heroTint);
        }

        // Floating 1-UP mushrooms
        for (Mushroom m : mushrooms) {
            PixelSprites.drawMushroom(c, paint, m.x, m.y, 1f);
        }

        // Warp Pipe (App Drawer)
        drawPipe(c, 74f, groundY - 22f, 32f, 22f, wld, "APPS");
        PixelFont.draw(c, paint, "SWIPE ^", 32f, groundY - 9f, wld.hudText, 1, 1, Color.BLACK);
        PixelFont.draw(c, paint, "CONFIG", 148f, groundY - 9f, wld.hudSub, 1, 1, Color.BLACK);

        // Ground tiles / Castle lava
        if (wld.isCastle) {
            for (float x = 0; x < VW; x += 18f) drawBrick(c, x, groundY, 18f, 18f, wld);
            paint.setColor(Color.parseColor("#C92B0C"));
            c.drawRect(0, groundY + 18f, VW, vh, paint);
            for (float x = 0; x < VW; x += 6f) {
                float wave = (float) Math.sin(animTime * 5f + x * 0.2f) * 2f;
                paint.setColor(Color.parseColor("#FF851B"));
                c.drawRect(x, groundY + 18f + wave, x + 6f, groundY + 22f + wave, paint);
                paint.setColor(Color.parseColor("#FFD93B"));
                c.drawRect(x + 1f, groundY + 19f + wave, x + 4f, groundY + 21f + wave, paint);
            }
        } else {
            paint.setColor(wld.groundTop);
            c.drawRect(0, groundY, VW, groundY + 6f, paint);
            paint.setColor(wld.groundLine);
            c.drawRect(0, groundY + 6f, VW, groundY + 7f, paint);
            int rowIdx = 0;
            for (float ry = groundY + 7f; ry < vh; ry += 14f, rowIdx++) {
                float ox = (rowIdx % 2 == 0) ? 0f : -9f;
                for (float rx = ox; rx < VW; rx += 18f) {
                    drawBrick(c, rx, ry, 18f, 14f, wld);
                }
            }
        }

        if (torchOn) {
            paint.setColor(Color.argb(65, 255, 250, 200));
            c.drawRect(0, 0, VW, vh, paint);
            PixelFont.draw(c, paint, "TORCH ON", VW / 2f, safeTopV + 26f, Color.parseColor("#FFF9B0"), 1, 1, Color.BLACK);
        }
    }

    private void drawDrawer(Canvas c, WorldTheme wld) {
        paint.setColor(wld.drawerBg);
        c.drawRect(0, 0, VW, vh, paint);
        int rowIdx = 0;
        for (float ry = 0; ry < vh; ry += 16f, rowIdx++) {
            float ox = (rowIdx % 2 == 0) ? 0f : -12f;
            for (float rx = ox; rx < VW; rx += 24f) {
                paint.setColor(wld.drawerBrick);
                c.drawRect(rx + 1f, ry + 1f, rx + 23f, ry + 15f, paint);
                paint.setColor(wld.drawerBrickLine);
                c.drawRect(rx, ry, rx + 24f, ry + 1f, paint);
            }
        }

        float hdrTop = safeTopV;
        float hdrBottom = hdrTop + 62f;
        paint.setColor(Color.argb(180, 0, 0, 0));
        c.drawRect(0, 0, VW, hdrBottom, paint);
        PixelFont.draw(c, paint, "BONUS STAGE " + wld.code, 10f, hdrTop + 7f, wld.accent, 1, 0, Color.BLACK);

        // Home exit button
        paint.setColor(wld.pipe);
        c.drawRect(136f, hdrTop + 4f, 172f, hdrTop + 20f, paint);
        paint.setColor(wld.pipeLight);
        c.drawRect(136f, hdrTop + 4f, 172f, hdrTop + 6f, paint);
        PixelFont.draw(c, paint, "HOME", 154f, hdrTop + 9f, Color.WHITE, 1, 1, Color.BLACK);

        PixelFont.draw(c, paint, pinMode ? "PIN:ON" : "PIN:OFF", 10f, hdrTop + 22f,
                pinMode ? Color.parseColor("#78FF6B") : wld.hudText, 1, 0, Color.BLACK);
        PixelFont.draw(c, paint, pinMode ? ("TAP SLOT " + (pinSlot + 1)) : "HOLD=OPTIONS", 172f, hdrTop + 22f, wld.hudSub, 1, 2, Color.BLACK);

        // Search box
        float sbY = hdrTop + 36f;
        paint.setColor(Color.BLACK);
        c.drawRect(10f, sbY, 170f, sbY + 21f, paint);
        paint.setColor(Color.parseColor("#161B26"));
        c.drawRect(12f, sbY + 2f, 168f, sbY + 19f, paint);
        paint.setColor(wld.accent);
        c.drawRect(10f, sbY, 170f, sbY + 1f, paint);
        String q = searchQuery.toUpperCase(Locale.US);
        String cur = (((int) (animTime * 2f)) % 2 == 0) ? "_" : "";
        PixelFont.draw(c, paint, q.isEmpty() ? "SEARCH APPS..." : (q.length() > 21 ? q.substring(0, 21) : q) + cur,
                16f, sbY + 7f, q.isEmpty() ? Color.parseColor("#7E8AA6") : Color.WHITE, 1, 0, 0);
        if (!q.isEmpty()) {
            PixelFont.draw(c, paint, "X", 162f, sbY + 7f, Color.parseColor("#FF7878"), 1, 1, 0);
        }

        // App grid (4 columns)
        float footTop = vh - safeBotV - 34f;
        c.save();
        c.clipRect(0, hdrBottom, VW, footTop);

        if (filteredApps.isEmpty()) {
            PixelFont.draw(c, paint, "NO APPS FOUND", VW / 2f, hdrBottom + 60f, Color.parseColor("#FFB0B0"), 1, 1, Color.BLACK);
        } else {
            float startY = hdrBottom + 10f - drawerScroll;
            for (int i = 0; i < filteredApps.size(); i++) {
                int col = i % 4;
                int row = i / 4;
                float ax = 6f + col * 42f;
                float ay = startY + row * 52f;
                if (ay + 50f < hdrBottom || ay > footTop) continue;
                AppEntry app = filteredApps.get(i);
                drawAppSlot(c, app, ax + 6f, ay, 30f, false, wld);
                boolean isPinned = false;
                for (AppEntry p : pinnedApps) {
                    if (p != null && p.key.equals(app.key)) { isPinned = true; break; }
                }
                if (isPinned) {
                    paint.setColor(Color.parseColor("#FBD000"));
                    c.drawRect(ax + 30f, ay - 2f, ax + 36f, ay + 4f, paint);
                    paint.setColor(Color.parseColor("#2B1600"));
                    c.drawRect(ax + 32f, ay, ax + 34f, ay + 2f, paint);
                }
                String lbl = app.shortLabel;
                if (lbl.length() > 6) lbl = lbl.substring(0, 6);
                PixelFont.draw(c, paint, lbl, ax + 21f, ay + 34f, Color.WHITE, 1, 1, Color.BLACK);
            }
        }
        c.restore();

        // Bottom dock pin selector
        paint.setColor(Color.argb(215, 0, 0, 0));
        c.drawRect(0, footTop, VW, vh, paint);
        paint.setColor(wld.accent);
        c.drawRect(0, footTop, VW, footTop + 1f, paint);
        PixelFont.draw(c, paint, "DOCK SLOTS:", 8f, footTop + 12f, wld.hudSub, 1, 0, 0);
        for (int i = 0; i < 4; i++) {
            float sx = 80f + i * 24f;
            boolean active = pinMode && pinSlot == i;
            paint.setColor(active ? wld.accent : Color.parseColor("#262D3D"));
            c.drawRect(sx, footTop + 7f, sx + 20f, footTop + 25f, paint);
            PixelFont.draw(c, paint, String.valueOf(i + 1), sx + 10f, footTop + 13f, active ? Color.BLACK : Color.WHITE, 1, 1, 0);
        }
    }

    private void drawAppSlot(Canvas c, AppEntry app, float x, float y, float size, boolean pressed, WorldTheme wld) {
        float oy = pressed ? y + 2f : y;
        paint.setColor(Color.argb(120, 0, 0, 0));
        c.drawRect(x + 2f, oy + 2f, x + size + 2f, oy + size + 2f, paint);
        paint.setColor(Color.parseColor("#111111"));
        c.drawRect(x, oy, x + size, oy + size, paint);
        paint.setColor(Color.parseColor("#283044"));
        c.drawRect(x + 1f, oy + 1f, x + size - 1f, oy + size - 1f, paint);
        paint.setColor(wld.accent);
        c.drawRect(x + 1f, oy + 1f, x + size - 1f, oy + 2f, paint);

        if (app != null) {
            android.graphics.Bitmap bmp = pixelIcons ? app.iconPixel : app.iconFull;
            iconPaint.setFilterBitmap(!pixelIcons);
            srcRect.set(0, 0, bmp.getWidth(), bmp.getHeight());
            dstRect.set(x + 3f, oy + 3f, x + size - 3f, oy + size - 3f);
            c.drawBitmap(bmp, srcRect, dstRect, iconPaint);
        } else {
            PixelFont.draw(c, paint, "+", x + size / 2f, oy + size / 2f - 6f, wld.hudSub, 2, 1, Color.BLACK);
        }
    }

    private void drawBrick(Canvas c, float x, float y, float w, float h, WorldTheme wld) {
        paint.setColor(wld.brickDark);
        c.drawRect(x, y, x + w, y + h, paint);
        paint.setColor(wld.brick);
        c.drawRect(x + 1f, y + 1f, x + w - 1f, y + h - 1f, paint);
        paint.setColor(wld.brickLight);
        c.drawRect(x + 1f, y + 1f, x + w - 1f, y + 2f, paint);
        c.drawRect(x + 1f, y + 1f, x + 2f, y + h - 1f, paint);
        paint.setColor(wld.brickDark);
        float mid = y + h / 2f;
        c.drawRect(x, mid, x + w, mid + 1f, paint);
        c.drawRect(x + w / 2f, y, x + w / 2f + 1f, mid, paint);
        c.drawRect(x + w / 4f, mid, x + w / 4f + 1f, y + h, paint);
    }

    private void drawQBlock(Canvas c, QBlock b, WorldTheme wld) {
        float by = b.y - (float) Math.sin(b.bump * Math.PI) * 7f;
        int pulse = ((int) (animTime * 5f)) % 4;
        int body = b.bumped ? Color.parseColor("#8D6346")
                : (pulse == 0 ? wld.qLight : (pulse == 2 ? wld.qBase : wld.qBright));
        paint.setColor(Color.parseColor("#111111"));
        c.drawRect(b.x, by, b.x + b.w, by + b.h, paint);
        paint.setColor(body);
        c.drawRect(b.x + 1f, by + 1f, b.x + b.w - 1f, by + b.h - 1f, paint);
        paint.setColor(b.bumped ? Color.parseColor("#B08463") : wld.qLight);
        c.drawRect(b.x + 1f, by + 1f, b.x + b.w - 1f, by + 2f, paint);
        c.drawRect(b.x + 1f, by + 1f, b.x + 2f, by + b.h - 1f, paint);
        paint.setColor(b.bumped ? Color.parseColor("#4D311E") : wld.qDark);
        c.drawRect(b.x + 1f, by + b.h - 2f, b.x + b.w - 1f, by + b.h - 1f, paint);
        c.drawRect(b.x + b.w - 2f, by + 1f, b.x + b.w - 1f, by + b.h - 1f, paint);
        paint.setColor(Color.parseColor("#2B1600"));
        c.drawRect(b.x + 3f, by + 3f, b.x + 4f, by + 4f, paint);
        c.drawRect(b.x + b.w - 4f, by + 3f, b.x + b.w - 3f, by + 4f, paint);
        c.drawRect(b.x + 3f, by + b.h - 4f, b.x + 4f, by + b.h - 3f, paint);
        c.drawRect(b.x + b.w - 4f, by + b.h - 4f, b.x + b.w - 3f, by + b.h - 3f, paint);
        PixelFont.draw(c, paint, b.bumped ? "-" : "?", b.x + b.w / 2f, by + 5f,
                Color.parseColor("#2B1600"), 2, 1, b.bumped ? 0 : wld.qLight);
        PixelFont.draw(c, paint, b.label, b.x + b.w / 2f, b.y + b.h + 4f, wld.hudText, 1, 1, Color.BLACK);
    }

    private void drawCloud(Canvas c, float x, float y, float s, WorldTheme wld) {
        float w = 30f * s, h = 12f * s;
        paint.setColor(wld.cloudShadow);
        c.drawRect(x, y + 3f, x + w, y + 3f + h, paint);
        c.drawRect(x + 4f, y, x + w - 4f, y + h + 2f, paint);
        paint.setColor(wld.cloud);
        c.drawRect(x + 1f, y + 2f, x + w - 1f, y + h, paint);
        c.drawRect(x + 5f, y - 1f, x + w - 5f, y + h - 1f, paint);
        c.drawRect(x + w * 0.25f, y - 4f, x + w * 0.7f, y + 2f, paint);
    }

    private void drawHill(Canvas c, float hx, float hw, float hh, WorldTheme wld) {
        for (float row = 0; row < hh; row += 2f) {
            float rw = hw * (float) Math.sin((row / hh) * Math.PI * 0.5);
            paint.setColor(row == 0 ? wld.hillDark : wld.hill);
            c.drawRect(hx - rw / 2f, groundY - hh + row, hx + rw / 2f, groundY - hh + row + 2f, paint);
        }
        paint.setColor(wld.hillDark);
        c.drawRect(hx - 4f, groundY - hh + 8f, hx - 2f, groundY - hh + 13f, paint);
        c.drawRect(hx + 3f, groundY - hh + 10f, hx + 5f, groundY - hh + 15f, paint);
    }

    private void drawPipe(Canvas c, float px0, float py0, float w, float h, WorldTheme wld, String label) {
        paint.setColor(Color.BLACK);
        c.drawRect(px0 + 2f, py0 + 9f, px0 + w - 2f, py0 + h, paint);
        paint.setColor(wld.pipe);
        c.drawRect(px0 + 3f, py0 + 9f, px0 + w - 3f, py0 + h, paint);
        paint.setColor(wld.pipeLight);
        c.drawRect(px0 + 5f, py0 + 9f, px0 + 9f, py0 + h, paint);
        paint.setColor(wld.pipeDark);
        c.drawRect(px0 + w - 9f, py0 + 9f, px0 + w - 3f, py0 + h, paint);

        paint.setColor(Color.BLACK);
        c.drawRect(px0, py0, px0 + w, py0 + 10f, paint);
        paint.setColor(wld.pipe);
        c.drawRect(px0 + 1f, py0 + 1f, px0 + w - 1f, py0 + 9f, paint);
        paint.setColor(wld.pipeLight);
        c.drawRect(px0 + 3f, py0 + 1f, px0 + 8f, py0 + 9f, paint);
        paint.setColor(wld.pipeDark);
        c.drawRect(px0 + w - 7f, py0 + 1f, px0 + w - 1f, py0 + 9f, paint);
        if (label != null) {
            PixelFont.draw(c, paint, label, px0 + w / 2f, py0 + 13f, Color.WHITE, 1, 1, Color.BLACK);
        }
    }

    private float getMaxDrawerScroll() {
        int rows = (int) Math.ceil(filteredApps.size() / 4.0);
        float hdrBottom = safeTopV + 62f;
        float footTop = vh - safeBotV - 34f;
        float visibleH = footTop - hdrBottom;
        return Math.max(0f, rows * 52f + 18f - visibleH);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(event);

        float vx = event.getX() / px;
        float vy = event.getY() / px;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                scroller.forceFinished(true);
                touchDownX = vx;
                touchDownY = vy;
                lastTouchY = vy;
                dragging = false;
                longPressHandled = false;
                pressedDockIdx = -1;

                if (inDrawer) {
                    AppEntry hit = findDrawerAppAt(vx, vy);
                    if (hit != null) {
                        longPressRunnable = () -> {
                            longPressHandled = true;
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                            cb.onAppLongPress(hit);
                        };
                        postDelayed(longPressRunnable, 480);
                    }
                } else {
                    for (int i = 0; i < 4; i++) {
                        float sx = 10f + i * 40f;
                        if (vx >= sx && vx <= sx + 38f && vy >= dockY - 4f && vy <= dockY + 50f) {
                            pressedDockIdx = i;
                            break;
                        }
                    }
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                float dy = vy - lastTouchY;
                lastTouchY = vy;
                if (Math.hypot(vx - touchDownX, vy - touchDownY) > 6f) {
                    dragging = true;
                    pressedDockIdx = -1;
                    if (longPressRunnable != null) {
                        removeCallbacks(longPressRunnable);
                        longPressRunnable = null;
                    }
                }
                if (inDrawer && dragging) {
                    drawerScroll = Math.max(0f, Math.min(getMaxDrawerScroll(), drawerScroll - dy));
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (longPressRunnable != null) {
                    removeCallbacks(longPressRunnable);
                    longPressRunnable = null;
                }
                pressedDockIdx = -1;
                if (longPressHandled) return true;

                float totalDy = touchDownY - vy;
                if (inDrawer && dragging) {
                    velocityTracker.computeCurrentVelocity(1000);
                    float vY = -velocityTracker.getYVelocity() / px;
                    if (totalDy < -44f && drawerScroll <= 1f) {
                        startTransition(false);
                    } else {
                        scroller.fling(0, Math.round(drawerScroll), 0, Math.round(vY),
                                0, 0, 0, Math.round(getMaxDrawerScroll()));
                        invalidate();
                    }
                    return true;
                }
                if (!inDrawer && totalDy > 30f) {
                    startTransition(true);
                    return true;
                }
                if (!dragging) {
                    handleTap(vx, vy);
                }
                return true;
        }
        return super.onTouchEvent(event);
    }

    private AppEntry findDrawerAppAt(float x, float y) {
        float hdrBottom = safeTopV + 62f;
        float footTop = vh - safeBotV - 34f;
        if (y < hdrBottom || y > footTop) return null;
        int col = (int) Math.floor((x - 6f) / 42f);
        int row = (int) Math.floor((y - (hdrBottom + 10f - drawerScroll)) / 52f);
        int idx = row * 4 + col;
        if (col >= 0 && col < 4 && idx >= 0 && idx < filteredApps.size()) {
            return filteredApps.get(idx);
        }
        return null;
    }

    private void handleTap(float x, float y) {
        if (inDrawer) {
            float hdrTop = safeTopV;
            float footTop = vh - safeBotV - 34f;
            if (x >= 132f && y >= hdrTop && y <= hdrTop + 26f) {
                startTransition(false);
                return;
            }
            if (x <= 72f && y >= hdrTop + 18f && y <= hdrTop + 34f) {
                pinMode = !pinMode;
                sound.playClick();
                invalidate();
                return;
            }
            if (y >= hdrTop + 34f && y <= hdrTop + 60f) {
                if (x >= 152f && !searchQuery.isEmpty()) {
                    setSearchQuery("");
                    sound.playClick();
                } else {
                    cb.onRequestSearch();
                }
                return;
            }
            if (y >= footTop) {
                for (int i = 0; i < 4; i++) {
                    float sx = 80f + i * 24f;
                    if (x >= sx && x <= sx + 22f) {
                        pinSlot = i;
                        pinMode = true;
                        sound.playClick();
                        invalidate();
                        return;
                    }
                }
                return;
            }
            AppEntry app = findDrawerAppAt(x, y);
            if (app != null) {
                if (pinMode) {
                    cb.onPinAppToSlot(app, pinSlot);
                    pinMode = false;
                    sound.playCoin();
                    spawnBurst(x, y, Color.parseColor("#FBD000"), 10);
                } else {
                    sound.playLaunch();
                    cb.onLaunchApp(app);
                }
            }
            return;
        }

        // Home screen taps
        if (y <= safeTopV + 22f && x >= 88f && x <= 128f) {
            cb.onCycleWorld();
            return;
        }
        if (bonusStarActive && Math.hypot(x - (bonusStarX + 8f), y - (bonusStarY + 8f)) < 22f) {
            bonusStarActive = false;
            score += 500;
            cb.onStatsChanged(score, coins, oneUps);
            sound.playStar();
            addPopup("+500!", bonusStarX + 8f, bonusStarY, Color.parseColor("#FFF7A8"));
            spawnBurst(bonusStarX + 8f, bonusStarY + 8f, Color.parseColor("#FBD000"), 16);
            return;
        }
        // Secret 1-UP block below clock
        if (x >= 72f && x <= 108f && y >= clockY + 54f && y <= clockY + 78f) {
            trigger1Up();
            return;
        }
        // Bottom-right CONFIG shortcut badge
        if (x >= 124f && x <= 176f && y >= groundY && y <= groundY + 28f) {
            sound.playClick();
            cb.onOpenSettings();
            return;
        }
        // Clouds puff
        for (int i = 0; i < cloudX.length; i++) {
            float cy = safeTopV + cloudY[i];
            if (x >= cloudX[i] && x <= cloudX[i] + 34f * cloudS[i] && y >= cy - 6f && y <= cy + 18f) {
                sound.playClick();
                spawnBurst(x, y, Color.WHITE, 8);
                score += 50;
                cb.onStatsChanged(score, coins, oneUps);
                addPopup("+50", x, y - 4f, Color.WHITE);
                return;
            }
        }
        // ? blocks
        for (QBlock b : blocks) {
            if (x >= b.x - 2f && x <= b.x + b.w + 2f && y >= b.y - 2f && y <= b.y + b.h + 12f) {
                if (Math.abs(heroX - (b.x + b.w / 2f)) < 24f) {
                    heroTargetX = null;
                    pendingHeroAction = null;
                    heroVy = -175f;
                    heroOnGround = false;
                    sound.playJump();
                    activateBlock(b);
                } else {
                    heroTargetX = b.x + b.w / 2f;
                    pendingHeroAction = () -> activateBlock(b);
                }
                return;
            }
        }
        // Favorite dock slots
        for (int i = 0; i < 4; i++) {
            float sx = 10f + i * 40f;
            if (x >= sx && x <= sx + 38f && y >= dockY - 4f && y <= dockY + 50f) {
                final int slot = i;
                final AppEntry app = pinnedApps[i];
                dockBump[i] = 1f;
                if (app != null) {
                    heroTargetX = sx + 20f;
                    pendingHeroAction = () -> {
                        spawnBurst(sx + 20f, dockY + 14f, WorldTheme.get(worldIdx).accent, 10);
                        sound.playLaunch();
                        postDelayed(() -> cb.onLaunchApp(app), 130);
                    };
                } else {
                    pinSlot = slot;
                    pinMode = true;
                    startTransition(true);
                }
                return;
            }
        }
        // Green warp pipe -> App Drawer
        if (x >= 68f && x <= 112f && y >= groundY - 26f && y <= groundY + 10f) {
            if (Math.abs(heroX - 90f) < 22f) {
                startTransition(true);
            } else {
                heroTargetX = 90f;
                pendingHeroAction = () -> startTransition(true);
            }
            return;
        }
        // Run & hop anywhere tapped
        heroTargetX = Math.max(10f, Math.min(VW - 10f, x));
        pendingHeroAction = () -> {};
    }
}
