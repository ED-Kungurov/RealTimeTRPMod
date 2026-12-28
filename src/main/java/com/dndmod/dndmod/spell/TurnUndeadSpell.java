package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/**
 * Класс умения Изгнание нежити (Turn Undead) и Уничтожение нежити (Destroy Undead) жреца.
 * Фикс/фича: Ранее умение отсутствовало в игре.
 * Решение: Полная реализация спасброска, проверок видимости/слуха (не слепой/не глухой),
 * эффекта испуга (frightened), убегания (TurnedTicks) и мгновенного уничтожения нежити по уровню CR.
 */
public class TurnUndeadSpell extends Spell {
    public TurnUndeadSpell() {
        super(
                "turn_undead",
                "Божественный канал: Изгнание нежити (Turn Undead)",
                MagicSchool.ABJURATION,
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

        // Spellcasting DC for Cleric is based on WISDOM
        int wisMod = casterData.getAbilityModifier(AbilityType.WISDOM);
        int profBonus = casterData.getProficiencyBonus();
        int dc = 8 + wisMod + profBonus;

        double radius = 15.0; // 15 blocks
        net.minecraft.world.phys.AABB area = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> undeadList = caster.level().getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity.isAlive() && entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
        );

        int affectedCount = 0;
        int destroyedCount = 0;
        int clericLevel = casterData.getLevel();

        for (LivingEntity undead : undeadList) {
            // Check line of sight and see/hear check (and not blind/deaf)
            boolean canSee = undead.hasLineOfSight(caster) && com.dndmod.dndmod.effect.ModEffects.canSee(undead);
            boolean canHear = com.dndmod.dndmod.effect.ModEffects.canHear(undead);

            if (canSee || canHear) {
                // Wisdom saving throw against Cleric Spell Save DC
                // БАГФИКС: Изгнание нежити накладывает испуг, но не устанавливало DndSaveVsFrightened.
                boolean saveSucceeded;
                undead.getPersistentData().putBoolean("DndSaveVsFrightened", true);
                try {
                    saveSucceeded = TurnTheUnholySpell.rollWisdomSave(undead, caster, dc, false);
                } finally {
                    undead.getPersistentData().remove("DndSaveVsFrightened");
                }
                if (!saveSucceeded) {
                    affectedCount++;

                    // Destroy Undead (Уничтожение нежити) logic:
                    // Destroy CR <= 2 at Cleric Level 5+
                    // Destroy CR <= 3 at Cleric Level 8+
                    int cr = com.dndmod.dndmod.character.MobDangerRating.getCR(undead.getType());
                    boolean destroyed = false;
                    if (clericLevel >= 8 && cr <= 3) {
                        destroyed = true;
                    } else if (clericLevel >= 5 && cr <= 2) {
                        destroyed = true;
                    }

                    if (destroyed) {
                        destroyedCount++;
                        // Instantly destroy the undead (deals magical damage exceeding max HP)
                        undead.hurt(undead.damageSources().magic(), Float.MAX_VALUE);

                        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH,
                                    undead.getX(), undead.getY() + 1.0, undead.getZ(),
                                    15, 0.3, 0.3, 0.3, 0.0);
                        }
                    } else {
                        // Apply frightened condition for 1 minute (1200 ticks)
                        undead.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                com.dndmod.dndmod.effect.ModEffects.FRIGHTENED, 1200, 0));

                        // Set NBT for Turned fleeing AI
                        undead.getPersistentData().putInt("TurnedTicks", 1200);
                        undead.getPersistentData().putUUID("TurnedCasterUuid", caster.getUUID());

                        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                                    undead.getX(), undead.getY() + 1.0, undead.getZ(),
                                    10, 0.3, 0.3, 0.3, 0.02);
                        }
                    }
                }
            }
        }

        // Bell Sound Effect
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        String logMsg = "Божественный канал: " + caster.getName().getString() + 
                " использует Изгнание нежити. Изгнано нежити: " + (affectedCount - destroyedCount) + 
                ", Уничтожено нежити: " + destroyedCount + " из " + undeadList.size() + " в радиусе 15 блоков.";
        CombatLogManager.logAndSync(logMsg, caster);
    }

    @Override
    public boolean isHarmful() {
        return true;
    }
}
