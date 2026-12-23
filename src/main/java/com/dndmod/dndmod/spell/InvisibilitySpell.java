package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

/**
 * Invisibility / Невидимость — Illusion Level 2, Concentration (up to 1 hour).
 *
 * Casts on up to 1 + (castLevel - 2) targets.
 * Each target gets MobEffects.INVISIBILITY and is marked with InvisibleBySpell tag.
 * Concentration tracked in player NBT: InvisibilityTargets = list of target UUIDs.
 * If target attacks or casts a spell, invisibility is removed for that target.
 */
public class InvisibilitySpell extends Spell {

    public InvisibilitySpell() {
        super(
                "invisibility",
                "Невидимость (Invisibility)",
                MagicSchool.ILLUSION,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.FERMENTED_SPIDER_EYE), 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit (buff)
                null, // No saving throw
                13.5, // Touch (4.5 blocks = 13.5 feet)
                DamageType.FORCE,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) return false;

        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.DRUID) {
            return com.dndmod.dndmod.character.SubclassIdentifiers.CIRCLE_OF_LAND.equals(data.getCharacterSubclass());
        }

        return getAllowedClasses().contains(cls);
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        // Play cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.0f);

        CompoundTag casterTag = caster.getPersistentData();
        ListTag targetList = new ListTag();

        for (LivingEntity target : targets) {
            // Apply vanilla Invisibility for 1 hour (72000 ticks)
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.INVISIBILITY,
                    72000,
                    0,
                    false,
                    false,
                    true
            ));

            // Mark target
            CompoundTag targetTag = target.getPersistentData();
            targetTag.putBoolean("InvisibleBySpell", true);
            targetTag.putString("InvisibilityCaster", caster.getStringUUID());

            // Add target to caster's list
            targetList.add(StringTag.valueOf(target.getStringUUID()));

            // Particles around target
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.PORTAL,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        20,
                        0.4, 0.4, 0.4,
                        0.1
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            CombatLogManager.logAndSync("Spell [Invisibility]: Наложено невидимость на " + target.getName().getString() + " на 1 час.", caster);
        }

        casterTag.put("InvisibilityTargets", targetList);

        // Start concentration
        SpellRegistry.startConcentration(caster, this);
    }
}
