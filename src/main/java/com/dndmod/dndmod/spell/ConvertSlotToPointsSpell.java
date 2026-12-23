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

public class ConvertSlotToPointsSpell extends Spell {
    public ConvertSlotToPointsSpell() {
        super(
                "slot_to_sorcery_points",
                "Преобразование ячейки (Convert Slot to Points)",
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

        int targetLevel = castLevel > 0 ? castLevel : 1;
        int currentSlots = data.getCurrentSpellSlots(targetLevel);
        
        if (currentSlots <= 0) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_slots_remaining"), true);
            return;
        }

        // Calculate sorcery points gained based on slot level
        int pointsGained = switch (targetLevel) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 5;
            case 4 -> 6;
            case 5 -> 7;
            default -> 0;
        };

        if (pointsGained <= 0) return;

        // Spend spell slot
        data.setCurrentSpellSlots(targetLevel, currentSlots - 1);
        
        // Add Sorcery Points (allowing overflow/uncapped)
        int currentPoints = data.getClassResourceCharges();
        data.setClassResourceChargesUncapped(currentPoints + pointsGained);

        // Sync with client
        PacketDistributor.sendToPlayer(caster, SyncCharacterPacket.from(data));

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);

        // Particle effects
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    15, 0.4, 0.4, 0.4, 0.1);
        }

        // Log results
        String logMsg = String.format("Преобразование ячейки: %s пожертвовал ячейку %d уровня и получил %d единиц чародейства (всего единиц: %d/%d).",
                caster.getName().getString(), targetLevel, pointsGained, data.getClassResourceCharges(), data.getMaxClassResource());
        CombatLogManager.logAndSync(logMsg, caster);

        // Set cooldowns (bonus action layout)
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(caster);
        if (activeLayout == 1) {
            caster.getPersistentData().putInt("DndLayout1Cooldown", 120);
            int cd2 = caster.getPersistentData().getInt("DndLayout2Cooldown");
            PacketDistributor.sendToPlayer(caster, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
        } else if (activeLayout == 2) {
            caster.getPersistentData().putInt("DndLayout2Cooldown", 120);
            int cd1 = caster.getPersistentData().getInt("DndLayout1Cooldown");
            PacketDistributor.sendToPlayer(caster, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
        }
    }
}
