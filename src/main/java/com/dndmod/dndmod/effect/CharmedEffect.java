package com.dndmod.dndmod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;

/**
 * Эффект Очарования (Charmed).
 * Исправление бага/ограничения: переводит агрессивных мобов в нейтральное состояние по отношению к наложившему.
 * Для жителей временно повышает репутацию с наложившим (Major Positive Gossip), а по окончании эффекта
 * репутация падает со значительным штрафом (Major Negative Gossip).
 * Для игроков блокирует возможность атаковать наложившего (как физически, так и заклинаниями).
 * Включает специфические изменения поведения животных и растений (козы, броненосцы, иглобрюхи, верблюды, лисы и др.) под действием эффекта.
 */
public class CharmedEffect extends MobEffect {
    private static java.lang.reflect.Field DATA_TRUSTED_ID_0_FIELD = null;
    private static java.lang.reflect.Field DATA_TRUSTED_ID_1_FIELD = null;

    protected CharmedEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true; // Apply logic every tick
    }

    @Override
    public boolean applyEffectTick(LivingEntity living, int amplifier) {
        if (living.level().isClientSide()) {
            return true;
        }

        java.util.UUID sourceUuid = living.getPersistentData().hasUUID("CharmedSource") ?
                living.getPersistentData().getUUID("CharmedSource") : null;
        net.minecraft.world.entity.Entity source = null;
        if (sourceUuid != null && living.level() instanceof ServerLevel sl) {
            source = sl.getEntity(sourceUuid);
        }

        // If the charmed entity is a Mob and the source is player, instantly pacify it
        if (living instanceof Mob mob && source instanceof LivingEntity le) {
            if (mob.getTarget() == le) {
                mob.setTarget(null);
            }
            if (mob.getLastHurtByMob() == le) {
                mob.setLastHurtByMob(null);
            }
        }

        // --- СПЕЦИФИЧЕСКИЕ ЭФФЕКТЫ ДЛЯ ОТДЕЛЬНЫХ МОБОВ (Очарование животных и растений) ---

        // 1. Коза (Goat): отмена тарана и атак через ИИ Brain
        if (living instanceof net.minecraft.world.entity.animal.goat.Goat goat) {
            goat.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.RAM_TARGET);
            goat.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
        }

        // 2. Иглобрюх (Pufferfish): не надувается при приближении игрока
        if (living instanceof net.minecraft.world.entity.animal.Pufferfish puffer) {
            puffer.setPuffState(0);
        }

        // 3. Броненосец (Armadillo): не сворачивается в клубок при приближении игрока
        if (living instanceof net.minecraft.world.entity.animal.armadillo.Armadillo armadillo) {
            armadillo.switchToState(net.minecraft.world.entity.animal.armadillo.Armadillo.ArmadilloState.IDLE);
        }

        // 4. Крипер (Creeper): не взрывается (принудительно сдувается)
        if (living instanceof net.minecraft.world.entity.monster.Creeper creeper) {
            creeper.setSwellDir(-1);
        }

        // 5. Временное приручение коней, верблюдов, лам (AbstractHorse)
        if (living instanceof net.minecraft.world.entity.animal.horse.AbstractHorse horse && source instanceof Player player) {
            if (!horse.isTamed()) {
                living.getPersistentData().putBoolean("WasNotTamedBeforeCharm", true);
                horse.setTamed(true);
                horse.setOwnerUUID(player.getUUID());
            }
        }

        // 6. Временное приручение приручаемых животных (кошка, волк, попугай)
        if (living instanceof net.minecraft.world.entity.TamableAnimal tamable && source instanceof Player player) {
            if (!tamable.isTame()) {
                living.getPersistentData().putBoolean("WasNotTamedBeforeCharm", true);
                tamable.tame(player);
            }
        }

        // 7. Временная доверчивость оцелота
        if (living instanceof net.minecraft.world.entity.animal.Ocelot ocelot) {
            if (!getOcelotTrusting(ocelot)) {
                living.getPersistentData().putBoolean("WasNotTrustingBeforeCharm", true);
                setOcelotTrusting(ocelot, true);
            }
        }

        // 8. Временное доверие лисы
        if (living instanceof net.minecraft.world.entity.animal.Fox fox && source instanceof Player player) {
            if (!checkFoxTrusts(fox, player.getUUID())) {
                living.getPersistentData().putBoolean("WasNotFoxTrustedBeforeCharm", true);
                addFoxTrusted(fox, player.getUUID());
            }
        }

        return true;
    }

    @Override
    public void onEffectStarted(LivingEntity living, int amplifier) {
        if (living.level().isClientSide()) return;
        java.util.UUID sourceUuid = living.getPersistentData().hasUUID("CharmedSource") ?
                living.getPersistentData().getUUID("CharmedSource") : null;
        if (sourceUuid == null) return;
        
        // Villager Gossip/Reputation Bonus
        if (living instanceof net.minecraft.world.entity.npc.Villager villager) {
            int bonus = net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE.max / 2;
            villager.getGossips().add(sourceUuid, net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE, bonus);
            living.getPersistentData().putInt("CharmedGossipBonus", bonus);
        }
    }

    // Прямые методы для Оцелота (Ocelot) и Лисы (Fox) через AccessTransformer (без рефлексии)
    public static boolean getOcelotTrusting(net.minecraft.world.entity.animal.Ocelot ocelot) {
        return ocelot.isTrusting();
    }

    public static void setOcelotTrusting(net.minecraft.world.entity.animal.Ocelot ocelot, boolean trusting) {
        ocelot.setTrusting(trusting);
    }

    public static boolean checkFoxTrusts(net.minecraft.world.entity.animal.Fox fox, java.util.UUID uuid) {
        return uuid != null && fox.trusts(uuid);
    }

    public static void clearFoxTrusted(net.minecraft.world.entity.animal.Fox fox, java.util.UUID uuid) {
        if (uuid == null) return;
        if (fox.getEntityData().get(net.minecraft.world.entity.animal.Fox.DATA_TRUSTED_ID_0).filter(u -> u.equals(uuid)).isPresent()) {
            fox.getEntityData().set(net.minecraft.world.entity.animal.Fox.DATA_TRUSTED_ID_0, java.util.Optional.empty());
        } else if (fox.getEntityData().get(net.minecraft.world.entity.animal.Fox.DATA_TRUSTED_ID_1).filter(u -> u.equals(uuid)).isPresent()) {
            fox.getEntityData().set(net.minecraft.world.entity.animal.Fox.DATA_TRUSTED_ID_1, java.util.Optional.empty());
        }
    }

    public static void addFoxTrusted(net.minecraft.world.entity.animal.Fox fox, java.util.UUID uuid) {
        if (uuid != null) {
            fox.addTrustedUUID(uuid);
        }
    }
}
