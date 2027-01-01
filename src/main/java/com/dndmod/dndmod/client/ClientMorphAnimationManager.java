package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Алгоритмический менеджер анимации превращения игрока в любого моба (Wild Shape / Polymorph).
 * Не требует заготовленных анимаций под каждую форму:
 * - автоматически считывает габариты (width, height) игрока и целевого моба;
 * - строит двухфазный squash-and-stretch с непрерывным оборотом 360° и подменой геометрии на t = 0.45;
 * - окружает фигуру процедурным вихревым коконом (RenderType.lightning()) и спиральными частицами;
 * - НЕ изменяет и НЕ трясёт камеру игрока (Camera Lock 0.0°).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientMorphAnimationManager {

    private static final float DURATION_SEC = 0.72F;
    private static final float SWAP_T = 0.45F;

    private static final Map<UUID, MorphState> STATES = new HashMap<>();
    private static final Set<UUID> PUSHED_PLAYER_POSES = new HashSet<>();
    private static final Map<UUID, MorphFrame> PUSHED_PLAYER_FRAMES = new HashMap<>();

    private ClientMorphAnimationManager() {
    }

    public record MorphFrame(
            String renderShape,
            float progress,
            float scaleX,
            float scaleY,
            float scaleZ,
            float spinDeg,
            float liftY,
            float cocoonWidth,
            float cocoonHeight,
            float shellAlpha,
            boolean arcanePalette
    ) {
    }

    private static final class MorphState {
        boolean initialized;
        String lastObservedShape = "";
        boolean morphing;
        String fromShape = "";
        String toShape = "";
        float elapsedSec;
        long lastRenderNanos;
        float fromW = 0.6F;
        float fromH = 1.8F;
        float toW = 0.6F;
        float toH = 1.8F;
        boolean arcanePalette;
        boolean midpointBurstSpawned;
    }

    public static void reset() {
        STATES.clear();
        PUSHED_PLAYER_POSES.clear();
        PUSHED_PLAYER_FRAMES.clear();
    }

    public static void markPlayerPosePushed(UUID playerId, MorphFrame frame) {
        PUSHED_PLAYER_POSES.add(playerId);
        PUSHED_PLAYER_FRAMES.put(playerId, frame);
    }

    public static MorphFrame consumePushedPlayerPose(UUID playerId) {
        if (!PUSHED_PLAYER_POSES.remove(playerId)) {
            return null;
        }
        return PUSHED_PLAYER_FRAMES.remove(playerId);
    }

    /**
     * Обновляет состояние и спавнит спиральные частицы даже в виде от 1-го лица
     * (где RenderPlayerEvent не вызывается для локального игрока).
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.isPaused()) {
            if (level == null && !STATES.isEmpty()) {
                reset();
            }
            return;
        }

        Set<UUID> seen = new HashSet<>();
        for (Player player : level.players()) {
            UUID id = player.getUUID();
            seen.add(id);
            String currentShape = player.getPersistentData().getString("ActiveWildShape");
            MorphState state = STATES.computeIfAbsent(id, k -> new MorphState());
            observeShapeChange(level, player, state, currentShape, true);

            if (state.morphing) {
                // БАГФИКС: В виде от 1-го лица RenderPlayerEvent не вызывается для локального игрока.
                // ПРИЧИНА: Без тикового продвижения elapsedSec анимация и спиральные частицы зависали на t=0.
                long now = System.nanoTime();
                if (state.lastRenderNanos == 0L || (now - state.lastRenderNanos) > 80_000_000L) {
                    state.elapsedSec += 0.05F;
                    state.lastRenderNanos = now;
                }
                float t = Mth.clamp(state.elapsedSec / DURATION_SEC, 0.0F, 1.0F);
                float curW = Mth.lerp(FpEasing.EASE_IN_OUT_SINE.eval(t), state.fromW, state.toW);
                float curH = Mth.lerp(FpEasing.EASE_IN_OUT_SINE.eval(t), state.fromH, state.toH);
                spawnSpiralParticles(level, player, curW, curH, t, state.arcanePalette);

                if (!state.midpointBurstSpawned && t >= SWAP_T) {
                    state.midpointBurstSpawned = true;
                    spawnMidpointBurst(level, player, curW, curH, state.arcanePalette);
                }
                if (t >= 1.0F) {
                    state.morphing = false;
                    state.lastRenderNanos = 0L;
                }
            }
        }

        Iterator<Map.Entry<UUID, MorphState>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            UUID id = it.next().getKey();
            if (!seen.contains(id)) {
                it.remove();
                PUSHED_PLAYER_POSES.remove(id);
                PUSHED_PLAYER_FRAMES.remove(id);
            }
        }
    }

    /**
     * Вызывается из ClientWildShapeRenderer.onRenderPlayerPre.
     * Возвращает null, если превращение сейчас не идёт.
     */
    public static MorphFrame sampleForRender(Player player, String currentShape) {
        Level level = player.level();
        UUID id = player.getUUID();
        MorphState state = STATES.computeIfAbsent(id, k -> new MorphState());
        observeShapeChange(level, player, state, currentShape, false);

        if (!state.morphing) {
            return null;
        }

        long now = System.nanoTime();
        if (state.lastRenderNanos != 0L) {
            float dt = (now - state.lastRenderNanos) / 1_000_000_000.0F;
            state.elapsedSec += Mth.clamp(dt, 0.0F, 0.08F);
        }
        state.lastRenderNanos = now;

        float t = Mth.clamp(state.elapsedSec / DURATION_SEC, 0.0F, 1.0F);
        if (t >= 1.0F) {
            state.morphing = false;
            state.lastRenderNanos = 0L;
            return null;
        }

        float sizeEase = FpEasing.EASE_IN_OUT_SINE.eval(t);
        float cocoonW = Mth.lerp(sizeEase, state.fromW, state.toW);
        float cocoonH = Mth.lerp(sizeEase, state.fromH, state.toH);
        float shellAlpha = (float) Math.pow(Mth.clamp(Mth.sin(t * Mth.PI), 0.0F, 1.0F), 1.35);
        float liftY = 0.14F * Mth.sin(t * Mth.PI);

        String renderShape;
        float scaleX;
        float scaleY;
        float spinDeg;

        if (t < SWAP_T) {
            renderShape = state.fromShape;
            float uOut = t / SWAP_T;
            float eOut = FpEasing.EASE_IN_CUBIC.eval(uOut);
            float ratioXZ = Mth.clamp(state.toW / state.fromW, 0.35F, 2.35F);
            float ratioY = Mth.clamp(state.toH / state.fromH, 0.35F, 2.35F);
            float bulge = Mth.sin(uOut * Mth.PI);
            scaleX = Math.max(0.15F, Mth.lerp(eOut, 1.0F, ratioXZ * 0.76F) * (1.0F + bulge * 0.14F));
            scaleY = Math.max(0.15F, Mth.lerp(eOut, 1.0F, ratioY * 0.76F) * (1.0F - bulge * 0.12F));
            spinDeg = 180.0F * FpEasing.EASE_IN_QUAD.eval(uOut);
        } else {
            renderShape = state.toShape;
            float uIn = (t - SWAP_T) / (1.0F - SWAP_T);
            float eIn = FpEasing.EASE_OUT_BACK.eval(uIn);
            float invRatioXZ = Mth.clamp(state.fromW / state.toW, 0.35F, 2.35F);
            float invRatioY = Mth.clamp(state.fromH / state.toH, 0.35F, 2.35F);
            float settleWave = Mth.sin(uIn * Mth.PI) * (1.0F - uIn) * 0.10F;
            float clampedBack = Mth.clamp(eIn, 0.0F, 1.15F);
            scaleX = Math.max(0.15F, Mth.lerp(clampedBack, invRatioXZ * 0.76F, 1.0F) * (1.0F - settleWave));
            scaleY = Math.max(0.15F, Mth.lerp(clampedBack, invRatioY * 0.76F, 1.0F) * (1.0F + settleWave * 1.15F));
            // Непрерывное совпадение угла: +180° == -180° на стыке t = 0.45, затем возврат к 0°
            spinDeg = -180.0F * (1.0F - FpEasing.EASE_OUT_CUBIC.eval(uIn));
        }

        return new MorphFrame(
                renderShape, t, scaleX, scaleY, scaleX,
                spinDeg, liftY, cocoonW, cocoonH, shellAlpha, state.arcanePalette
        );
    }

    public static void applyMorphTransform(PoseStack poseStack, MorphFrame frame) {
        poseStack.translate(0.0F, frame.liftY(), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(frame.spinDeg()));
        poseStack.scale(frame.scaleX(), frame.scaleY(), frame.scaleZ());
    }

    /**
     * Процедурный 3D-кокон превращения: 3 встречных кольца + 4 восходящие спиральные ленты.
     */
    public static void renderMorphVortexShell(PoseStack poseStack, MultiBufferSource buffers, MorphFrame frame) {
        float alpha = Mth.clamp(frame.shellAlpha(), 0.0F, 1.0F);
        if (alpha <= 0.02F) {
            return;
        }

        int primaryRgb = frame.arcanePalette() ? 0xA875FF : 0x4BE08A;
        int accentRgb = frame.arcanePalette() ? 0xF5D87A : 0xD8FF9E;
        int pR = (primaryRgb >> 16) & 0xFF;
        int pG = (primaryRgb >> 8) & 0xFF;
        int pB = primaryRgb & 0xFF;
        int aR = (accentRgb >> 16) & 0xFF;
        int aG = (accentRgb >> 8) & 0xFF;
        int aB = accentRgb & 0xFF;

        float baseRadius = Math.max(0.45F, frame.cocoonWidth() * 0.68F + 0.14F);
        float height = Math.max(0.75F, frame.cocoonHeight() * 1.08F + 0.16F);
        float t = frame.progress();

        poseStack.pushPose();
        Matrix4f mat = poseStack.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());

        // 3 встречно вращающихся горизонтальных кольца
        int ringSegments = 18;
        for (int r = 0; r < 3; r++) {
            float yFrac = 0.22F + r * 0.28F;
            float ringY = height * yFrac + Mth.sin(t * Mth.TWO_PI * 1.5F + r * 2.1F) * 0.06F;
            float rad = baseRadius * (0.90F + 0.18F * Mth.sin(t * Mth.PI + r * 0.9F));
            float halfBand = 0.042F;
            float phase = t * Mth.TWO_PI * (r % 2 == 0 ? 1.8F : -2.2F) + r * 1.05F;
            int colR = (r == 1) ? aR : pR;
            int colG = (r == 1) ? aG : pG;
            int colB = (r == 1) ? aB : pB;
            int a = (int) (alpha * (r == 1 ? 190 : 165));

            for (int i = 0; i < ringSegments; i++) {
                float ang0 = phase + (i / (float) ringSegments) * Mth.TWO_PI;
                float ang1 = phase + ((i + 1) / (float) ringSegments) * Mth.TWO_PI;
                float x0 = Mth.cos(ang0) * rad;
                float z0 = Mth.sin(ang0) * rad;
                float x1 = Mth.cos(ang1) * rad;
                float z1 = Mth.sin(ang1) * rad;
                emitQuad(vc, mat,
                        x0, ringY - halfBand, z0,
                        x1, ringY - halfBand, z1,
                        x1, ringY + halfBand, z1,
                        x0, ringY + halfBand, z0,
                        colR, colG, colB, a);
            }
        }

        // 4 восходящие спиральные ленты вокруг силуэта
        int strandCount = 4;
        int strandSteps = 10;
        for (int s = 0; s < strandCount; s++) {
            float baseAng = s * (Mth.TWO_PI / strandCount) + t * Mth.TWO_PI * 1.65F;
            int colR = (s % 2 == 0) ? pR : aR;
            int colG = (s % 2 == 0) ? pG : aG;
            int colB = (s % 2 == 0) ? pB : aB;
            float halfWidth = 0.045F;

            for (int i = 0; i < strandSteps; i++) {
                float f0 = i / (float) strandSteps;
                float f1 = (i + 1) / (float) strandSteps;
                float y0 = f0 * height;
                float y1 = f1 * height;
                float r0 = baseRadius * (0.72F + 0.36F * Mth.sin(f0 * Mth.PI));
                float r1 = baseRadius * (0.72F + 0.36F * Mth.sin(f1 * Mth.PI));
                float ang0 = baseAng + f0 * Mth.PI * 1.65F;
                float ang1 = baseAng + f1 * Mth.PI * 1.65F;
                float x0 = Mth.cos(ang0) * r0;
                float z0 = Mth.sin(ang0) * r0;
                float x1 = Mth.cos(ang1) * r1;
                float z1 = Mth.sin(ang1) * r1;
                float tx0 = -Mth.sin(ang0) * halfWidth;
                float tz0 = Mth.cos(ang0) * halfWidth;
                float tx1 = -Mth.sin(ang1) * halfWidth;
                float tz1 = Mth.cos(ang1) * halfWidth;
                int a = (int) (alpha * 155 * Mth.sin(((f0 + f1) * 0.5F) * Mth.PI));
                if (a <= 4) {
                    continue;
                }
                emitQuad(vc, mat,
                        x0 - tx0, y0, z0 - tz0,
                        x0 + tx0, y0, z0 + tz0,
                        x1 + tx1, y1, z1 + tz1,
                        x1 - tx1, y1, z1 - tz1,
                        colR, colG, colB, a);
            }
        }

        poseStack.popPose();
    }

    private static void observeShapeChange(
            Level level, Player player, MorphState state, String currentShape, boolean fromTick) {
        if (!state.initialized) {
            state.initialized = true;
            state.lastObservedShape = currentShape;
            return;
        }
        if (currentShape.equals(state.lastObservedShape)) {
            return;
        }

        // Если форма сменилась прямо посреди анимации — стартуем от текущей видимой формы
        String prevVisible;
        if (state.morphing) {
            float prevT = Mth.clamp(state.elapsedSec / DURATION_SEC, 0.0F, 1.0F);
            prevVisible = (prevT < SWAP_T) ? state.fromShape : state.toShape;
        } else {
            prevVisible = state.lastObservedShape;
        }

        state.lastObservedShape = currentShape;
        state.fromShape = prevVisible;
        state.toShape = currentShape;
        state.morphing = true;
        state.elapsedSec = 0.0F;
        state.lastRenderNanos = System.nanoTime();
        state.midpointBurstSpawned = false;

        float[] fromDims = measureDimensions(level, player, prevVisible);
        float[] toDims = measureDimensions(level, player, currentShape);
        state.fromW = fromDims[0];
        state.fromH = fromDims[1];
        state.toW = toDims[0];
        state.toH = toDims[1];

        state.arcanePalette = "sheep".equals(currentShape)
                || "sheep".equals(prevVisible)
                || player.getPersistentData().contains("PolymorphCaster");

        if (fromTick) {
            level.playLocalSound(
                    player.getX(), player.getY() + state.toH * 0.5, player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                    0.55F, currentShape.isEmpty() ? 0.85F : 1.25F, false
            );
        }
    }

    private static float[] measureDimensions(Level level, Player player, String shapeId) {
        if (shapeId == null || shapeId.isEmpty()) {
            EntityDimensions d = player.getDimensions(Pose.STANDING);
            return new float[]{Math.max(0.28F, d.width()), Math.max(0.28F, d.height())};
        }
        Entity mob = ClientWildShapeRenderer.getOrCreateCachedMob(level, player, shapeId);
        if (mob != null) {
            return new float[]{Math.max(0.28F, mob.getBbWidth()), Math.max(0.28F, mob.getBbHeight())};
        }
        return new float[]{0.6F, 1.8F};
    }

    private static void spawnSpiralParticles(
            Level level, Player player, float curW, float curH, float t, boolean arcane) {
        ParticleOptions pMain = arcane ? ParticleTypes.ENCHANT : ParticleTypes.HAPPY_VILLAGER;
        ParticleOptions pSoft = arcane ? ParticleTypes.WITCH : ParticleTypes.SPORE_BLOSSOM_AIR;
        double rad = Math.max(0.45, curW * 0.72 + 0.12);
        for (int i = 0; i < 2; i++) {
            double ang = t * Mth.TWO_PI * 2.4 + i * Math.PI;
            double px = player.getX() + Math.cos(ang) * rad;
            double pz = player.getZ() + Math.sin(ang) * rad;
            double py = player.getY() + (t * curH) + (i * 0.18);
            level.addParticle(i == 0 ? pMain : pSoft, px, py, pz, 0.0, 0.04, 0.0);
        }
    }

    private static void spawnMidpointBurst(
            Level level, Player player, float curW, float curH, boolean arcane) {
        ParticleOptions burst = arcane ? ParticleTypes.END_ROD : ParticleTypes.POOF;
        double cy = player.getY() + curH * 0.45;
        double spread = Math.max(0.35, curW * 0.55);
        for (int i = 0; i < 10; i++) {
            double ang = (i / 10.0) * Mth.TWO_PI;
            level.addParticle(
                    burst,
                    player.getX() + Math.cos(ang) * spread * 0.35,
                    cy,
                    player.getZ() + Math.sin(ang) * spread * 0.35,
                    Math.cos(ang) * 0.08,
                    0.03 + (i % 3) * 0.02,
                    Math.sin(ang) * 0.08
            );
        }
    }

    private static void emitQuad(
            VertexConsumer vc, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
    }
}
