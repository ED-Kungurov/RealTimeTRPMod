package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

/**
 * Свобода перемещения (Freedom of Movement) — Abjuration Level 4.
 * Длительность: 1 час.
 * Существо, которого вы коснулись, игнорирует труднопроходимую местность.
 * Заклинания и магические эффекты не могут снизить его скорость или парализовать.
 */
public class FreedomOfMovementSpell extends Spell {

    public FreedomOfMovementSpell() {
        super(
                "freedom_of_movement",
                "Свобода перемещения (Freedom of Movement)",
                MagicSchool.ABJURATION,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.LEATHER), 0,
                false, // Requires Concentration: false
                false, // Ritual
                true, // Guaranteed hit (buff)
                null,
                13.5, // Touch range = 13.5 feet (4.5 blocks)
                DamageType.FORCE,
                Set.of(CharacterClass.BARD, CharacterClass.CLERIC, CharacterClass.RANGER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        // Play cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);

        for (LivingEntity target : targets) {
            long expiryTime = target.level().getGameTime() + 72000; // 1 hour = 72000 ticks
            target.getPersistentData().putLong("FreedomOfMovementExpiry", expiryTime);

            // Particles
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.END_ROD,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        15,
                        0.3, 0.5, 0.3,
                        0.05
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            CombatLogManager.logAndSync("Spell [Freedom of Movement]: Наложено Свободу перемещения на " + target.getName().getString() + " на 1 час.", caster);
            if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
                CombatLogManager.logAndSync("Spell [Freedom of Movement]: На вас наложено заклинание Свобода перемещения на 1 час.", targetPlayer);
            }
        }
    }
}
