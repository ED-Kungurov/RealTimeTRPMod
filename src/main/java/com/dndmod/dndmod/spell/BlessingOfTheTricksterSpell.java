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
import net.minecraft.nbt.CompoundTag;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class BlessingOfTheTricksterSpell extends Spell {
    public BlessingOfTheTricksterSpell() {
        super(
                "blessing_of_the_trickster",
                "Благословение обманщика (Blessing of the Trickster)",
                MagicSchool.ABJURATION,
                0, // Level 0 (active class feature)
                false, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null,
                13.5, // Touch (4.5 blocks = 13.5 feet)
                null,
                Set.of(CharacterClass.CLERIC)
        );
    }

    @Override
    public boolean isBonusAction() {
        return false; // 1 action
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
            return;
        }
        LivingEntity target = targets.get(0);

        if (target == caster) {
            caster.displayClientMessage(Component.translatable("message.dndmod.cannot_cast_on_self"), true);
            return;
        }

        // Remove old blessing if exists
        CompoundTag casterData = caster.getPersistentData();
        if (casterData.hasUUID("TricksterBlessingTargetUuid")) {
            UUID oldTargetUuid = casterData.getUUID("TricksterBlessingTargetUuid");
            net.minecraft.world.entity.Entity oldTarget = caster.serverLevel().getEntity(oldTargetUuid);
            if (oldTarget instanceof LivingEntity oldLiving) {
                CompoundTag oldTargetData = oldLiving.getPersistentData();
                oldTargetData.remove("HasBlessingOfTheTrickster");
                oldTargetData.remove("BlessingOfTheTricksterExpiry");
                oldTargetData.remove("BlessingOfTheTricksterCaster");
                if (oldLiving instanceof ServerPlayer oldPlayer) {
                    oldPlayer.displayClientMessage(Component.translatable("message.dndmod.blessing_of_the_trickster_lost"), false);
                }
            }
        }

        long expiryTime = caster.level().getGameTime() + 72000; // 1 hour = 72000 ticks
        
        CompoundTag targetData = target.getPersistentData();
        targetData.putBoolean("HasBlessingOfTheTrickster", true);
        targetData.putLong("BlessingOfTheTricksterExpiry", expiryTime);
        targetData.putUUID("BlessingOfTheTricksterCaster", caster.getUUID());

        casterData.putUUID("TricksterBlessingTargetUuid", target.getUUID());

        // Particle effect
        try {
            caster.serverLevel().sendParticles(
                    net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    target.getX(), target.getY() + 1.0, target.getZ(),
                    15,
                    0.3, 0.5, 0.3,
                    0.1
            );
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        String logMsg = "Благословение обманщика: " + caster.getName().getString() + " наложил Благословение обманщика на " + target.getName().getString() + " на 1 час.";
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer sp) {
            CombatLogManager.logAndSync(logMsg, sp);
        }
    }
}
