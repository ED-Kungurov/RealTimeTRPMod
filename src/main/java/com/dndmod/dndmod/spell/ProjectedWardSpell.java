package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.Set;

public class ProjectedWardSpell extends Spell {

    public ProjectedWardSpell() {
        super(
                "projected_ward",
                "Проекция защиты (Projected Ward)",
                MagicSchool.ABJURATION,
                0,     // Level 0 (Class ability)
                false, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Concentration
                false, // Ritual
                true,  // Guaranteed hit
                null,  // Saving throw
                75.0,  // 15 blocks (75 feet)
                null,  // No damage
                Set.of(CharacterClass.WIZARD)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public boolean isBonusAction() { return true; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        LivingEntity target = targets.get(0);

        int currentWard = caster.getPersistentData().getInt("ArcaneWardHp");
        if (currentWard <= 0) {
            caster.displayClientMessage(Component.translatable("message.dndmod.projected_ward.no_ward"), true);
            return;
        }

        // Записываем связи
        target.getPersistentData().putUUID("ProjectedWardSharedWith", caster.getUUID());
        target.getPersistentData().putInt("ProjectedWardTicks", 240);

        caster.getPersistentData().putUUID("ProjectedWardSharedTarget", target.getUUID());
        caster.getPersistentData().putInt("ProjectedWardTicks", 240);

        CombatLogManager.logAndSync("Проекция защиты: Вы разделили свою магическую защиту с " + target.getName().getString() + " на 12 секунд.", caster);
        if (target instanceof ServerPlayer targetPlayer) {
            CombatLogManager.logAndSync(caster.getName().getString() + " разделил с вами свою магическую защиту на 12 секунд.", targetPlayer);
        }
    }
}
