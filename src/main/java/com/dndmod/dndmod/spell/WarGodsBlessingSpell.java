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
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.Set;

/**
 * Умение Благословение бога войны (War God's Blessing).
 * Бонусное действие, дистанция 15 блоков (45 футов). Тратит 1 заряд Божественного канала.
 * Следующая атака цели получает +10 к попаданию при промахе.
 * Если атака попала бы и без этого, заряд возвращается жрецу.
 */
public class WarGodsBlessingSpell extends Spell {
    public WarGodsBlessingSpell() {
        super(
                "war_gods_blessing",
                "Божественный канал: Благословение бога войны",
                MagicSchool.ABJURATION,
                0,
                false, false, false,
                ItemStack.EMPTY, 0,
                false, false, true,
                null,
                45.0, // Range = 45 feet (15 blocks)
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
            caster.displayClientMessage(Component.literal("§cНет цели для благословения!"), true);
            return;
        }
        LivingEntity target = targets.get(0);
        if (target == null || !target.isAlive()) {
            caster.displayClientMessage(Component.literal("§cЦель мертва или не найдена!"), true);
            return;
        }
        if (target == caster) {
            caster.displayClientMessage(Component.literal("§cВы не можете благословить самого себя этой способностью!"), true);
            return;
        }

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int cdCharges = casterData.getClassResourceCharges();
        if (cdCharges <= 0) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_channel_divinity"), true);
            return;
        }

        // Spend charge
        casterData.setClassResourceCharges(cdCharges - 1);
        PacketDistributor.sendToPlayer(caster, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(casterData));

        target.getPersistentData().putBoolean("WarGodsBlessingActive", true);
        target.getPersistentData().putUUID("WarGodsBlessingCaster", caster.getUUID());

        String logMsg = String.format("Благословение бога войны: наложено на %s. Потрачен 1 заряд Божественного канала.", target.getName().getString());
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer targetPlayer) {
            CombatLogManager.logAndSync(String.format("Благословение бога войны: жрец %s наложил на вас благословение. +10 к следующей атаке при промахе.", caster.getName().getString()), targetPlayer);
        }
    }
}
