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

public class ArcaneRecoverySpell extends Spell {
    public ArcaneRecoverySpell() {
        super(
                "arcane_recovery",
                "Магическое восстановление (Arcane Recovery)",
                MagicSchool.EVOCATION,
                1, // Level 1 (to enable the slot selection wheel on the client)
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
                Set.of(CharacterClass.WIZARD)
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
        int maxSlots = data.getMaxSpellSlots(targetLevel);
        
        if (currentSlots >= maxSlots) {
            caster.displayClientMessage(Component.translatable("message.dndmod.spell_slots_full"), true);
            return;
        }

        // Restore slot
        data.setCurrentSpellSlots(targetLevel, currentSlots + 1);

        // Sync with client
        PacketDistributor.sendToPlayer(caster, SyncCharacterPacket.from(data));

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.5f);

        // Particle effects
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    15, 0.4, 0.4, 0.4, 0.1);
        }

        // Log results
        String logMsg = String.format("Магическое восстановление: %s восстанавливает ячейку %d уровня (осталось зарядов: %d/%d).",
                caster.getName().getString(), targetLevel, data.getClassResourceCharges(), data.getMaxClassResource());
        CombatLogManager.logAndSync(logMsg, caster);

        // Set cooldowns (bonus action layout)
        // БАГФИКС: В креативе ставился кулдаун на хотбар, а при вызове на Layout 1 отправлялся 2-аргументный SyncLayoutCooldownsPacket,
        // который перезаписывал DndLayout1CombatCooldown полным 120-тиковым кулдауном.
        // ПРИЧИНА СБОЯ: Отсутствовала проверка caster.isCreative() и использовался устаревший конструктор SyncLayoutCooldownsPacket.
        if (!caster.isCreative()) {
            int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(caster);
            if (activeLayout == 1) {
                com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(caster, false);
            } else if (activeLayout == 2) {
                com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(caster);
            }
        }
    }
}
