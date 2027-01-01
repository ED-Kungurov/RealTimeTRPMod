package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.WildShapeFormRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ClientWildShapeRenderer {

    private static final Map<String, Entity> ENTITY_CACHE = new HashMap<>();

    public static void resetEntityCache() {
        ENTITY_CACHE.clear();
        ClientMorphAnimationManager.reset();
    }

    public static Entity getOrCreateCachedMob(Level level, Player player, String shapeId) {
        if (level == null || player == null || shapeId == null || shapeId.isEmpty()) {
            return null;
        }
        String cacheKey = player.getUUID() + ":" + shapeId;
        Entity mob = ENTITY_CACHE.get(cacheKey);
        if (mob == null || mob.level() != level) {
            WildShapeFormRegistry.FormInfo form = WildShapeFormRegistry.getForm(shapeId);
            if (form != null) {
                mob = form.entityType().create(level);
                if (mob != null) {
                    ENTITY_CACHE.put(cacheKey, mob);
                }
            }
        }
        return mob;
    }

    public static Entity getGuardianDummy() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        return ENTITY_CACHE.get(mc.player.getUUID() + ":guardian");
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        var model = event.getRenderer().getModel();

        // Reset visibility to defaults first
        model.body.visible = true;
        model.leftArm.visible = true;
        model.rightArm.visible = true;
        model.leftLeg.visible = true;
        model.rightLeg.visible = true;
        model.leftPants.visible = true;
        model.rightPants.visible = true;
        model.leftSleeve.visible = true;
        model.rightSleeve.visible = true;
        model.jacket.visible = true;
        model.head.visible = true;
        model.hat.visible = true;

        if (player.getPersistentData().contains("GaseousFormExpiry") || player.getPersistentData().getInt("GaseousFormActive") > 0) {
            model.body.visible = false;
            model.leftArm.visible = false;
            model.rightArm.visible = false;
            model.leftLeg.visible = false;
            model.rightLeg.visible = false;
            model.leftPants.visible = false;
            model.rightPants.visible = false;
            model.leftSleeve.visible = false;
            model.rightSleeve.visible = false;
            model.jacket.visible = false;
        }

        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        // Алгоритмическая анимация превращения (работает для всех форм Wild Shape, Polymorph и возврата в игрока).
        ClientMorphAnimationManager.MorphFrame morphFrame =
                ClientMorphAnimationManager.sampleForRender(player, activeShape);
        if (morphFrame != null) {
            if (morphFrame.renderShape().isEmpty()) {
                event.getPoseStack().pushPose();
                ClientMorphAnimationManager.applyMorphTransform(event.getPoseStack(), morphFrame);
                ClientMorphAnimationManager.markPlayerPosePushed(player.getUUID(), morphFrame);
                return;
            }
            WildShapeFormRegistry.FormInfo morphForm = WildShapeFormRegistry.getForm(morphFrame.renderShape());
            if (morphForm != null) {
                event.setCanceled(true);
                renderMorphedMob(event, player, morphFrame.renderShape(), morphFrame);
                return;
            }
        }

        if (activeShape.isEmpty()) return;

        WildShapeFormRegistry.FormInfo form = WildShapeFormRegistry.getForm(activeShape);
        if (form == null) return;

        event.setCanceled(true);
        renderMorphedMob(event, player, activeShape, null);
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        Player player = event.getEntity();
        ClientMorphAnimationManager.MorphFrame morphFrame =
                ClientMorphAnimationManager.consumePushedPlayerPose(player.getUUID());
        if (morphFrame != null) {
            event.getPoseStack().popPose();
            ClientMorphAnimationManager.renderMorphVortexShell(
                    event.getPoseStack(), event.getMultiBufferSource(), morphFrame);
        }
    }

    private static void renderMorphedMob(
            RenderPlayerEvent.Pre event,
            Player player,
            String activeShape,
            ClientMorphAnimationManager.MorphFrame morphFrame) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        // ФИКС БАГА: entityCache хранил только ключ activeShape, из-за чего в мультиплеере игроки затирали дикие облики друг друга.
        Entity mob = getOrCreateCachedMob(mc.level, player, activeShape);
        if (mob == null) return;

        if ("slime".equals(activeShape) && mob instanceof Slime slime) {
            int stage = player.getPersistentData().getInt("SlimeStage");
            int size = (stage == 0) ? 4 : (stage == 1) ? 2 : 1;
            slime.setSize(size, true);
        } else if ("polar_bear".equals(activeShape) && mob instanceof PolarBear bear) {
            bear.setStanding(player.swingTime > 0);
        } else if ("sheep".equals(activeShape) && mob instanceof Sheep sheep) {
            // ФИКС БАГА: Цвет шерсти овцы при Превращении отображался белым независимо от потраченной шерсти.
            // ПРИЧИНА СБОЯ: На клиенте отсутствовало сопоставление цвета с сохраненным NBT/синхронизированным полем.
            // РЕШЕНИЕ: Считываем цвет из NBT-тега PolymorphColor (переданного сервером через SlimeStage) и применяем к овце.
            int colorId = player.getPersistentData().getInt("PolymorphColor");
            sheep.setColor(DyeColor.byId(colorId));
        }

        mob.xo = player.xo;
        mob.yo = player.yo;
        mob.zo = player.zo;
        if (mob instanceof LivingEntity le) {
            le.xOld = player.xOld;
            le.yOld = player.yOld;
            le.zOld = player.zOld;
        }
        mob.setPos(player.getX(), player.getY(), player.getZ());
        mob.setYRot(player.getYRot());
        if ("goat".equals(activeShape)) {
            mob.setXRot(Math.max(-20.0f, Math.min(20.0f, player.getXRot())));
        } else {
            mob.setXRot(player.getXRot());
        }
        mob.tickCount = player.tickCount;

        if (mob instanceof LivingEntity le) {
            if ("goat".equals(activeShape)) {
                float yawDiff = Mth.wrapDegrees(player.yHeadRot - player.yBodyRot);
                yawDiff = Math.max(-35.0f, Math.min(35.0f, yawDiff));
                le.yHeadRot = player.yBodyRot + yawDiff;
                le.yHeadRotO = player.yBodyRotO + yawDiff;
                le.setXRot(Math.max(-20.0f, Math.min(20.0f, player.getXRot())));
                le.xRotO = Math.max(-20.0f, Math.min(20.0f, player.xRotO));
            } else {
                le.yHeadRot = player.yHeadRot;
                le.yHeadRotO = player.yHeadRotO;
                le.xRotO = player.xRotO;
            }
            le.yBodyRot = player.yBodyRot;
            le.yBodyRotO = player.yBodyRotO;
            le.yRotO = player.yRotO;
            le.walkAnimation.speedOld = player.walkAnimation.speedOld;
            le.walkAnimation.speed = player.walkAnimation.speed;
            le.walkAnimation.position = player.walkAnimation.position;
            le.swingTime = player.swingTime;
            le.swinging = player.swinging;
            le.setDeltaMovement(player.getDeltaMovement());

            // Фикс: репликация анимации на основе тиков, чтобы предотвратить дергание при высоком FPS
            int lastTick = le.getPersistentData().getInt("ClientLastTick");
            boolean isNewTick = player.tickCount != lastTick;
            if (isNewTick) {
                le.getPersistentData().putInt("ClientLastTick", player.tickCount);
            }

            if (le instanceof Slime slime && isNewTick) {
                slime.oSquish = slime.squish;
                slime.squish = slime.squish + (slime.targetSquish - slime.squish) * 0.5F;
                slime.targetSquish *= 0.6F;
                boolean wasOnGround = slime.getPersistentData().getBoolean("ClientWasOnGround");
                boolean isOnGround = player.onGround();
                if (isOnGround && !wasOnGround) {
                    slime.targetSquish = -0.5F;
                } else if (!isOnGround && wasOnGround) {
                    slime.targetSquish = 1.0F;
                }
                slime.getPersistentData().putBoolean("ClientWasOnGround", isOnGround);
            }

            // Фикс заторможенного возвращения в обычное состояние (slideBack) и наложения анимаций Бриза.
            // БАГФИКС: При удержании Пробела в воздухе анимация прыжка Бриза не начиналась повторно после приземления.
            // ПРИЧИНА: Переход 2 -> 0 -> 1 происходил в одном тике, поэтому ветка остановки (else) не выполнялась,
            // а longJump.startIfStopped() игнорировал уже запущенный с прошлого прыжка клип.
            if (le instanceof Breeze breeze) {
                int breezeJumpStatus = player.getPersistentData().getInt("BreezeJumpStatus");
                int prevJumpStatus = breeze.getPersistentData().getInt("ClientLastBreezeJumpStatus");
                if (breezeJumpStatus == 1) {
                    if (prevJumpStatus != 1) {
                        breeze.longJump.start(breeze.tickCount);
                    } else {
                        breeze.longJump.startIfStopped(breeze.tickCount);
                    }
                    breeze.slide.stop();
                    breeze.slideBack.stop();
                } else if (breezeJumpStatus == 2) {
                    breeze.longJump.startIfStopped(breeze.tickCount);
                    breeze.slide.stop();
                    breeze.slideBack.stop();
                } else {
                    breeze.longJump.stop();
                    boolean isMoving = player.getDeltaMovement().horizontalDistanceSqr() > 0.002;
                    if (isMoving) {
                        breeze.slide.startIfStopped(breeze.tickCount);
                        breeze.slideBack.stop();
                    } else if (breeze.slide.isStarted()) {
                        breeze.slideBack.start(breeze.tickCount);
                        breeze.slide.stop();
                    }
                }
                breeze.getPersistentData().putInt("ClientLastBreezeJumpStatus", breezeJumpStatus);
            }

            if (le instanceof Parrot parrot && isNewTick) {
                parrot.oFlap = parrot.flap;
                parrot.oFlapSpeed = parrot.flapSpeed;
                boolean isAirborne = !player.onGround();
                parrot.flapSpeed = Mth.clamp(parrot.flapSpeed + (isAirborne ? 4.0F : -1.0F) * 0.3F, 0.0F, 1.0F);
                float flapping = parrot.getPersistentData().contains("ClientFlapping") ? parrot.getPersistentData().getFloat("ClientFlapping") : 1.0f;
                if (isAirborne && flapping < 1.0F) {
                    flapping = 1.0F;
                }
                flapping *= 0.9F;
                parrot.flap = parrot.flap + flapping * 2.0F;
                parrot.getPersistentData().putFloat("ClientFlapping", flapping);
            }

            if (le instanceof Armadillo armadillo) {
                boolean hunkered = player.getPersistentData().getBoolean("ArmadilloHunkered");
                armadillo.switchToState(hunkered ? Armadillo.ArmadilloState.SCARED : Armadillo.ArmadilloState.IDLE);
                armadillo.inStateTicks = (long) player.tickCount;
                armadillo.setupAnimationStates();
            }

            if (le instanceof Guardian guardian) {
                int targetId = player.getPersistentData().getInt("GuardianAttackTargetId");
                if (!player.getPersistentData().contains("GuardianAttackTargetId") || targetId == -1) {
                    targetId = -1;
                }
                guardian.setActiveAttackTarget(targetId != -1 ? targetId : 0);
                if (targetId != -1) {
                    int attackTicks = player.getPersistentData().getInt("GuardianAttackTicks");
                    guardian.clientSideAttackTime = Math.min(80, Math.max(0, (40 - attackTicks) * 2));
                } else {
                    guardian.clientSideAttackTime = 0;
                }
            }

            if (le instanceof Creeper creeper) {
                int fuse = ClientModEvents.creeperFuseTicks;
                creeper.swell = fuse;
                creeper.oldSwell = Math.max(0, fuse - 1);
                boolean isAttacking = mc.options.keyAttack.isDown();
                creeper.setSwellDir(isAttacking ? 1 : -1);
            }
        }

        if (morphFrame != null) {
            event.getPoseStack().pushPose();
            ClientMorphAnimationManager.applyMorphTransform(event.getPoseStack(), morphFrame);
            mc.getEntityRenderDispatcher().render(
                    mob,
                    0.0, 0.0, 0.0,
                    player.getYRot(),
                    event.getPartialTick(),
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight()
            );
            event.getPoseStack().popPose();
            ClientMorphAnimationManager.renderMorphVortexShell(
                    event.getPoseStack(), event.getMultiBufferSource(), morphFrame);
        } else {
            mc.getEntityRenderDispatcher().render(
                    mob,
                    0.0, 0.0, 0.0,
                    player.getYRot(),
                    event.getPartialTick(),
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight()
            );
        }
    }
}
