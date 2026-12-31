package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.Set;

/**
 * Умение Боевой священник (War Priest).
 * Позволяет совершить melee атаку бонусным действием, минуя перезарядку.
 */
public class WarPriestAttackSpell extends Spell {
    public WarPriestAttackSpell() {
        super(
                "war_priest_attack",
                "Атака боевого священника",
                MagicSchool.EVOCATION,
                0,
                false, false, false,
                ItemStack.EMPTY, 0,
                false, false, true,
                null,
                15.0, // Range = 15 feet (5 blocks)
                null,
                Set.of(CharacterClass.CLERIC)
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
        return 0;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // БАГФИКС: Сообщения «Боевого священника» были захардкожены через Component.literal,
        // заряды списывались даже в Творчестве, а ручная запись 120 затирала cd1Combat.
        // ПРИЧИНА: Отсутствовали ключи локализации, проверка isCreative() и вызов triggerLayout1Cooldown/triggerLayout2Cooldown.
        if (targets == null || targets.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.war_priest_no_target"), true);
            return;
        }
        LivingEntity target = targets.get(0);
        if (target == null || !target.isAlive()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.war_priest_invalid_target"), true);
            return;
        }

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        boolean isCreative = caster.isCreative();
        int wisMod = casterData.getAbilityModifier(AbilityType.WISDOM);
        int maxCharges = Math.max(1, wisMod);
        int spentCharges = caster.getPersistentData().getInt("WarPriestSpentCharges");
        if (!isCreative && spentCharges >= maxCharges) {
            caster.displayClientMessage(Component.translatable("message.dndmod.war_priest_no_charges"), true);
            return;
        }

        // Consume charge (outside creative)
        int newSpent = spentCharges;
        if (!isCreative) {
            newSpent = spentCharges + 1;
            caster.getPersistentData().putInt("WarPriestSpentCharges", newSpent);
        }

        // Apply layout cooldown (bonus action)
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(caster);
        if (activeLayout == 1) {
            com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(caster, false);
        } else if (activeLayout == 2) {
            com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(caster);
        }

        // Perform attack bypassing cooldowns
        caster.getPersistentData().putBoolean("BypassAttackCooldown", true);
        caster.getPersistentData().putDouble("MeleeAttackScale", 1.0);

        caster.attack(target);

        caster.getPersistentData().remove("BypassAttackCooldown");
        caster.getPersistentData().remove("MeleeAttackScale");

        String logMsg = String.format("Боевой священник: Использовано бонусное действие для атаки. Потрачен 1 заряд (%d/%d осталось).", Math.max(0, maxCharges - newSpent), maxCharges);
        CombatLogManager.logAndSync(logMsg, caster);
    }
}
