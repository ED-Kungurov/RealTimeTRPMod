package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket;
import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.custom.DataDrivenManeuver;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ManeuverRegistry {
    private static final Map<String, Maneuver> REGISTRY = new ConcurrentHashMap<>();
    private static final Map<String, Maneuver> BUILTIN_MANEUVERS = new LinkedHashMap<>();
    private static final Set<String> CUSTOM_MANEUVER_IDS = ConcurrentHashMap.newKeySet();

    static {
        register(new Maneuver("lunging_attack", "Атака с выпадом (Lunging Attack)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.lunging_attack"), true);
            }
        });

        register(new Maneuver("pushing_attack", "Толкающая атака (Pushing Attack)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.pushing_attack"), true);
            }
        });

        register(new Maneuver("precision_attack", "Точная атака (Precision Attack)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.precision_attack"), true);
            }
        });

        register(new Maneuver("rally", "Сплочение (Rally)", true, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.rally"), true);
            }
        });

        register(new Maneuver("goading_attack", "Провоцирующая атака (Goading Attack)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.goading_attack"), true);
            }
        });

        register(new Maneuver("disarming_attack", "Обезоруживающая атака (Disarming Attack)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.disarming_attack"), true);
            }
        });

        register(new Maneuver("feinting_attack", "Атака с финтом (Feinting Attack)", true, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.feinting_attack"), true);
            }
        });

        register(new Maneuver("distracting_strike", "Отвлекающий удар (Distracting Strike)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.distracting_strike"), true);
            }
        });

        register(new Maneuver("sweeping_attack", "Широкая атака (Sweeping Attack)", false, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.sweeping_attack"), true);
            }
        });

        register(new Maneuver("parry", "Парирование (Parry)", true, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.parry"), true);
            }
        });

        register(new Maneuver("riposte", "Ответный удар (Riposte)", true, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                executor.displayClientMessage(Component.translatable("message.dndmod.maneuver.riposte"), true);
            }
        });

        register(new Maneuver("evasive_footwork", "Активное уклонение (Evasive Footwork)", true, Set.of(CharacterClass.WARRIOR)) {
            @Override
            public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
                CharacterData data = CharacterCapability.getCharacterData(executor);
                if (data == null || !data.isCharacterCreated()) return;

                if (!com.dndmod.dndmod.character.SubclassIdentifiers.BATTLE_MASTER.equals(data.getCharacterSubclass()) && !data.hasFeat("martial_adept")) {
                    return;
                }

                int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(executor);
                if (activeLayout == 1 && executor.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                    executor.displayClientMessage(Component.translatable("message.dndmod.action_recharging"), true);
                    return;
                }
                if (activeLayout == 2 && executor.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                    executor.displayClientMessage(Component.translatable("message.dndmod.bonus_recharging"), true);
                    return;
                }

                // БАГФИКС: Ранее «Активное уклонение» блокировалось и списывало кость превосходства даже в режиме Творчества,
                // а уведомление об активации всегда отправлялось пакетом ExecuteManeuverPacket даже при отказе (КД или 0 костей).
                // ПРИЧИНА: Отсутствовала проверка isCreative() и отправка уведомления только после успешного применения.
                boolean isCreative = executor.isCreative();
                int charges = data.getClassResourceCharges();
                if (!isCreative && charges <= 0) {
                    executor.displayClientMessage(Component.translatable("message.dndmod.no_superiority_dice"), true);
                    return;
                }

                int dieSize = data.getNextSuperiorityDieSize();
                if (dieSize <= 0) dieSize = 8; // fallback

                // Spend 1 superiority die (outside creative)
                if (!isCreative) {
                    data.setClassResourceCharges(charges - 1);
                    PacketDistributor.sendToPlayer(executor, SyncCharacterPacket.from(data));
                }

                // Roll superiority die
                int rollVal = WeaponManager.roll(dieSize);

                // Set NBT AC Bonus and Ticks
                DamageRelations.setStatusTick(executor, "EvasiveFootworkAcBonus", rollVal);
                DamageRelations.setStatusTick(executor, "EvasiveFootworkTicks", 240); // 12 seconds

                // Фикс перезарядки дополнительной атаки для приемов.
                // Причина бага: При использовании приемов напрямую (например, "evasive_footwork") кулдаун жестко зашивался в 120 тиков.
                // Решение: Вызываем triggerLayout1Cooldown(executor, false) или triggerLayout2Cooldown(executor) для правильного распределения кулдаунов.
                if (activeLayout == 1) {
                    com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(executor, false);
                } else if (activeLayout == 2) {
                    com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(executor);
                }

                // Log to Combat Log
                String logMsg = "Активное уклонение: Потрачена кость превосходства. КД увеличен на " + rollVal + " (d" + dieSize + ": [" + rollVal + "]) на 12 секунд.";
                CombatLogManager.logAndSync(logMsg, executor);

                // Play sound and spawn particles
                executor.level().playSound(null, executor.getX(), executor.getY(), executor.getZ(),
                        SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1.0f, 1.0f);

                if (executor.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                            executor.getX(), executor.getY() + 1.0, executor.getZ(),
                            5, 0.3, 0.3, 0.3, 0.0);
                }

                com.dndmod.dndmod.event.ModEvents.sendNotification(executor, "spell.dndmod.evasive_footwork", "evasive_footwork");
            }
        });

        BUILTIN_MANEUVERS.putAll(REGISTRY);
    }

    public static Maneuver getBuiltinManeuver(String id) {
        return id != null ? BUILTIN_MANEUVERS.get(id) : null;
    }

    public static synchronized void replaceCustomManeuvers(Collection<DataDrivenManeuver> customManeuvers) {
        for (String oldCustomId : CUSTOM_MANEUVER_IDS) {
            Maneuver builtin = BUILTIN_MANEUVERS.get(oldCustomId);
            if (builtin != null) {
                REGISTRY.put(oldCustomId, builtin);
            } else {
                REGISTRY.remove(oldCustomId);
            }
        }
        CUSTOM_MANEUVER_IDS.clear();
        if (customManeuvers == null) return;
        for (DataDrivenManeuver maneuver : customManeuvers) {
            if (maneuver == null || maneuver.getId() == null || maneuver.getId().isEmpty()) continue;
            REGISTRY.put(maneuver.getId(), maneuver);
            CUSTOM_MANEUVER_IDS.add(maneuver.getId());
        }
    }

    public static void register(Maneuver maneuver) {
        REGISTRY.put(maneuver.getId(), maneuver);
    }

    public static Maneuver getManeuver(String id) {
        return REGISTRY.get(id);
    }

    public static Map<String, Maneuver> getRegisteredManeuvers() {
        return REGISTRY;
    }
}
