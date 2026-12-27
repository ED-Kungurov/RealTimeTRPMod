package com.dndmod.dndmod.entity;

import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Magic Missile projectile entity.
 *
 * Appearance  : Spectral Arrow model/texture (via MagicMissileRenderer).
 * Movement    : Homing/guided — curves around obstacles every tick.
 * Collision   : Passes through all solid blocks; hits only the intended target.
 * Range       : Discards itself after travelling maxDistanceBlocks.
 * Stagger     : Holds position for launchDelayTicks before flying, so multiple
 *               missiles launched in the same cast arrive sequentially.
 * Damage      : Resets Minecraft's invincibility timer before every hit so all
 *               missiles deal their full independent 1d4+1 Force damage.
 */
public class MagicMissileProjectile extends AbstractArrow {

    // -----------------------------------------------------------------------
    // Tuning constants
    // -----------------------------------------------------------------------
    private static final double SPEED             = 0.75; // blocks / tick (~15 b/s)
    private static final double STEERING_STRENGTH = 0.25; // how aggressively it curves each tick

    /** Ticks between consecutive missile launches in a single cast. */
    public static final int LAUNCH_INTERVAL_TICKS = 6; // 0.3 s between missiles

    // -----------------------------------------------------------------------
    // Runtime state (not saved to NBT — missiles are transient)
    // -----------------------------------------------------------------------
    private int    targetEntityId    = -1;
    private double distanceTraveled  = 0.0;
    private double maxDistanceBlocks = 24.0; // default (120 feet = 24 blocks)
    private boolean hitDealt         = false; // prevent double-damage on same tick

    /**
     * How many ticks this missile waits at its spawn position before flying.
     * Missile 0 → 0, missile 1 → LAUNCH_INTERVAL_TICKS, missile 2 → 2×, etc.
     */
    private int launchDelayTicks = 0;
    private int castLevel = 1;

    // -----------------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------------

    /** Required by EntityType.Builder (deserialisation / client-side spawn). */
    public MagicMissileProjectile(EntityType<? extends AbstractArrow> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
        this.setNoGravity(true);
    }

    /** Internal — called by the factory; uses the shooter constructor for correct owner setup. */
    private MagicMissileProjectile(EntityType<? extends AbstractArrow> type,
                                    LivingEntity shooter,
                                    Level level) {
        super(type, shooter, level, ItemStack.EMPTY, null);
        this.pickup = Pickup.DISALLOWED;
        this.setNoGravity(true);
    }

    /**
     * Factory method — creates and initialises a single missile, ready to be
     * added to the world with {@code level.addFreshEntity()}.
     *
     * @param caster         the casting ServerPlayer
     * @param target         the chosen target entity
     * @param maxDistBlocks  spell range in blocks (from Spell.getSpellRange)
     * @param missileIndex   0-based index of this missile within the cast
     *                       (controls the stagger delay)
     * @param castLevel      the level at which the spell was cast
     */
    public static MagicMissileProjectile create(ServerPlayer caster,
                                                LivingEntity target,
                                                double maxDistBlocks,
                                                int missileIndex,
                                                int castLevel) {
        Level level = caster.level();
        MagicMissileProjectile proj = new MagicMissileProjectile(
                ModEntities.MAGIC_MISSILE.get(), caster, level);

        proj.targetEntityId    = target.getId();
        proj.maxDistanceBlocks = maxDistBlocks;
        proj.launchDelayTicks  = missileIndex * LAUNCH_INTERVAL_TICKS;
        proj.castLevel         = castLevel;

        // Spawn position: caster's eye with a small random offset for visual variety
        double rx = (caster.getRandom().nextDouble() - 0.5) * 0.4;
        double rz = (caster.getRandom().nextDouble() - 0.5) * 0.4;
        proj.setPos(caster.getX() + rx, caster.getEyeY() - 0.1, caster.getZ() + rz);
        proj.setOwner(caster);

        // Initial velocity toward target center
        Vec3 toTarget = target.getBoundingBox().getCenter()
                              .subtract(proj.position())
                              .normalize()
                              .scale(SPEED);
        proj.setDeltaMovement(toTarget);

        // Initial rotation so the arrow faces the target from the first frame
        double hLen = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
        proj.setXRot((float) (-Math.atan2(toTarget.y, hLen) * Mth.RAD_TO_DEG));
        proj.setYRot((float) (Math.atan2(toTarget.x, toTarget.z)  * Mth.RAD_TO_DEG));
        proj.xRotO = proj.getXRot();
        proj.yRotO = proj.getYRot();

        // Missiles waiting for their turn are invisible so they don't "pool" at origin
        if (proj.launchDelayTicks > 0) {
            proj.setInvisible(true);
        }

        return proj;
    }

    // -----------------------------------------------------------------------
    // Tick — custom movement, no block collision
    // -----------------------------------------------------------------------

    @Override
    public void tick() {
        // Save previous position / rotation for renderer interpolation
        this.xo     = getX();
        this.yo     = getY();
        this.zo     = getZ();
        this.yRotO  = getYRot();
        this.xRotO  = getXRot();

        tickCount++;

        // Hard lifetime cap (12 s)
        if (tickCount > 240) {
            discard();
            return;
        }

        // ── Stagger: count down before this missile starts flying ──
        if (launchDelayTicks > 0) {
            launchDelayTicks--;
            if (launchDelayTicks == 0) {
                // Time to launch — re-compute initial velocity from current position to target
                if (!level().isClientSide()) {
                    LivingEntity target = resolveTarget();
                    if (target != null && target.isAlive()) {
                        Vec3 toTarget = target.getBoundingBox().getCenter()
                                              .subtract(position())
                                              .normalize()
                                              .scale(SPEED);
                        setDeltaMovement(toTarget);
                    }
                }
                setInvisible(false); // become visible the moment it starts flying
            }
            // While waiting: stay put (no movement)
            return;
        }

        // ── Server-side game logic ──
        if (!level().isClientSide()) {
            LivingEntity target = resolveTarget();

            Vec3 motion = getDeltaMovement();
            distanceTraveled += motion.length();

            // Range limit reached
            if (distanceTraveled > maxDistanceBlocks) {
                if (!hitDealt && target != null && target.isAlive()) {
                    dealDamage(target);
                }
                discard();
                return;
            }

            if (target != null && target.isAlive()) {
                // Proximity hit (bounding-box contact)
                AABB bb = target.getBoundingBox().inflate(0.35);
                if (bb.contains(position())) {
                    if (!hitDealt) dealDamage(target);
                    discard();
                    return;
                }

                // Homing: blend current motion toward target each tick
                Vec3 toTarget  = target.getBoundingBox().getCenter().subtract(position());
                Vec3 newMotion = motion.scale(1.0 - STEERING_STRENGTH)
                                       .add(toTarget.normalize().scale(STEERING_STRENGTH))
                                       .normalize()
                                       .scale(SPEED);
                setDeltaMovement(newMotion);
                motion = newMotion;
            }
        }

        // ── Both sides: advance position (bypasses block collision) ──
        Vec3 motion = getDeltaMovement();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);

        // Keep arrow rotation aligned with its direction of travel
        double hLen = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        setXRot((float) (-Math.atan2(motion.y, hLen) * Mth.RAD_TO_DEG));
        setYRot((float) (Math.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
    }

    // -----------------------------------------------------------------------
    // Collision overrides
    // -----------------------------------------------------------------------

    @Override
    protected void onHitBlock(BlockHitResult result) {
        // Intentionally empty — Magic Missile passes through all solid blocks.
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        // Damage is dealt in tick() proximity check for precise control.
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return ItemStack.EMPTY; // cannot be picked up
    }

    // -----------------------------------------------------------------------
    // Damage application — with invincibility frame reset
    // -----------------------------------------------------------------------

    private void dealDamage(LivingEntity target) {
        hitDealt = true;
        if (!(getOwner() instanceof ServerPlayer caster)) return;

        // Реакция «Щит» полностью блокирует Волшебные стрелы (D&D 5e).
        if (target instanceof ServerPlayer targetPlayer
                && com.dndmod.dndmod.combat.ReactionManager.tryTriggerShieldForMagicMissile(targetPlayer)) {
            targetPlayer.level().playSound(null, targetPlayer.getX(), targetPlayer.getY(), targetPlayer.getZ(),
                    net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,
                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.2f);
            CombatLogManager.logAndSync(
                    "Щит: Волшебная стрела полностью отражена!",
                    targetPlayer
            );
            CombatLogManager.logAndSync(
                    "Волшебная стрела отражена заклинанием Щит цели " + targetPlayer.getName().getString() + ".",
                    caster
            );
            return;
        }

        // ── Reset Minecraft's invincibility timer so this missile deals full
        //    damage even if another missile hit the same target recently. ──
        target.invulnerableTime = 0;
        target.lastHurt = 0f;

        int dmg = WeaponManager.roll(4) + 1; // 1d4 + 1 Force damage

        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        if (data != null && data.isCharacterCreated()
            && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD
            && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EMPOWERED_EVOCATION)) {
            dmg += data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.INTELLIGENCE);
        }

        target.getPersistentData().putBoolean("IsSpellDamage",         true);
        target.getPersistentData().putString("SpellPrimaryDamageType", "FORCE");
        target.getPersistentData().putString("SpellName",               "Волшебные стрелы (Magic Missile)");
        target.getPersistentData().putInt("LastSpellDamageLevel",      this.castLevel);
        target.getPersistentData().putString("LastSpellDamageSchool",   "EVOCATION");
        target.getPersistentData().putUUID("LastSpellDamageCaster",     caster.getUUID());

        target.hurt(caster.damageSources().indirectMagic(this, caster), (float) dmg);

        CombatLogManager.logAndSync(
                "Снаряд Волшебных стрел нанёс " + dmg + " урона Силой по " +
                        target.getName().getString(),
                caster
            );
        }

    // -----------------------------------------------------------------------
    // NBT — minimal (target ID is runtime-only; missiles are transient)
    // -----------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("MaxDist",     maxDistanceBlocks);
        tag.putInt("LaunchDelay",    launchDelayTicks);
        tag.putInt("CastLevel",      castLevel);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        maxDistanceBlocks = tag.getDouble("MaxDist");
        launchDelayTicks  = tag.getInt("LaunchDelay");
        castLevel         = tag.getInt("CastLevel");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /** Resolves the target from its runtime entity ID. Returns null if gone. */
    private LivingEntity resolveTarget() {
        if (targetEntityId == -1) return null;
        var entity = level().getEntity(targetEntityId);
        return (entity instanceof LivingEntity le) ? le : null;
    }
}
