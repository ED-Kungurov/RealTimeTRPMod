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

import java.util.List;
import java.util.Set;

/**
 * Класс умения "Божественный канал: Очарование животных и растений" (Charm Animals and Plants).
 * Умение Жреца Домена Природы, получаемое на 2-м уровне.
 */
public class CharmAnimalsAndPlantsSpell extends Spell {
    public CharmAnimalsAndPlantsSpell() {
        super(
                "charm_animals_and_plants",
                "Божественный канал: Очарование животных и растений",
                MagicSchool.ENCHANTMENT,
                0, // Level 0 (Channel Divinity feature)
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                45.0, // Range = 45 feet (15 blocks)
                null, // Damage type
                Set.of(CharacterClass.CLERIC)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        // Spellcasting DC is based on WISDOM
        int wisMod = casterData.getAbilityModifier(AbilityType.WISDOM);
        int profBonus = casterData.getProficiencyBonus();
        int dc = 8 + wisMod + profBonus;

        double radius = 15.0; // 15 blocks
        net.minecraft.world.phys.AABB area = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> potentialTargets = caster.level().getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity.isAlive() && isCharmTarget(entity)
        );

        int affectedCount = 0;

        for (LivingEntity entity : potentialTargets) {
            // Проверка видимости: существо должно видеть жреца (у него нет слепоты, и есть линия взора)
            boolean canSee = entity.hasLineOfSight(caster) && com.dndmod.dndmod.effect.ModEffects.canSee(entity);
            if (canSee) {
                if (com.dndmod.dndmod.weapon.WeaponManager.isImmuneToCharmed(entity)) {
                    CombatLogManager.logAndSync("Аура преданности защищает " + entity.getName().getString() + " от очарования.", caster);
                    continue;
                }
                // Wisdom saving throw against Cleric Spell Save DC
                boolean saveSucceeded;
                entity.getPersistentData().putBoolean("DndSaveVsCharmed", true);
                try {
                    saveSucceeded = TurnTheUnholySpell.rollWisdomSave(entity, caster, dc, false);
                } finally {
                    entity.getPersistentData().remove("DndSaveVsCharmed");
                }
                if (!saveSucceeded) {
                    affectedCount++;

                    // Устанавливаем NBT-источник очарования
                    entity.getPersistentData().putUUID("CharmedSource", caster.getUUID());

                    // Накладываем ванильный/кастомный эффект очарования на 1 минуту (1200 тиков)
                    entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            com.dndmod.dndmod.effect.ModEffects.CHARMED, 1200, 0));

                    // Спавним сердечки вокруг очарованного моба на сервере
                    if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                                entity.getX(), entity.getY() + 0.5, entity.getZ(),
                                7, 0.3, 0.3, 0.3, 0.0);
                    }
                }
            }
        }

        // Природный звук каста (звук применения заклинания вызывателя/иллюзиониста)
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 0.8f);

        String logMsg = "Божественный канал: " + caster.getName().getString() + 
                " использует Очарование животных и растений. Очаровано существ: " + affectedCount + 
                " из " + potentialTargets.size() + " в радиусе 15 блоков.";
        CombatLogManager.logAndSync(logMsg, caster);
    }

    @Override
    public boolean isHarmful() {
        return false;
    }

    /**
     * Проверяет, является ли сущность Зверем или Растением (согласно Minecraft / D&D 5e классификации).
     */
    public static boolean isCharmTarget(LivingEntity entity) {
        if (entity == null) return false;
        return entity instanceof net.minecraft.world.entity.animal.Animal
                || entity instanceof net.minecraft.world.entity.ambient.AmbientCreature
                || entity instanceof net.minecraft.world.entity.animal.WaterAnimal
                || entity instanceof net.minecraft.world.entity.animal.AbstractFish
                || entity instanceof net.minecraft.world.entity.monster.Creeper
                || entity instanceof net.minecraft.world.entity.monster.Spider
                || entity instanceof net.minecraft.world.entity.animal.Bee
                || entity instanceof net.minecraft.world.entity.animal.axolotl.Axolotl
                || entity instanceof net.minecraft.world.entity.monster.Bogged;
    }
}
