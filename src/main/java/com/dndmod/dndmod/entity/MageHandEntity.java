package com.dndmod.dndmod.entity;

import com.dndmod.dndmod.spell.MageHandManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.UUID;

/**
 * Призрачная парящая «Волшебная рука» (Mage Hand).
 * Характеристики: 1 ХП, КД 10 (через MobStats), 1 слот для предмета/блока, длительность 1 минута (1200 тиков).
 * Всегда держится слегка над землёй и испускает частицы распада #8575FC с заднего рваного среза.
 */
public class MageHandEntity extends PathfinderMob {

    public static final int DEFAULT_MAX_AGE_TICKS = 1200; // 1 минута
    public static final double HOVER_MIN_CLEARANCE = 0.36;

    /** Клиентский коллбэк (устанавливается в ClientMageHandController), чтобы серверные пакеты не дёргали камеру. */
    public static java.util.function.IntPredicate clientLocalControlCheck = id -> false;

    private static final DustParticleOptions SPELL_DUST_BASE =
            new DustParticleOptions(new Vector3f(0.522F, 0.459F, 0.988F), 0.65F); // #8575FC
    private static final DustParticleOptions SPELL_DUST_LIGHT =
            new DustParticleOptions(new Vector3f(0.769F, 0.729F, 1.0F), 0.45F); // #C4BAFF

    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID =
            SynchedEntityData.defineId(MageHandEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<ItemStack> HELD_ITEM =
            SynchedEntityData.defineId(MageHandEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> CONTROLLED =
            SynchedEntityData.defineId(MageHandEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LEGERDEMAIN_INVISIBLE =
            SynchedEntityData.defineId(MageHandEntity.class, EntityDataSerializers.BOOLEAN);

    public final AnimationState idleAnimationState = new AnimationState();

    private int ageTicks = 0;
    private int maxAgeTicks = DEFAULT_MAX_AGE_TICKS;
    private boolean movingDownByControl = false;
    private int pickupCooldown = 0;

    public MageHandEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = false;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FLYING_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .add(Attributes.ARMOR, 0.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER_UUID, Optional.empty());
        builder.define(HELD_ITEM, ItemStack.EMPTY);
        builder.define(CONTROLLED, false);
        builder.define(LEGERDEMAIN_INVISIBLE, false);
    }

    @Override
    protected void registerGoals() {
        // Управляется напрямую заклинателем — ИИ-целей нет.
    }

    public Optional<UUID> getOwnerUuid() {
        return this.entityData.get(OWNER_UUID);
    }

    public void setOwnerUuid(UUID uuid) {
        this.entityData.set(OWNER_UUID, Optional.ofNullable(uuid));
    }

    public ItemStack getHeldItem() {
        return this.entityData.get(HELD_ITEM);
    }

    public void setHeldItem(ItemStack stack) {
        this.entityData.set(HELD_ITEM, stack != null ? stack.copy() : ItemStack.EMPTY);
    }

    public boolean isControlled() {
        return this.entityData.get(CONTROLLED);
    }

    public void setControlled(boolean controlled) {
        this.entityData.set(CONTROLLED, controlled);
    }

    public boolean isLegerdemainInvisible() {
        return this.entityData.get(LEGERDEMAIN_INVISIBLE);
    }

    public void setLegerdemainInvisible(boolean invisible) {
        this.entityData.set(LEGERDEMAIN_INVISIBLE, invisible);
    }

    @Override
    public boolean isInvisibleTo(Player player) {
        // «Улучшенная волшебная рука» (Мистический ловкач 3 ур.): полностью невидима для всех, кроме владельца
        if (isLegerdemainInvisible()) {
            return getOwnerUuid().map(uuid -> !uuid.equals(player.getUUID())).orElse(true);
        }
        return super.isInvisibleTo(player);
    }

    public void setMovingDownByControl(boolean movingDown) {
        this.movingDownByControl = movingDown;
    }

    public int getAgeTicks() {
        return ageTicks;
    }

    public int getMaxAgeTicks() {
        return maxAgeTicks;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
        // Парящая рука не получает урон от падения.
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
        // Призрачная рука не расталкивает сущности.
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        // ФИКС БАГА РАББЕРБЭНДИНГА КАМЕРЫ: При повороте мыши в режиме управления рукой происходил сильный откат угла обзора.
        // ПРИЧИНА: Серверные пакеты синхронизации приходили с задержкой 1–2 тика и через lerpTo возвращали yRot/xRot назад.
        // РЕШЕНИЕ: Для локально управляемой руки сохраняем текущие клиентские углы вместо устаревших серверных.
        if (this.level().isClientSide() && clientLocalControlCheck.test(this.getId())) {
            super.lerpTo(x, y, z, this.getYRot(), this.getXRot(), steps);
            return;
        }
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    @Override
    public void lerpHeadTo(float yRot, int steps) {
        if (this.level().isClientSide() && clientLocalControlCheck.test(this.getId())) {
            return;
        }
        super.lerpHeadTo(yRot, steps);
    }

    @Override
    public void tick() {
        super.tick();
        this.setNoGravity(true);

        if (this.level().isClientSide()) {
            this.idleAnimationState.startIfStopped(this.tickCount);
            spawnVoidDissolveParticles();
            return;
        }

        // Серверная логика времени жизни, автоподбора предметов и мягкого парения над землёй
        ageTicks++;
        if (ageTicks >= maxAgeTicks) {
            dropHeldItem(false);
            notifyOwnerRemoved();
            this.discard();
            return;
        }

        if (pickupCooldown > 0) {
            pickupCooldown--;
        } else {
            tryAutoPickupNearbyItem();
        }

        applyHoverPhysics();
        movingDownByControl = false;
    }

    private void tryAutoPickupNearbyItem() {
        ItemStack held = getHeldItem();
        if (!held.isEmpty() && held.getCount() >= held.getMaxStackSize()) {
            return;
        }
        java.util.List<ItemEntity> nearby = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(0.65),
                e -> e.isAlive() && !e.hasPickUpDelay() && !e.getItem().isEmpty()
        );
        for (ItemEntity itemEntity : nearby) {
            ItemStack incoming = itemEntity.getItem();
            if (held.isEmpty()) {
                setHeldItem(incoming.copy());
                itemEntity.discard();
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.45F, 1.35F);
                return;
            }
            if (ItemStack.isSameItemSameComponents(held, incoming)) {
                int space = held.getMaxStackSize() - held.getCount();
                if (space <= 0) {
                    return;
                }
                int take = Math.min(space, incoming.getCount());
                ItemStack updated = held.copy();
                updated.grow(take);
                setHeldItem(updated);
                if (take >= incoming.getCount()) {
                    itemEntity.discard();
                } else {
                    ItemStack rem = incoming.copy();
                    rem.shrink(take);
                    itemEntity.setItem(rem);
                }
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.45F, 1.35F);
                return;
            }
        }
    }

    private void applyHoverPhysics() {
        Vec3 vel = this.getDeltaMovement();
        // Мягкое затухание скорости, чтобы рука плавно останавливалась и висела на месте
        vel = vel.scale(0.72);

        if (!movingDownByControl) {
            double groundY = findGroundBelowY();
            if (groundY != Double.NEGATIVE_INFINITY) {
                double clearance = this.getY() - groundY;
                if (clearance < HOVER_MIN_CLEARANCE) {
                    double lift = Math.min(0.08, (HOVER_MIN_CLEARANCE - clearance) * 0.35 + 0.01);
                    vel = new Vec3(vel.x, Math.max(vel.y, lift), vel.z);
                }
            }
        }
        this.setDeltaMovement(vel);
    }

    private double findGroundBelowY() {
        Level lvl = this.level();
        BlockPos start = BlockPos.containing(this.getX(), this.getY(), this.getZ());
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos check = start.below(dy);
            var shape = lvl.getBlockState(check).getCollisionShape(lvl, check);
            if (!shape.isEmpty()) {
                return check.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return Double.NEGATIVE_INFINITY;
    }

    private void spawnVoidDissolveParticles() {
        if (isLegerdemainInvisible() || this.tickCount % 2 != 0) {
            return;
        }
        float yawRad = (float) Math.toRadians(this.yBodyRot);
        // Направление назад от кисти к рваному срезу
        double backX = Math.sin(yawRad);
        double backZ = -Math.cos(yawRad);
        double cutX = this.getX() + backX * 0.22;
        double cutY = this.getY() + 0.21;
        double cutZ = this.getZ() + backZ * 0.22;

        double jx = (this.random.nextDouble() - 0.5) * 0.18;
        double jy = (this.random.nextDouble() - 0.5) * 0.18;
        double jz = (this.random.nextDouble() - 0.5) * 0.18;

        this.level().addParticle(
                this.random.nextBoolean() ? SPELL_DUST_BASE : SPELL_DUST_LIGHT,
                cutX + jx, cutY + jy, cutZ + jz,
                backX * 0.02, 0.015, backZ * 0.02
        );

        if (this.tickCount % 8 == 0) {
            this.level().addParticle(
                    ParticleTypes.ENCHANT,
                    cutX + jx, cutY + jy + 0.08, cutZ + jz,
                    backX * 0.06, 0.04, backZ * 0.06
            );
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.level().isClientSide() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }
        Optional<UUID> owner = getOwnerUuid();
        if (owner.isEmpty() || !owner.get().equals(player.getUUID()) || isControlled()) {
            return InteractionResult.PASS;
        }
        // Обмен 1-слотового инвентаря руки с основной рукой владельца
        ItemStack playerStack = player.getItemInHand(hand);
        ItemStack handStack = getHeldItem();
        if (!playerStack.isEmpty() && handStack.isEmpty()) {
            setHeldItem(playerStack.copy());
            player.setItemInHand(hand, ItemStack.EMPTY);
            return InteractionResult.CONSUME;
        } else if (!handStack.isEmpty() && playerStack.isEmpty()) {
            player.setItemInHand(hand, handStack.copy());
            setHeldItem(ItemStack.EMPTY);
            return InteractionResult.CONSUME;
        } else if (!handStack.isEmpty() && !playerStack.isEmpty()) {
            setHeldItem(playerStack.copy());
            player.setItemInHand(hand, handStack.copy());
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    /**
     * Выбрасывает предмет из единственного слота руки в мир (перед кистью либо на месте сущности).
     */
    public void dropHeldItem(boolean inFront) {
        if (this.level().isClientSide()) {
            return;
        }
        ItemStack held = getHeldItem();
        if (held.isEmpty()) {
            return;
        }
        double dx = this.getX();
        double dy = this.getY() + 0.15;
        double dz = this.getZ();
        if (inFront) {
            Vec3 look = this.getLookAngle();
            dx += look.x * 0.45;
            dz += look.z * 0.45;
        }
        ItemEntity drop = new ItemEntity(this.level(), dx, dy, dz, held.copy());
        if (inFront) {
            // Бросаем предмет вперёд в направлении взгляда руки/игрока
            Vec3 look = this.getLookAngle();
            drop.setDeltaMovement(look.x * 0.32, look.y * 0.28 + 0.08, look.z * 0.32);
        }
        drop.setDefaultPickUpDelay();
        this.level().addFreshEntity(drop);
        setHeldItem(ItemStack.EMPTY);
        this.pickupCooldown = 25;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide() && !this.isAlive()) {
            dropHeldItem(false);
            notifyOwnerRemoved();
        }
        return result;
    }

    @Override
    public void die(DamageSource damageSource) {
        if (!this.level().isClientSide()) {
            dropHeldItem(false);
            notifyOwnerRemoved();
        }
        super.die(damageSource);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide() && reason.shouldDestroy()) {
            dropHeldItem(false);
            notifyOwnerRemoved();
        }
        super.remove(reason);
    }

    private void notifyOwnerRemoved() {
        if (this.level() instanceof ServerLevel serverLevel) {
            getOwnerUuid().ifPresent(uuid -> {
                Entity owner = serverLevel.getEntity(uuid);
                if (owner instanceof ServerPlayer sp) {
                    MageHandManager.onHandRemoved(sp, this);
                }
            });
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        getOwnerUuid().ifPresent(uuid -> tag.putUUID("OwnerUuid", uuid));
        tag.putInt("AgeTicks", ageTicks);
        tag.putInt("MaxAgeTicks", maxAgeTicks);
        tag.putBoolean("LegerdemainInvisible", isLegerdemainInvisible());
        ItemStack held = getHeldItem();
        if (!held.isEmpty()) {
            tag.put("HeldItem", held.save(this.registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUuid")) {
            setOwnerUuid(tag.getUUID("OwnerUuid"));
        }
        ageTicks = tag.getInt("AgeTicks");
        if (tag.contains("MaxAgeTicks")) {
            maxAgeTicks = Math.max(20, tag.getInt("MaxAgeTicks"));
        }
        if (tag.contains("LegerdemainInvisible")) {
            setLegerdemainInvisible(tag.getBoolean("LegerdemainInvisible"));
        }
        if (tag.contains("HeldItem")) {
            setHeldItem(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("HeldItem")));
        }
    }
}
