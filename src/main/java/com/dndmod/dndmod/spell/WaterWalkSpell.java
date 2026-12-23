package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class WaterWalkSpell extends Spell {
    public WaterWalkSpell() {
        super(
                "water_walk",
                "Хождение по воде (Water Walk)",
                MagicSchool.TRANSMUTATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.BAMBOO), 0,
                false, // Concentration
                true, // Ritual
                true, // Guaranteed hit (buff)
                null, // Saving throw
                45.0, // 45 feet = 15 blocks
                DamageType.FORCE,
                Set.of(CharacterClass.DRUID, CharacterClass.CLERIC, CharacterClass.RANGER, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.0f);

        for (LivingEntity target : targets) {
            // Apply Water Walk for 1 hour (72000 ticks)
            target.getPersistentData().putLong("WaterWalkExpiry", target.level().getGameTime() + 72000);
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "WaterWalkTicks", 72000);

            // If target is submerged in liquid, raise them to the surface
            double x = target.getX();
            double y = target.getY();
            double z = target.getZ();
            BlockPos pos = BlockPos.containing(x, y, z);
            if (isLiquidBlock(target.level(), pos)) {
                double surfaceY = getLiquidSurfaceY(target.level(), pos);
                target.teleportTo(x, surfaceY, z);
            }

            // Visual particles on target
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.SPLASH,
                        target.getX(), target.getY() + 0.1, target.getZ(),
                        20,
                        0.3, 0.1, 0.3,
                        0.05
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            CombatLogManager.logAndSync("Spell [Water Walk]: Наложено на " + target.getName().getString() + " на 1 час.", caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync("Spell [Water Walk]: На вас наложено Хождение по воде на 1 час.", targetPlayer);
            }
        }
    }

    private static boolean isLiquidBlock(net.minecraft.world.level.Level level, BlockPos pos) {
        net.minecraft.world.level.material.FluidState fluid = level.getFluidState(pos);
        net.minecraft.world.level.block.state.BlockState bs = level.getBlockState(pos);
        return !fluid.isEmpty() || bs.is(Blocks.POWDER_SNOW);
    }

    private static double getLiquidSurfaceY(net.minecraft.world.level.Level level, BlockPos startPos) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(startPos.getX(), startPos.getY(), startPos.getZ());
        while (isLiquidBlock(level, pos)) {
            pos.move(net.minecraft.core.Direction.UP);
            if (pos.getY() > level.getMaxBuildHeight()) break;
        }
        return pos.getY();
    }
}
