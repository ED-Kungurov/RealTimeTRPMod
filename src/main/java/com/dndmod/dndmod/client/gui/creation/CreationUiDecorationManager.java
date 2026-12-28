package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterSubrace;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Управляет состоянием классовых тем, плавных переходов, увеличенных расовых декораций
 * (включая 1–2 обязательные уникальные фирменные фичи на каждой вкладке в единственном экземпляре),
 * 3–4-кадровых клик-анимаций без пропадания объекта и лёгких UI-частиц.
 */
public final class CreationUiDecorationManager {

    private static final float CLASS_TRANSITION_DURATION = 0.60f;
    private static final float DECOR_REVEAL_DURATION = 0.45f;
    private static final int MAX_PARTICLES = 112;

    public static final class DecorAssignment {
        public final RaceUiDecorType.DecorSprite sprite;
        public final float staggerOffset;

        public DecorAssignment(RaceUiDecorType.DecorSprite sprite, float staggerOffset) {
            this.sprite = sprite;
            this.staggerOffset = staggerOffset;
        }
    }

    private static final class ClickAnimState {
        final long startMs;
        final int durationMs;

        ClickAnimState(long startMs, int durationMs) {
            this.startMs = startMs;
            this.durationMs = durationMs;
        }
    }

    private static final class VisiblePanelRect {
        final String stableKey;
        final int x, y, w, h;

        VisiblePanelRect(String stableKey, int x, int y, int w, int h) {
            this.stableKey = stableKey;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private static final class UiParticle {
        float x, y;
        float vx, vy;
        float baseX;
        float age, maxAge;
        float swayAmp, swayFreq, swayPhase;
        int color;
        int size;
        RaceUiDecorType.ParticleProfile profile;
    }

    private final long sessionSeed;
    private final Random particleRng = new Random();
    private final Map<String, ClickAnimState> clickAnims = new HashMap<>();
    private final List<UiParticle> particles = new ArrayList<>();
    private final List<VisiblePanelRect> visiblePanels = new ArrayList<>();

    private long lastNanoTime = 0L;
    private boolean classThemeUnlocked = false;
    private ClassUiTheme previousTheme = ClassUiTheme.NEUTRAL;
    private ClassUiTheme currentTheme = ClassUiTheme.NEUTRAL;
    private float classTransitionProgress = 1.0f;

    private CharacterSubrace currentDecorSubrace = null;
    private float decorRevealProgress = 1.0f;

    private int currentStep = -1;
    private List<String> currentStepCandidates = Collections.emptyList();

    public CreationUiDecorationManager() {
        this.sessionSeed = new Random().nextLong();
    }

    /**
     * Регистрирует список основных кнопок текущего шага, на которых гарантированно
     * (строго в единственном экземпляре на каждую) появятся 1–2 уникальные фирменные фичи расы.
     *
     * Боковые вкладки ("tab_*") и кнопка "Далее" исключаются при наличии других кнопок,
     * чтобы фирменный декор сайдбара не перепрыгивал между вкладками при переходах.
     */
    public void setStepSignatureCandidates(int step, List<String> candidateKeys) {
        this.currentStep = step;
        this.currentStepCandidates = (candidateKeys == null || candidateKeys.isEmpty())
                ? Collections.emptyList()
                : new ArrayList<>(candidateKeys);
    }

    public void beginFrame(CharacterSubrace selectedSubrace, CharacterClass selectedClass, boolean enteredClassStep) {
        visiblePanels.clear();

        long nowNano = System.nanoTime();
        float dt = (lastNanoTime == 0L) ? 0.016f : (nowNano - lastNanoTime) / 1_000_000_000.0f;
        lastNanoTime = nowNano;
        if (dt < 0.0f) dt = 0.0f;
        if (dt > 0.05f) dt = 0.05f;

        if (enteredClassStep) {
            classThemeUnlocked = true;
        }

        ClassUiTheme targetTheme = classThemeUnlocked ? ClassUiTheme.forClass(selectedClass) : ClassUiTheme.NEUTRAL;
        if (targetTheme != currentTheme) {
            previousTheme = currentTheme;
            currentTheme = targetTheme;
            classTransitionProgress = 0.0f;
        }

        if (classTransitionProgress < 1.0f) {
            classTransitionProgress = Math.min(1.0f, classTransitionProgress + dt / CLASS_TRANSITION_DURATION);
            if (classTransitionProgress >= 1.0f) {
                previousTheme = currentTheme;
            }
        }

        if (selectedSubrace != currentDecorSubrace) {
            currentDecorSubrace = selectedSubrace;
            decorRevealProgress = 0.0f;
            clickAnims.clear();
        }

        if (decorRevealProgress < 1.0f) {
            decorRevealProgress = Math.min(1.0f, decorRevealProgress + dt / DECOR_REVEAL_DURATION);
        }

        long nowMs = System.currentTimeMillis();
        clickAnims.entrySet().removeIf(e -> nowMs - e.getValue().startMs >= e.getValue().durationMs);

        updateParticles(dt);
    }

    private void updateParticles(float dt) {
        Iterator<UiParticle> it = particles.iterator();
        while (it.hasNext()) {
            UiParticle p = it.next();
            p.age += dt;
            if (p.age >= p.maxAge) {
                it.remove();
                continue;
            }
            if (p.profile == RaceUiDecorType.ParticleProfile.FALL_GENTLE
                    || p.profile == RaceUiDecorType.ParticleProfile.RISE_GENTLE) {
                p.baseX += p.vx * dt;
                p.y += p.vy * dt;
                p.x = p.baseX + (float) Math.sin(p.age * p.swayFreq + p.swayPhase) * p.swayAmp;
            } else {
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                p.vy += 12.0f * dt;
            }
        }
    }

    /**
     * Детерминированно выбирает 1–2 кнопки текущего шага для обязательных уникальных фич расы.
     * Не меняется при переключении вкладок туда-обратно.
     */
    private DecorAssignment getSignatureDecorForKey(String stableKey) {
        if (currentDecorSubrace == null || stableKey == null || currentStepCandidates.isEmpty()) {
            return null;
        }
        List<RaceUiDecorType.DecorSprite> sigs = RaceUiDecorType.forSubraceSignature(currentDecorSubrace);
        if (sigs.isEmpty()) return null;

        int n = currentStepCandidates.size();
        int h = mixHash(sessionSeed, currentDecorSubrace.ordinal() * 31 + currentStep, 0x51A7F3);
        int idx0 = Math.floorMod(h, n);
        if (stableKey.equals(currentStepCandidates.get(idx0))) {
            return new DecorAssignment(sigs.get(0), 0.04f);
        }

        if (sigs.size() >= 2 && n >= 3) {
            int step = Math.max(1, Math.floorMod(h >>> 12, Math.max(1, n - 1)));
            int idx1 = (idx0 + step) % n;
            if (stableKey.equals(currentStepCandidates.get(idx1))) {
                return new DecorAssignment(sigs.get(1), 0.12f);
            }
        }
        return null;
    }

    /**
     * Детерминированно возвращает расовый декор для кнопки/панели в текущей сессии экрана.
     */
    public DecorAssignment getDecoration(String stableKey, boolean isTextPanel, int w, int h) {
        if (currentDecorSubrace == null || stableKey == null) return null;
        if (!isTextPanel && (w < 34 || h < 16)) return null;

        if (!isTextPanel) {
            DecorAssignment sigAssign = getSignatureDecorForKey(stableKey);
            if (sigAssign != null) {
                return sigAssign;
            }
        }

        List<RaceUiDecorType.DecorSprite> variants = RaceUiDecorType.forSubraceRegular(currentDecorSubrace);
        if (variants.isEmpty()) return null;

        int hash = mixHash(sessionSeed, currentDecorSubrace.ordinal(), stableKey.hashCode());
        int bucket = hash & 0xFF;
        // Повышенная плотность расовых особенностей: ~62.5% кнопок и ~76.5% текстовых панелей
        int threshold = isTextPanel ? 196 : 160;
        if (bucket >= threshold) {
            return null;
        }

        int variantIdx = Math.floorMod(hash >>> 8, variants.size());
        float stagger = ((hash >>> 16) & 0xFF) / 255.0f * 0.24f;
        return new DecorAssignment(variants.get(variantIdx), stagger);
    }

    public void registerVisibleTextPanel(String stableKey, int x, int y, int w, int h) {
        if (stableKey != null && w > 0 && h > 0) {
            visiblePanels.add(new VisiblePanelRect(stableKey, x, y, w, h));
        }
    }

    public void handleTextPanelClick(double mouseX, double mouseY) {
        for (int i = visiblePanels.size() - 1; i >= 0; i--) {
            VisiblePanelRect r = visiblePanels.get(i);
            if (r.contains(mouseX, mouseY)) {
                onElementClicked(r.stableKey, true, r.x, r.y, r.w, r.h);
                break;
            }
        }
    }

    /**
     * Запускает 4-кадровую анимацию и частицы. Сам декор НИКОГДА не пропадает и не скрывается.
     */
    public void onElementClicked(String stableKey, boolean isTextPanel, int x, int y, int w, int h) {
        DecorAssignment assignment = getDecoration(stableKey, isTextPanel, w, h);
        if (assignment == null) return;

        RaceUiDecorType.DecorSprite sprite = assignment.sprite;
        clickAnims.put(stableKey, new ClickAnimState(System.currentTimeMillis(), sprite.animDurationMs));

        if (sprite.particleProfile == RaceUiDecorType.ParticleProfile.NONE
                || sprite.particleColors.length == 0
                || sprite.particleCount <= 0) {
            return;
        }

        int cx = sprite.getParticleCenterX(x, w);
        int cy = sprite.getParticleCenterY(y, h);
        spawnParticles(sprite, cx, cy);
    }

    private void spawnParticles(RaceUiDecorType.DecorSprite sprite, int cx, int cy) {
        for (int i = 0; i < sprite.particleCount; i++) {
            if (particles.size() >= MAX_PARTICLES) {
                particles.remove(0);
            }
            UiParticle p = new UiParticle();
            p.profile = sprite.particleProfile;
            p.color = sprite.particleColors[particleRng.nextInt(sprite.particleColors.length)];
            p.size = (particleRng.nextFloat() < 0.30f) ? 2 : 1;
            p.age = 0.0f;
            float spread = sprite.signature ? 18.0f : 10.0f;
            p.x = cx + (particleRng.nextFloat() - 0.5f) * spread;
            p.y = cy + (particleRng.nextFloat() - 0.5f) * 6.0f;
            p.baseX = p.x;
            p.swayPhase = particleRng.nextFloat() * 6.283f;
            p.swayFreq = 3.5f + particleRng.nextFloat() * 2.5f;
            p.swayAmp = 1.5f + particleRng.nextFloat() * 2.5f;

            switch (sprite.particleProfile) {
                case FALL_GENTLE -> {
                    p.vx = (particleRng.nextFloat() - 0.5f) * 6.0f;
                    p.vy = 16.0f + particleRng.nextFloat() * 14.0f;
                    p.maxAge = 0.70f + particleRng.nextFloat() * 0.45f;
                }
                case RISE_GENTLE -> {
                    p.vx = (particleRng.nextFloat() - 0.5f) * 7.0f;
                    p.vy = -(14.0f + particleRng.nextFloat() * 14.0f);
                    p.maxAge = 0.60f + particleRng.nextFloat() * 0.40f;
                }
                case SPARKLE_BURST -> {
                    float angle = particleRng.nextFloat() * 6.283f;
                    float speed = 10.0f + particleRng.nextFloat() * 18.0f;
                    p.vx = (float) Math.cos(angle) * speed;
                    p.vy = (float) Math.sin(angle) * speed - 6.0f;
                    p.maxAge = 0.38f + particleRng.nextFloat() * 0.28f;
                }
                case DRIFT_DIAGONAL -> {
                    p.vx = 14.0f + particleRng.nextFloat() * 12.0f;
                    p.vy = 6.0f + particleRng.nextFloat() * 10.0f;
                    p.maxAge = 0.55f + particleRng.nextFloat() * 0.35f;
                }
                default -> {
                    p.vx = 0;
                    p.vy = 0;
                    p.maxAge = 0.2f;
                }
            }
            particles.add(p);
        }
    }

    public int getCurrentFrameIndex(String stableKey, int frameCount) {
        if (frameCount <= 1) return 0;
        ClickAnimState state = clickAnims.get(stableKey);
        if (state == null) return 0;

        long elapsed = System.currentTimeMillis() - state.startMs;
        if (elapsed < 0 || elapsed >= state.durationMs) return 0;

        float p = (float) elapsed / (float) state.durationMs;
        int animFrames = frameCount - 1;
        int idx = 1 + (int) (p * animFrames);
        return Math.min(frameCount - 1, Math.max(1, idx));
    }

    public float getDecorVisibility(DecorAssignment assignment) {
        if (assignment == null) return 0.0f;
        float span = Math.max(0.15f, 1.0f - assignment.staggerOffset);
        float raw = (decorRevealProgress - assignment.staggerOffset) / span;
        if (raw <= 0.0f) return 0.0f;
        if (raw >= 1.0f) return 1.0f;
        return easeInOutCubic(raw);
    }

    public ClassUiTheme getPreviousTheme() {
        return previousTheme;
    }

    public ClassUiTheme getCurrentTheme() {
        return currentTheme;
    }

    public float getClassTransitionEased() {
        return easeInOutCubic(classTransitionProgress);
    }

    public boolean isTransitioningClass() {
        return classTransitionProgress < 1.0f && previousTheme != currentTheme;
    }

    public void renderParticles(GuiGraphics g) {
        for (UiParticle p : particles) {
            float life = 1.0f - (p.age / p.maxAge);
            int alpha = Math.max(0, Math.min(255, (int) (life * 255.0f)));
            if (alpha <= 10) continue;
            int col = (alpha << 24) | (p.color & 0x00FFFFFF);
            int ix = Math.round(p.x);
            int iy = Math.round(p.y);
            g.fill(ix, iy, ix + p.size, iy + p.size, col);
        }
    }

    private static int mixHash(long seed, int a, int b) {
        long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xBF58476D1CE4E5B9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h = h ^ (h >>> 31);
        return (int) (h ^ (h >>> 32));
    }

    private static float easeInOutCubic(float x) {
        return x < 0.5f ? 4.0f * x * x * x : 1.0f - (float) Math.pow(-2.0f * x + 2.0f, 3.0f) / 2.0f;
    }
}
