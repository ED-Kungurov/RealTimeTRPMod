package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.List;
import java.util.Set;

public class CloakOfShadowsSpell extends Spell {
    public CloakOfShadowsSpell() {
        super(
                "cloak_of_shadows",
                "Божественный канал: Плащ теней (Channel Divinity: Cloak of Shadows)",
                MagicSchool.ILLUSION,
                0, // Level 0 (active class feature)
                false, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null,
                0.0, // Self target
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
        // Накладываем невидимость на 30 секунд (600 тиков)
        // visible = false (чтобы не отображались частицы эффекта), showIcon = true
        caster.addEffect(new MobEffectInstance(
                MobEffects.INVISIBILITY,
                600, // 30 seconds
                0,
                false,
                false, // no particles!
                true
        ));

        // Помечаем игрока NBT-тегом, чтобы при атаке/заклинании невидимость спадала
        caster.getPersistentData().putBoolean("InvisibleBySpell", true);

        // Sound effect (негромкий мистический звук)
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.5f);

        CombatLogManager.logAndSync("Божественный канал: " + caster.getName().getString() + " использует Плащ теней и становится невидимым.", caster);
    }
}
