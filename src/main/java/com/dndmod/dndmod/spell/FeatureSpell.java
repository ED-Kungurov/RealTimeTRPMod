package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import net.minecraft.world.item.ItemStack;
import java.util.Set;

public class FeatureSpell extends Spell {
    private final boolean bonusAction;

    public FeatureSpell(String id, String name, Set<CharacterClass> classes) {
        this(id, name, false, classes);
    }

    public FeatureSpell(String id, String name, boolean bonusAction, Set<CharacterClass> classes) {
        super(id, name, MagicSchool.EVOCATION, 0, false, false, false, ItemStack.EMPTY, 0, false, false, true, null, 0, null, classes);
        this.bonusAction = bonusAction;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public boolean isBonusAction() {
        return bonusAction;
    }

    @Override
    public void cast(net.minecraft.server.level.ServerPlayer caster, java.util.List<net.minecraft.world.entity.LivingEntity> targets, net.minecraft.core.BlockPos targetBlockPos, int castLevel) {
        // Реализуется конкретными обработчиками особенностей / подклассами
    }
}
