package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.MobDangerRating;
import com.dndmod.dndmod.character.AbilityScores;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.combat.CombatSystem;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.command.ModCommands;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.character.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Mob;
import com.dndmod.dndmod.ai.NoiseManager;
import com.dndmod.dndmod.ai.MobGroupAlertManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;


/**
 * Фасад серверных утилит и делегатов для обратной совместимости внешних вызовов.
 * Все @SubscribeEvent обработчики перенесены в специализированные классы пакета event.
 */
public class ModEvents {

    public static void sendNotification(net.minecraft.world.entity.Entity entity, String translationKey,
            String iconId) {
        if (entity instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player,
                    new com.dndmod.dndmod.network.packet.SyncNotificationPacket(translationKey, iconId));
        }
    }

    public static boolean isActionOnCooldown(net.minecraft.world.entity.Mob mob) {
        if (mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
            mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            return false;
        }
        int cooldown = mob.getPersistentData().getInt("DndActionCooldown");
        return cooldown > 0;
    }

    public static boolean isBonusActionOnCooldown(net.minecraft.world.entity.Mob mob) {
        if (mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
            mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            return false;
        }
        int cooldown = mob.getPersistentData().getInt("DndBonusActionCooldown");
        return cooldown > 0;
    }

    public static boolean hasJustActedInSameTick(net.minecraft.world.entity.Mob mob) {
        if (mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
            mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            return false;
        }
        long lastTick = mob.getPersistentData().getLong("DndLastActionTick");
        return lastTick == mob.level().getGameTime();
    }

    public static void triggerAction(net.minecraft.world.entity.Mob mob, int cooldownTicks) {
        mob.getPersistentData().putInt("DndActionCooldown", cooldownTicks);
        mob.getPersistentData().putLong("DndLastActionTick", mob.level().getGameTime());
    }

    public static void triggerAction(net.minecraft.world.entity.Mob mob) {
        int cooldown = 120; // 6 seconds
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
        if (path.contains("piglin_brute") || path.contains("vindicator")) {
            cooldown = 60; // 3 seconds
        }
        triggerAction(mob, cooldown);
    }

    public static void triggerBonusAction(net.minecraft.world.entity.Mob mob, int cooldownTicks) {
        mob.getPersistentData().putInt("DndBonusActionCooldown", cooldownTicks);
        mob.getPersistentData().putLong("DndLastActionTick", mob.level().getGameTime());
    }

    public static void triggerBonusAction(net.minecraft.world.entity.Mob mob) {
        triggerBonusAction(mob, 120); // 6 seconds
    }

    public static void unlockTutorial(ServerPlayer player, String tutorialId, boolean showToast) {
        if (player.level().isClientSide()) return;
        net.minecraft.nbt.CompoundTag pTag = getPersistedData(player);
        String key = "DndTutorial" + tutorialId.substring(0, 1).toUpperCase() + tutorialId.substring(1) + "Unlocked";
        if (!pTag.getBoolean(key)) {
            pTag.putBoolean(key, true);
            // Синхронизируем разблокировку с клиентом
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket(tutorialId, true, showToast));
        }
    }

    public static void unlockResistsTutorial(ServerPlayer player, boolean gotResist, boolean gotVulnerable, boolean gotImmune) {
        if (player.level().isClientSide()) return;
        net.minecraft.nbt.CompoundTag pTag = getPersistedData(player);
        if (!pTag.getBoolean("DndTutorialResistsUnlocked")) {
            pTag.putBoolean("DndTutorialResistsUnlocked", true);

            // Разблокируем все 3 статьи обучения (resists, resists_vulnerability, resists_immunity)
            // Но показываем только один тост с приоритетом: Иммунитет > Уязвимость > Сопротивление
            String selectedToastId = "resists";
            if (gotImmune) {
                selectedToastId = "resists_immunity";
            } else if (gotVulnerable) {
                selectedToastId = "resists_vulnerability";
            }

            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("resists", true, "resists".equals(selectedToastId)));
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("resists_vulnerability", true, "resists_vulnerability".equals(selectedToastId)));
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("resists_immunity", true, "resists_immunity".equals(selectedToastId)));
        }
    }

    // БАГФИКС: Конфликт ванильных всплывающих подсказок (например, рецепты лодки) с D&D подсказками, а также переполнение экрана подсказками.
    // ПРИЧИНА СБОЯ: Подсказки отправлялись мгновенно без учета других тостов и без приоритезации, что приводило к наслоению или полотну из подсказок.
    // РЕШЕНИЕ: Новая система использует приоритеты, очередь сообщений на клиенте с периодической проверкой занятости тостов Minecraft, а также отложенный показ.
    public static void handleD20RollTutorial(ServerPlayer player, int roll, boolean isAttack) {
        if (player.level().isClientSide()) return;
        net.minecraft.nbt.CompoundTag pTag = getPersistedData(player);

        if (!pTag.getBoolean("DndTutorialD20SystemUnlocked")) {
            pTag.putBoolean("DndTutorialD20SystemUnlocked", true);

            String toastId = "d20";
            if (isAttack) {
                if (roll == 20) {
                    toastId = "critical_success";
                } else if (roll == 1) {
                    toastId = "critical_miss";
                } else {
                    toastId = "attack";
                }
            } else {
                if (roll == 20) {
                    toastId = "critical_success";
                } else if (roll == 1) {
                    toastId = "critical_miss";
                } else {
                    toastId = "d20";
                }
            }

            pTag.putBoolean("DndTutorialD20Unlocked", true);
            pTag.putBoolean("DndTutorialCritical_successUnlocked", true);
            pTag.putBoolean("DndTutorialCritical_missUnlocked", true);

            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("d20", true, "d20".equals(toastId)));
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("critical_success", true, "critical_success".equals(toastId)));
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("critical_miss", true, "critical_miss".equals(toastId)));

            if (isAttack) {
                pTag.putBoolean("DndTutorialAttackUnlocked", true);
                PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("attack", true, "attack".equals(toastId)));
            }
        } else {
            if (isAttack && !pTag.getBoolean("DndTutorialAttackUnlocked")) {
                pTag.putBoolean("DndTutorialAttackUnlocked", true);
                PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("attack", true, false));
            }
        }
    }

    public static final net.minecraft.resources.ResourceLocation RACIAL_SPEED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "racial_speed");
    public static final net.minecraft.resources.ResourceLocation BARBARIAN_SPEED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "barbarian_speed");
    public static final net.minecraft.resources.ResourceLocation LONGSTRIDER_SPEED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "longstrider_speed");
    public static final net.minecraft.resources.ResourceLocation DWARVEN_TOUGHNESS_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "dwarven_toughness");
    public static final net.minecraft.resources.ResourceLocation TOUGH_FEAT_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "tough_feat");
    public static final net.minecraft.resources.ResourceLocation RACIAL_SCALE_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "racial_scale");
    public static final net.minecraft.resources.ResourceLocation HEAVY_ARMOR_SPEED_PENALTY_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "heavy_armor_speed_penalty");
    public static final net.minecraft.resources.ResourceLocation SPIRIT_GUARDIANS_SPEED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "spirit_guardians_speed");
    public static final net.minecraft.resources.ResourceLocation MELEE_SLOWDOWN_SPEED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "melee_slowdown_speed");
    public static final net.minecraft.resources.ResourceLocation THUNDEROUS_SMITE_SLOW_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "thunderous_smite_slow");
    public static final net.minecraft.resources.ResourceLocation LUNGING_REACH_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "lunging_reach");
    public static final net.minecraft.resources.ResourceLocation EXHAUSTION_SPEED_HALVED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "exhaustion_speed_halved");
    public static final net.minecraft.resources.ResourceLocation EXHAUSTION_SPEED_ZERO_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "exhaustion_speed_zero");
    public static final net.minecraft.resources.ResourceLocation EXHAUSTION_HP_HALVED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "exhaustion_hp_halved");
    public static final net.minecraft.resources.ResourceLocation DASH_SPEED_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "dash_speed");
    public static final net.minecraft.resources.ResourceLocation PRONE_STAND_UP_PENALTY_MOD_ID = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("dndmod", "prone_stand_up_penalty");


    public static final java.util.Map<java.util.UUID, MinigameEventHandler.ServerLockpickState> ACTIVE_LOCKPICKS = MinigameEventHandler.ACTIVE_LOCKPICKS;
    public static final java.util.Map<java.util.UUID, MinigameEventHandler.ServerFortuneState> ACTIVE_FORTUNE_ROLLS = MinigameEventHandler.ACTIVE_FORTUNE_ROLLS;
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> ORES_TAG = MinigameEventHandler.ORES_TAG;

    public static void triggerLayout1Cooldown(Player player, boolean isCombatAction) {
        HotbarLayoutManager.triggerLayout1Cooldown(player, isCombatAction);
    }

    public static void triggerLayout2Cooldown(Player player) {
        HotbarLayoutManager.triggerLayout2Cooldown(player);
    }

    public static void applyMeleeSlowdown(Player player) {
        HotbarLayoutManager.applyMeleeSlowdown(player);
    }

    public static void triggerCHotbarCooldown(Player player, int cooldown) {
        HotbarLayoutManager.triggerCHotbarCooldown(player, cooldown);
    }

    public static void triggerCHotbarCooldown(Player player) {
        HotbarLayoutManager.triggerCHotbarCooldown(player);
    }

    public static net.minecraft.nbt.CompoundTag getPersistedData(Player player) {
        return HotbarLayoutManager.getPersistedData(player);
    }

    public static int getActiveLayout(Player player) {
        return HotbarLayoutManager.getActiveLayout(player);
    }

    public static int loadLayoutSelectedSlot(Player player, int layout) {
        return HotbarLayoutManager.loadLayoutSelectedSlot(player, layout);
    }

    public static void swapHotbarLayout(Player player, int targetLayout) {
        HotbarLayoutManager.swapHotbarLayout(player, targetLayout);
    }

    public static void setSlotInLayout(Player player, int layout, int slotIndex, ItemStack stack) {
        HotbarLayoutManager.setSlotInLayout(player, layout, slotIndex, stack);
    }

    public static ItemStack getNormalHotbarItem(Player player, int slotIndex) {
        return HotbarLayoutManager.getNormalHotbarItem(player, slotIndex);
    }

    public static boolean addItemToLayout0(Player player, ItemStack stack) {
        return HotbarLayoutManager.addItemToLayout0(player, stack);
    }

    public static java.util.List<ItemStack> getLayoutItems(Player player, int layout) {
        return HotbarLayoutManager.getLayoutItems(player, layout);
    }

    public static void syncOffhandCooldown(ServerPlayer player, int cooldown, int maxCooldown) {
        HotbarLayoutManager.syncOffhandCooldown(player, cooldown, maxCooldown);
    }

    public static ItemStack getActualCombatWeapon(Player player, ItemStack heldItem) {
        return CombatEventHandler.getActualCombatWeapon(player, heldItem);
    }

    public static boolean isFriendlyTo(net.minecraft.world.entity.LivingEntity target, Player player) {
        return CombatEventHandler.isFriendlyTo(target, player);
    }

    public static boolean isWearingAccessory(Player player, net.minecraft.world.item.Item item) {
        return CombatEventHandler.isWearingAccessory(player, item);
    }

    public static boolean isElixir(ItemStack stack) {
        return WorldInteractionHandler.isElixir(stack);
    }

    public static void applyChestInteractionPenalty(Player player, net.minecraft.world.phys.Vec3 pos, int penalty) {
        WorldInteractionHandler.applyChestInteractionPenalty(player, pos, penalty);
    }

    public static void handleFortuneNextRoll(ServerPlayer player) {
        MinigameEventHandler.handleFortuneNextRoll(player);
    }

    public static void handleFortuneFinish(ServerPlayer player) {
        MinigameEventHandler.handleFortuneFinish(player);
    }

    public static void handleLockpickFinish(ServerPlayer player) {
        MinigameEventHandler.handleLockpickFinish(player);
    }

    public static void applyRacialModifiers(ServerPlayer player, CharacterData data) {
        PlayerTickEventHandler.applyRacialModifiers(player, data);
    }

    public static boolean isWearingDndHeavyArmor(Player player) {
        return PlayerTickEventHandler.isWearingDndHeavyArmor(player);
    }

    public static void syncExploredChunks(ServerPlayer player) {
        PlayerTickEventHandler.syncExploredChunks(player);
    }

    public static void updateExploredChunk(ServerPlayer player, int centerCx, int centerCz) {
        PlayerTickEventHandler.updateExploredChunk(player, centerCx, centerCz);
    }

    public static void performShortRest(ServerPlayer player, CharacterData data) {
        RestSystemHandler.performShortRest(player, data);
    }

    public static void performShortRest(ServerPlayer player, CharacterData data, boolean isShort) {
        RestSystemHandler.performShortRest(player, data, isShort);
    }

    public static void performLongRest(ServerPlayer player, CharacterData data) {
        RestSystemHandler.performLongRest(player, data);
    }

    public static void resetWarlockRestFeatures(Player player, CharacterData data) {
        RestSystemHandler.resetWarlockRestFeatures(player, data);
    }

    public static void handleWildShapeLmbAttack(ServerPlayer sp, net.minecraft.world.entity.Entity targetEntity) {
        EntityAiEventHandler.handleWildShapeLmbAttack(sp, targetEntity);
    }
}
