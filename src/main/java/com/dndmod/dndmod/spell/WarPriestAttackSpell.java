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
        if (targets == null || targets.isEmpty()) {
            caster.displayClientMessage(Component.literal("§cНет цели для атаки!"), true);
            return;
        }
        LivingEntity target = targets.get(0);
        if (target == null || !target.isAlive()) {
            caster.displayClientMessage(Component.literal("§cЦель мертва или не найдена!"), true);
            return;
        }

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int wisMod = casterData.getAbilityModifier(AbilityType.WISDOM);
        int maxCharges = Math.max(1, wisMod);
        int spentCharges = caster.getPersistentData().getInt("WarPriestSpentCharges");
        if (spentCharges >= maxCharges) {
            caster.displayClientMessage(Component.literal("§cУ вас нет зарядов Боевого священника!"), true);
            return;
        }

        // Consume charge
        caster.getPersistentData().putInt("WarPriestSpentCharges", spentCharges + 1);

        // Apply layout cooldown (bonus action)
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

        // Perform attack bypassing cooldowns
        caster.getPersistentData().putBoolean("BypassAttackCooldown", true);
        caster.getPersistentData().putDouble("MeleeAttackScale", 1.0);

        caster.attack(target);

        caster.getPersistentData().remove("BypassAttackCooldown");
        caster.getPersistentData().remove("MeleeAttackScale");

        String logMsg = String.format("Боевой священник: Использовано бонусное действие для атаки. Потрачен 1 заряд (%d/%d осталось).", maxCharges - (spentCharges + 1), maxCharges);
        CombatLogManager.logAndSync(logMsg, caster);
    }
}
