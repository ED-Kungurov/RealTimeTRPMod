package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

public class CreateSlotFromPointsSpell extends Spell {
    public CreateSlotFromPointsSpell() {
        super(
                "sorcery_points_to_slot",
                "Создание ячеек (Create Slot from Points)",
                MagicSchool.TRANSMUTATION,
                1, // Level 1 to enable slot selection wheel on the client
                false, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Concentration
                false, // Ritual
                true,  // Guaranteed hit
                null,  // Saving throw
                0.0,   // Range = Touch/Self
                DamageType.FORCE,
                Set.of(CharacterClass.SORCERER)
        );
    }

    @Override
    public boolean isBonusAction() {
        return true;
    }

    @Override
    public AoEShape getAoEShape() {
        return AoEShape.NONE;
    }

    @Override
    public double getAoESizeFeet() {
        return 0.0;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        boolean isCreative = caster.isCreative();
        int targetLevel = castLevel > 0 ? castLevel : 1;
        int pointsCost = switch (targetLevel) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 5;
            case 4 -> 6;
            case 5 -> 7;
            default -> 999;
        };

        int currentPoints = data.getClassResourceCharges();
        // БАГФИКС: Чародей в креативе не мог создать ячейку при нехватке очков чародейства, тратил очки и получал кулдаун,
        // а 2-аргументный SyncLayoutCooldownsPacket перезаписывал боевой кулдаун DndLayout1CombatCooldown.
        // ПРИЧИНА СБОЯ: Отсутствовала проверка isCreative и использовался устаревший конструктор SyncLayoutCooldownsPacket.
        if (!isCreative && currentPoints < pointsCost) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_sorcery_points"), true);
            return;
        }

        // Spend sorcery points
        if (!isCreative) {
            data.setClassResourceCharges(currentPoints - pointsCost);
        }

        // Add spell slot (allowing overflow/uncapped)
        int currentSlots = data.getCurrentSpellSlots(targetLevel);
        data.setCurrentSpellSlotsUncapped(targetLevel, currentSlots + 1);

        // Sync with client
        PacketDistributor.sendToPlayer(caster, SyncCharacterPacket.from(data));

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS,
                0.7f, 1.5f);

        // Particle effects
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    15, 0.4, 0.4, 0.4, 0.1);
        }

        // Log results
        String logMsg = String.format("Создание ячеек: %s потратил %d единиц чародейства и создал ячейку %d уровня (всего ячеек этого уровня: %d/%d).",
                caster.getName().getString(), pointsCost, targetLevel, data.getCurrentSpellSlots(targetLevel), data.getMaxSpellSlots(targetLevel));
        CombatLogManager.logAndSync(logMsg, caster);

        // Set cooldowns (bonus action layout)
        if (!isCreative) {
            int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(caster);
            if (activeLayout == 1) {
                com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(caster, false);
            } else if (activeLayout == 2) {
                com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(caster);
            }
        }
    }
}
