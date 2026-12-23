package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class BeaconOfHopeSpell extends Spell {
    public BeaconOfHopeSpell() {
        super(
                "beacon_of_hope",
                "Маяк надежды (Beacon of hope)",
                MagicSchool.ABJURATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                true, // Concentration
                false, // Ritual
                true, // Target-specific validation in cast
                null,
                45.0, // Range = 45 feet (15 blocks)
                null,
                Set.of(CharacterClass.CLERIC)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;

        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        // Store targets in caster's NBT and set BeaconOfHopeActive on them
        ListTag targetList = new ListTag();
        for (LivingEntity target : targets) {
            String uuidStr = target.getStringUUID();
            targetList.add(StringTag.valueOf(uuidStr));

            target.getPersistentData().putBoolean("BeaconOfHopeActive", true);
            target.getPersistentData().putUUID("BeaconOfHopeCaster", caster.getUUID());

            // Sounds & Particles for each target
            try {
                caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                        0.8f, 1.5f);
                if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.GLOW,
                            target.getX(), target.getY() + 1.0, target.getZ(),
                            10, 0.4, 0.5, 0.4, 0.05
                    );
                }
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }
        }
        
        caster.getPersistentData().put("BeaconOfHopeTargets", targetList);
        caster.getPersistentData().putInt("BeaconOfHopeDuration", 1200); // 1 minute (1200 ticks)

        String logMsg = String.format("Spell [Beacon of hope]: %s накладывает Маяк надежды на %d целей.",
                caster.getName().getString(), targets.size());
        CombatLogManager.logAndSync(logMsg, caster);
    }
}
