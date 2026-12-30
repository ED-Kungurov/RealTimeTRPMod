package com.dndmod.dndmod.entity;

import com.dndmod.dndmod.spell.SpellRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class TrickeryCloneEntity extends PathfinderMob {

    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID = 
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> OWNER_NAME = 
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> CONTROLLED_BY_PLAYER = 
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> REPLICATE_MOVEMENT_DATA = 
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> REPLICATE_Y_HEAD_ROT_DATA = 
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> REPLICATE_Y_BODY_ROT_DATA = 
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    // ФИКС БАГА: Клон при первом спавне видно стоял в стандартной позе несколько кадров до начала анимации.
    // ПРИЧИНА СБОЯ 1: walkAnimation — клиентское поле, не синхронизируется с пакетом спавна.
    // ПРИЧИНА СБОЯ 2: DeltaMovement на клиенте всегда Vec3.ZERO при первом рендере — инерции нет.
    // ПРИЧИНА СБОЯ 3: Даже если передать speed/position, ванильный LivingEntity.tick() сбрасывает walkAnimation каждый тик.
    // РЕШЕНИЕ: SPAWN_ANIM_SPEED/POSITION/COUNTER — начальные значения анимации, передаются вместе с пакетом спавна.
    //   COUNTER хранит обратный отсчёт тиков принудительного применения анимации (пока физика не разгонится).
    //   SPAWN_DELTA_X/Y/Z — начальный вектор скорости (инерция прыжка), тоже передаётся с пакетом спавна.
    private static final EntityDataAccessor<Float> SPAWN_ANIM_SPEED =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPAWN_ANIM_POSITION =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SPAWN_ANIM_COUNTER =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SPAWN_DELTA_X =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPAWN_DELTA_Y =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPAWN_DELTA_Z =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> MISLEAD_INVISIBLE_BODY =
            SynchedEntityData.defineId(TrickeryCloneEntity.class, EntityDataSerializers.BOOLEAN);

    /** Клиентский коллбэк (устанавливается в ClientMisleadController), чтобы пакеты сервера не дёргали камеру. */
    public static java.util.function.IntPredicate clientLocalMisleadControlCheck = id -> false;

    private boolean isMisleadClone = false;
    private boolean replicateMovement = false;
    private float replicateXxa = 0.0F;
    private float replicateZza = 0.0F;
    private boolean replicateJumping = false;
    private boolean replicateSprinting = false;
    private boolean replicateSneaking = false;
    private float replicateYRot = 0.0F;
    private float replicateXRot = 0.0F;
    private float replicateYHeadRot = 0.0F;
    private float replicateYBodyRot = 0.0F;
    private boolean replicateSwimming = false;

    // Поля прямого управления невидимым телом в бесшовном режиме Mislead
    private boolean bodyActivelyControlled = false;
    private float bodyInputForward = 0.0F;
    private float bodyInputStrafe = 0.0F;
    private boolean bodyInputJumping = false;
    private boolean bodyInputSprinting = false;
    private boolean bodyInputSneaking = false;
    private float bodyInputYaw = 0.0F;
    private float bodyInputPitch = 0.0F;

    public static void captureAndSetReplicateMovement(ServerPlayer player, TrickeryCloneEntity clone) {
        float xxa = 0.0F;
        float zza = 0.0F;
        boolean jumping = false;
        boolean isSprinting = false;
        boolean isSneaking = false;
        boolean isSwimming = false;

        float yaw = player.getYRot();
        float pitch = player.getXRot();
        float headYaw = player.getYHeadRot();
        float bodyYaw = player.yBodyRot;

        // ФИКС БАГА: Клон бегал с аномальной скоростью стрелы, игнорировал шаг/приседание и не бежал без прыжков.
        // ПРИЧИНА СБОЯ: На сервере player.getDeltaMovement() часто сбрасывается в 0, из-за чего вводы xxa/zza не считывались.
        // РЕШЕНИЕ: Вводы считываются на клиенте и передаются через NBT CastSpellPacket. Ветка fallback через getDeltaMovement удалена,
        //   так как давала неверные значения (не учитывала ванильный коэффициент 0.7F для обычной ходьбы).
        if (player.getPersistentData().contains("MisleadCastXxa")) {
            xxa = player.getPersistentData().getFloat("MisleadCastXxa");
            zza = player.getPersistentData().getFloat("MisleadCastZza");
            jumping = player.getPersistentData().getBoolean("MisleadCastJumping");
            isSprinting = player.getPersistentData().getBoolean("MisleadCastSprinting");
            isSneaking = player.getPersistentData().getBoolean("MisleadCastSneaking");
            isSwimming = player.getPersistentData().getBoolean("MisleadCastSwimming");
        }
        
        clone.setReplicateMovement(true, xxa, zza, jumping, isSprinting, isSneaking, isSwimming, yaw, pitch, headYaw, bodyYaw);
    }

    public boolean isMisleadClone() {
        return this.isMisleadClone;
    }

    public void setMisleadClone(boolean val) {
        this.isMisleadClone = val;
    }

    public boolean isMisleadInvisibleBody() {
        return this.entityData.get(MISLEAD_INVISIBLE_BODY);
    }

    public void setMisleadInvisibleBody(boolean val) {
        this.entityData.set(MISLEAD_INVISIBLE_BODY, val);
    }

    public void setBodyActivelyControlled(boolean controlled) {
        this.bodyActivelyControlled = controlled;
        if (!controlled) {
            this.bodyInputForward = 0.0F;
            this.bodyInputStrafe = 0.0F;
            this.bodyInputJumping = false;
            this.bodyInputSprinting = false;
            this.bodyInputSneaking = false;
            this.setSprinting(false);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        // ФИКС БАГА РАББЕРБЭНДИНГА КАМЕРЫ (Mislead): для локально управляемого невидимого тела
        // сохраняем текущие клиентские углы обзора вместо устаревших серверных.
        if (this.level().isClientSide() && clientLocalMisleadControlCheck.test(this.getId())) {
            super.lerpTo(x, y, z, this.getYRot(), this.getXRot(), steps);
            return;
        }
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    @Override
    public void lerpHeadTo(float yRot, int steps) {
        if (this.level().isClientSide() && clientLocalMisleadControlCheck.test(this.getId())) {
            return;
        }
        super.lerpHeadTo(yRot, steps);
    }

    public void setReplicateMovement(boolean rep, float xxa, float zza, boolean jump, boolean sprint, boolean sneak, boolean swim, float yRot, float xRot, float yHeadRot, float yBodyRot) {
        this.replicateMovement = rep;
        this.replicateXxa = xxa;
        this.replicateZza = zza;
        this.replicateJumping = jump;
        this.replicateSprinting = sprint;
        this.replicateSneaking = sneak;
        this.replicateSwimming = swim;
        this.replicateYRot = yRot;
        this.replicateXRot = xRot;
        this.replicateYHeadRot = yHeadRot;
        this.replicateYBodyRot = yBodyRot;
        this.setSprinting(sprint);
        this.setShiftKeyDown(sneak);
        this.setSwimming(swim);
        
        // Обновляем синхронизированные данные сущности (SynchedEntityData) для передачи на клиент.
        this.entityData.set(REPLICATE_MOVEMENT_DATA, rep);
        this.entityData.set(REPLICATE_Y_HEAD_ROT_DATA, yHeadRot);
        this.entityData.set(REPLICATE_Y_BODY_ROT_DATA, yBodyRot);
    }

    @Override
    public void tick() {
        // ФИКС БАГА: Оригинальное тело игрока («спящее» тело на исходной позиции) продолжало двигаться и бежать во время контроля клона.
        // ПРИЧИНА СБОЯ: Флаг replicateMovement продолжал действовать на клоне, даже когда он становился контролируемым телом игрока.
        // РЕШЕНИЕ: Добавлено условие !this.isControlledByPlayer(), запрещающее репликацию движения для оригинального спящего тела.
        if (!this.level().isClientSide()) {
            if (this.isMisleadInvisibleBody()) {
                if (this.bodyActivelyControlled) {
                    this.xxa = this.bodyInputStrafe;
                    this.zza = this.bodyInputForward;
                    this.jumping = this.bodyInputJumping;
                    this.setSprinting(this.bodyInputSprinting);
                    this.setShiftKeyDown(this.bodyInputSneaking);
                    this.setSwimming(this.isInWater() && this.bodyInputSprinting);
                    if (this.isSwimming()) {
                        this.setPose(net.minecraft.world.entity.Pose.SWIMMING);
                    } else if (this.bodyInputSneaking) {
                        this.setPose(net.minecraft.world.entity.Pose.CROUCHING);
                    } else {
                        this.setPose(net.minecraft.world.entity.Pose.STANDING);
                    }
                    this.setYRot(this.bodyInputYaw);
                    this.setXRot(this.bodyInputPitch);
                    this.setYHeadRot(this.bodyInputYaw);
                    this.yBodyRot = this.bodyInputYaw;
                    this.yBodyRotO = this.bodyInputYaw;
                    this.yHeadRotO = this.bodyInputYaw;
                    this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
                } else {
                    // Когда игрок вернулся в управление видимым двойником, невидимое тело стоит на месте под гравитацией
                    this.xxa = 0.0F;
                    this.zza = 0.0F;
                    this.jumping = false;
                    this.setSprinting(false);
                    Vec3 currentVel = this.getDeltaMovement();
                    this.setDeltaMovement(0.0, currentVel.y, 0.0);
                }
            } else if (this.isControlledByPlayer()) {
                // ФИКС БАГА: Под спящим телом игрока продолжали спавниться частицы бега, и оно не падало (висело в воздухе, не подвергаясь гравитации).
                // ПРИЧИНА СБОЯ: Принудительный сброс вектора скорости в Vec3.ZERO перетирал вертикальное ускорение свободного падения.
                // РЕШЕНИЕ: Обнуляем ТОЛЬКО горизонтальную составляющую скорости (X и Z), сохраняя текущую вертикальную скорость Y для работы гравитации. Также сбрасываем спринт для удаления частиц.
                this.xxa = 0.0F;
                this.zza = 0.0F;
                this.jumping = false;
                this.setSprinting(false);
                Vec3 currentVel = this.getDeltaMovement();
                this.setDeltaMovement(0.0, currentVel.y, 0.0);
            } else if (this.replicateMovement) {
                this.xxa = this.replicateXxa;
                this.zza = this.replicateZza;
                this.jumping = this.replicateJumping;
                
                // ФИКС БАГА: Клон не крался (приседал) и не сохранял состояние бега (спринта) из-за ванильного сброса в aiStep().
                // РЕШЕНИЕ: Принудительно устанавливаем и поддерживаем состояния sprinting, sneaking и позы (Pose) каждый тик.
                this.setSprinting(this.replicateSprinting);
                this.setShiftKeyDown(this.replicateSneaking);
                this.setSwimming(this.replicateSwimming);
                if (this.replicateSwimming) {
                    this.setPose(net.minecraft.world.entity.Pose.SWIMMING);
                } else if (this.replicateSneaking) {
                    this.setPose(net.minecraft.world.entity.Pose.CROUCHING);
                } else {
                    this.setPose(net.minecraft.world.entity.Pose.STANDING);
                }

                // ФИКС БАГА: У клона тело направлено всегда в ту же сторону что и голова по отношению к сторонам света, хотя у игрока это работает не так.
                // ПРИЧИНА СБОЯ: yBodyRot затиралась тем же значением replicateYRot, что и голова.
                // РЕШЕНИЕ: Синхронизируем тело и голову раздельно, используя сохраненные replicateYHeadRot и replicateYBodyRot.
                this.setYRot(this.replicateYRot);
                this.setXRot(this.replicateXRot);
                this.setYHeadRot(this.replicateYHeadRot);
                this.yBodyRot = this.replicateYBodyRot;
                this.yBodyRotO = this.replicateYBodyRot;
                this.yHeadRotO = this.replicateYHeadRot;

                // ФИКС БАГА: Скорость клона при беге была аномально высокой.
                // ПРИЧИНА СБОЯ: Скорость устанавливалась вручную через getAttributeBaseValue() * 1.3, хотя
                //   setSprinting(true) уже добавляет Sprint-модификатор к атрибуту MOVEMENT_SPEED через Entity.setSprinting().
                //   Итого: getAttributeValue() уже = base * 1.3, а мы ещё раз умножали на 1.3 → * 1.69 от нормы.
                // РЕШЕНИЕ: Просто используем getAttributeValue() — все модификаторы (бег, присяд, racial speed) уже учтены через атрибуты.
                this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));

            }

        }

        // ФИКС БАГА: Счётчик анимации декрементировался на клиенте — другие клиенты (наблюдатели) не видели уменьшения,
        //   анимация никогда не "отпускалась", а при первом серверном dirty-update счётчик прыгал обратно к 20.
        // ПРИЧИНА СБОЯ: entityData.set() на клиенте — локальная операция, не отправляется на сервер и другим клиентам.
        // РЕШЕНИЕ: Декрементируем на СЕРВЕРЕ — изменение автоматически рассылается всем клиентам как dirty-обновление.
        if (!this.level().isClientSide()) {
            int spawnCnt = this.entityData.get(SPAWN_ANIM_COUNTER);
            if (spawnCnt > 0) {
                this.entityData.set(SPAWN_ANIM_COUNTER, spawnCnt - 1);
            }
        }


        // ФИКС БАГА: Клон при обычном беге немного поворачивал тело в сторону движения.
        // ПРИЧИНА СБОЯ: Ванильный LivingEntity.tick() -> super.tick() пересчитывал yBodyRot по траектории, затирая наше значение.
        //   Предыдущее исправление выставляло углы ПОСЛЕ super.tick(), что было уже поздно.
        // РЕШЕНИЕ: Принудительно устанавливаем yBodyRot/yHeadRot ДО super.tick(), чтобы ванильный код начинал от правильных значений.

        if (this.level().isClientSide() && this.entityData.get(REPLICATE_MOVEMENT_DATA) && !this.entityData.get(CONTROLLED_BY_PLAYER)) {
            float yHead = this.entityData.get(REPLICATE_Y_HEAD_ROT_DATA);
            float yBody = this.entityData.get(REPLICATE_Y_BODY_ROT_DATA);
            this.setYHeadRot(yHead);
            this.yBodyRot = yBody;
            this.yBodyRotO = yBody;
            this.yHeadRotO = yHead;
        }

        super.tick();

        // Применяем принудительную коррекцию yBodyRot/yHeadRot ПОСЛЕ super.tick() тоже, на случай если super.tick() всё равно затёр.
        if (this.level().isClientSide()) {
            if (this.entityData.get(CONTROLLED_BY_PLAYER)) {
                this.setSprinting(false);
            } else if (this.entityData.get(REPLICATE_MOVEMENT_DATA)) {
                float yHead = this.entityData.get(REPLICATE_Y_HEAD_ROT_DATA);
                float yBody = this.entityData.get(REPLICATE_Y_BODY_ROT_DATA);
                this.setYHeadRot(yHead);
                this.yBodyRot = yBody;
                this.yBodyRotO = yBody;
                this.yHeadRotO = yHead;

                // ФИКС БАГА: Клон при спавне рендерился с нулевой анимацией ходьбы и без инерции прыжка.
                // ПРИЧИНА СБОЯ: walkAnimation и DeltaMovement — клиентские поля, не синхронизируются с пакетом спавна.
                //   Одиночное применение сбрасывалось ванильным LivingEntity.tick() в следующем же тике.
                // РЕШЕНИЕ: SPAWN_ANIM_COUNTER — счётчик (например 12 тиков = ~0.6 сек), в течение которых принудительно
                //   применяем начальные значения анимации и DeltaMovement. SPAWN_DELTA_X/Y/Z несут начальную инерцию.
                int counter = this.entityData.get(SPAWN_ANIM_COUNTER);
                if (counter > 0) {
                    float spawnSpeed = this.entityData.get(SPAWN_ANIM_SPEED);
                    float spawnPos   = this.entityData.get(SPAWN_ANIM_POSITION);
                    if (spawnSpeed != 0.0F) {
                        this.walkAnimation.setSpeed(spawnSpeed);
                        // Прогресс анимации нарастает по мере убывания счётчика (20 - counter тиков уже прошло)
                        this.walkAnimation.position(spawnPos + spawnSpeed * (20 - counter));
                    }
                    // Инерция прыжка: применяем только в первые несколько тиков
                    if (counter > 16) {
                        float dx = this.entityData.get(SPAWN_DELTA_X);
                        float dy = this.entityData.get(SPAWN_DELTA_Y);
                        float dz = this.entityData.get(SPAWN_DELTA_Z);
                        if (dx != 0.0F || dy != 0.0F || dz != 0.0F) {
                            this.setDeltaMovement(dx, dy, dz);
                        }
                    }
                    // Счётчик теперь декрементируется на СЕРВЕРЕ (не здесь) — мы только читаем.
                }
            }
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // ФИКС БАГА: Двойник не прыгал при воспроизведении движения, хотя прыжок был зажат при призыве. Также он автоматически подпрыгивал (всплывал) в воде.
        // ПРИЧИНА СБОЯ: В ванильном Mob.aiStep() сбрасывается флаг jumping в false до вызова LivingEntity.aiStep(), а также автоматически включается jumping при нахождении в воде.
        // РЕШЕНИЕ: Переопределяем флаг jumping сохраненным вводом игрока, чтобы прыжок происходил только тогда, когда игрок зажал пробел.
        if (!this.level().isClientSide() && this.isMisleadInvisibleBody() && this.bodyActivelyControlled) {
            this.jumping = this.bodyInputJumping;
            if (this.bodyInputJumping && this.onGround()) {
                this.jumpFromGround();
            }
        } else if (!this.level().isClientSide() && this.replicateMovement && !this.isControlledByPlayer()) {
            this.jumping = this.replicateJumping;
            if (this.replicateJumping && this.onGround()) {
                this.jumpFromGround();
            }
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        // ФИКС БАГА: Двойник от заклинания Фальшивый двойник (Mislead) не двигался (просто стоял на месте, хотя проигрывались частицы бега).
        // ПРИЧИНА СБОЯ: В Mob.aiStep() при отсутствии активной навигации/целей ИИ-контроллер автоматически сбрасывал xxa, zza и скорость перемещения (speedModifier) в 0.
        // РЕШЕНИЕ: Замещаем вектор движения travelVector нашими значениями replicateXxa/replicateZza, а также принудительно задаем скорость через setSpeed().
        if (!this.level().isClientSide() && this.isMisleadInvisibleBody()) {
            if (this.bodyActivelyControlled) {
                this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
                this.setYRot(this.bodyInputYaw);
                this.setXRot(this.bodyInputPitch);
                this.setYHeadRot(this.bodyInputYaw);
                this.yBodyRot = this.bodyInputYaw;
                if (this.isSwimming() && this.isInWater() && this.bodyInputForward > 0.0F) {
                    Vec3 currentVel = this.getDeltaMovement();
                    this.setDeltaMovement(currentVel.x, this.getLookAngle().y * 0.15D, currentVel.z);
                }
                travelVector = new Vec3(this.bodyInputStrafe, travelVector.y, this.bodyInputForward);
            } else {
                travelVector = new Vec3(0.0, travelVector.y, 0.0);
            }
            super.travel(travelVector);
            return;
        }
        if (!this.level().isClientSide() && this.replicateMovement && !this.isControlledByPlayer()) {
            // ФИКС БАГА: Скорость клона при спринте была ~в  1.69х больше игрока.
            // ПРИЧИНА СБОЯ: Тройное накопление спринт-модификатора:
            //   (1) createClone() записал player.getAttributeValue() уже включая Sprint*1.3
            //   (2) setSprinting(true) в setReplicateMovement() добавлял ещё *1.3 к MOVEMENT_SPEED атрибуту
            //   (3) Вручное умножение *1.3 здесь = итого *2.197
            // РЕШЕНИЕ: Просто используем getAttributeValue() — все модификаторы (бег через setSprinting, racial speed, longstrider)
            //   уже учтены атрибутом. Дополнительного ручного умножения не нужно.
            this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
            
            // Поддерживаем правильные раздельные углы поворота во время физического перемещения
            this.setYRot(this.replicateYRot);
            this.setXRot(this.replicateXRot);
            this.setYHeadRot(this.replicateYHeadRot);
            this.yBodyRot = this.replicateYBodyRot;
            
            // ФИКС БАГА: Клон плывет будто наверх, двигаясь вперед в воде.
            // ПРИЧИНА СБОЯ: Мобы не имеют логики перемещения по вертикали в зависимости от pitch (наклона камеры) при плавании в воде, в отличие от игроков, и автоматически всплывают.
            // РЕШЕНИЕ: Копируем игровую логику плавания по вертикали. Задаем Y-скорость на основе pitch (getLookAngle().y) при движении вперед.
            if (this.isSwimming() && this.isInWater()) {
                double lookY = this.getLookAngle().y;
                if (this.replicateZza > 0.0F) {
                    Vec3 currentVel = this.getDeltaMovement();
                    this.setDeltaMovement(currentVel.x, lookY * 0.15D, currentVel.z);
                }
            }
            
            travelVector = new Vec3(this.replicateXxa, travelVector.y, this.replicateZza);
        }
        super.travel(travelVector);
    }

    public TrickeryCloneEntity(EntityType<? extends PathfinderMob> type, net.minecraft.world.level.Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER_UUID, Optional.empty());
        builder.define(OWNER_NAME, "");
        builder.define(CONTROLLED_BY_PLAYER, false);
        builder.define(REPLICATE_MOVEMENT_DATA, false);
        builder.define(REPLICATE_Y_HEAD_ROT_DATA, 0.0F);
        builder.define(REPLICATE_Y_BODY_ROT_DATA, 0.0F);
        builder.define(SPAWN_ANIM_SPEED, 0.0F);
        builder.define(SPAWN_ANIM_POSITION, 0.0F);
        builder.define(SPAWN_ANIM_COUNTER, 0);
        builder.define(SPAWN_DELTA_X, 0.0F);
        builder.define(SPAWN_DELTA_Y, 0.0F);
        builder.define(SPAWN_DELTA_Z, 0.0F);
        builder.define(MISLEAD_INVISIBLE_BODY, false);
    }

    public Optional<UUID> getOwnerUuid() {
        return this.entityData.get(OWNER_UUID);
    }

    public void setOwnerUuid(Optional<UUID> uuid) {
        this.entityData.set(OWNER_UUID, uuid);
    }

    public String getOwnerName() {
        return this.entityData.get(OWNER_NAME);
    }

    public void setOwnerName(String name) {
        this.entityData.set(OWNER_NAME, name);
    }

    public boolean isControlledByPlayer() {
        return this.entityData.get(CONTROLLED_BY_PLAYER);
    }

    public void setControlledByPlayer(boolean controlled) {
        this.entityData.set(CONTROLLED_BY_PLAYER, controlled);
    }

    public Player getOwner() {
        return getOwnerUuid().map(uuid -> this.level().getPlayerByUUID(uuid)).orElse(null);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new TrickeryCloneMoveToEnemyGoal(this));
        this.goalSelector.addGoal(2, new TrickeryCloneStrollGoal(this, 1.0D));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)) {
            return super.hurt(source, amount);
        }
        if (!this.level().isClientSide() && source.getEntity() != this) {
            Player owner = getOwner();
            if (owner instanceof ServerPlayer serverOwner) {
                if (this.isMisleadInvisibleBody() || serverOwner.getPersistentData().getBoolean("IsControllingClone")) {
                    if (!this.isMisleadInvisibleBody()) {
                        removeCloneControl(serverOwner, true);
                    }
                    SpellRegistry.terminateConcentration(serverOwner);
                    serverOwner.hurt(source, amount);
                }
            }
        }
        return false;
    }

    // ФИКС БАГА: Иллюзия (клон) получала урон от лавы, огня, горения или атак и могла быть уничтожена,
    // а также проигрывала звуки получения урона и накладывала статус-эффекты.
    // ПРИЧИНА СБОЯ: Иллюзия наследовала стандартное поведение PathfinderMob, что делало её уязвимой.
    // РЕШЕНИЕ: Переопределены методы уязвимости/иммунитетов: клон неуязвим во всех случаях, кроме
    // тех, когда им управляет игрок (для передачи урона владельцу). Также отключены эффекты огня, замерзания и зелий.
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)) {
            return false;
        }
        Player owner = getOwner();
        if (owner instanceof ServerPlayer serverOwner) {
            if (this.isMisleadInvisibleBody() || serverOwner.getPersistentData().getBoolean("IsControllingClone")) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() { return false; }
    @Override
    public boolean shouldDropExperience() { return false; }
    @Override
    public boolean dampensVibrations() { return true; }
    @Override
    public boolean isSilent() { return true; }

    @Override
    public boolean isPushable() { return false; }
    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {}
    @Override
    public boolean canBeCollidedWith() { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        getOwnerUuid().ifPresent(uuid -> tag.putUUID("OwnerUuid", uuid));
        tag.putString("OwnerName", getOwnerName());
        tag.putBoolean("ControlledByPlayer", isControlledByPlayer());
        tag.putBoolean("IsMisleadClone", isMisleadClone);
        tag.putBoolean("MisleadInvisibleBody", isMisleadInvisibleBody());
        tag.putBoolean("ReplicateMovement", replicateMovement);
        tag.putFloat("ReplicateXxa", replicateXxa);
        tag.putFloat("ReplicateZza", replicateZza);
        tag.putBoolean("ReplicateJumping", replicateJumping);
        tag.putBoolean("ReplicateSprinting", replicateSprinting);
        tag.putBoolean("ReplicateSneaking", replicateSneaking);
        tag.putFloat("ReplicateYRot", replicateYRot);
        tag.putFloat("ReplicateXRot", replicateXRot);
        tag.putFloat("ReplicateYHeadRot", replicateYHeadRot);
        tag.putFloat("ReplicateYBodyRot", replicateYBodyRot);
        tag.putBoolean("ReplicateSwimming", replicateSwimming);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUuid")) {
            setOwnerUuid(Optional.of(tag.getUUID("OwnerUuid")));
        }
        setOwnerName(tag.getString("OwnerName"));
        setControlledByPlayer(tag.getBoolean("ControlledByPlayer"));
        this.isMisleadClone = tag.getBoolean("IsMisleadClone");
        this.setMisleadInvisibleBody(tag.getBoolean("MisleadInvisibleBody"));
        this.replicateMovement = tag.getBoolean("ReplicateMovement");
        this.replicateXxa = tag.getFloat("ReplicateXxa");
        this.replicateZza = tag.getFloat("ReplicateZza");
        this.replicateJumping = tag.getBoolean("ReplicateJumping");
        this.replicateSprinting = tag.getBoolean("ReplicateSprinting");
        this.replicateSneaking = tag.getBoolean("ReplicateSneaking");
        this.replicateYRot = tag.getFloat("ReplicateYRot");
        this.replicateXRot = tag.getFloat("ReplicateXRot");
        this.replicateYHeadRot = tag.getFloat("ReplicateYHeadRot");
        this.replicateYBodyRot = tag.getFloat("ReplicateYBodyRot");
        this.replicateSwimming = tag.getBoolean("ReplicateSwimming");
    }

    public static void createClone(ServerPlayer player) {
        createClone(player, false);
    }

    public static TrickeryCloneEntity createClone(ServerPlayer player, boolean spawnAtPlayer) {
        return createClone(player, spawnAtPlayer, false);
    }

    public static TrickeryCloneEntity createClone(ServerPlayer player, boolean spawnAtPlayer, boolean isMislead) {
        removeClone(player);

        TrickeryCloneEntity clone = new TrickeryCloneEntity(com.dndmod.dndmod.entity.ModEntities.TRICKERY_CLONE.get(), player.level());
        clone.setOwnerUuid(Optional.of(player.getUUID()));
        clone.setOwnerName(player.getName().getString());
        clone.setCustomName(player.getDisplayName());
        clone.setCustomNameVisible(true);

        Vec3 spawnPos;
        if (spawnAtPlayer) {
            spawnPos = player.position();
        } else {
            Vec3 eyePos = player.getEyePosition(1.0F);
            Vec3 lookVec = player.getLookAngle();
            Vec3 endPos = eyePos.add(lookVec.scale(15.0));
            net.minecraft.world.level.ClipContext clipContext = new net.minecraft.world.level.ClipContext(
                    eyePos, endPos,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    player
            );
            net.minecraft.world.phys.BlockHitResult hitResult = player.level().clip(clipContext);
            spawnPos = hitResult.getLocation();
            if (hitResult.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                spawnPos = spawnPos.subtract(lookVec.scale(0.5));
            }

            net.minecraft.world.level.ClipContext downContext = new net.minecraft.world.level.ClipContext(
                    spawnPos, spawnPos.add(0, -5, 0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    player
            );
            net.minecraft.world.phys.BlockHitResult downHit = player.level().clip(downContext);
            if (downHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                spawnPos = downHit.getLocation();
            }
        }

        clone.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot(), player.getXRot());
        clone.setPose(player.getPose());

        // ФИКС БАГА: Клон спавнился повернутым в дефолтную сторону света, игнорируя наклон и поворот головы игрока.
        // ПРИЧИНА СБОЯ: clone.moveTo() копирует только базовый YRot/XRot, но для отрисовки головы и тела мобов используются yHeadRot и yBodyRot.
        // РЕШЕНИЕ: Принудительно устанавливаем yHeadRot и yBodyRot клона в значения игрока.
        clone.setYHeadRot(player.getYHeadRot());
        clone.setYBodyRot(player.yBodyRot);

        // Copy player inventory / armor / weapons
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            clone.setItemSlot(slot, player.getItemBySlot(slot).copy());
            clone.setDropChance(slot, 0.0F);
        }

        // ФИКС БАГА: Клон спавнился в дефолтной позе стояния и «зависал» на месте перед стартом движения.
        // ПРИЧИНА СБОЯ: Скорость, вводы, состояние анимации и вектор движения задавались ПОСЛЕ добавления сущности в мир, из-за чего первый пакет спавна отправлялся клиентам с нулевой скоростью и дефолтной позой.
        // РЕШЕНИЕ: Настраиваем атрибуты скорости, репликацию движения, вектор текущей скорости (DeltaMovement) и прогресс анимации ДО вызова addFreshEntity.
        if (isMislead) {
            clone.setMisleadClone(true);
            // ФИКС БАГА: При спавне скорость клона при спринте была в 1.69х выше игрока.
            // ПРИЧИНА СБОЯ: setBaseValue(player.getAttributeValue()) — если игрок спринтует, getAttributeValue() уже включает *1.3.
            //   Затем setSprinting(true) добавляет к атрибуту клона ещё *1.3 = итого BASE_CLONE = player * 1.69.
            // РЕШЕНИЕ: Если игрок спринтует, делим на 1.3 чтобы записать значение БЕЗ спринта как BASE. setSprinting() сам добавит *1.3 потом.
            double playerSpeed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (player.isSprinting()) playerSpeed /= 1.3;
            clone.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(playerSpeed);
            captureAndSetReplicateMovement(player, clone);
            Vec3 playerDelta = player.getDeltaMovement();
            clone.setDeltaMovement(playerDelta);
            clone.walkAnimation.setSpeed(player.walkAnimation.speed());
            clone.walkAnimation.position(player.walkAnimation.position());
            // ФИКС БАГА: Сохраняем начальные значения анимации и инерции в SynchedEntityData ДО addFreshEntity.
            // Они уйдут клиентам ВМЕСТЕ с пакетом спавна (в отличие от отдельного SyncCloneAnimationPacket).
            // SPAWN_ANIM_COUNTER = 12 тиков (~0.6 сек) принудительного применения на клиенте.
            clone.entityData.set(SPAWN_ANIM_SPEED, player.walkAnimation.speed());
            clone.entityData.set(SPAWN_ANIM_POSITION, player.walkAnimation.position());
            // ФИКС БАГА: Счётчик увеличен до 20 тиков (~1 сек). Теперь декрементируется на сервере,
            //   чтобы все клиенты видели правильное значение через dirty-обновление SynchedEntityData.
            clone.entityData.set(SPAWN_ANIM_COUNTER, 20);
            clone.entityData.set(SPAWN_DELTA_X, (float) playerDelta.x);
            clone.entityData.set(SPAWN_DELTA_Y, (float) playerDelta.y);
            clone.entityData.set(SPAWN_DELTA_Z, (float) playerDelta.z);
            
            player.getPersistentData().putBoolean("IsControllingClone", false);
            
            // Синхронизируем состояние контроля с клиентом для корректного отображения HUD (по умолчанию игрок не управляет клоном при спавне)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncCloneControlPacket(
                    false, player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount()
            ));
        }

        player.level().addFreshEntity(clone);

        if (isMislead) {
            // ФИКС БАГА: Клон при спавне стоял без движения ног 0.3-0.5 секунды.
            // ПРИЧИНА СБОЯ: walkAnimation.speed и position не синхронизируются пакетом спавна моба.
            // РЕШЕНИЕ: Отправляем кастомный пакет SyncCloneAnimationPacket всем отслеживающим игрокам сразу после спавна.
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(clone,
                    new com.dndmod.dndmod.network.packet.SyncCloneAnimationPacket(
                            clone.getId(), player.walkAnimation.speed(), player.walkAnimation.position()
                    )
            );
        }

        player.getPersistentData().putUUID("ActiveTrickeryCloneUuid", clone.getUUID());
        player.getPersistentData().putInt("ActiveTrickeryCloneId", clone.getId());

        // ФИКС БАГА: При призыве иллюзорного двойника от заклинания Фальшивый двойник (Mislead)
        // проигрывались эффекты и звуки, выдававшие позицию иллюзии и игрока.
        // РЕШЕНИЕ: У звуков и частиц теперь стоит проверка (!spawnAtPlayer), чтобы при касте Mislead
        // (где spawnAtPlayer = true) эффекты не проигрывались.
        if (!spawnAtPlayer) {
            player.level().playSound(null, clone.getX(), clone.getY(), clone.getZ(),
                    net.minecraft.sounds.SoundEvents.ILLUSIONER_MIRROR_MOVE, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0F, 1.0F);

            if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                        clone.getX(), clone.getY() + 1.0, clone.getZ(),
                        30, 0.5, 0.5, 0.5, 0.1);
            }
        }

        return clone;
    }

    public static boolean isInMisleadSeamlessMode(ServerPlayer player) {
        return player != null
                && player.getPersistentData().getBoolean("MisleadSeamlessMode")
                && hasActiveClone(player);
    }

    /**
     * Создаёт невидимое тело игрока в бесшовном режиме Mislead:
     * реальный ServerPlayer остаётся видимым и без единого разрыва анимации продолжает бежать,
     * а камера и управление WASD+мышью переносятся на невидимую сущность TrickeryCloneEntity.
     */
    public static TrickeryCloneEntity createMisleadSeamlessBody(ServerPlayer player) {
        removeClone(player);

        TrickeryCloneEntity body = new TrickeryCloneEntity(com.dndmod.dndmod.entity.ModEntities.TRICKERY_CLONE.get(), player.level());
        body.setOwnerUuid(Optional.of(player.getUUID()));
        body.setOwnerName(player.getName().getString());
        body.setMisleadClone(true);
        body.setMisleadInvisibleBody(true);
        body.setInvisible(true);
        body.setCustomNameVisible(false);
        body.setBodyActivelyControlled(true);

        body.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        body.setYHeadRot(player.getYHeadRot());
        body.setYBodyRot(player.yBodyRot);
        body.setPose(player.getPose());
        body.bodyInputYaw = player.getYRot();
        body.bodyInputPitch = player.getXRot();

        double playerSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (player.isSprinting()) {
            playerSpeed /= 1.3;
        }
        var speedAttr = body.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.setBaseValue(playerSpeed);
        }
        body.setDeltaMovement(player.getDeltaMovement());

        player.level().addFreshEntity(body);

        CompoundTag nbt = player.getPersistentData();
        nbt.putUUID("ActiveTrickeryCloneUuid", body.getUUID());
        nbt.putInt("ActiveTrickeryCloneId", body.getId());
        nbt.putBoolean("MisleadSeamlessMode", true);
        nbt.putBoolean("MisleadControllingInvisible", true);
        nbt.putBoolean("IsControllingClone", true);
        nbt.putBoolean("MisleadInvisibilityActive", true);
        nbt.putBoolean("InvisibleBySpell", true);
        nbt.putString("InvisibilityCaster", player.getStringUUID());
        net.minecraft.nbt.ListTag targetList = new net.minecraft.nbt.ListTag();
        targetList.add(net.minecraft.nbt.StringTag.valueOf(body.getStringUUID()));
        nbt.put("InvisibilityTargets", targetList);

        float decoyXxa = nbt.getFloat("MisleadCastXxa");
        float decoyZza = nbt.getFloat("MisleadCastZza");
        boolean decoyJump = nbt.getBoolean("MisleadCastJumping");
        boolean decoySprint = nbt.getBoolean("MisleadCastSprinting");
        boolean decoySneak = nbt.getBoolean("MisleadCastSneaking");

        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket(
                        body.getId(), true, true,
                        decoyZza, decoyXxa, decoyJump, decoySprint, decoySneak
                ));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.dndmod.dndmod.network.packet.SyncCloneControlPacket(
                        true, player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount()
                ));

        return body;
    }

    public static void toggleMisleadSeamlessPerspective(ServerPlayer player) {
        if (!isInMisleadSeamlessMode(player)) {
            return;
        }
        CompoundTag nbt = player.getPersistentData();
        UUID bodyUuid = nbt.getUUID("ActiveTrickeryCloneUuid");
        net.minecraft.world.entity.Entity ent = player.serverLevel().getEntity(bodyUuid);
        if (!(ent instanceof TrickeryCloneEntity body) || !body.isAlive()) {
            return;
        }

        boolean nextControlInvisible = !nbt.getBoolean("MisleadControllingInvisible");
        nbt.putBoolean("MisleadControllingInvisible", nextControlInvisible);
        body.setBodyActivelyControlled(nextControlInvisible);

        float decoyXxa = nbt.getFloat("MisleadCastXxa");
        float decoyZza = nbt.getFloat("MisleadCastZza");
        boolean decoyJump = nbt.getBoolean("MisleadCastJumping");
        boolean decoySprint = nbt.getBoolean("MisleadCastSprinting");
        boolean decoySneak = nbt.getBoolean("MisleadCastSneaking");

        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket(
                        body.getId(), true, nextControlInvisible,
                        decoyZza, decoyXxa, decoyJump, decoySprint, decoySneak
                ));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.dndmod.dndmod.network.packet.SyncCloneControlPacket(
                        true, player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount()
                ));
    }

    public static void handleMisleadBodyControl(ServerPlayer player, com.dndmod.dndmod.network.packet.MisleadBodyControlPacket packet) {
        if (!isInMisleadSeamlessMode(player)) {
            return;
        }
        CompoundTag nbt = player.getPersistentData();
        if (!nbt.getBoolean("MisleadControllingInvisible")) {
            return;
        }
        UUID bodyUuid = nbt.getUUID("ActiveTrickeryCloneUuid");
        net.minecraft.world.entity.Entity ent = player.serverLevel().getEntity(bodyUuid);
        if (!(ent instanceof TrickeryCloneEntity body) || !body.isAlive() || !body.isMisleadInvisibleBody()) {
            return;
        }

        body.bodyActivelyControlled = true;
        body.bodyInputForward = net.minecraft.util.Mth.clamp(packet.forward(), -1.0F, 1.0F);
        body.bodyInputStrafe = net.minecraft.util.Mth.clamp(packet.strafe(), -1.0F, 1.0F);
        body.bodyInputJumping = packet.jumping();
        body.bodyInputSneaking = packet.sneaking();
        body.bodyInputSprinting = packet.sprinting() && !packet.sneaking() && body.bodyInputForward > 0.1F;
        body.bodyInputYaw = packet.yRot();
        body.bodyInputPitch = net.minecraft.util.Mth.clamp(packet.xRot(), -90.0F, 90.0F);
    }

    public static void removeClone(ServerPlayer player) {
        CompoundTag nbt = player.getPersistentData();
        if (nbt.getBoolean("MisleadSeamlessMode")) {
            Vec3 oldDecoyPos = player.position();
            UUID bodyUuid = nbt.hasUUID("ActiveTrickeryCloneUuid") ? nbt.getUUID("ActiveTrickeryCloneUuid") : null;
            TrickeryCloneEntity body = null;
            if (bodyUuid != null) {
                net.minecraft.world.entity.Entity ent = player.serverLevel().getEntity(bodyUuid);
                if (ent instanceof TrickeryCloneEntity tc) {
                    body = tc;
                }
            }

            nbt.remove("MisleadSeamlessMode");
            nbt.remove("MisleadControllingInvisible");
            nbt.remove("ActiveTrickeryCloneUuid");
            nbt.remove("ActiveTrickeryCloneId");
            nbt.putBoolean("IsControllingClone", false);
            nbt.putBoolean("MisleadInvisibilityActive", false);
            nbt.remove("InvisibleBySpell");
            nbt.remove("InvisibilityCaster");
            nbt.remove("InvisibilityTargets");

            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket(
                            -1, false, false, 0.0F, 0.0F, false, false, false
                    ));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.dndmod.dndmod.network.packet.SyncCloneControlPacket(
                            false, player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount()
                    ));

            if (body != null) {
                player.teleportTo(body.getX(), body.getY(), body.getZ());
                player.setYRot(body.getYRot());
                player.setXRot(body.getXRot());
                player.setYHeadRot(body.getYHeadRot());
                player.yBodyRot = body.yBodyRot;
                player.setPose(body.getPose());
                player.setSprinting(false);
                body.discard();
            }

            if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF,
                        oldDecoyPos.x, oldDecoyPos.y + 1.0, oldDecoyPos.z,
                        20, 0.3, 0.3, 0.3, 0.05);
            }
            return;
        }

        removeCloneControl(player, true);

        if (nbt.hasUUID("ActiveTrickeryCloneUuid")) {
            UUID cloneUuid = nbt.getUUID("ActiveTrickeryCloneUuid");
            nbt.remove("ActiveTrickeryCloneUuid");
            nbt.remove("ActiveTrickeryCloneId");

            net.minecraft.world.entity.Entity ent = player.serverLevel().getEntity(cloneUuid);
            if (ent instanceof TrickeryCloneEntity clone) {
                if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF,
                            clone.getX(), clone.getY() + 1.0, clone.getZ(),
                            20, 0.3, 0.3, 0.3, 0.05);
                }
                clone.discard();
            }
        }
    }

    public static boolean hasActiveClone(ServerPlayer player) {
        if (player.getPersistentData().hasUUID("ActiveTrickeryCloneUuid")) {
            UUID cloneUuid = player.getPersistentData().getUUID("ActiveTrickeryCloneUuid");
            net.minecraft.world.entity.Entity ent = player.serverLevel().getEntity(cloneUuid);
            return ent instanceof TrickeryCloneEntity && ent.isAlive();
        }
        return false;
    }

    public static void toggleCloneControl(ServerPlayer player) {
        if (!hasActiveClone(player)) return;

        UUID cloneUuid = player.getPersistentData().getUUID("ActiveTrickeryCloneUuid");
        TrickeryCloneEntity clone = (TrickeryCloneEntity) player.serverLevel().getEntity(cloneUuid);
        if (clone == null || !clone.isAlive()) return;

        boolean isControlling = player.getPersistentData().getBoolean("IsControllingClone");

        // ФИКС БАГА: Перенос сознания в иллюзию Mislead проигрывал звуки телепортации хоруса и частицы дыхания дракона, выдававшие обман.
        // РЕШЕНИЕ: Добавлено условие (!clone.isMisleadClone()), полностью убирающее визуальные и аудиоэффекты при переносе в клона Mislead.
        if (!clone.isMisleadClone()) {
            player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    25, 0.3, 0.3, 0.3, 0.05);
            player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH,
                    clone.getX(), clone.getY() + 1.0, clone.getZ(),
                    25, 0.3, 0.3, 0.3, 0.05);

            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.sounds.SoundEvents.CHORUS_FRUIT_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0F, 1.2F);
            player.level().playSound(null, clone.getX(), clone.getY(), clone.getZ(),
                    net.minecraft.sounds.SoundEvents.CHORUS_FRUIT_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0F, 1.2F);
        }

        if (!isControlling) {
            double playerX = player.getX();
            double playerY = player.getY();
            double playerZ = player.getZ();

            // ФИКС БАГА: Невидимость спящего тела сбрасывалась при переходе в клон или обратно.
            // ПРИЧИНА СБОЯ: Принудительный телепорт вызывал побочные события, а проверка эффектов сбивалась из-за тиков урона/коллизий.
            // РЕШЕНИЕ: Задаем временный флаг "MisleadSwapping", блокирующий сброс невидимости на время перехода, и используем надежный NBT-тег "MisleadInvisibilityActive".
            player.getPersistentData().putBoolean("MisleadSwapping", true);
            try {
                // Transfer consciousness: Swap positions
                Vec3 playerPos = player.position();
                float playerYRot = player.getYRot();
                float playerXRot = player.getXRot();
                float playerYHeadRot = player.getYHeadRot();
                float playerYBodyRot = player.yBodyRot;
                net.minecraft.world.entity.Pose playerPose = player.getPose();

                player.teleportTo(clone.getX(), clone.getY(), clone.getZ());
                player.setYRot(clone.getYRot());
                player.setXRot(clone.getXRot());
                player.setYHeadRot(clone.getYHeadRot());
                player.yBodyRot = clone.yBodyRot;
                player.setPose(clone.getPose());

                // ФИКС БАГА: При переключении сознания на клона, направление взгляда и поза тела ломались.
                // ПРИЧИНА СБОЯ: Копировались только YRot/XRot, но yHeadRot, yBodyRot и Pose оставались дефолтными.
                // РЕШЕНИЕ: Добавлен обмен углами поворота головы, тела и позами (Pose) между игроком и клоном.
                clone.teleportTo(playerPos.x, playerPos.y, playerPos.z);
                clone.setYRot(playerYRot);
                clone.setXRot(playerXRot);
                clone.setYHeadRot(playerYHeadRot);
                clone.yBodyRot = playerYBodyRot;
                clone.setPose(playerPose);

                player.getPersistentData().putBoolean("IsControllingClone", true);
                clone.setControlledByPlayer(true);
                clone.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);

                // ФИКС БАГА: При переносе сознания было заметно невидимость игрока и видимость клона.
                // РЕШЕНИЕ: Меняем местами невидимость. Клон (который теперь стоит на месте игрока) становится невидимым,
                // а игрок (который теперь находится на позиции клона) становится видимым. Используем надежный NBT-тег MisleadInvisibilityActive.
                if (clone.isMisleadClone()) {
                    boolean invActive = player.getPersistentData().getBoolean("MisleadInvisibilityActive");
                    if (invActive) {
                        player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                        player.getPersistentData().remove("InvisibleBySpell");
                        
                        clone.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.INVISIBILITY,
                                72000, 0, false, false, false
                        ));
                        clone.getPersistentData().putBoolean("InvisibleBySpell", true);
                        clone.getPersistentData().putString("InvisibilityCaster", player.getStringUUID());

                        net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                        newList.add(net.minecraft.nbt.StringTag.valueOf(clone.getStringUUID()));
                        player.getPersistentData().put("InvisibilityTargets", newList);
                    }
                }

                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncCloneTransitionPacket(
                        playerX, playerY, playerZ,
                        clone.getX(), clone.getY(), clone.getZ(),
                        clone.getYRot(), clone.getXRot()
                ));
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncCloneControlPacket(
                        true, player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount()
                ));

                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.controlling_clone"), true);
            } finally {
                player.getPersistentData().remove("MisleadSwapping");
            }
        } else {
            // Return consciousness
            removeCloneControl(player, true);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.returned_to_body"), true);
        }
    }

    public static void removeCloneControl(ServerPlayer player, boolean teleportBack) {
        boolean isControlling = player.getPersistentData().getBoolean("IsControllingClone");
        if (!isControlling) return;

        player.getPersistentData().putBoolean("IsControllingClone", false);

        if (!player.getPersistentData().hasUUID("ActiveTrickeryCloneUuid")) {
            return;
        }
        UUID cloneUuid = player.getPersistentData().getUUID("ActiveTrickeryCloneUuid");
        if (cloneUuid != null) {
            net.minecraft.world.entity.Entity ent = player.serverLevel().getEntity(cloneUuid);
            if (ent instanceof TrickeryCloneEntity clone) {
                clone.setControlledByPlayer(false);

                // Задаем временный флаг "MisleadSwapping", блокирующий сброс невидимости на время перехода.
                player.getPersistentData().putBoolean("MisleadSwapping", true);
                try {
                    // Save player movement state to mislead clone right before consciousness transfer back
                    if (clone.isMisleadClone()) {
                        captureAndSetReplicateMovement(player, clone);

                        // Копируем вектор скорости и отправляем фазу анимации на клиент через SyncCloneAnimationPacket
                        clone.setDeltaMovement(player.getDeltaMovement());
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(clone,
                                new com.dndmod.dndmod.network.packet.SyncCloneAnimationPacket(
                                        clone.getId(), player.walkAnimation.speed(), player.walkAnimation.position()
                                )
                        );

                        // ФИКС БАГА: Невидимость оставалась на клоне после возвращения сознания в тело.
                        // РЕШЕНИЕ: Если у клона была активна невидимость, переносим ее обратно игроку. Используем надежный NBT-тег MisleadInvisibilityActive.
                        boolean invActive = player.getPersistentData().getBoolean("MisleadInvisibilityActive");
                        if (invActive) {
                            clone.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                            clone.getPersistentData().remove("InvisibleBySpell");
                            clone.getPersistentData().remove("InvisibilityCaster");
                            
                            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.INVISIBILITY,
                                    72000, 0, false, false, false
                            ));
                            player.getPersistentData().putBoolean("InvisibleBySpell", true);
                            player.getPersistentData().putString("InvisibilityCaster", player.getStringUUID());

                            net.minecraft.nbt.ListTag targetList = new net.minecraft.nbt.ListTag();
                            targetList.add(net.minecraft.nbt.StringTag.valueOf(player.getStringUUID()));
                            player.getPersistentData().put("InvisibilityTargets", targetList);
                        }
                    }

                    double playerX = player.getX();
                    double playerY = player.getY();
                    double playerZ = player.getZ();

                    if (teleportBack) {
                        Vec3 clonePos = clone.position();
                        float cloneYRot = clone.getYRot();
                        float cloneXRot = clone.getXRot();
                        float cloneYHeadRot = clone.getYHeadRot();
                        float cloneYBodyRot = clone.yBodyRot;
                        net.minecraft.world.entity.Pose clonePose = clone.getPose();

                        Vec3 playerPos = player.position();
                        float playerYRot = player.getYRot();
                        float playerXRot = player.getXRot();
                        float playerYHeadRot = player.getYHeadRot();
                        float playerYBodyRot = player.yBodyRot;
                        net.minecraft.world.entity.Pose playerPose = player.getPose();

                        player.teleportTo(clonePos.x, clonePos.y, clonePos.z);
                        player.setYRot(cloneYRot);
                        player.setXRot(cloneXRot);
                        player.setYHeadRot(cloneYHeadRot);
                        player.yBodyRot = cloneYBodyRot;
                        player.setPose(clonePose);

                        // ФИКС БАГА: При переключении сознания обратно, направление взгляда и поза тела ломались.
                        // ПРИЧИНА СБОЯ: Копировались только YRot/XRot, но yHeadRot, yBodyRot и Pose оставались дефолтными.
                        // РЕШЕНИЕ: Добавлен обмен углами поворота головы, тела и позами (Pose) между игроком и клоном.
                        clone.teleportTo(playerPos.x, playerPos.y, playerPos.z);
                        clone.setYRot(playerYRot);
                        clone.setXRot(playerXRot);
                        clone.setYHeadRot(playerYHeadRot);
                        clone.yBodyRot = playerYBodyRot;
                        clone.setPose(playerPose);

                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncCloneTransitionPacket(
                                playerX, playerY, playerZ,
                                player.getX(), player.getY(), player.getZ(),
                                player.getYRot(), player.getXRot()
                        ));
                    }
                } finally {
                    player.getPersistentData().remove("MisleadSwapping");
                }
            }
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncCloneControlPacket(
                false, player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount()
        ));
    }

    public static class TrickeryCloneMoveToEnemyGoal extends Goal {
        private final TrickeryCloneEntity clone;
        private LivingEntity targetEnemy;
        private int pathRecalcTicks = 0;

        public TrickeryCloneMoveToEnemyGoal(TrickeryCloneEntity clone) {
            this.clone = clone;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (clone.isControlledByPlayer() || clone.isMisleadClone()) return false;

            Player owner = clone.getOwner();
            double radius = 15.0;
            List<LivingEntity> list = clone.level().getEntitiesOfClass(LivingEntity.class, clone.getBoundingBox().inflate(radius), entity -> {
                if (entity == clone || entity == owner) return false;
                if (entity instanceof net.minecraft.world.entity.monster.Enemy) {
                    return true;
                }
                if (entity instanceof net.minecraft.world.entity.Mob mob) {
                    return mob.getTarget() == owner;
                }
                return false;
            });

            if (list.isEmpty()) return false;

            targetEnemy = list.stream().min(java.util.Comparator.comparingDouble(clone::distanceToSqr)).orElse(null);
            return targetEnemy != null;
        }

        @Override
        public void start() {
            pathRecalcTicks = 0;
            if (targetEnemy != null) {
                clone.getNavigation().moveTo(targetEnemy, 1.25);
            }
        }

        @Override
        public void tick() {
            if (targetEnemy != null) {
                clone.getLookControl().setLookAt(targetEnemy, 30.0F, 30.0F);
                if (--pathRecalcTicks <= 0) {
                    pathRecalcTicks = 10;
                    if (clone.distanceToSqr(targetEnemy) > 2.0) {
                        clone.getNavigation().moveTo(targetEnemy, 1.25);
                    }
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return targetEnemy != null && targetEnemy.isAlive() && clone.distanceToSqr(targetEnemy) < 225.0 && !clone.isControlledByPlayer();
        }
    }

    public static class TrickeryCloneStrollGoal extends WaterAvoidingRandomStrollGoal {
        private final TrickeryCloneEntity clone;

        public TrickeryCloneStrollGoal(TrickeryCloneEntity clone, double speed) {
            super(clone, speed);
            this.clone = clone;
        }

        @Override
        public boolean canUse() {
            if (clone.isControlledByPlayer() || clone.isMisleadClone()) return false;
            return super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            if (clone.isControlledByPlayer()) return false;
            return super.canContinueToUse();
        }
    }
}
