package com.dndmod.dndmod.client;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.Random;

/**
 * Контекстные анимации и микро-частицы для классовых ресурсов HUD:
 * Ярость/Бешенство варвара, Вдохновение барда (выдача/получение/трата), ячейки заклинаний,
 * метамагия чародея, дикий облик друида, Божественный канал, ячейки восстановления волшебника,
 * кости превосходства воина и слот концентрации.
 */
public final class HudResourceAnimator {

    private static final int MAX_PARTICLES = 96;
    private static final HudParticle[] PARTICLES = new HudParticle[MAX_PARTICLES];
    private static final Random RNG = new Random();

    static {
        for (int i = 0; i < MAX_PARTICLES; i++) {
            PARTICLES[i] = new HudParticle();
        }
    }

    // ── Общее время / защита от ложных вспышек при входе или смене класса ──
    private static boolean initialized = false;
    private static long lastNano = 0L;
    private static float timeSec = 0.0f;
    private static float dt = 0.0f;

    // ── Снапшот предыдущего кадра ──
    private static CharacterClass prevClass = null;
    private static int prevCharges = 0;
    private static int prevMaxCharges = 0;
    private static final int[] prevSlots = new int[6];
    private static int prevSelectedSlotLevel = 1;
    private static int prevBardicDie = 0;
    private static int prevCombatDie = 0;
    private static String prevWildShape = "";
    private static boolean prevRaging = false;
    private static boolean prevFrenzied = false;
    private static String prevMetamagic = "";
    private static long prevMetamagicDuration = 0L;
    private static String prevConcentration = "";

    // ── Таймеры анимаций ──
    private static float badgeFlashTimer = 0.0f;
    private static float badgeFlashMax = 0.55f;
    private static int badgeFlashRgb = 0xFFFFFF;
    private static boolean badgeFlashIsSpend = true;
    private static float badgeKickTimer = 0.0f;

    private static final float[][] slotGemFlash = new float[6][12];
    private static final boolean[][] slotGemWasGain = new boolean[6][12];
    private static final float[] slotBlockPulse = new float[6];
    private static float selectedSlotPulse = 0.0f;

    private static final float[] supDieFlash = new float[12];
    private static final boolean[] supDieWasGain = new boolean[12];
    private static final float[] supDieDelay = new float[12];

    private static float inspiredBardicPop = 0.0f;
    private static float inspiredCombatPop = 0.0f;
    private static float ghostBardicTimer = 0.0f;
    private static int ghostBardicDie = 0;
    private static float ghostCombatTimer = 0.0f;
    private static int ghostCombatDie = 0;

    private static float concentrationStartFlash = 0.0f;

    // ── Накопители периодических микро-частиц ──
    private static float rageEmberAccum = 0.0f;
    private static float frenzyEmberAccum = 0.0f;
    private static float metaSparkAccum = 0.0f;
    private static float wildLeafAccum = 0.0f;
    private static float glintAccum = 0.0f;
    private static float inspiredGlintAccum = 0.0f;
    private static float concMoteAccum = 0.0f;

    // Кэшированные координаты для спавна частиц прямо из beginFrame/render-хуков
    private static int lastBadgeX = 0;
    private static int lastBadgeY = 0;
    private static boolean hasBadgePos = false;
    private static int lastConcX = 0;
    private static int lastConcY = 0;
    private static boolean hasConcPos = false;
    private static int lastInspiredBardicX = 0;
    private static int lastInspiredCombatX = 0;
    private static int lastInspiredY = 0;
    private static boolean hasInspiredPos = false;

    private HudResourceAnimator() {}

    public static void reset() {
        initialized = false;
        lastNano = 0L;
        timeSec = 0.0f;
        dt = 0.0f;
        prevClass = null;
        prevCharges = 0;
        prevMaxCharges = 0;
        prevSelectedSlotLevel = 1;
        prevBardicDie = 0;
        prevCombatDie = 0;
        prevWildShape = "";
        prevRaging = false;
        prevFrenzied = false;
        prevMetamagic = "";
        prevMetamagicDuration = 0L;
        prevConcentration = "";

        badgeFlashTimer = 0.0f;
        badgeKickTimer = 0.0f;
        selectedSlotPulse = 0.0f;
        inspiredBardicPop = 0.0f;
        inspiredCombatPop = 0.0f;
        ghostBardicTimer = 0.0f;
        ghostBardicDie = 0;
        ghostCombatTimer = 0.0f;
        ghostCombatDie = 0;
        concentrationStartFlash = 0.0f;

        rageEmberAccum = 0.0f;
        frenzyEmberAccum = 0.0f;
        metaSparkAccum = 0.0f;
        wildLeafAccum = 0.0f;
        glintAccum = 0.0f;
        inspiredGlintAccum = 0.0f;
        concMoteAccum = 0.0f;

        hasBadgePos = false;
        hasConcPos = false;
        hasInspiredPos = false;

        for (int i = 0; i < 6; i++) {
            prevSlots[i] = 0;
            slotBlockPulse[i] = 0.0f;
            for (int j = 0; j < 12; j++) {
                slotGemFlash[i][j] = 0.0f;
                slotGemWasGain[i][j] = false;
            }
        }
        for (int i = 0; i < 12; i++) {
            supDieFlash[i] = 0.0f;
            supDieWasGain[i] = false;
            supDieDelay[i] = 0.0f;
        }
        for (HudParticle p : PARTICLES) {
            p.life = 0.0f;
        }
    }

    public static void beginFrame(Minecraft mc) {
        if (mc == null || mc.player == null || mc.player.isCreative() || mc.player.isSpectator()
                || !ClientCharacterData.characterCreated) {
            initialized = false;
            lastNano = 0L;
            return;
        }

        long now = System.nanoTime();
        if (lastNano == 0L) {
            dt = 0.0f;
        } else {
            dt = Math.min(0.05f, Math.max(0.0f, (now - lastNano) * 1.0e-9f));
        }
        lastNano = now;
        timeSec += dt;

        // Тикаем таймеры и частицы
        badgeFlashTimer = Math.max(0.0f, badgeFlashTimer - dt);
        badgeKickTimer = Math.max(0.0f, badgeKickTimer - dt);
        selectedSlotPulse = Math.max(0.0f, selectedSlotPulse - dt);
        inspiredBardicPop = Math.max(0.0f, inspiredBardicPop - dt);
        inspiredCombatPop = Math.max(0.0f, inspiredCombatPop - dt);
        ghostBardicTimer = Math.max(0.0f, ghostBardicTimer - dt);
        ghostCombatTimer = Math.max(0.0f, ghostCombatTimer - dt);
        concentrationStartFlash = Math.max(0.0f, concentrationStartFlash - dt);

        for (int lvl = 1; lvl <= 5; lvl++) {
            slotBlockPulse[lvl] = Math.max(0.0f, slotBlockPulse[lvl] - dt);
            for (int i = 0; i < 12; i++) {
                slotGemFlash[lvl][i] = Math.max(0.0f, slotGemFlash[lvl][i] - dt);
            }
        }
        for (int i = 0; i < 12; i++) {
            if (supDieDelay[i] > 0.0f) {
                supDieDelay[i] = Math.max(0.0f, supDieDelay[i] - dt);
            } else {
                supDieFlash[i] = Math.max(0.0f, supDieFlash[i] - dt);
            }
        }

        tickParticles(dt);

        // Текущие значения
        CharacterClass cls = ClientCharacterData.characterClass;
        int charges = ClientCharacterData.getClassResourceCharges();
        int maxCharges = ClientCharacterData.getMaxClassResource();
        int selLevel = ClientModEvents.selectedSpellSlotLevel;
        int bardicDie = ClientCharacterData.bardicInspirationDice;
        int combatDie = ClientCharacterData.combatInspirationDice;
        CompoundTag nbt = mc.player.getPersistentData();
        String wildShape = nbt.getString("ActiveWildShape");
        if (wildShape == null) wildShape = "";
        int rageTicks = nbt.getInt("RageTicks");
        boolean raging = rageTicks > 0;
        boolean frenzied = raging && nbt.getInt("FrenzyTicks") > 0;
        String meta = ClientCharacterData.activeMetamagic == null ? "" : ClientCharacterData.activeMetamagic;
        long gameTime = mc.level != null ? mc.level.getGameTime() : 0L;
        boolean metaActive = !meta.isEmpty() && gameTime <= ClientCharacterData.activeMetamagicExpiryTick;
        String activeMetaId = metaActive ? meta : "";
        String conc = ClientCharacterData.activeConcentrationSpell == null ? "" : ClientCharacterData.activeConcentrationSpell;

        if (!initialized || prevClass != cls) {
            initialized = true;
            prevClass = cls;
            prevCharges = charges;
            prevMaxCharges = maxCharges;
            for (int lvl = 1; lvl <= 5; lvl++) {
                prevSlots[lvl] = ClientCharacterData.getCurrentSpellSlots(lvl);
            }
            prevSelectedSlotLevel = selLevel;
            prevBardicDie = bardicDie;
            prevCombatDie = combatDie;
            prevWildShape = wildShape;
            prevRaging = raging;
            prevFrenzied = frenzied;
            prevMetamagic = activeMetaId;
            if (metaActive) {
                prevMetamagicDuration = Math.max(20L, ClientCharacterData.activeMetamagicExpiryTick - gameTime);
            } else {
                prevMetamagicDuration = 0L;
            }
            prevConcentration = conc;
            return;
        }

        // Обновление базовых координат, если рендер ещё не сохранил их в прошлом кадре
        int badgeFallbackX = mc.getWindow().getGuiScaledWidth() / 2 - 19;
        int badgeFallbackY = mc.getWindow().getGuiScaledHeight() - 49;
        if (!hasBadgePos) {
            lastBadgeX = badgeFallbackX;
            lastBadgeY = badgeFallbackY;
        }
        int bx = lastBadgeX;
        int by = lastBadgeY;

        // ── 1. Классовый ресурс: трата / восстановление ──
        if (charges != prevCharges && maxCharges > 0) {
            boolean spent = charges < prevCharges;
            if (cls == CharacterClass.WARRIOR || (ClientCharacterData.getSuperiorityDieSize() > 0 && cls != CharacterClass.BARBARIAN && cls != CharacterClass.BARD && cls != CharacterClass.SORCERER && cls != CharacterClass.CLERIC && cls != CharacterClass.PALADIN && cls != CharacterClass.WIZARD && cls != CharacterClass.DRUID)) {
                int spentBefore = Math.max(0, prevMaxCharges - prevCharges);
                int spentNow = Math.max(0, maxCharges - charges);
                if (spent) {
                    for (int i = spentBefore; i < Math.min(12, spentNow); i++) {
                        supDieFlash[i] = 0.50f;
                        supDieWasGain[i] = false;
                        supDieDelay[i] = 0.0f;
                    }
                } else {
                    int waveIdx = 0;
                    for (int i = Math.min(11, spentBefore - 1); i >= Math.max(0, spentNow); i--) {
                        supDieFlash[i] = 0.55f;
                        supDieWasGain[i] = true;
                        supDieDelay[i] = waveIdx * 0.07f;
                        waveIdx++;
                    }
                }
            } else if (cls == CharacterClass.BARBARIAN) {
                triggerBadge(spent ? 0.55f : 0.55f, spent ? 0xFF7020 : 0xFFD060, spent);
                if (spent) {
                    spawnBurst(bx + 4.5f, by + 4.5f, 10, 0xFFFF6B1A, 0xFFFFD54F, 18.0f, 34.0f, 0.55f, ParticleStyle.EMBER);
                } else {
                    spawnBurst(bx + 4.5f, by + 6.0f, 6, 0xFFFF5722, 0xFFFFE082, 8.0f, 18.0f, 0.55f, ParticleStyle.RISING);
                }
            } else if (cls == CharacterClass.BARD) {
                triggerBadge(0.60f, spent ? 0xFFE066 : 0xFFF7D4, spent);
                if (spent) {
                    spawnBurst(bx + 4.5f, by + 4.0f, 6, 0xFFFFE066, 0xFFFFF6B8, 12.0f, 24.0f, 0.60f, ParticleStyle.SPARKLE);
                } else {
                    spawnBurst(bx + 4.5f, by + 7.0f, 4, 0xFFFFD54F, 0xFFFFFFFF, 5.0f, 14.0f, 0.60f, ParticleStyle.RISING);
                }
            } else if (cls == CharacterClass.SORCERER) {
                triggerBadge(spent ? 0.55f : 0.60f, spent ? 0xFF4D79 : 0xB29CFF, spent);
                if (spent) {
                    spawnBurst(bx + 4.5f, by + 4.5f, 7, 0xFFFF4D79, 0xFFB29CFF, 14.0f, 28.0f, 0.55f, ParticleStyle.SPARK);
                } else {
                    spawnConverging(bx + 4.5f, by + 4.5f, 6, 0xFFC5B4FF, 0xFFFF85A8, 11.0f, 0.55f);
                }
            } else if (cls == CharacterClass.DRUID) {
                triggerBadge(spent ? 0.65f : 0.60f, spent ? 0x56E388 : 0xA8F590, spent);
                spawnBurst(bx + 4.5f, by + 4.5f, spent ? 8 : 5, 0xFF4CE07A, 0xFFA8F590, 10.0f, 22.0f, 0.65f, ParticleStyle.LEAF);
            } else if (cls == CharacterClass.CLERIC || cls == CharacterClass.PALADIN) {
                triggerBadge(0.60f, 0xFFF3B0, spent);
                spawnBurst(bx + 4.5f, by + 4.5f, spent ? 6 : 5, 0xFFFFE57F, 0xFFFFFFFF, 8.0f, 18.0f, 0.60f, ParticleStyle.RISING);
            } else if (cls == CharacterClass.WIZARD) {
                triggerBadge(spent ? 0.55f : 0.60f, spent ? 0xC8C4FF : 0x8BAEFF, spent);
                spawnBurst(bx + 4.5f, by + 4.5f, 6, 0xFF8575FC, 0xFFEAE4FF, 10.0f, 20.0f, 0.58f, ParticleStyle.ARCANE);
            }
        }

        // Дополнительный триггер, если Ярость/Бешенство включили в креативе или без изменения заряда
        if (cls == CharacterClass.BARBARIAN) {
            if (raging && !prevRaging) {
                triggerBadge(0.55f, 0xFF6B1A, true);
                spawnBurst(bx + 4.5f, by + 4.5f, 10, 0xFFFF3D00, 0xFFFFD54F, 16.0f, 32.0f, 0.55f, ParticleStyle.EMBER);
            }
            if (frenzied && !prevFrenzied) {
                triggerBadge(0.65f, 0xFFFFFF, true);
                spawnBurst(bx + 4.5f, by + 4.5f, 14, 0xFFFF1744, 0xFFFFFFFF, 20.0f, 40.0f, 0.60f, ParticleStyle.EMBER);
            }
        }

        // Триггер превращения / возврата дикого облика друида
        if (cls == CharacterClass.DRUID && !wildShape.equals(prevWildShape)) {
            if (!wildShape.isEmpty()) {
                triggerBadge(0.65f, 0x6FF59A, true);
                spawnBurst(bx + 4.5f, by + 4.5f, 9, 0xFF3FD970, 0xFFC7FF9E, 12.0f, 26.0f, 0.65f, ParticleStyle.LEAF);
            } else {
                triggerBadge(0.45f, 0xD8FFE0, false);
                spawnBurst(bx + 4.5f, by + 4.5f, 5, 0xFFE0FFE8, 0xFF7AD999, 7.0f, 15.0f, 0.45f, ParticleStyle.RISING);
            }
        }

        // Запоминаем полную длительность активной метамагии для полоски прогресса сверху
        if (!activeMetaId.isEmpty() && !activeMetaId.equals(prevMetamagic)) {
            prevMetamagicDuration = Math.max(20L, ClientCharacterData.activeMetamagicExpiryTick - gameTime);
            triggerBadge(0.35f, 0xD6B8FF, false);
            spawnBurst(bx + 4.5f, by + 4.5f, 6, 0xFFB29CFF, 0xFFFF4D79, 10.0f, 22.0f, 0.45f, ParticleStyle.SPARK);
        } else if (activeMetaId.isEmpty()) {
            prevMetamagicDuration = 0L;
        }

        // ── 2. Ячейки заклинаний ──
        for (int lvl = 1; lvl <= 5; lvl++) {
            int cur = ClientCharacterData.getCurrentSpellSlots(lvl);
            int prev = prevSlots[lvl];
            if (cur != prev) {
                boolean gain = cur > prev;
                int lo = Math.max(0, Math.min(cur, prev));
                int hi = Math.min(12, Math.max(cur, prev));
                for (int i = lo; i < hi; i++) {
                    slotGemFlash[lvl][i] = gain ? 0.60f : 0.50f;
                    slotGemWasGain[lvl][i] = gain;
                }
                slotBlockPulse[lvl] = gain ? 0.60f : 0.45f;
            }
            prevSlots[lvl] = cur;
        }
        if (selLevel != prevSelectedSlotLevel) {
            selectedSlotPulse = 0.25f;
            prevSelectedSlotLevel = selLevel;
        }

        // ── 3. Вдохновение барда у получателя (получение / трата с ghost-анимацией) ──
        if (bardicDie != prevBardicDie) {
            float ix = hasInspiredPos ? lastInspiredBardicX + 4.5f : bx - 5.5f;
            float iy = hasInspiredPos ? lastInspiredY + 4.5f : by + 4.5f;
            if (prevBardicDie == 0 && bardicDie > 0) {
                inspiredBardicPop = 0.40f;
                spawnBurst(ix, iy, 6, 0xFFFFE066, 0xFFFFFFFF, 10.0f, 22.0f, 0.55f, ParticleStyle.SPARKLE);
            } else if (prevBardicDie > 0 && bardicDie == 0) {
                ghostBardicDie = prevBardicDie;
                ghostBardicTimer = 0.60f;
                spawnBurst(ix, iy - 1.5f, 8, 0xFFFFE57F, 0xFFFFFFFF, 12.0f, 28.0f, 0.62f, ParticleStyle.SPARKLE);
            }
        }
        if (combatDie != prevCombatDie) {
            float ix = hasInspiredPos ? lastInspiredCombatX + 4.5f : bx - 15.5f;
            float iy = hasInspiredPos ? lastInspiredY + 4.5f : by + 4.5f;
            if (prevCombatDie == 0 && combatDie > 0) {
                inspiredCombatPop = 0.40f;
                spawnBurst(ix, iy, 6, 0xFFFFE066, 0xFFFFFFFF, 10.0f, 22.0f, 0.55f, ParticleStyle.SPARKLE);
            } else if (prevCombatDie > 0 && combatDie == 0) {
                ghostCombatDie = prevCombatDie;
                ghostCombatTimer = 0.60f;
                spawnBurst(ix, iy - 1.5f, 8, 0xFFFFE57F, 0xFFFFFFFF, 12.0f, 28.0f, 0.62f, ParticleStyle.SPARKLE);
            }
        }

        // ── 4. Концентрация ──
        if (!conc.isEmpty() && !conc.equals(prevConcentration)) {
            concentrationStartFlash = 0.45f;
            if (hasConcPos) {
                spawnBurst(lastConcX + 11.0f, lastConcY + 3.0f, 6, 0xFFFFD54F, 0xFFFFFFFF, 8.0f, 18.0f, 0.55f, ParticleStyle.RISING);
            }
        }

        // ── 5. Непрерывные фоновые микро-частицы ──
        if (cls == CharacterClass.BARBARIAN && raging) {
            if (frenzied) {
                frenzyEmberAccum += dt * 22.0f;
                while (frenzyEmberAccum >= 1.0f) {
                    frenzyEmberAccum -= 1.0f;
                    int col = pickFrenzyColor();
                    spawnEmber(bx + 1.0f + RNG.nextFloat() * 7.0f, by + RNG.nextFloat() * 4.0f, col, true);
                }
            } else {
                // За последние 3 сек. (60 тиков) огонь начинает прерывисто «чихать»
                boolean sputtering = rageTicks <= 60 && Math.sin(timeSec * 24.0f) < -0.15f;
                if (!sputtering) {
                    rageEmberAccum += dt * 8.5f;
                    while (rageEmberAccum >= 1.0f) {
                        rageEmberAccum -= 1.0f;
                        int col = pickRageColor();
                        spawnEmber(bx + 1.0f + RNG.nextFloat() * 7.0f, by + 1.0f + RNG.nextFloat() * 4.0f, col, false);
                    }
                }
            }
        }

        if (cls == CharacterClass.SORCERER && !activeMetaId.isEmpty()) {
            metaSparkAccum += dt * 12.5f;
            while (metaSparkAccum >= 1.0f) {
                metaSparkAccum -= 1.0f;
                float ang = RNG.nextFloat() * (float) (Math.PI * 2.0);
                float sx = bx + 4.5f + (float) Math.cos(ang) * 4.8f;
                float sy = by + 4.5f + (float) Math.sin(ang) * 4.8f;
                int col = switch (RNG.nextInt(3)) {
                    case 0 -> 0xFFB29CFF;
                    case 1 -> 0xFFFF4D79;
                    default -> 0xFFFFFFFF;
                };
                spawnOne(sx, sy, (float) Math.cos(ang) * 7.0f, (float) Math.sin(ang) * 7.0f - 4.0f,
                        0.28f + RNG.nextFloat() * 0.16f, col, 1, ParticleStyle.SPARK);
            }
        } else if (cls == CharacterClass.SORCERER && charges > 0
                && SubclassIdentifiers.WILD_MAGIC.equals(ClientCharacterData.characterSubclass)) {
            glintAccum += dt;
            if (glintAccum >= 2.5f) {
                glintAccum = 0.0f;
                int col = RNG.nextBoolean() ? 0xFFFF91E6 : 0xFF8CFFFF;
                spawnOne(bx + 1.0f + RNG.nextFloat() * 7.0f, by + 1.0f + RNG.nextFloat() * 7.0f,
                        0.0f, -6.0f, 0.55f, col, 1, ParticleStyle.SPARKLE);
            }
        }

        if (cls == CharacterClass.DRUID && !wildShape.isEmpty()) {
            wildLeafAccum += dt * 3.8f;
            while (wildLeafAccum >= 1.0f) {
                wildLeafAccum -= 1.0f;
                int col = switch (RNG.nextInt(3)) {
                    case 0 -> 0xFF4CE07A;
                    case 1 -> 0xFFA8F590;
                    default -> 0xFF2E8B57;
                };
                // Листья срывает ветром влево и чуть вниз от значка дикого облика
                spawnOne(bx + 4.0f + RNG.nextFloat() * 5.0f, by + 1.0f + RNG.nextFloat() * 5.0f,
                        -14.0f - RNG.nextFloat() * 10.0f, 3.5f + RNG.nextFloat() * 4.0f,
                        0.70f + RNG.nextFloat() * 0.35f, col, 1, ParticleStyle.LEAF);
            }
        }

        if (bardicDie > 0 || combatDie > 0) {
            inspiredGlintAccum += dt;
            if (inspiredGlintAccum >= 1.8f && hasInspiredPos) {
                inspiredGlintAccum = 0.0f;
                float gx = (bardicDie > 0 ? lastInspiredBardicX : lastInspiredCombatX) + 1.0f + RNG.nextFloat() * 7.0f;
                spawnOne(gx, lastInspiredY + RNG.nextFloat() * 3.0f, 0.0f, -8.0f, 0.55f, 0xFFFFF2A6, 1, ParticleStyle.SPARKLE);
            }
        }

        if (!conc.isEmpty() && hasConcPos) {
            concMoteAccum += dt * 1.6f;
            while (concMoteAccum >= 1.0f) {
                concMoteAccum -= 1.0f;
                spawnOne(lastConcX + 3.0f + RNG.nextFloat() * 16.0f, lastConcY + 2.0f,
                        (RNG.nextFloat() - 0.5f) * 3.0f, -9.0f - RNG.nextFloat() * 5.0f,
                        0.75f, 0xFFFFDF7A, 1, ParticleStyle.RISING);
            }
        }

        prevCharges = charges;
        prevMaxCharges = maxCharges;
        prevBardicDie = bardicDie;
        prevCombatDie = combatDie;
        prevWildShape = wildShape;
        prevRaging = raging;
        prevFrenzied = frenzied;
        prevMetamagic = activeMetaId;
        prevConcentration = conc;
    }

    private static void triggerBadge(float duration, int rgb, boolean isSpend) {
        badgeFlashTimer = duration;
        badgeFlashMax = Math.max(0.1f, duration);
        badgeFlashRgb = rgb;
        badgeFlashIsSpend = isSpend;
        badgeKickTimer = isSpend ? 0.16f : 0.12f;
    }

    // ── Смещения значка класса (микро-дрожь в Бешенстве / отдача при трате) ──

    public static int getBadgeOffsetX(Minecraft mc) {
        if (mc.player == null) return 0;
        if (ClientCharacterData.characterClass == CharacterClass.BARBARIAN
                && mc.player.getPersistentData().getInt("RageTicks") > 0
                && mc.player.getPersistentData().getInt("FrenzyTicks") > 0) {
            float wave = (float) Math.sin(timeSec * 52.0f + Math.cos(timeSec * 31.0f) * 2.0f);
            return Math.abs(wave) > 0.45f ? (wave > 0.0f ? 1 : -1) : 0;
        }
        return 0;
    }

    public static int getBadgeOffsetY(Minecraft mc) {
        if (badgeKickTimer > 0.0f) {
            return badgeFlashIsSpend ? 1 : -1;
        }
        if (mc.player != null && ClientCharacterData.characterClass == CharacterClass.BARBARIAN
                && mc.player.getPersistentData().getInt("RageTicks") > 0
                && mc.player.getPersistentData().getInt("FrenzyTicks") > 0) {
            return Math.sin(timeSec * 67.0f) > 0.65f ? -1 : 0;
        }
        return 0;
    }

    // ── Эффекты поверх значка классового ресурса ──

    public static void renderClassBadgeOverlay(GuiGraphics g, Minecraft mc, CharacterClass cls, int x, int y,
                                               int current, String heldSpellId) {
        lastBadgeX = x;
        lastBadgeY = y;
        hasBadgePos = true;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        switch (cls) {
            case BARBARIAN -> {
                int rageTicks = mc.player != null ? mc.player.getPersistentData().getInt("RageTicks") : 0;
                boolean frenzied = rageTicks > 0 && mc.player.getPersistentData().getInt("FrenzyTicks") > 0;
                if (frenzied) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 14.0f);
                    int outAlpha = Math.round((0.55f + 0.45f * pulse) * 255.0f);
                    g.renderOutline(x - 1, y - 1, 11, 11, (outAlpha << 24) | 0xFF1E3A);
                    int coreAlpha = Math.round((0.18f + 0.22f * pulse) * 255.0f);
                    g.fill(x, y, x + 9, y + 9, (coreAlpha << 24) | 0xFFD54F);
                } else if (rageTicks > 0) {
                    boolean sputtering = rageTicks <= 60 && Math.sin(timeSec * 24.0f) < -0.15f;
                    if (!sputtering) {
                        float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 8.5f);
                        int a = Math.round((0.14f + 0.16f * pulse) * 255.0f);
                        g.fill(x, y, x + 9, y + 9, (a << 24) | 0xFF6B1A);
                    }
                }
            }
            case BARD -> {
                boolean holdingInsp = current > 0 && ("bardic_inspiration".equals(heldSpellId) || "combat_inspiration".equals(heldSpellId));
                if (holdingInsp) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 6.0f);
                    int a = Math.round((0.18f + 0.25f * pulse) * 255.0f);
                    g.renderOutline(x - 1, y - 1, 11, 11, (a << 24) | 0xFFE57F);
                }
            }
            case SORCERER -> {
                long gameTime = mc.level != null ? mc.level.getGameTime() : 0L;
                boolean metaActive = ClientCharacterData.activeMetamagic != null
                        && !ClientCharacterData.activeMetamagic.isEmpty()
                        && gameTime <= ClientCharacterData.activeMetamagicExpiryTick;
                if (metaActive) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 11.0f);
                    int outColor = pulse > 0.5f ? 0xB29CFF : 0xFF4D79;
                    int outAlpha = Math.round((0.60f + 0.35f * pulse) * 255.0f);
                    g.renderOutline(x - 1, y - 1, 11, 11, (outAlpha << 24) | outColor);
                    if (prevMetamagicDuration > 0L) {
                        float rem = Math.max(0.0f, Math.min(1.0f,
                                (ClientCharacterData.activeMetamagicExpiryTick - gameTime) / (float) prevMetamagicDuration));
                        int barW = Math.max(1, Math.round(9.0f * rem));
                        g.fill(x, y - 2, x + barW, y - 1, 0xFFEADBFF);
                    }
                }
            }
            case DRUID -> {
                if (mc.player != null) {
                    CompoundTag nbt = mc.player.getPersistentData();
                    String activeForm = nbt.getString("ActiveWildShape");
                    if (activeForm != null && !activeForm.isEmpty()) {
                        int wsHp = nbt.getInt("WildShapeHp");
                        int wsMax = nbt.getInt("WildShapeMaxHp");
                        boolean lowHp = wsMax > 0 && wsHp > 0 && wsHp <= Math.max(1, wsMax / 3);
                        float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * (lowHp ? 10.0f : 4.2f));
                        int col = lowHp ? 0xFF6B3D : 0x4CE07A;
                        int a = Math.round(((lowHp ? 0.45f : 0.30f) + 0.35f * pulse) * 255.0f);
                        g.renderOutline(x - 1, y - 1, 11, 11, (a << 24) | col);
                    }
                }
            }
            case CLERIC, PALADIN -> {
                boolean holdingDiv = current > 0 && ("turn_undead".equals(heldSpellId)
                        || "preserve_life".equals(heldSpellId)
                        || "invoke_duplicity".equals(heldSpellId)
                        || "cloak_of_shadows".equals(heldSpellId)
                        || "guided_strike".equals(heldSpellId)
                        || "sacred_weapon".equals(heldSpellId)
                        || "turn_the_unholy".equals(heldSpellId)
                        || "natures_wrath".equals(heldSpellId)
                        || "turn_the_faithless".equals(heldSpellId)
                        || "abjure_enemy".equals(heldSpellId)
                        || "vow_of_enmity".equals(heldSpellId));
                if (holdingDiv) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 5.0f);
                    int a = Math.round((0.25f + 0.30f * pulse) * 255.0f);
                    g.renderOutline(x - 1, y - 1, 11, 11, (a << 24) | 0xFFE58A);
                }
            }
            case WIZARD -> {
                int wardHp = mc.player != null ? mc.player.getPersistentData().getInt("ArcaneWardHp") : 0;
                boolean hasPortent = !ClientCharacterData.portentRolls.isEmpty();
                if (wardHp > 0 || hasPortent) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 4.5f);
                    if (pulse > 0.65f) {
                        int a = Math.round((pulse - 0.65f) / 0.35f * 220.0f);
                        g.fill(x + 7, y + 1, x + 8, y + 2, (a << 24) | 0xEAE4FF);
                    }
                }
            }
            default -> { }
        }

        // Общая вспышка при трате / восстановлении
        if (badgeFlashTimer > 0.0f) {
            float t = badgeFlashTimer / badgeFlashMax;
            int flashA = Math.round(t * t * 185.0f);
            if (flashA > 2) {
                if (!badgeFlashIsSpend && cls == CharacterClass.BARD) {
                    // Восходящий перелив арпеджио у барда
                    int sweepY = y + Math.round(t * 8.0f);
                    g.fill(x, Math.max(y, sweepY), x + 9, Math.min(y + 9, sweepY + 2), (flashA << 24) | badgeFlashRgb);
                } else if (badgeFlashIsSpend && (cls == CharacterClass.CLERIC || cls == CharacterClass.PALADIN)) {
                    // Световая крестовина Божественного канала
                    int reach = Math.round((1.0f - t) * 4.0f) + 2;
                    g.fill(x + 4, y + 4 - reach, x + 5, y + 5 + reach, (flashA << 24) | 0xFFF8D6);
                    g.fill(x + 4 - reach, y + 4, x + 5 + reach, y + 5, (flashA << 24) | 0xFFF8D6);
                } else {
                    g.fill(x, y, x + 9, y + 9, (flashA << 24) | badgeFlashRgb);
                }
            }
        }

        RenderSystem.disableBlend();
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ── Эффекты ячеек заклинаний ──

    public static void renderSpellGemOverlay(GuiGraphics g, int level, int index, int gx, int gy,
                                             boolean isActive, boolean isNextToSpend, boolean holdingSpell, boolean isSelected) {
        if (level < 1 || level > 5 || index < 0 || index >= 12) return;
        float timer = slotGemFlash[level][index];
        if (timer > 0.0f) {
            boolean gain = slotGemWasGain[level][index];
            float maxT = gain ? 0.60f : 0.50f;
            float t = Math.min(1.0f, timer / maxT);
            // Спавн частиц в самом начале вспышки (когда timer только взвели)
            if (timer > maxT - dt * 1.5f && dt > 0.0f) {
                if (gain) {
                    spawnBurst(gx + 1.5f, gy + 1.5f, 2, 0xFFD8E8FF, 0xFF8575FC, 5.0f, 12.0f, 0.45f, ParticleStyle.ARCANE);
                } else {
                    spawnBurst(gx + 1.5f, gy + 1.5f, 3, 0xFFEAE4FF, 0xFF8575FC, 6.0f, 15.0f, 0.45f, ParticleStyle.ARCANE);
                }
            }
            int col = gain ? 0xD8E8FF : 0xEAE4FF;
            int a = Math.round(t * 230.0f);
            if (a > 2) {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                g.fill(gx, gy, gx + 3, gy + 3, (a << 24) | col);
                RenderSystem.disableBlend();
            }
        } else if (holdingSpell && isSelected && isActive && isNextToSpend) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 8.0f);
            int a = Math.round((0.15f + 0.45f * pulse) * 255.0f);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.fill(gx, gy, gx + 1, gy + 1, (a << 24) | 0xFFFFFF);
            RenderSystem.disableBlend();
        }
    }

    public static void renderSpellBlockOverlay(GuiGraphics g, int level, int x, int y, int width,
                                               boolean isSelected, boolean isDimmed, boolean holdingSpell, int activeSlots) {
        if (level < 1 || level > 5) return;
        float pulseT = slotBlockPulse[level];
        if (pulseT > 0.0f) {
            int a = Math.round(Math.min(1.0f, pulseT / 0.45f) * 190.0f);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.renderOutline(x, y, width, 9, (a << 24) | 0xC8C4FF);
            RenderSystem.disableBlend();
        }
        if (isSelected && selectedSlotPulse > 0.0f) {
            int a = Math.round((selectedSlotPulse / 0.25f) * 230.0f);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.renderOutline(x - 1, y - 1, width + 2, 11, (a << 24) | 0xD6D9FF);
            RenderSystem.disableBlend();
        } else if (isSelected && holdingSpell && !isDimmed && activeSlots > 0) {
            float breathe = 0.5f + 0.5f * (float) Math.sin(timeSec * 6.5f);
            int a = Math.round((0.25f + 0.55f * breathe) * 255.0f);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.renderOutline(x, y, width, 9, (a << 24) | 0xB4BAFF);
            RenderSystem.disableBlend();
        }
    }

    // ── Кости превосходства воина ──

    public static int getSuperiorityDieOffsetY(int index) {
        if (index < 0 || index >= 12) return 0;
        if (supDieDelay[index] > 0.0f) return 0;
        float t = supDieFlash[index];
        if (t > 0.34f) {
            return supDieWasGain[index] ? -1 : 1;
        }
        return 0;
    }

    public static void renderSuperiorityDieOverlay(GuiGraphics g, int index, int x, int y) {
        if (index < 0 || index >= 12) return;
        if (supDieDelay[index] > 0.0f) return;
        float timer = supDieFlash[index];
        if (timer <= 0.0f) return;
        boolean gain = supDieWasGain[index];
        float maxT = gain ? 0.55f : 0.50f;
        if (!gain && timer > maxT - dt * 1.5f && dt > 0.0f) {
            spawnBurst(x + 4.5f, y + 4.5f, 5, 0xFFFFB74D, 0xFFFFFFFF, 10.0f, 22.0f, 0.48f, ParticleStyle.SPARK);
        }
        float t = Math.min(1.0f, timer / maxT);
        int a = Math.round(t * t * 210.0f);
        if (a > 2) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.fill(x, y, x + 9, y + 9, (a << 24) | (gain ? 0xFFF3C4 : 0xFFE0B2));
            RenderSystem.disableBlend();
        }
    }

    // ── Вдохновение барда у получателя (парение + pop-in + ghost при трате) ──

    public static boolean hasInspiredGhost() {
        return ghostBardicTimer > 0.0f || ghostCombatTimer > 0.0f;
    }

    public static void renderInspiredAnimated(GuiGraphics g, int startX, int baseY, int bardicDie, int combatDie,
                                              ResourceLocation d6, ResourceLocation d8, ResourceLocation d10) {
        hasInspiredPos = true;
        lastInspiredY = baseY;
        lastInspiredBardicX = startX;
        lastInspiredCombatX = bardicDie > 0 || ghostBardicTimer > 0.0f ? startX - 10 : startX;

        int bob = Math.sin(timeSec * 2.8f) > 0.55f ? -1 : 0;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        int x = startX;
        if (bardicDie > 0) {
            ResourceLocation tex = pickDieTex(bardicDie, d6, d8, d10);
            int popY = inspiredBardicPop > 0.25f ? -1 : 0;
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            g.blit(tex, x, baseY + bob + popY, 0.0f, 0.0f, 9, 9, 9, 9);
            if (inspiredBardicPop > 0.0f) {
                int a = Math.round((inspiredBardicPop / 0.40f) * 200.0f);
                g.fill(x, baseY + bob + popY, x + 9, baseY + bob + popY + 9, (a << 24) | 0xFFF6B8);
            }
            x -= 10;
        } else if (ghostBardicTimer > 0.0f && ghostBardicDie > 0) {
            renderGhostDie(g, pickDieTex(ghostBardicDie, d6, d8, d10), x, baseY, ghostBardicTimer);
            x -= 10;
        }

        if (combatDie > 0) {
            ResourceLocation tex = pickDieTex(combatDie, d6, d8, d10);
            int popY = inspiredCombatPop > 0.25f ? -1 : 0;
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            g.blit(tex, x, baseY + bob + popY, 0.0f, 0.0f, 9, 9, 9, 9);
            if (inspiredCombatPop > 0.0f) {
                int a = Math.round((inspiredCombatPop / 0.40f) * 200.0f);
                g.fill(x, baseY + bob + popY, x + 9, baseY + bob + popY + 9, (a << 24) | 0xFFF6B8);
            }
        } else if (ghostCombatTimer > 0.0f && ghostCombatDie > 0) {
            renderGhostDie(g, pickDieTex(ghostCombatDie, d6, d8, d10), x, baseY, ghostCombatTimer);
        }

        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static void renderGhostDie(GuiGraphics g, ResourceLocation tex, int x, int baseY, float timer) {
        float progress = 1.0f - (timer / 0.60f);
        float alpha = Math.max(0.0f, 1.0f - progress * progress);
        int lift = Math.round(progress * 4.5f);
        g.setColor(1.0F, 1.0F, 0.92F, alpha);
        g.blit(tex, x, baseY - lift, 0.0f, 0.0f, 9, 9, 9, 9);
        int fa = Math.round(alpha * (1.0f - progress * 0.5f) * 190.0f);
        if (fa > 2) {
            g.fill(x, baseY - lift, x + 9, baseY - lift + 9, (fa << 24) | 0xFFFFFF);
        }
    }

    private static ResourceLocation pickDieTex(int size, ResourceLocation d6, ResourceLocation d8, ResourceLocation d10) {
        return (size == 8) ? d8 : (size == 10) ? d10 : d6;
    }

    // ── Концентрация ──

    public static void renderConcentrationOverlay(GuiGraphics g, int slotX, int slotY, ResourceLocation offhandSprite) {
        lastConcX = slotX;
        lastConcY = slotY;
        hasConcPos = true;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float breathe = 0.5f + 0.5f * (float) Math.sin(timeSec * 3.8f);
        float alpha = 0.14f + 0.24f * breathe;
        g.setColor(1.0F, 0.94F, 0.55F, alpha);
        g.blitSprite(offhandSprite, slotX, slotY, 29, 24);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);

        if (concentrationStartFlash > 0.0f) {
            int fa = Math.round((concentrationStartFlash / 0.45f) * 160.0f);
            g.fill(slotX + 3, slotY + 4, slotX + 19, slotY + 20, (fa << 24) | 0xFFF3B0);
        }
        RenderSystem.disableBlend();
    }

    // ── Пул микро-частиц ──

    public static void renderParticles(GuiGraphics g) {
        boolean any = false;
        for (HudParticle p : PARTICLES) {
            if (p.life > 0.0f) {
                any = true;
                break;
            }
        }
        if (!any) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (HudParticle p : PARTICLES) {
            if (p.life <= 0.0f) continue;
            float t = Math.max(0.0f, Math.min(1.0f, p.life / p.maxLife));
            int a = Math.round(t * 255.0f);
            if (a <= 4) continue;
            int col = (a << 24) | (p.rgb & 0xFFFFFF);
            int px = Math.round(p.x);
            int py = Math.round(p.y);
            g.fill(px, py, px + p.size, py + p.size, col);
        }
        RenderSystem.disableBlend();
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void tickParticles(float d) {
        for (HudParticle p : PARTICLES) {
            if (p.life <= 0.0f) continue;
            p.life -= d;
            if (p.life <= 0.0f) {
                p.life = 0.0f;
                continue;
            }
            p.x += p.vx * d;
            p.y += p.vy * d;
            switch (p.style) {
                case EMBER -> {
                    p.x += (float) Math.sin(timeSec * 16.0f + p.phase) * 9.0f * d;
                    p.vy -= 10.0f * d;
                }
                case LEAF -> {
                    // Ветер сносит листья влево и чуть вниз с лёгким покачиванием
                    p.vy += (float) Math.sin(timeSec * 6.5f + p.phase) * 7.0f * d;
                    p.vx -= 3.0f * d;
                }
                case SPARKLE, RISING -> {
                    p.vx *= (1.0f - Math.min(1.0f, d * 2.5f));
                }
                case SPARK, ARCANE -> {
                    p.vx *= (1.0f - Math.min(1.0f, d * 4.0f));
                    p.vy *= (1.0f - Math.min(1.0f, d * 2.5f));
                    p.vy -= 6.0f * d;
                }
            }
        }
    }

    private static void spawnEmber(float x, float y, int rgb, boolean frenzy) {
        float vx = (RNG.nextFloat() - 0.5f) * (frenzy ? 14.0f : 6.0f);
        float vy = frenzy ? (-18.0f - RNG.nextFloat() * 14.0f) : (-9.0f - RNG.nextFloat() * 7.0f);
        float life = frenzy ? (0.30f + RNG.nextFloat() * 0.25f) : (0.38f + RNG.nextFloat() * 0.28f);
        int size = (frenzy && RNG.nextFloat() < 0.25f) ? 2 : 1;
        spawnOne(x, y, vx, vy, life, rgb, size, ParticleStyle.EMBER);
    }

    private static int pickRageColor() {
        return switch (RNG.nextInt(3)) {
            case 0 -> 0xFFFF4500;
            case 1 -> 0xFFFF8C00;
            default -> 0xFFFFD54F;
        };
    }

    private static int pickFrenzyColor() {
        return switch (RNG.nextInt(5)) {
            case 0 -> 0xFFFF1744;
            case 1 -> 0xFFFF5722;
            case 2 -> 0xFFFFB300;
            case 3 -> 0xFFFFF59D;
            default -> 0xFFFFFFFF;
        };
    }

    private static void spawnBurst(float cx, float cy, int count, int colA, int colB,
                                   float minSpeed, float maxSpeed, float life, ParticleStyle style) {
        for (int i = 0; i < count; i++) {
            float ang = (float) ((Math.PI * 2.0 * i) / count + (RNG.nextFloat() - 0.5f) * 0.5f);
            float spd = minSpeed + RNG.nextFloat() * (maxSpeed - minSpeed);
            int col = (i % 2 == 0) ? colA : colB;
            spawnOne(cx, cy, (float) Math.cos(ang) * spd, (float) Math.sin(ang) * spd - 6.0f,
                    life * (0.75f + RNG.nextFloat() * 0.4f), col, 1, style);
        }
    }

    private static void spawnConverging(float cx, float cy, int count, int colA, int colB, float radius, float life) {
        for (int i = 0; i < count; i++) {
            float ang = (float) ((Math.PI * 2.0 * i) / count + RNG.nextFloat() * 0.3f);
            float sx = cx + (float) Math.cos(ang) * radius;
            float sy = cy + (float) Math.sin(ang) * radius;
            float vx = (cx - sx) / Math.max(0.1f, life);
            float vy = (cy - sy) / Math.max(0.1f, life);
            spawnOne(sx, sy, vx, vy, life, (i % 2 == 0) ? colA : colB, 1, ParticleStyle.ARCANE);
        }
    }

    private static void spawnOne(float x, float y, float vx, float vy, float life, int rgb, int size, ParticleStyle style) {
        for (HudParticle p : PARTICLES) {
            if (p.life <= 0.0f) {
                p.x = x;
                p.y = y;
                p.vx = vx;
                p.vy = vy;
                p.life = life;
                p.maxLife = life;
                p.rgb = rgb;
                p.size = size;
                p.style = style;
                p.phase = RNG.nextFloat() * 6.283f;
                return;
            }
        }
    }

    private enum ParticleStyle {
        EMBER, SPARKLE, ARCANE, LEAF, RISING, SPARK
    }

    private static final class HudParticle {
        float x, y, vx, vy;
        float life, maxLife;
        int rgb;
        int size = 1;
        float phase;
        ParticleStyle style = ParticleStyle.RISING;
    }
}
