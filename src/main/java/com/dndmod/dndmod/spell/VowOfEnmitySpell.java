package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class VowOfEnmitySpell extends Spell {
    public VowOfEnmitySpell() {
        super(
                "vow_of_enmity",
                "Обет вражды (Vow of Enmity)",
                MagicSchool.ABJURATION,
                0, // Level 0
                true, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                15.0, // Range = 15 feet (5 blocks)
                null, // Damage type
                Set.of(CharacterClass.PALADIN)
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
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        if (!com.dndmod.dndmod.effect.ModEffects.canSee(caster)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.caster_blinded"), true);
            return;
        }

        long expiry = caster.level().getGameTime() + 1200; // 1 minute
        caster.getPersistentData().putBoolean("VowOfEnmityActive", true);
        caster.getPersistentData().putUUID("VowOfEnmityTargetUuid", target.getUUID());
        caster.getPersistentData().putLong("VowOfEnmityExpiry", expiry);

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.WITHER_DEATH, net.minecraft.sounds.SoundSource.PLAYERS,
                0.2f, 2.0f);

        // Particles
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER,
                    target.getX(), target.getY() + 1.0, target.getZ(),
                    10, 0.4, 0.4, 0.4, 0.1);
        }

        String logMsg = "Божественный канал: " + caster.getName().getString() + " дает Обет вражды против " + target.getName().getString() + " на 1 минуту.";
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer sp) {
            CombatLogManager.logAndSync(logMsg, sp);
        }
    }
}
