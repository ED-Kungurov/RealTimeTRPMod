package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class FarStepSpell extends Spell {
    public FarStepSpell() {
        super(
                "far_step",
                "Далекий шаг (Far Step)",
                MagicSchool.CONJURATION,
                5, // Level 5
                true, // Verbal
                false, // Somatic
                false, // Material
                null, 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                90.0, // 90 feet = 30 blocks
                null, // No damage type
                Set.of(CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public boolean isBonusAction() {
        return true;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        ServerLevel level = caster.serverLevel();
        double maxDist = getSpellRange(caster, this);
        Vec3 start = caster.position();
        Vec3 targetPos;

        if (!targets.isEmpty()) {
            targetPos = targets.get(0).position();
        } else if (targetBlockPos != null) {
            targetPos = Vec3.atBottomCenterOf(targetBlockPos);
        } else {
            Vec3 look = caster.getLookAngle();
            targetPos = caster.getEyePosition().add(look.scale(maxDist));
        }

        // Cap range to 30 blocks from caster position
        Vec3 toTarget = targetPos.subtract(start);
        if (toTarget.length() > maxDist) {
            targetPos = start.add(toTarget.normalize().scale(maxDist));
        }

        // Find safe position near target
        Vec3 safePos = findSafePosition(level, targetPos, start);

        // Teleport player
        caster.teleportTo(safePos.x, safePos.y, safePos.z);
        caster.resetFallDistance();

        // Sounds
        level.playSound(null, start.x, start.y, start.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, safePos.x, safePos.y, safePos.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);

        // Particles
        spawnFarParticles(level, start);
        spawnFarParticles(level, safePos);

        // Log to combat log
        double distanceTeleported = safePos.distanceTo(start);
        CombatLogManager.logAndSync("Spell Far Step: Вы телепортировались на " + String.format("%.1f", distanceTeleported) + " блоков.", caster);

        // Start concentration if not active
        if (!"far_step".equals(caster.getPersistentData().getString("ActiveConcentrationSpell"))) {
            SpellRegistry.startConcentration(caster, this);
            caster.getPersistentData().putInt("FarStepDuration", 1200); // 1 minute = 1200 ticks
        }
    }

    private Vec3 findSafePosition(ServerLevel level, Vec3 target, Vec3 fallback) {
        BlockPos basePos = BlockPos.containing(target);
        int[] yOffsets = {0, 1, 2, -1, -2, -3, 3, -4, -5};
        int[] xOffsets = {0, 1, -1, 0, 0, 1, -1, 1, -1};
        int[] zOffsets = {0, 0, 0, 1, -1, 1, -1, -1, 1};

        // First pass: look for a space with ground underneath
        for (int r = 0; r < xOffsets.length; r++) {
            int dx = xOffsets[r];
            int dz = zOffsets[r];
            for (int dy : yOffsets) {
                BlockPos footPos = basePos.offset(dx, dy, dz);
                BlockPos headPos = footPos.above();
                BlockPos groundPos = footPos.below();

                if (isPassable(level, footPos) && isPassable(level, headPos)) {
                    if (!level.getBlockState(groundPos).isAir()) {
                        return Vec3.atBottomCenterOf(footPos);
                    }
                }
            }
        }

        // Second pass: look for any passable space
        for (int r = 0; r < xOffsets.length; r++) {
            int dx = xOffsets[r];
            int dz = zOffsets[r];
            for (int dy : yOffsets) {
                BlockPos footPos = basePos.offset(dx, dy, dz);
                BlockPos headPos = footPos.above();

                if (isPassable(level, footPos) && isPassable(level, headPos)) {
                    return Vec3.atBottomCenterOf(footPos);
                }
            }
        }

        return target.add(0, 0.1, 0);
    }

    private boolean isPassable(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getCollisionShape(level, pos).isEmpty();
    }

    private void spawnFarParticles(ServerLevel level, Vec3 pos) {
        for (int i = 0; i < 20; i++) {
            double rx = level.random.nextGaussian() * 0.5;
            double ry = level.random.nextGaussian() * 0.5;
            double rz = level.random.nextGaussian() * 0.5;
            level.sendParticles(ParticleTypes.PORTAL, pos.x + rx, pos.y + 0.5 + ry, pos.z + rz, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.CLOUD, pos.x + rx, pos.y + 0.5 + ry, pos.z + rz, 1, 0, 0, 0, 0);
        }
    }
}
