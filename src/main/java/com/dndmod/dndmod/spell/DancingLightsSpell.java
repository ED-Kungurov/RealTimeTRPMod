package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;

import java.util.List;
import java.util.Set;

public class DancingLightsSpell extends Spell {
    public DancingLightsSpell() {
        super(
                "dancing_lights",
                "Пляшущие огоньки (Dancing Lights)",
                MagicSchool.EVOCATION,
                0, // Cantrip
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.GLOW_BERRIES, 1), 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit/placement
                null, // Saving throw
                180.0, // 180 feet = 60 blocks
                null,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targetBlockPos == null) return;

        ServerLevel level = caster.serverLevel();
        CompoundTag data = caster.getPersistentData();

        // 1. Check if we need to start a new concentration
        String active = data.getString("ActiveConcentrationSpell");
        ListTag posList = data.getList("DancingLightsPositions", 10); // 10 is Compound Tag

        boolean isNewConcentration = !"dancing_lights".equals(active) || posList.size() >= 4;

        if (isNewConcentration) {
            // Terminate previous concentration (which removes old dancing lights and other spells)
            SpellRegistry.terminateConcentration(caster);
            
            // Start concentration
            SpellRegistry.startConcentration(caster, this);
            
            // Re-fetch clean list after termination
            posList = new ListTag();
            data.put("DancingLightsPositions", posList);
            data.putInt("DancingLightsDuration", 1200); // 1 minute (1200 ticks)
        }

        // 2. Find placement position
        BlockPos placePos = targetBlockPos;
        // If the targeted block cannot be replaced, try adjacent/up
        if (!level.getBlockState(placePos).isAir() && !level.getBlockState(placePos).canBeReplaced()) {
            placePos = placePos.above();
        }

        // Double check it's air or replaceable
        if (level.getBlockState(placePos).isAir() || level.getBlockState(placePos).canBeReplaced()) {
            BlockState lightState = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 8);
            level.setBlockAndUpdate(placePos, lightState);

            // Record coordinates
            CompoundTag posTag = new CompoundTag();
            posTag.putInt("x", placePos.getX());
            posTag.putInt("y", placePos.getY());
            posTag.putInt("z", placePos.getZ());
            posTag.putString("dim", level.dimension().location().toString());
            posList.add(posTag);
            
            // Make sure the list is in persistent data
            data.put("DancingLightsPositions", posList);

            // Play light chime sound
            level.playSound(null, placePos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.4f);

            // Spawn particles
            level.sendParticles(
                    ParticleTypes.GLOW,
                    placePos.getX() + 0.5, placePos.getY() + 0.5, placePos.getZ() + 0.5,
                    12, 0.25, 0.25, 0.25, 0.05
            );
            
            // Sync concentration to client so HUD highlights it
            SpellRegistry.syncConcentration(caster);
        }
    }
}
