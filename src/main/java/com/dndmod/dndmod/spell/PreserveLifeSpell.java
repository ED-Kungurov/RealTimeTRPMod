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
import java.util.ArrayList;

public class PreserveLifeSpell extends Spell {

    public PreserveLifeSpell() {
        super(
                "preserve_life",
                "Божественный канал: Сохранение жизни (Channel Divinity: Preserve Life)",
                MagicSchool.EVOCATION,
                0,
                false,
                false,
                false,
                ItemStack.EMPTY, 0,
                false,
                false,
                true,
                null,
                45.0,
                null,
                Set.of(CharacterClass.CLERIC)
        );
    }

    private boolean isUndeadOrConstruct(LivingEntity entity) {
        if (entity.isInvertedHealAndHarm()) return true;
        if (entity instanceof net.minecraft.world.entity.animal.IronGolem) return true;
        if (entity instanceof net.minecraft.world.entity.animal.SnowGolem) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        return path.contains("golem") || path.contains("undead");
    }

    @Override
    public boolean isBonusAction() {
        return false; // Требует действия (1-я страница книги)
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

        // Лимит ХП для лечения равен уровню жреца умноженному на 5
        int totalPool = data.getLevel() * 5;
        int pool = totalPool;

        // Отфильтровываем валидные цели (макс 5 целей)
        List<LivingEntity> eligibleTargets = new ArrayList<>();
        for (LivingEntity target : targets) {
            if (target == null || target.isRemoved() || !target.isAlive()) continue;
            if (isUndeadOrConstruct(target)) continue;
            eligibleTargets.add(target);
            if (eligibleTargets.size() >= 5) break;
        }

        // Собираем информацию о здоровье
        List<HealTargetInfo> allInfos = new ArrayList<>();
        for (LivingEntity target : eligibleTargets) {
            int maxHp = (int) target.getMaxHealth();
            int currentHp = (int) target.getHealth();
            int halfMax = (int) Math.ceil(maxHp / 2.0);
            int maxNeeded = Math.max(0, halfMax - currentHp);

            allInfos.add(new HealTargetInfo(target, maxNeeded));
        }

        // Распределяем с помощью копии списка активных
        List<HealTargetInfo> active = new ArrayList<>();
        for (HealTargetInfo info : allInfos) {
            if (info.maxNeeded > 0) {
                active.add(info);
            }
        }

        while (pool > 0 && !active.isEmpty()) {
            int activeCount = active.size();
            int share = pool / activeCount;
            
            if (share <= 0) {
                for (int i = 0; i < active.size() && pool > 0; i++) {
                    HealTargetInfo info = active.get(i);
                    info.allocated += 1;
                    pool -= 1;
                }
                break;
            }

            List<HealTargetInfo> nextActive = new ArrayList<>();
            for (HealTargetInfo info : active) {
                int remainingNeeded = info.maxNeeded - info.allocated;
                int toGive = Math.min(share, remainingNeeded);
                info.allocated += toGive;
                pool -= toGive;

                if (info.allocated < info.maxNeeded) {
                    nextActive.add(info);
                }
            }
            active = nextActive;
        }

        // Применяем исцеление
        StringBuilder targetsLog = new StringBuilder("Сохранение жизни: выбранные цели:\n");
        boolean healedAny = false;

        for (HealTargetInfo info : allInfos) {
            if (info.allocated > 0) {
                info.entity.heal((float) info.allocated);
                healedAny = true;

                // Эффекты
                try {
                    if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                info.entity.getX(), info.entity.getY() + 1.0, info.entity.getZ(),
                                10, 0.3, 0.5, 0.3, 0.1
                        );
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.HEART,
                                info.entity.getX(), info.entity.getY() + 1.2, info.entity.getZ(),
                                3, 0.2, 0.3, 0.2, 0.05
                        );
                    }
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }

                caster.level().playSound(null, info.entity.getX(), info.entity.getY(), info.entity.getZ(),
                        net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.2f);

                targetsLog.append("- ").append(info.entity.getName().getString())
                          .append(": восстановлено ").append(info.allocated).append(" ОЗ (текущее здоровье: ").append((int)info.entity.getHealth()).append("/").append((int)info.entity.getMaxHealth()).append(")\n");
            } else {
                targetsLog.append("- ").append(info.entity.getName().getString())
                          .append(": не требует лечения (уже >= 50% здоровья)\n");
            }
        }

        if (!healedAny) {
            targetsLog.append("(ни одна цель не была излечена)\n");
        }

        targetsLog.append("Нераспределенный остаток пула лечения: ").append(pool).append(" ОЗ.");
        CombatLogManager.logAndSync(targetsLog.toString(), caster);
    }

    private static class HealTargetInfo {
        final LivingEntity entity;
        final int maxNeeded;
        int allocated = 0;

        HealTargetInfo(LivingEntity entity, int maxNeeded) {
            this.entity = entity;
            this.maxNeeded = maxNeeded;
        }
    }
}
