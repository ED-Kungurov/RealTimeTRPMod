package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class SpiderClimbSpell extends Spell {
    public SpiderClimbSpell() {
        super(
                "spider_climb",
                "Паук (Spider climb)",
                MagicSchool.TRANSMUTATION,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.SPIDER_EYE), 0,
                true, // Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                13.5, // Touch range = 13.5 feet (4.5 blocks)
                null,
                Set.of(CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        // Sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.SPIDER_AMBIENT, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.3f);

        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        // Store target in caster's NBT
        net.minecraft.nbt.ListTag targetList = new net.minecraft.nbt.ListTag();
        targetList.add(net.minecraft.nbt.StringTag.valueOf(target.getUUID().toString()));
        caster.getPersistentData().put("SpiderClimbTargets", targetList);

        // Apply ticks on target
        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "SpiderClimbTicks", 72000); // 1 hour = 72000 ticks
        target.getPersistentData().putString("SpiderClimbCaster", caster.getUUID().toString());

        // Visual particles
        try {
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.CRIT,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        12, 0.3, 0.5, 0.3, 0.1
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Spell [Spider climb]: Наложено на " + target.getName().getString() + " на 1 час.", caster);
        if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Spell [Spider climb]: На вас наложено Паук на 1 час.", targetPlayer);
        }
    }
}
