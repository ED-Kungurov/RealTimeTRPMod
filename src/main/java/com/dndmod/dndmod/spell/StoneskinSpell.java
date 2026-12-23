package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class StoneskinSpell extends Spell {
    public StoneskinSpell() {
        super(
                "stoneskin",
                "Каменная кожа (Stoneskin)",
                MagicSchool.ABJURATION,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(ModItems.BRILLIANT_DUST.get(), 1), // 1 brilliant dust
                100, // Cost 100
                true, // Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                13.5, // Touch range = 13.5 feet (4.5 blocks, same as invisibility)
                null, // Damage type
                Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.RANGER, CharacterClass.SORCERER)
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

        // Cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.STONE_PLACE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 0.8f);

        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        // Store target in caster's NBT
        net.minecraft.nbt.ListTag targetList = new net.minecraft.nbt.ListTag();
        targetList.add(net.minecraft.nbt.StringTag.valueOf(target.getUUID().toString()));
        caster.getPersistentData().put("StoneskinTargets", targetList);

        // Apply Stoneskin ticks on target and sync it
        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "StoneskinTicks", 72000); // 1 hour = 72000 ticks
        target.getPersistentData().putString("StoneskinCaster", caster.getUUID().toString());

        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Spell [Stoneskin]: Наложено на " + target.getName().getString() + " на 1 час.", caster);
        if (target instanceof ServerPlayer targetPlayer) {
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Spell [Stoneskin]: На вас наложено Каменная кожа на 1 час.", targetPlayer);
        }
    }
}
