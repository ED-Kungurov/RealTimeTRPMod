package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class CombatInspirationSpell extends Spell {
    public CombatInspirationSpell() {
        super(
                "combat_inspiration",
                "Боевое вдохновение (Combat Inspiration)",
                MagicSchool.EVOCATION,
                0,
                false,
                false,
                false,
                ItemStack.EMPTY,
                0,
                false,
                false,
                true,
                null,
                90.0,
                DamageType.FORCE,
                Set.of(CharacterClass.BARD)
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

        if (!com.dndmod.dndmod.effect.ModEffects.canHear(target)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.target_deafened"), true);
            return;
        }

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        // Calculate die size based on caster level
        int dieSize = 6;
        int level = casterData.getLevel();
        if (level >= 10) {
            dieSize = 10;
        } else if (level >= 5) {
            dieSize = 8;
        }

        // If caster previously inspired someone (whether bardic or combat), remove it
        if (caster.getPersistentData().hasUUID("ActiveInspirationTarget")) {
            UUID prevTargetUuid = caster.getPersistentData().getUUID("ActiveInspirationTarget");
            net.minecraft.world.entity.Entity prevEntity = caster.serverLevel().getEntity(prevTargetUuid);
            if (prevEntity instanceof LivingEntity prevTarget) {
                prevTarget.getPersistentData().remove("BardicInspirationDice");
                prevTarget.getPersistentData().remove("BardicInspirationCaster");
                prevTarget.getPersistentData().remove("BardicInspirationExpiry");
                prevTarget.getPersistentData().remove("CombatInspirationDice");
                prevTarget.getPersistentData().remove("CombatInspirationCaster");
                prevTarget.getPersistentData().remove("CombatInspirationExpiry");
                
                if (prevTarget instanceof ServerPlayer prevPlayer) {
                    CharacterData prevData = CharacterCapability.getCharacterData(prevPlayer);
                    if (prevData != null) {
                        prevData.setBardicInspirationDice(0);
                        prevData.setCombatInspirationDice(0);
                        PacketDistributor.sendToPlayer(prevPlayer, SyncCharacterPacket.from(prevData));
                    }
                }
            }
            caster.getPersistentData().remove("ActiveInspirationTarget");
        }

        // Apply new inspiration to target
        target.getPersistentData().putInt("CombatInspirationDice", dieSize);
        target.getPersistentData().putUUID("CombatInspirationCaster", caster.getUUID());
        target.getPersistentData().putLong("CombatInspirationExpiry", target.level().getGameTime() + 12000); // 10 minutes = 12000 ticks

        // Save active target on caster
        caster.getPersistentData().putUUID("ActiveInspirationTarget", target.getUUID());

        if (target instanceof ServerPlayer targetPlayer) {
            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetData.setCombatInspirationDice(dieSize);
                PacketDistributor.sendToPlayer(targetPlayer, SyncCharacterPacket.from(targetData));
                com.dndmod.dndmod.event.ModEvents.sendNotification(targetPlayer, "spell.dndmod.combat_inspiration", "combat_inspiration");
            }
        }

        // Play musical/inspiration sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.4f);
    }
}
