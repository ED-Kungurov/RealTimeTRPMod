package com.dndmod.dndmod.client.gui.creation;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterSubrace;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Управляет состоянием классовых тем, плавных переходов, крупных расовых декораций,
 * 2 обязательных уникальных фич на вкладку (в единственном экземпляре),
 * 3–4-кадровых клик-анимаций БЕЗ пропадания и реалистичных UI-частиц.
 */
public final class CreationUiDecorationManager {

    private static final float CLASS_TRANSITION_DURATION = 0.60f;
    private static final float DECOR_REVEAL_DURATION = 0.45f;
    private static final int MAX_PARTICLES = 96;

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
        int sizeW, sizeH;
        RaceUiDecorType.ParticleProfile profile;
    }

    private final long sessionSeed;
    private final Random particleRng = new Random();
    private final Map<String, ClickAnimState> clickAnims = new HashMap<>();
    private final List<UiParticle> particles = new ArrayList<>();
    private final List<VisiblePanelRect> visiblePanels = new ArrayList<>();

    // Обязательные 2 уникальные фичи для текущей вкладки (stableKey -> sprite index 0 или 1)
    private final Map<String, Integer> signatureAssignments = new HashMap<>();
    private int lastTabStepId = -1;
    private List<String> lastMainButtonKeys = List.of();

    private long lastNanoTime = 0L;
    private boolean classThemeUnlocked = false;
    private ClassUiTheme previousTheme = ClassUiTheme.NEUTRAL;
    private ClassUiTheme currentTheme = ClassUiTheme.NEUTRAL;
    private float classTransitionProgress = 1.0f;

    private CharacterSubrace currentDecorSubrace = null;
    private float decorRevealProgress = 1.0f;

    public CreationUiDecorationManager() {
        this.sessionSeed = new Random().nextLong();
    }

    /**
     * Разблокирует классовые темы/рамку (до первого выбора класса кнопки остаются ванильными).
     */
    public void unlockClassTheme() {
        this.classThemeUnlocked = true;
    }

    /**
     * Регистрирует основные кнопки текущей вкладки для детерминированного назначения
     * 2 обязательных уникальных крупных фич в единственном экземпляре.
     */
    public void registerTabButtons(int stepId, List<String> mainButtonKeys) {
        this.lastTabStepId = stepId;
        this.lastMainButtonKeys = new ArrayList<>(mainButtonKeys);
        recomputeSignatureAssignments();
    }

    private void recomputeSignatureAssignments() {
        signatureAssignments.clear();
        if (currentDecorSubrace == null || lastMainButtonKeys.isEmpty()) return;

        List<RaceUiDecorType.DecorSprite> sigs = RaceUiDecorType.getSignatureSprites(currentDecorSubrace);
        if (sigs.isEmpty()) return;

        int n = lastMainButtonKeys.size();
        int h0 = mixHash(sessionSeed, currentDecorSubrace.ordinal(), lastTabStepId * 31 + 7);
        int idx0 = Math.floorMod(h0, n);
        signatureAssignments.put(lastMainButtonKeys.get(idx0), 0);

        if (n >= 2 && sigs.size() >= 2) {
            int h1 = mixHash(sessionSeed, currentDecorSubrace.ordinal(), lastTabStepId * 31 + 19);
            int idx1 = Math.floorMod(h1, n - 1);
            if (idx1 >= idx0) idx1++;
            signatureAssignments.put(lastMainButtonKeys.get(idx1), 1);
        }
    }

    /**
     * Вызывается в начале каждого кадра render() экрана создания персонажа.
     */
    public void beginFrame(CharacterSubrace selectedSubrace, CharacterClass selectedClass) {
        visiblePanels.clear();

        long nowNano = System.nanoTime();
        float dt = (lastNanoTime == 0L) ? 0.016f : (nowNano - lastNanoTime) / 1_000_000_000.0f;
        lastNanoTime = nowNano;
        if (dt < 0.0f) dt = 0.0f;
        if (dt > 0.05f) dt = 0.05f;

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
            recomputeSignatureAssignments();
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
            } else if (p.profile == RaceUiDecorType.ParticleProfile.DRIP_SLOW) {
                p.y += p.vy * dt;
                p.vy += 26.0f * dt;
            }
        }
    }

    /**
     * Детерминированно возвращает декор для кнопки/панели в текущей сессии экрана.
     * Не меняется при переключении вкладок туда-обратно.
     */
    public DecorAssignment getDecoration(String stableKey, boolean isTextPanel, int w, int h) {
        if (currentDecorSubrace == null || stableKey == null) return null;
        if (!isTextPanel && (w < 34 || h < 16)) return null;

        // 1. Обязательная уникальная крупная фича на вкладке (строго в единственном экземпляре)
        if (!isTextPanel) {
            Integer sigIdx = signatureAssignments.get(stableKey);
            if (sigIdx != null) {
                List<RaceUiDecorType.DecorSprite> sigs = RaceUiDecorType.getSignatureSprites(currentDecorSubrace);
                if (sigIdx >= 0 && sigIdx < sigs.size()) {
                    return new DecorAssignment(sigs.get(sigIdx), 0.0f);
                }
            }
        }

        // 2. Регулярные средние/крупные фичи с повышенной плотностью
        List<RaceUiDecorType.DecorSprite> regulars = RaceUiDecorType.getRegularSprites(currentDecorSubrace);
        if (regulars.isEmpty()) return null;

        int hash = mixHash(sessionSeed, currentDecorSubrace.ordinal(), stableKey.hashCode());
        int bucket = hash & 0xFF;
        boolean isSidebarTab = stableKey.startsWith("tab_");
        int threshold = isTextPanel ? 200 : (isSidebarTab ? 192 : 158); // ~78% панелей, ~75% вкладок, ~62% кнопок
        if (bucket >= threshold) {
            return null;
        }

        int variantIdx = Math.floorMod(hash >>> 8, regulars.size());
        float stagger = ((hash >>> 16) & 0xFF) / 255.0f * 0.24f;
        return new DecorAssignment(regulars.get(variantIdx), stagger);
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
     * Запускает 3–4-кадровую анимацию декора и частицы (только если есть чему сыпаться).
     * Декорация НИКОГДА не пропадает и не уменьшается после нажатия.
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

        int drawW = Math.min(sprite.contentW, w + 4);
        int ax = sprite.getAnchorX(x, w) + drawW / 2;
        int ay = sprite.getAnchorY(y, h) + sprite.contentH / 2;
        spawnParticles(sprite, ax, ay, Math.max(4, drawW - 4));
    }

    /**
     * Напоминание о текущей локации при нажатии «Далее»: запускает анимацию на новой кнопке слева.
     */
    public void triggerSidebarStepReminder(String tabKey, int x, int y, int w, int h) {
        onElementClicked(tabKey, false, x, y, w, h);
    }

    private void spawnParticles(RaceUiDecorType.DecorSprite sprite, int cx, int cy, int spreadW) {
        for (int i = 0; i < sprite.particleCount; i++) {
            if (particles.size() >= MAX_PARTICLES) {
                particles.remove(0);
            }
            UiParticle p = new UiParticle();
            p.profile = sprite.particleProfile;
            p.color = sprite.particleColors[particleRng.nextInt(sprite.particleColors.length)];
            p.age = 0.0f;
            p.x = cx + (particleRng.nextFloat() - 0.5f) * spreadW;
            p.y = cy + (particleRng.nextFloat() - 0.5f) * Math.max(2, sprite.contentH - 2);
            p.baseX = p.x;
            p.swayPhase = particleRng.nextFloat() * 6.283f;
            p.swayFreq = 3.2f + particleRng.nextFloat() * 2.4f;
            p.swayAmp = 1.4f + particleRng.nextFloat() * 2.2f;

            switch (sprite.particleProfile) {
                case FALL_GENTLE -> {
                    p.sizeW = (particleRng.nextFloat() < 0.25f) ? 2 : 1;
                    p.sizeH = 1;
                    p.vx = (particleRng.nextFloat() - 0.5f) * 5.0f;
                    p.vy = 14.0f + particleRng.nextFloat() * 14.0f;
                    p.maxAge = 0.70f + particleRng.nextFloat() * 0.45f;
                }
                case DRIP_SLOW -> {
                    p.sizeW = 1;
                    p.sizeH = 2;
                    p.vx = 0.0f;
                    p.vy = 12.0f + particleRng.nextFloat() * 8.0f;
                    p.maxAge = 0.65f + particleRng.nextFloat() * 0.35f;
                }
                case RISE_GENTLE -> {
                    p.sizeW = 1;
                    p.sizeH = 1;
                    p.vx = (particleRng.nextFloat() - 0.5f) * 6.0f;
                    p.vy = -(13.0f + particleRng.nextFloat() * 12.0f);
                    p.maxAge = 0.60f + particleRng.nextFloat() * 0.40f;
                }
                default -> {
                    p.sizeW = 1;
                    p.sizeH = 1;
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
            g.fill(ix, iy, ix + p.sizeW, iy + p.sizeH, col);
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
