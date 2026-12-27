package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.effect.ModEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ClientWorldRenderHandler {

    // Исправление бага: лазерная атака Стража не отображалась от первого лица.
    // Причина: в первом лице игрок не рендерится через RenderPlayerEvent.Pre,
    // из-за чего фиктивная модель Стража и её лазер не рисовались вовсе.
    // Решение: принудительно запускаем рендер Стража на этапе AFTER_ENTITIES,
    // а саму модель скрываем в миксине, оставляя видимым только луч лазера.
    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            ClientSpellAoEPreviewRenderer.render(event);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.options.getCameraType().isFirstPerson()) {
            String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
            if ("guardian".equals(activeShape)) {
                Entity mob = ClientWildShapeRenderer.getOrCreateCachedMob(mc.level, mc.player, "guardian");
                if (mob != null) {
                    mob.xo = mc.player.xo;
                    mob.yo = mc.player.yo;
                    mob.zo = mc.player.zo;
                    if (mob instanceof LivingEntity le) {
                        le.xOld = mc.player.xOld;
                        le.yOld = mc.player.yOld;
                        le.zOld = mc.player.zOld;

                        le.yHeadRot = mc.player.yHeadRot;
                        le.yHeadRotO = mc.player.yHeadRotO;
                        le.xRotO = mc.player.xRotO;
                        le.yBodyRot = mc.player.yBodyRot;
                        le.yBodyRotO = mc.player.yBodyRotO;
                        le.yRotO = mc.player.yRotO;

                        int targetId = mc.player.getPersistentData().getInt("GuardianAttackTargetId");
                        if (!mc.player.getPersistentData().contains("GuardianAttackTargetId") || targetId == -1) {
                            targetId = -1;
                        }

                        if (le instanceof Guardian guardian) {
                            guardian.setActiveAttackTarget(targetId != -1 ? targetId : 0);
                            if (targetId != -1) {
                                int attackTicks = mc.player.getPersistentData().getInt("GuardianAttackTicks");
                                guardian.clientSideAttackTime = Math.min(80, Math.max(0, (40 - attackTicks) * 2));
                            } else {
                                guardian.clientSideAttackTime = 0;
                            }
                        }
                    }
                    mob.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
                    mob.setYRot(mc.player.getYRot());
                    mob.setXRot(mc.player.getXRot());
                    mob.tickCount = mc.player.tickCount;

                    double x = mc.player.getX() - event.getCamera().getPosition().x;
                    double y = mc.player.getY() - event.getCamera().getPosition().y;
                    double z = mc.player.getZ() - event.getCamera().getPosition().z;

                    float partialTicks = event.getPartialTick().getGameTimeDeltaTicks();
                    mc.getEntityRenderDispatcher().render(
                            mob,
                            x, y, z,
                            mc.player.getYRot(),
                            partialTicks,
                            event.getPoseStack(),
                            mc.renderBuffers().bufferSource(),
                            mc.getEntityRenderDispatcher().getPackedLightCoords(mob, partialTicks)
                    );
                }
            }
        }

        if (mc.level == null) return;

        // Render paralyzed lines around affected entities
        double camX = event.getCamera().getPosition().x;
        double camY = event.getCamera().getPosition().y;
        double camZ = event.getCamera().getPosition().z;
        PoseStack poseStack = event.getPoseStack();
        float partialTicks = event.getPartialTick().getGameTimeDeltaTicks();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.hasEffect(ModEffects.PARALYZED)) {
                double x = living.getX() - camX;
                double y = living.getY() - camY;
                double z = living.getZ() - camZ;
                poseStack.pushPose();
                poseStack.translate(x, y, z);
                renderParalyzedLines(living, poseStack, partialTicks);
                poseStack.popPose();
            }
        }
    }

    private static void renderParalyzedLines(LivingEntity entity, PoseStack poseStack, float partialTicks) {
        float height = entity.getBbHeight();
        float radius = entity.getBbWidth() * 0.7f;
        if (radius < 0.3f) radius = 0.3f;
        int numLines = 8;
        float w = 0.02f;

        Matrix4f matrix = poseStack.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        long time = entity.tickCount;
        float animTime = (float) (time + partialTicks) * 0.15f;

        for (int i = 0; i < numLines; i++) {
            double theta = i * (2.0 * Math.PI / numLines);
            float dx = (float) (radius * Math.cos(theta));
            float dz = (float) (radius * Math.sin(theta));
            float nx = -dz / radius;
            float nz = dx / radius;

            int segments = 6;
            for (int s = 0; s < segments; s++) {
                float y1 = height * ((float) s / segments);
                float y2 = height * ((float) (s + 1) / segments);

                float midY = (y1 + y2) * 0.5f;
                float wave = (float) Math.sin(midY * 3.0f - animTime + i * 1.5f);
                float alpha = Math.max(0.0f, Math.min(0.45f, 0.15f + 0.25f * wave));

                float fade1 = (float) Math.sin((y1 / height) * Math.PI);
                float fade2 = (float) Math.sin((y2 / height) * Math.PI);
                float a1 = alpha * fade1;
                float a2 = alpha * fade2;

                float r = 1.0f;
                float g = 0.7f;
                float b = 0.85f;

                builder.addVertex(matrix, dx - nx * w, y1, dz - nz * w).setColor(r, g, b, a1);
                builder.addVertex(matrix, dx + nx * w, y1, dz + nz * w).setColor(r, g, b, a1);
                builder.addVertex(matrix, dx + nx * w, y2, dz + nz * w).setColor(r, g, b, a2);
                builder.addVertex(matrix, dx - nx * w, y2, dz - nz * w).setColor(r, g, b, a2);
            }
        }

        BufferUploader.drawWithShader(builder.build());

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long elapsed = System.currentTimeMillis() - ClientModEvents.transitionStartTime;
        if (elapsed < ClientModEvents.transitionDurationMs) {
            double t = (double) elapsed / ClientModEvents.transitionDurationMs;
            double easedT = t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;

            double x = ClientModEvents.transitionStartX + (ClientModEvents.transitionEndX - ClientModEvents.transitionStartX) * easedT;
            double y = ClientModEvents.transitionStartY + (ClientModEvents.transitionEndY - ClientModEvents.transitionStartY) * easedT;
            double z = ClientModEvents.transitionStartZ + (ClientModEvents.transitionEndZ - ClientModEvents.transitionStartZ) * easedT;

            event.getCamera().setPosition(new Vec3(x, y, z));
        }

        Minecraft mc = Minecraft.getInstance();
        boolean isPetrified = mc.player != null && (mc.player.hasEffect(ModEffects.PETRIFIED) || mc.player.getPersistentData().contains("PetrifiedTicks"));
        if (mc.player != null && (mc.player.hasEffect(ModEffects.PARALYZED) || isPetrified)) {
            if (!mc.player.getPersistentData().contains("ParalyzedYaw")) {
                mc.player.getPersistentData().putFloat("ParalyzedYaw", mc.player.getYRot());
                mc.player.getPersistentData().putFloat("ParalyzedPitch", mc.player.getXRot());
            }
            float yaw = mc.player.getPersistentData().getFloat("ParalyzedYaw");
            float pitch = mc.player.getPersistentData().getFloat("ParalyzedPitch");
            event.setYaw(yaw);
            event.setPitch(pitch);
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || !entity.isAlive()) return;

        if (entity.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
            if (event.getRenderer() instanceof LivingEntityRenderer<?, ?> livingRenderer) {
                EntityModel<?> model = livingRenderer.getModel();
                if (model instanceof HeadedModel headedModel) {
                    PoseStack poseStack = event.getPoseStack();
                    poseStack.pushPose();
                    headedModel.getHead().translateAndRotate(poseStack);
                    poseStack.translate(0.0, -0.48, 0.0);

                    VertexConsumer consumer = event.getMultiBufferSource().getBuffer(
                            RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/block/iron_block.png"))
                    );

                    int light = event.getPackedLight();
                    int r = 220;
                    int g = 220;
                    int b = 220;
                    int a = 255;

                    drawBox(poseStack, consumer, -0.28125f, -0.0625f, 0.25f, 0.28125f, 0.0f, 0.28125f, r, g, b, a, light);
                    drawBox(poseStack, consumer, -0.28125f, -0.0625f, -0.28125f, 0.28125f, 0.0f, -0.25f, r, g, b, a, light);
                    drawBox(poseStack, consumer, 0.25f, -0.0625f, -0.28125f, 0.28125f, 0.0f, 0.28125f, r, g, b, a, light);
                    drawBox(poseStack, consumer, -0.28125f, -0.0625f, -0.28125f, -0.25f, 0.0f, 0.28125f, r, g, b, a, light);

                    drawBox(poseStack, consumer, 0.21875f, -0.1875f, 0.21875f, 0.28125f, 0.0f, 0.28125f, r, g, b, a, light);
                    drawBox(poseStack, consumer, -0.28125f, -0.1875f, 0.21875f, -0.21875f, 0.0f, 0.28125f, r, g, b, a, light);
                    drawBox(poseStack, consumer, 0.21875f, -0.1875f, -0.28125f, 0.28125f, 0.0f, -0.21875f, r, g, b, a, light);
                    drawBox(poseStack, consumer, -0.28125f, -0.1875f, -0.28125f, -0.21875f, 0.0f, -0.21875f, r, g, b, a, light);

                    drawBox(poseStack, consumer, -0.03125f, -0.15625f, 0.25f, 0.03125f, 0.0f, 0.28125f, r, g, b, a, light);
                    drawBox(poseStack, consumer, -0.03125f, -0.15625f, -0.28125f, 0.03125f, 0.0f, -0.25f, r, g, b, a, light);
                    drawBox(poseStack, consumer, 0.25f, -0.15625f, -0.03125f, 0.28125f, 0.0f, 0.03125f, r, g, b, a, light);
                    drawBox(poseStack, consumer, -0.28125f, -0.15625f, -0.03125f, -0.25f, 0.0f, 0.03125f, r, g, b, a, light);

                    poseStack.popPose();
                }
            }
        }
    }

    private static void drawBox(PoseStack poseStack, VertexConsumer consumer,
                                float xMin, float yMin, float zMin, float xMax, float yMax, float zMax,
                                int r, int g, int b, int a, int light) {
        Matrix4f mat = poseStack.last().pose();
        PoseStack.Pose pose = poseStack.last();

        vertex(consumer, mat, pose, xMin, yMin, zMax, 0, 0, 1, 0.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMin, zMax, 0, 0, 1, 1.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMax, zMax, 0, 0, 1, 1.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMax, zMax, 0, 0, 1, 0.0f, 0.0f, r, g, b, a, light);

        vertex(consumer, mat, pose, xMin, yMin, zMin, 0, 0, -1, 0.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMax, zMin, 0, 0, -1, 0.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMax, zMin, 0, 0, -1, 1.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMin, zMin, 0, 0, -1, 1.0f, 1.0f, r, g, b, a, light);

        vertex(consumer, mat, pose, xMin, yMin, zMin, -1, 0, 0, 0.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMin, zMax, -1, 0, 0, 1.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMax, zMax, -1, 0, 0, 1.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMax, zMin, -1, 0, 0, 0.0f, 0.0f, r, g, b, a, light);

        vertex(consumer, mat, pose, xMax, yMin, zMin, 1, 0, 0, 0.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMax, zMin, 1, 0, 0, 0.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMax, zMax, 1, 0, 0, 1.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMin, zMax, 1, 0, 0, 1.0f, 1.0f, r, g, b, a, light);

        vertex(consumer, mat, pose, xMin, yMax, zMin, 0, 1, 0, 0.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMax, zMax, 0, 1, 0, 0.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMax, zMax, 0, 1, 0, 1.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMax, zMin, 0, 1, 0, 1.0f, 0.0f, r, g, b, a, light);

        vertex(consumer, mat, pose, xMin, yMin, zMin, 0, -1, 0, 0.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMin, zMin, 0, -1, 0, 1.0f, 0.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMax, yMin, zMax, 0, -1, 0, 1.0f, 1.0f, r, g, b, a, light);
        vertex(consumer, mat, pose, xMin, yMin, zMax, 0, -1, 0, 0.0f, 1.0f, r, g, b, a, light);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f mat, PoseStack.Pose pose,
                               float x, float y, float z, float nx, float ny, float nz, float u, float v,
                               int r, int g, int b, int a, int light) {
        consumer.addVertex(mat, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setUv1(0, 0)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
