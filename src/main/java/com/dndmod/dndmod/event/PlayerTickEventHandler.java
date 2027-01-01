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


@EventBusSubscriber(modid = DnDMod.MOD_ID)
public class PlayerTickEventHandler {

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        handlePlayerLogin(event);
        handlePlayerLoggedInEffects(event);
    }

    private static final java.util.Map<java.util.UUID, Integer> LAST_SNEAK_SYNC = new java.util.concurrent.ConcurrentHashMap<>();

    private static void syncRogueSneakAttackStance(ServerPlayer sp) {
        var data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
        if (data == null || !data.isCharacterCreated()
                || !data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SNEAK_ATTACK)) {
            Integer prev = LAST_SNEAK_SYNC.remove(sp.getUUID());
            if (prev != null && prev != 0) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncSneakAttackReadyPacket(false, false, -1));
            }
            return;
        }
        ItemStack mainItem = sp.getMainHandItem();
        ItemStack offItem = sp.getOffhandItem();
        boolean mainValid = com.dndmod.dndmod.weapon.WeaponManager.canUseSneakAttackWeapon(mainItem, false, null);
        boolean offValid = com.dndmod.dndmod.weapon.WeaponManager.canUseSneakAttackWeapon(offItem, false, null);
        boolean mainReady = false;
        boolean offReady = false;
        int targetId = -1;

        if (mainValid || offValid) {
            double reach = sp.entityInteractionRange();
            net.minecraft.world.phys.Vec3 eye = sp.getEyePosition(1.0F);
            net.minecraft.world.phys.Vec3 look = sp.getViewVector(1.0F);
            net.minecraft.world.phys.Vec3 end = eye.add(look.scale(reach));

            var blockHit = sp.level().clip(new net.minecraft.world.level.ClipContext(
                    eye, end,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    sp));
            double maxDistSqr = blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? eye.distanceToSqr(blockHit.getLocation())
                    : reach * reach;
            net.minecraft.world.phys.AABB searchBox = sp.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0D);
            var entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                    sp, eye, end, searchBox,
                    e -> !e.isSpectator() && e.isPickable() && e instanceof net.minecraft.world.entity.LivingEntity le && le.isAlive(),
                    maxDistSqr);
            if (entityHit != null && entityHit.getEntity() instanceof net.minecraft.world.entity.LivingEntity target) {
                targetId = target.getId();
                if (mainValid) {
                    mainReady = CombatEventHandler.canPerformMeleeSneakAttackOnTarget(sp, target, mainItem);
                }
                if (offValid) {
                    offReady = CombatEventHandler.canPerformMeleeSneakAttackOnTarget(sp, target, offItem);
                }
            }
        }

        int packed = (mainReady ? 1 : 0) | (offReady ? 2 : 0) | ((targetId + 1) << 2);
        Integer prev = LAST_SNEAK_SYNC.put(sp.getUUID(), packed);
        if (prev == null || prev != packed) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                    new com.dndmod.dndmod.network.packet.SyncSneakAttackReadyPacket(mainReady, offReady, targetId));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOutSneakCache(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() != null) {
            LAST_SNEAK_SYNC.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onPlayerTickPost(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        handlePlayerTickMain(event);
        handlePlayerTickPost(event);
    }

    @SubscribeEvent
    public static void onEntityTickPre(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        handleLivingTickPre(event);
        handleEntityTickPre(event);
    }

    @SubscribeEvent
    public static void onEntityTickPost(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        handleEntityTickPost(event);
        handleEnderDragonTick(event);
    }

    public static void applyRacialModifiers(ServerPlayer player, CharacterData data) {
        var speedAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.removeModifier(ModEvents.RACIAL_SPEED_MOD_ID);
            speedAttr.removeModifier(ModEvents.BARBARIAN_SPEED_MOD_ID);
            speedAttr.removeModifier(ModEvents.HEAVY_ARMOR_SPEED_PENALTY_MOD_ID);
        }
        var hpAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.removeModifier(ModEvents.DWARVEN_TOUGHNESS_MOD_ID);
            hpAttr.removeModifier(ModEvents.TOUGH_FEAT_MOD_ID);
        }
        var scaleAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (scaleAttr != null) {
            scaleAttr.removeModifier(ModEvents.RACIAL_SCALE_MOD_ID);
        }

        if (!data.isCharacterCreated()) {
            com.dndmod.dndmod.character.ClassFeatureMechanicsManager.applyAspectBearModifiers(player, data);
            if (hpAttr != null) {
                hpAttr.setBaseValue(20.0);
            }
            return;
        }

        com.dndmod.dndmod.character.ClassFeatureMechanicsManager.applyAspectBearModifiers(player, data);

        // Set base max HP to calculated D&D value
        if (hpAttr != null) {
            hpAttr.setBaseValue(data.calculateMaxHp());
        }

        double speedModifierVal = 0.0;
        var race = data.getCharacterRace();
        var subrace = data.getCharacterSubrace();

        // БАГФИКС: У дварфов была базовая скорость 30 футов вместо положенных 25 футов по D&D 5e PHB.
        // ПРИЧИНА: CharacterRace.DWARF отсутствовал в проверке штрафа -17% (25 футов).
        if (race == com.dndmod.dndmod.character.CharacterRace.DWARF
                || race == com.dndmod.dndmod.character.CharacterRace.GNOME
                || race == com.dndmod.dndmod.character.CharacterRace.HALFLING) {
            speedModifierVal = -0.17;
        } else if (subrace == com.dndmod.dndmod.character.CharacterSubrace.WOOD_ELF) {
            speedModifierVal = 0.17;
        }

        if (speedAttr != null && speedModifierVal != 0.0) {
            speedAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    ModEvents.RACIAL_SPEED_MOD_ID, speedModifierVal,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }

        double healthModifierVal = 0.0;
        if (subrace == com.dndmod.dndmod.character.CharacterSubrace.HILL_DWARF) {
            healthModifierVal = 1.0 + (data.getLevel() - 1);
        }

        if (hpAttr != null && healthModifierVal > 0.0) {
            hpAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    ModEvents.DWARVEN_TOUGHNESS_MOD_ID, healthModifierVal,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }

        if (data.hasFeat("tough") && hpAttr != null) {
            double toughHp = data.getLevel() * 2.0;
            hpAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    ModEvents.TOUGH_FEAT_MOD_ID, toughHp,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }

        double scaleModifierVal = 0.0;
        if (race == com.dndmod.dndmod.character.CharacterRace.GNOME
                || race == com.dndmod.dndmod.character.CharacterRace.HALFLING) {
            scaleModifierVal = -0.35;
        } else if (race == com.dndmod.dndmod.character.CharacterRace.DWARF) {
            // Высота стоя: 1.8 * 0.82 = 1.476 (ниже человека, выше гнома/полурослика 1.17);
            // в приседе: 1.5 * 0.82 = 1.23 > 1.0 (не проходит в туннель 1 блок высотой), камера опускается через SCALE.
            scaleModifierVal = -0.18;
        }

        if (scaleAttr != null && scaleModifierVal != 0.0) {
            scaleAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    ModEvents.RACIAL_SCALE_MOD_ID, scaleModifierVal,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }

        // Adjust current health to prevent overflowing the new max health (if player is
        // alive)
        if (hpAttr != null && player.isAlive()) {
            float prevHealth = player.getHealth();
            float finalMax = player.getMaxHealth();
            player.setHealth(Math.min(prevHealth, finalMax));
        }
    }


    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        CharacterData oldData = CharacterCapability.getCharacterData(event.getOriginal());
        CharacterData newData = CharacterCapability.getCharacterData(event.getEntity());
        newData.copyFrom(oldData);
        if (event.getEntity() instanceof ServerPlayer sp) {
            applyRacialModifiers(sp, newData);
        }

        // ФИКС БАГА: Рассинхрон getPersistedData() (PlayerPersisted) и getPersistentData() (ROOT) при клонировании игрока.
        // ПРИЧИНА СБОЯ: Часть ключей (TidesOfChaos*, ExhaustionLevel, DndLayout*Cooldown, ArcaneWard*, ProjectedWard*)
        // хранилась в корневом getPersistentData(), но onPlayerClone искал их в getPersistedData() и терял при смене измерения/респавне.
        net.minecraft.nbt.CompoundTag oldTag = HotbarLayoutManager.getPersistedData(event.getOriginal());
        net.minecraft.nbt.CompoundTag newTag = HotbarLayoutManager.getPersistedData(event.getEntity());
        net.minecraft.nbt.CompoundTag oldRoot = event.getOriginal().getPersistentData();
        net.minecraft.nbt.CompoundTag newRoot = event.getEntity().getPersistentData();

        if (oldTag.contains("SecondWindUsed")) {
            newTag.putBoolean("SecondWindUsed", oldTag.getBoolean("SecondWindUsed"));
        }
        if (oldTag.contains("ActionSurgeUsed")) {
            newTag.putBoolean("ActionSurgeUsed", oldTag.getBoolean("ActionSurgeUsed"));
        }
        if (oldTag.contains("IndomitableUsed")) {
            newTag.putBoolean("IndomitableUsed", oldTag.getBoolean("IndomitableUsed"));
        }
        if (oldRoot.contains("TidesOfChaosUsed")) {
            newRoot.putBoolean("TidesOfChaosUsed", oldRoot.getBoolean("TidesOfChaosUsed"));
        }
        if (oldRoot.contains("TidesOfChaosActive")) {
            newRoot.putBoolean("TidesOfChaosActive", oldRoot.getBoolean("TidesOfChaosActive"));
        }
        if (oldTag.contains("LayOnHandsUsed")) {
            newTag.putBoolean("LayOnHandsUsed", oldTag.getBoolean("LayOnHandsUsed"));
        }
        if (oldTag.contains("DragonBreathUsed")) {
            newTag.putBoolean("DragonBreathUsed", oldTag.getBoolean("DragonBreathUsed"));
        }
        if (oldTag.contains("NaturalRecoveryUsed")) {
            newTag.putBoolean("NaturalRecoveryUsed", oldTag.getBoolean("NaturalRecoveryUsed"));
        }
        // Данные новой карты следопыта хранятся в RangerMapSavedData на уровне каждого измерения.
        // Ниже оставлено копирование legacy-тегов для совместимости со старыми сохранениями до миграции.
        if (oldTag.contains("ExploredChunks")) {
            newTag.putLongArray("ExploredChunks", oldTag.getLongArray("ExploredChunks"));
        }
        if (oldTag.contains("RangerMarkers")) {
            newTag.put("RangerMarkers", oldTag.get("RangerMarkers").copy());
        }
        if (oldTag.contains("RangerTrees")) {
            newTag.put("RangerTrees", oldTag.get("RangerTrees").copy());
        }

        if (event.isWasDeath()) {
            newRoot.putInt(com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL, 0);
            newRoot.putBoolean(ExhaustionManager.KEY_HUNGER_EXHAUSTION_ACTIVE, false);
            newRoot.remove(ExhaustionManager.KEY_LAST_RESTED_DAY);
            newRoot.remove(ExhaustionManager.KEY_LAST_SLEEPLESS_PENALTY_DAY);
            newRoot.remove(ExhaustionManager.KEY_SAW_NIGHT_ON_DAY);
        } else {
            if (oldRoot.contains(com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL)) {
                newRoot.putInt(com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL,
                        oldRoot.getInt(com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL));
            }
            if (oldRoot.contains(ExhaustionManager.KEY_LAST_RESTED_DAY)) {
                newRoot.putLong(ExhaustionManager.KEY_LAST_RESTED_DAY,
                        oldRoot.getLong(ExhaustionManager.KEY_LAST_RESTED_DAY));
            }
            if (oldRoot.contains(ExhaustionManager.KEY_LAST_SLEEPLESS_PENALTY_DAY)) {
                newRoot.putLong(ExhaustionManager.KEY_LAST_SLEEPLESS_PENALTY_DAY,
                        oldRoot.getLong(ExhaustionManager.KEY_LAST_SLEEPLESS_PENALTY_DAY));
            }
            if (oldRoot.contains(ExhaustionManager.KEY_SAW_NIGHT_ON_DAY)) {
                newRoot.putLong(ExhaustionManager.KEY_SAW_NIGHT_ON_DAY,
                        oldRoot.getLong(ExhaustionManager.KEY_SAW_NIGHT_ON_DAY));
            }
            if (oldRoot.contains(ExhaustionManager.KEY_HUNGER_EXHAUSTION_ACTIVE)) {
                newRoot.putBoolean(ExhaustionManager.KEY_HUNGER_EXHAUSTION_ACTIVE,
                        oldRoot.getBoolean(ExhaustionManager.KEY_HUNGER_EXHAUSTION_ACTIVE));
            }
        }
        for (int layout = 0; layout < 3; layout++) {
            String key = HotbarLayoutManager.getLayoutKey(layout);
            if (oldTag.contains(key)) {
                newTag.put(key, oldTag.get(key).copy());
            }
            String slotKey = HotbarLayoutManager.getSelectedSlotKey(layout);
            if (oldTag.contains(slotKey)) {
                newTag.putInt(slotKey, oldTag.getInt(slotKey));
            }
        }

        if (oldRoot.contains("DndLayout1Cooldown")) {
            newRoot.putInt("DndLayout1Cooldown", oldRoot.getInt("DndLayout1Cooldown"));
        }
        if (oldRoot.contains("DndLayout2Cooldown")) {
            newRoot.putInt("DndLayout2Cooldown", oldRoot.getInt("DndLayout2Cooldown"));
        }
        if (oldRoot.contains("DndReactionCooldown") && !event.isWasDeath()) {
            newRoot.putInt("DndReactionCooldown", oldRoot.getInt("DndReactionCooldown"));
        } else {
            newRoot.putInt("DndReactionCooldown", 0);
        }
        if (oldTag.contains("DndMobKills")) {
            newTag.put("DndMobKills", oldTag.get("DndMobKills").copy());
        }
        if (oldTag.contains("DndVillagerLevelUp")) {
            newTag.put("DndVillagerLevelUp", oldTag.get("DndVillagerLevelUp").copy());
        }

        if (event.isWasDeath()) {
            HotbarLayoutManager.setActiveLayout(event.getEntity(), 0);
        } else {
            HotbarLayoutManager.setActiveLayout(event.getEntity(), HotbarLayoutManager.getActiveLayout(event.getOriginal()));
        }

        if (!event.isWasDeath()) {
            if (oldRoot.contains("ArcaneWardHp")) {
                newRoot.putInt("ArcaneWardHp", oldRoot.getInt("ArcaneWardHp"));
            }
            if (oldRoot.contains("ArcaneWardMaxHp")) {
                newRoot.putInt("ArcaneWardMaxHp", oldRoot.getInt("ArcaneWardMaxHp"));
            }
            if (oldRoot.contains("ProjectedWardTicks")) {
                newRoot.putInt("ProjectedWardTicks", oldRoot.getInt("ProjectedWardTicks"));
            }
            if (oldRoot.contains("ProjectedWardSharedTarget")) {
                newRoot.putUUID("ProjectedWardSharedTarget", oldRoot.getUUID("ProjectedWardSharedTarget"));
            }
            if (oldRoot.contains("ProjectedWardSharedWith")) {
                newRoot.putUUID("ProjectedWardSharedWith", oldRoot.getUUID("ProjectedWardSharedWith"));
            }
        }
    }


    private static void handlePlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            if (HotbarLayoutManager.getActiveLayout(serverPlayer) != 0) {
                HotbarLayoutManager.swapHotbarLayout(serverPlayer, 0);
            }
            CharacterData data = CharacterCapability.getCharacterData(serverPlayer);
            com.dndmod.dndmod.spell.MageHandManager.stopControl(serverPlayer);
            if (serverPlayer.getPersistentData().getBoolean("MisleadSeamlessMode")) {
                com.dndmod.dndmod.entity.TrickeryCloneEntity.removeClone(serverPlayer);
            }
            applyRacialModifiers(serverPlayer, data);
            PacketDistributor.sendToPlayer(serverPlayer, SyncCharacterPacket.from(data));
            PacketDistributor.sendToPlayer(serverPlayer, com.dndmod.dndmod.spell.custom.CustomSpellManager.createSyncPacket());
            com.dndmod.dndmod.spell.custom.CustomSoundManager.syncAllToPlayer(serverPlayer);
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncEditorAccessPacket(
                    com.dndmod.dndmod.util.ModGameRules.isEditorEnabled(serverPlayer.getServer())));

            // Синхронизация обучения D&D при входе (не показываем тост)
            net.minecraft.nbt.CompoundTag pTag = HotbarLayoutManager.getPersistedData(serverPlayer);
            boolean attackUnlocked = pTag.getBoolean("DndTutorialAttackUnlocked");
            boolean resistsUnlocked = pTag.getBoolean("DndTutorialResistsUnlocked");
            boolean lockpickingUnlocked = pTag.getBoolean("DndTutorialLockpickingUnlocked");
            boolean chestBreakingUnlocked = pTag.getBoolean("DndTutorialChest_breakingUnlocked");

            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("attack", attackUnlocked, false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("resists", resistsUnlocked, false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("resists_vulnerability", resistsUnlocked, false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("resists_immunity", resistsUnlocked, false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("lockpicking", lockpickingUnlocked, false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("chest_breaking", chestBreakingUnlocked, false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("d20", pTag.getBoolean("DndTutorialD20Unlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("critical_success", pTag.getBoolean("DndTutorialCritical_successUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("critical_miss", pTag.getBoolean("DndTutorialCritical_missUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("class", pTag.getBoolean("DndTutorialClassUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("subclass", pTag.getBoolean("DndTutorialSubclassUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("races", pTag.getBoolean("DndTutorialRacesUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("action_types", pTag.getBoolean("DndTutorialAction_typesUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("prone", pTag.getBoolean("DndTutorialProneUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("restrained", pTag.getBoolean("DndTutorialRestrainedUnlocked"), false));
            PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("mage_hand", pTag.getBoolean("DndTutorialMage_handUnlocked"), false));
            com.dndmod.dndmod.world.WorldCharacterRulesData.syncToPlayer(serverPlayer);

            // Синхронизация Магической защиты (Arcane Ward) при входе
            int arcaneWardHp = serverPlayer.getPersistentData().getInt("ArcaneWardHp");
            int arcaneWardMaxHp = serverPlayer.getPersistentData().getInt("ArcaneWardMaxHp");
            if (arcaneWardMaxHp > 0) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new com.dndmod.dndmod.network.packet.SyncArcaneWardPacket(serverPlayer.getId(), arcaneWardHp, arcaneWardMaxHp));
            }

            // БАГФИКС: Степень истощения не синхронизировалась с клиентом при входе в мир.
            // ПРИЧИНА: onPlayerLoggedIn не отправлял текущий ExhaustionLevel через DamageRelations.setStatusTick(...).
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(
                    serverPlayer,
                    com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL,
                    serverPlayer.getPersistentData().getInt(com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL));

            // ФИКС БАГА: При перезаходе во время Ярости/Бешенства клиент терял визуальные эффекты HUD.
            // ПРИЧИНА СБОЯ: onPlayerLoggedIn не синхронизировал RageTicks и FrenzyTicks.
            int loginRageTicks = serverPlayer.getPersistentData().getInt("RageTicks");
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(serverPlayer, "RageTicks", loginRageTicks);
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(
                    serverPlayer,
                    "FrenzyTicks",
                    (loginRageTicks > 0 && serverPlayer.getPersistentData().getBoolean("FrenzyActive")) ? 1 : 0);
            syncFpAbilityStateFlags(serverPlayer, true);

            // Sync concentration state (in case player had active concentration before
            // disconnect)
            com.dndmod.dndmod.spell.SpellRegistry.syncConcentration(serverPlayer);

            if (serverPlayer.getPersistentData().contains("GaseousFormExpiry")) {
                PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket(
                        serverPlayer.getId(),
                        true
                ));
            }
            if (data.isCharacterCreated()
                    && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURAL_EXPLORER)) {
                syncExploredChunks(serverPlayer);
            }
        }
    }


    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            // Respawn = player died; concentration breaks
            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(serverPlayer);
            com.dndmod.dndmod.spell.MageHandManager.dismissHand(serverPlayer);
            CharacterData data = CharacterCapability.getCharacterData(serverPlayer);
            applyRacialModifiers(serverPlayer, data);
            PacketDistributor.sendToPlayer(serverPlayer, SyncCharacterPacket.from(data));
            PacketDistributor.sendToPlayer(serverPlayer, com.dndmod.dndmod.spell.custom.CustomSpellManager.createSyncPacket());

            // Синхронизация Магической защиты (Arcane Ward) при респавне
            serverPlayer.getPersistentData().remove("ArcaneWardHp");
            serverPlayer.getPersistentData().remove("ArcaneWardMaxHp");
            PacketDistributor.sendToPlayer(serverPlayer,
                    new com.dndmod.dndmod.network.packet.SyncArcaneWardPacket(serverPlayer.getId(), 0, 0));

            // БАГФИКС: Степень истощения не синхронизировалась с клиентом при респавне.
            // ПРИЧИНА: onPlayerRespawn не отправлял сброшенный/сохранённый ExhaustionLevel через DamageRelations.setStatusTick(...).
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(
                    serverPlayer,
                    com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL,
                    serverPlayer.getPersistentData().getInt(com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL));

            // ФИКС БАГА: После гибели во время Ярости/Бешенства у клиента оставалась красная рамка и эффект огня на значке Ярости.
            // ПРИЧИНА СБОЯ: onPlayerRespawn не сбрасывал и не синхронизировал RageTicks/FrenzyActive/FrenzyTicks на клиенте.
            serverPlayer.getPersistentData().remove("RageTicks");
            serverPlayer.getPersistentData().remove("FrenzyActive");
            serverPlayer.getPersistentData().remove("FrenzyTicks");
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(serverPlayer, "RageTicks", 0);
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(serverPlayer, "FrenzyTicks", 0);
            syncFpAbilityStateFlags(serverPlayer, true);

            if (data.isCharacterCreated()
                    && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURAL_EXPLORER)) {
                syncExploredChunks(serverPlayer);
            }
        }
    }

    /**
     * Синхронизирует компактную битовую маску флагов предусловий FP-анимаций и счётчик Жреца войны.
     * Отправляет пакет только при изменении значения (или при force=true на входе/респавне).
     */
    private static void syncFpAbilityStateFlags(ServerPlayer sp, boolean force) {
        if (sp == null) {
            return;
        }
        var pTag = ModEvents.getPersistedData(sp);
        var root = sp.getPersistentData();
        int mask = 0;
        if (pTag.getBoolean("SecondWindUsed")) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_SECOND_WIND_USED;
        }
        if (pTag.getBoolean("ActionSurgeUsed")) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_ACTION_SURGE_USED;
        }
        if (pTag.getBoolean("DragonBreathUsed")) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_DRAGON_BREATH_USED;
        }
        if (pTag.getBoolean("LayOnHandsUsed")) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_LAY_ON_HANDS_USED;
        }
        if (root.getBoolean("TidesOfChaosUsed")) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_TIDES_OF_CHAOS_USED;
        }
        long lastCantrip = root.getLong("LastCantripCastTime");
        if (lastCantrip > 0 && (sp.level().getGameTime() - lastCantrip) <= 120L) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_WAR_MAGIC_READY;
        }
        if (!pTag.getString("DndWeaponBondId").isEmpty()) {
            mask |= com.dndmod.dndmod.util.NbtKeys.FP_MASK_HAS_WEAPON_BOND;
        }

        int warPriestSpent = root.getInt(com.dndmod.dndmod.util.NbtKeys.WAR_PRIEST_SPENT_CHARGES);

        if (force || !root.contains("_SyncedFpAbilityMask") || root.getInt("_SyncedFpAbilityMask") != mask) {
            root.putInt("_SyncedFpAbilityMask", mask);
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(
                    sp, com.dndmod.dndmod.util.NbtKeys.FP_ABILITY_STATE_MASK, mask);
        }
        if (force || !root.contains("_SyncedWarPriestSpent") || root.getInt("_SyncedWarPriestSpent") != warPriestSpent) {
            root.putInt("_SyncedWarPriestSpent", warPriestSpent);
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(
                    sp, com.dndmod.dndmod.util.NbtKeys.WAR_PRIEST_SPENT_CHARGES, warPriestSpent);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            CharacterData data = CharacterCapability.getCharacterData(serverPlayer);
            com.dndmod.dndmod.spell.MageHandManager.dismissHand(serverPlayer);
            applyRacialModifiers(serverPlayer, data);
            PacketDistributor.sendToPlayer(serverPlayer, SyncCharacterPacket.from(data));
            PacketDistributor.sendToPlayer(serverPlayer, com.dndmod.dndmod.spell.custom.CustomSpellManager.createSyncPacket());

            // Синхронизация Магической защиты (Arcane Ward) при смене дименшна
            int arcaneWardHp = serverPlayer.getPersistentData().getInt("ArcaneWardHp");
            int arcaneWardMaxHp = serverPlayer.getPersistentData().getInt("ArcaneWardMaxHp");
            if (arcaneWardMaxHp > 0) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new com.dndmod.dndmod.network.packet.SyncArcaneWardPacket(serverPlayer.getId(), arcaneWardHp, arcaneWardMaxHp));
            }

            if (data.isCharacterCreated()
                    && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURAL_EXPLORER)) {
                syncExploredChunks(serverPlayer);
            }
        }
    }


    public static void handleSpiritGuardiansActive(ServerPlayer caster) {
        if (caster.tickCount % 5 == 0) {
            double radius = 5.0;
            double eyeY = caster.getEyeY();
            int particleCount = 12;
            for (int i = 0; i < particleCount; i++) {
                double angle = (2 * Math.PI / particleCount) * i + (caster.level().getRandom().nextDouble() * 0.2);
                double px = caster.getX() + radius * Math.cos(angle);
                double pz = caster.getZ() + radius * Math.sin(angle);
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.GLOW,
                        px, eyeY + (caster.level().getRandom().nextDouble() - 0.5) * 0.5, pz,
                        1,
                        0.0, 0.0, 0.0,
                        0.0);
            }
        }

        int dc = caster.getPersistentData().getInt("SpiritGuardiansDC");
        int castLevel = caster.getPersistentData().getInt("SpiritGuardiansCastLevel");
        if (dc <= 0)
            dc = 13;
        if (castLevel <= 0)
            castLevel = 3;

        net.minecraft.world.phys.Vec3 origin = caster.getEyePosition().subtract(0, 0.5, 0);
        java.util.Set<net.minecraft.core.BlockPos> affectedBlocks = com.dndmod.dndmod.spell.AoEGeometryHelper
                .calculateCylinder(caster.level(), origin, 5.0, 1.0);
        java.util.List<net.minecraft.world.entity.LivingEntity> areaEntities = com.dndmod.dndmod.spell.AoEGeometryHelper
                .findAffectedEntities(caster.level(), affectedBlocks, caster);

        for (net.minecraft.world.entity.LivingEntity target : areaEntities) {
            var speedAttr = target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speedAttr != null && !speedAttr.hasModifier(ModEvents.SPIRIT_GUARDIANS_SPEED_MOD_ID)) {
                speedAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        ModEvents.SPIRIT_GUARDIANS_SPEED_MOD_ID,
                        -0.5,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }

            int cooldown = target.getPersistentData().getInt("SpiritGuardiansCooldown");
            if (cooldown <= 0) {
                int saveRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                int targetWisMod = 0;
                int targetProf = 0;
                boolean saveSucceeded = false;
                String formattedRolls = String.valueOf(saveRoll);

                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager
                            .rollSavingThrow(targetPlayer, com.dndmod.dndmod.character.AbilityType.WISDOM,
                                    DamageType.RADIANT, true, dc);
                    saveRoll = saveRollResult.getFinalRoll();
                    targetWisMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                    targetProf = targetData.hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE)
                            ? targetData.getProficiencyBonus()
                            : 0;
                    int saveValue = saveRoll + targetWisMod + targetProf;
                    saveSucceeded = saveValue >= dc;
                    formattedRolls = saveRollResult.getFormattedRolls();
                } else {
                    var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                    if (mobScores != null) {
                        targetWisMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                    }
                    int saveValue = saveRoll + targetWisMod;
                    saveSucceeded = saveValue >= dc;
                }

                int finalSaveValue = saveRoll + targetWisMod + targetProf;

                int dice = 3 + (castLevel - 3);
                int dmg = 0;
                for (int i = 0; i < dice; i++) {
                    dmg += com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                }

                if (saveSucceeded) {
                    dmg = (int) Math.ceil(dmg / 2.0);
                }

                String saveResultText = saveSucceeded ? "Успех (половина урона: " + dmg + ")"
                        : "Провал (полный урон: " + dmg + ")";
                String saveLog = "Спасбросок [" + target.getName().getString() + "]: " + formattedRolls +
                        " + " + targetWisMod + " (Wis)" + (targetProf > 0 ? " + " + targetProf + " (Prof)" : "") + " = "
                        + finalSaveValue + " vs СЛ " + dc + " -> " + saveResultText;

                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(saveLog, caster);
                if (target instanceof ServerPlayer targetPlayer) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(saveLog, targetPlayer);
                }

                target.invulnerableTime = 0;
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "RADIANT");
                target.getPersistentData().putString("SpellName", "Spirit Guardians");
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) dmg);

                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, net.minecraft.sounds.SoundSource.PLAYERS,
                        0.8f, 1.3f);
                try {
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                            target.getX(), target.getY() + 1.0, target.getZ(),
                            10,
                            0.2, 0.4, 0.2,
                            0.02);
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }

                target.getPersistentData().putInt("SpiritGuardiansCooldown", 120);
            }
        }
    }

    public static void checkAndCleanupSpiritGuardians(net.minecraft.world.entity.LivingEntity living) {
        if (living.level().isClientSide())
            return;

        boolean isInsideSG = false;
        for (Player player : living.level().players()) {
            if (player instanceof ServerPlayer sp
                    && "spirit_guardians".equals(sp.getPersistentData().getString("ActiveConcentrationSpell"))) {
                if (living.distanceToSqr(sp) <= 100.0) {
                    net.minecraft.world.phys.Vec3 origin = sp.getEyePosition().subtract(0, 0.5, 0);
                    java.util.Set<net.minecraft.core.BlockPos> blocks = com.dndmod.dndmod.spell.AoEGeometryHelper
                            .calculateCylinder(sp.level(), origin, 5.0, 1.0);
                    if (com.dndmod.dndmod.spell.AoEGeometryHelper.isEntityAffected(living, blocks)) {
                        isInsideSG = true;
                        break;
                    }
                }
            }
        }

        if (!isInsideSG) {
            var speedAttr = living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speedAttr != null && speedAttr.hasModifier(ModEvents.SPIRIT_GUARDIANS_SPEED_MOD_ID)) {
                speedAttr.removeModifier(ModEvents.SPIRIT_GUARDIANS_SPEED_MOD_ID);
            }
        }
    }

    public static void handleWildShapePassives(Player player) {
        // ФИКС БАГА: Не работал полет в Газообразной форме.
        // ПРИЧИНА СБОЯ: Метод handleWildShapePassives возвращал управление в самом начале,
        // если ActiveWildShape пустой. Так как Газообразная форма - это заклинание, а не дикий облик,
        // проверка activeForm.isEmpty() приводила к мгновенному выходу до обработки полета.
        boolean hasGaseousFlight = false;
        if (player.level().isClientSide()) {
            hasGaseousFlight = player.getPersistentData().getInt("GaseousFormActive") > 0;
        } else {
            hasGaseousFlight = player.getPersistentData().contains("GaseousFormExpiry");
        }

        if (hasGaseousFlight) {
            boolean isJumping = player.jumping;

            if (isJumping) {
                player.setDeltaMovement(player.getDeltaMovement().x, 0.15, player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
            } else if (!player.onGround()) {
                player.setDeltaMovement(player.getDeltaMovement().x, Math.max(player.getDeltaMovement().y, -0.06), player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
            }
            if (player.onGround() && !isJumping) {
                player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
            }
        }

        String activeForm = player.getPersistentData().getString("ActiveWildShape");
        if (activeForm.isEmpty()) return;

        com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo info = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(activeForm);
        if (info == null) return;

        // ФИКС БАГА: Мертвая ветка "warden" (формы нет в WildShapeFormRegistry) заменена чистой проверкой;
        // слепота у "warden" раньше не срабатывала и не совпадала со снятием у "guardian".
        if ("slime".equals(activeForm)) {
            if (player.onGround() && (player.xxa != 0.0F || player.zza != 0.0F)) {
                int stage = player.getPersistentData().getInt("SlimeStage");
                double jumpY = (stage == 0) ? 0.55 : (stage == 1) ? 0.48 : 0.42;
                player.setDeltaMovement(player.getDeltaMovement().x * 1.5, jumpY, player.getDeltaMovement().z * 1.5);
            }
        }

        boolean isJumping = player.jumping;

        // Custom flight (Allay, Blaze, Parrot)
        if ("allay".equals(activeForm) || "blaze".equals(activeForm) || "parrot".equals(activeForm)) {
            if (isJumping) {
                player.setDeltaMovement(player.getDeltaMovement().x, 0.15, player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
            } else if (!player.onGround()) {
                player.setDeltaMovement(player.getDeltaMovement().x, Math.max(player.getDeltaMovement().y, -0.06), player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
            }
            if (player.onGround() && !isJumping) {
                player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
            }
        }


        // Dolphin air and dryout
        if ("dolphin".equals(activeForm)) {
            if (player.isInWaterOrRain()) {
                player.getPersistentData().remove("DolphinDryTicks");
                if (player.tickCount % 4 != 0) {
                    player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + 1));
                }
            } else {
                int dryTicks = player.getPersistentData().getInt("DolphinDryTicks") + 1;
                player.getPersistentData().putInt("DolphinDryTicks", dryTicks);
                if (dryTicks > 2400) {
                    if (player.tickCount % 20 == 0) {
                        player.hurt(player.damageSources().dryOut(), 1.0f);
                    }
                }
            }
        } else {
            if (info.hasWaterBreathing()) {
                player.setAirSupply(player.getMaxAirSupply());
            }
        }

        // Aquatic speed & flopping on land (Dolphin, Guardian)
        if ("dolphin".equals(activeForm) || "guardian".equals(activeForm)) {
            var speedAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speedAttr != null) {
                if (player.isInWater()) {
                    speedAttr.setBaseValue("dolphin".equals(activeForm) ? 0.18 : 0.14);
                } else {
                    speedAttr.setBaseValue(0.02);
                    if (player.onGround() && (player.zza != 0.0f || player.xxa != 0.0f)) {
                        player.setDeltaMovement(player.getDeltaMovement().x, 0.2, player.getDeltaMovement().z);
                        if (player.tickCount % 15 == 0) {
                            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                                    net.minecraft.sounds.SoundEvents.COD_FLOP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.0f);
                        }
                    }
                }
            }
        }

        // Strider lava walking & floating
        if ("strider".equals(activeForm)) {
            if (player.isInLava()) {
                net.minecraft.world.phys.Vec3 delta = player.getDeltaMovement();
                player.setDeltaMovement(delta.x, Math.max(delta.y, 0.05), delta.z);
                player.fallDistance = 0.0f;
                player.setOnGround(true);
            }
        }

        // Ravager block breaking (break leaves, crops, bushes, bamboo)
        if ("ravager".equals(activeForm) && (Math.abs(player.getDeltaMovement().x) > 0.05 || Math.abs(player.getDeltaMovement().z) > 0.05)) {
            net.minecraft.world.phys.AABB box = player.getBoundingBox().inflate(0.2);
            net.minecraft.core.BlockPos.betweenClosedStream(box).forEach(pos -> {
                net.minecraft.world.level.block.state.BlockState state = player.level().getBlockState(pos);
                net.minecraft.world.level.block.Block b = state.getBlock();
                if (b instanceof net.minecraft.world.level.block.LeavesBlock ||
                    b instanceof net.minecraft.world.level.block.CropBlock ||
                    b instanceof net.minecraft.world.level.block.BushBlock ||
                    b == net.minecraft.world.level.block.Blocks.BAMBOO ||
                    b == net.minecraft.world.level.block.Blocks.BAMBOO_SAPLING) {
                    player.level().destroyBlock(pos, true, player);
                }
            });
        }

        if (info.hasFireImmunity()) {
            player.clearFire();
        }

        if (info.hasWallClimbing() && player.horizontalCollision) {
            net.minecraft.world.phys.Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, 0.2, v.z);
            player.fallDistance = 0.0f;
        }

        if (info.hasFlight() && !player.onGround() && player.getDeltaMovement().y < 0.0 && !"allay".equals(activeForm) && !"blaze".equals(activeForm)) {
            net.minecraft.world.phys.Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, Math.max(v.y, -0.15), v.z);
            player.fallDistance = 0.0f;
        }
    }

    public static String getHeldSpellId(ServerPlayer player) {
        net.minecraft.world.item.ItemStack stack = player.getInventory().getSelected();
        if (stack.isEmpty()) return "";
        if (stack.is(com.dndmod.dndmod.item.ModItems.FIREBALL_SCROLL.get())) return "fireball";
        if (stack.is(com.dndmod.dndmod.item.ModItems.FIREBOLT_SCROLL.get())) return "firebolt";
        if (stack.is(com.dndmod.dndmod.item.ModItems.MAGIC_MISSILE_SCROLL.get())) return "magic_missile";
        if (stack.is(com.dndmod.dndmod.item.ModItems.MISTY_STEP_SCROLL.get())) return "misty_step";
        if (stack.is(com.dndmod.dndmod.item.ModItems.SCORCHING_RAY_SCROLL.get())) return "scorching_ray";
        
        net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null) {
            String abilityId = customData.copyTag().getString("AbilityId");
            if (!abilityId.isEmpty()) return abilityId;
            String spellId = customData.copyTag().getString("SpellId");
            if (!spellId.isEmpty()) return spellId;
        }
        return "";
    }


    private static void handlePlayerTickMain(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        handleWildShapePassives(player);

        if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
            // ФИКС БАГА: Игрок должен иметь возможность нажать Shift дважды, находясь в теле клона, чтобы досрочно сбросить концентрацию и вернуться.
            // ПРИЧИНА СБОЯ: Отсутствовал механизм отслеживания двойного нажатия Shift на сервере.
            // РЕШЕНИЕ: Отслеживаем изменение состояния приседания на сервере. Если игрок приседает повторно с интервалом менее 15 тиков, сбрасываем концентрацию.
            if (sp.getPersistentData().getBoolean("IsControllingClone")) {
                boolean currentSneak = sp.isShiftKeyDown();
                boolean lastSneak = sp.getPersistentData().getBoolean("MisleadLastSneakState");
                if (currentSneak && !lastSneak) {
                    long now = sp.level().getGameTime();
                    long lastPress = sp.getPersistentData().getLong("MisleadLastSneakPressTime");
                    if (now - lastPress < 15 && lastPress != 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                    } else {
                        sp.getPersistentData().putLong("MisleadLastSneakPressTime", now);
                    }
                }
                sp.getPersistentData().putBoolean("MisleadLastSneakState", currentSneak);
            }
            // Track spell selection changes to trigger Dancing Lights layout cooldown
            String currentSpell = getHeldSpellId(sp);
            String lastSpell = sp.getPersistentData().getString("dndmod_last_selected_spell");
            int currentLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(sp);
            int lastLayout = sp.getPersistentData().getInt("dndmod_last_selected_layout");
            
            boolean selectionChanged = !currentSpell.equals(lastSpell) || currentLayout != lastLayout;
            
            if (selectionChanged) {
                if (sp.getPersistentData().getBoolean("dndmod_dancing_lights_cast_pending")) {
                    int castLayout = sp.getPersistentData().getInt("dndmod_dancing_lights_cast_layout");
                    if (castLayout == 2) {
                        com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(sp);
                    } else if (castLayout == 1) {
                        com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(sp, true);
                    }
                    sp.getPersistentData().remove("dndmod_dancing_lights_cast_pending");
                    sp.getPersistentData().remove("dndmod_dancing_lights_cast_layout");
                }
                sp.getPersistentData().putString("dndmod_last_selected_spell", currentSpell);
                sp.getPersistentData().putInt("dndmod_last_selected_layout", currentLayout);
            }
            if (sp.getPersistentData().contains("ProjectedWardTicks")) {
                int ticks = sp.getPersistentData().getInt("ProjectedWardTicks");
                if (ticks > 0) {
                    sp.getPersistentData().putInt("ProjectedWardTicks", ticks - 1);
                    if (ticks - 1 <= 0) {
                        sp.getPersistentData().remove("ProjectedWardTicks");
                        if (sp.getPersistentData().contains("ProjectedWardSharedTarget")) {
                            java.util.UUID targetUuid = sp.getPersistentData().getUUID("ProjectedWardSharedTarget");
                            sp.getPersistentData().remove("ProjectedWardSharedTarget");
                            net.minecraft.world.entity.Entity targetEnt = null;
                            for (net.minecraft.server.level.ServerLevel serverLevel : sp.server.getAllLevels()) {
                                net.minecraft.world.entity.Entity found = serverLevel.getEntity(targetUuid);
                                if (found != null) {
                                    targetEnt = found;
                                    break;
                                }
                            }
                            if (targetEnt != null) {
                                targetEnt.getPersistentData().remove("ProjectedWardSharedWith");
                                targetEnt.getPersistentData().remove("ProjectedWardTicks");
                            }
                        }
                    }
                }
            }

            String activeForm = sp.getPersistentData().getString("ActiveWildShape");
            if ("slime".equals(activeForm)) {
                int stage = sp.getPersistentData().getInt("SlimeStage");
                if (stage < 2) {
                    net.minecraft.world.phys.AABB slimeBox = sp.getBoundingBox().inflate(0.1);
                    java.util.List<net.minecraft.world.entity.LivingEntity> collided = sp.level().getEntitiesOfClass(
                            net.minecraft.world.entity.LivingEntity.class,
                            slimeBox,
                            e -> e != sp && e.isAlive()
                    );
                    if (!collided.isEmpty()) {
                        CharacterData data = CharacterCapability.getCharacterData(sp);
                        int conMod = data != null ? data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION) : 3;
                        int dc = 10 + conMod;
                        for (net.minecraft.world.entity.LivingEntity target : collided) {
                            // Skip pets
                            if (target instanceof net.minecraft.world.entity.monster.Slime slimePet && slimePet.getPersistentData().getBoolean("SlimePet")) {
                                continue;
                            }
                            int cd = target.getPersistentData().getInt("SlimeTouchCooldown");
                            if (cd <= 0) {
                                target.getPersistentData().putInt("SlimeTouchCooldown", 20);
                                boolean damaged = true;
                                if (target instanceof ServerPlayer targetPlayer) {
                                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                    if (targetData != null && targetData.isCharacterCreated()) {
                                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                                targetPlayer, com.dndmod.dndmod.character.AbilityType.CONSTITUTION, com.dndmod.dndmod.weapon.DamageType.ACID, false, dc);
                                        int saveRoll = saveRollResult.getFinalRoll();
                                        int targetConMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION);
                                        boolean conProf = targetData.hasProficiency(Skill.CONSTITUTION_SAVE);
                                        int saveProfBonus = conProf ? targetData.getProficiencyBonus() : 0;
                                        int saveValue = saveRoll + targetConMod + saveProfBonus;
                                        boolean saveSucceeded = saveValue >= dc;
                                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);

                                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                                        if (saveRollResult.isCritSuccess()) saveRollDisplay += " (Критический успех!)";
                                        else if (saveRollResult.isCritFailure()) saveRollDisplay += " (Критический провал!)";

                                        String saveResultStr = saveSucceeded ? "Success (Avoided)" : "Failed (Damaged)";
                                        StringBuilder sbSave = new StringBuilder();
                                        sbSave.append("\n\nConstitution Saving Throw:\n");
                                        sbSave.append("Con Save: ").append(saveRollDisplay).append(" + ").append(targetConMod).append(" (Con)");
                                        if (conProf) {
                                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                                        }
                                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                                        sbSave.append("Result: ").append(saveResultStr);
                                        targetPlayer.getPersistentData().putString("SlimeSaveResultStr", sbSave.toString());

                                        if (saveSucceeded) {
                                            damaged = false;
                                        }
                                    }
                                }

                                if (damaged) {
                                    int rolled = (stage == 0) ? WeaponManager.roll(8) : WeaponManager.roll(4);
                                    com.dndmod.dndmod.weapon.DamageType touchDmgType = com.dndmod.dndmod.weapon.DamageType.ACID;
                                    if (data != null && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PRIMAL_STRIKE)) {
                                        if (com.dndmod.dndmod.combat.DamageRelations.isResistant(target, touchDmgType)
                                                || com.dndmod.dndmod.combat.DamageRelations.isImmune(target, touchDmgType)
                                                || com.dndmod.dndmod.combat.DamageRelations.isVulnerable(target, com.dndmod.dndmod.weapon.DamageType.FORCE, null)) {
                                            touchDmgType = com.dndmod.dndmod.weapon.DamageType.FORCE;
                                        }
                                    }
                                    com.dndmod.dndmod.combat.DamageRelations.Result res = com.dndmod.dndmod.combat.DamageRelations.calculate(target, touchDmgType, rolled);
                                    target.hurt(sp.damageSources().mobAttack(sp), res.finalDamage);
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Слизень (дикий облик): Автоматическое касание наносит " + res.finalDamage + " (" + touchDmgType.name() + ") урона по " + target.getName().getString() + ".", sp);
                                }
                            }
                        }
                    }
                }
            }

            int ramTicks = sp.getPersistentData().getInt("GoatRamTicks");
            if (ramTicks > 0) {
                sp.getPersistentData().putInt("GoatRamTicks", ramTicks - 1);

                net.minecraft.world.phys.AABB box = sp.getBoundingBox().inflate(0.5);
                java.util.List<net.minecraft.world.entity.LivingEntity> entities = sp.level().getEntitiesOfClass(
                        net.minecraft.world.entity.LivingEntity.class,
                        box,
                        e -> e != sp && e.isAlive()
                );

                String hitList = sp.getPersistentData().getString("GoatRamHitList");
                java.util.Set<String> hitSet = new java.util.HashSet<>(java.util.Arrays.asList(hitList.split(",")));

                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                boolean changed = false;

                for (net.minecraft.world.entity.LivingEntity target : entities) {
                    String idStr = String.valueOf(target.getId());
                    if (!hitSet.contains(idStr)) {
                        hitSet.add(idStr);
                        changed = true;

                        int strength = 10;
                        int level = 1;
                        com.dndmod.dndmod.character.CharacterData charData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                        if (charData != null) {
                            strength = charData.getAbilityScore(com.dndmod.dndmod.character.AbilityType.STRENGTH);
                            level = charData.getLevel();
                        }
                        int strMod = (strength - 10) / 2;
                        int profBonus = 2 + (level - 1) / 4;

                        int attackRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                        int totalAttack = attackRoll + strMod + profBonus;

                        com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                        int targetAC = mobScores != null ? mobScores.getArmorClass() : 10 + target.getArmorValue();

                        boolean isCritical = (attackRoll == 20);
                        boolean isHit = isCritical || (attackRoll != 1 && totalAttack >= targetAC);

                        if (isHit) {
                            int dmgRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(4) + com.dndmod.dndmod.weapon.WeaponManager.roll(4) + strMod;
                            if (isCritical) {
                                dmgRoll += com.dndmod.dndmod.weapon.WeaponManager.roll(4) + com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                            }
                            int finalDmg = Math.max(1, dmgRoll);

                            com.dndmod.dndmod.weapon.DamageType dmgType = com.dndmod.dndmod.weapon.DamageType.BLUDGEONING;
                            if (charData != null && charData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PRIMAL_STRIKE)) {
                                if (com.dndmod.dndmod.combat.DamageRelations.isResistant(target, dmgType) 
                                        || com.dndmod.dndmod.combat.DamageRelations.isImmune(target, dmgType)
                                        || com.dndmod.dndmod.combat.DamageRelations.isVulnerable(target, com.dndmod.dndmod.weapon.DamageType.FORCE, null)) {
                                    dmgType = com.dndmod.dndmod.weapon.DamageType.FORCE;
                                }
                            }
                            com.dndmod.dndmod.combat.DamageRelations.Result dmgRes = com.dndmod.dndmod.combat.DamageRelations.calculate(target, dmgType, finalDmg);

                            target.hurt(sp.damageSources().mobAttack(sp), dmgRes.finalDamage);
                            target.knockback(0.8, -look.x, -look.z);

                            sp.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                    net.minecraft.sounds.SoundEvents.GOAT_RAM_IMPACT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

                            String logMsg = String.format("Коза таранит %s! Бросок атаки: %d + %d = %d vs AC %d (%s). Попадание! Нанесено %d урона (%s).",
                                    target.getName().getString(), attackRoll, strMod + profBonus, totalAttack, targetAC, isCritical ? "Крит!" : "Успех", dmgRes.finalDamage, dmgType.name());
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, sp);
                        } else {
                            String logMsg = String.format("Коза пытается протаранить %s! Бросок атаки: %d + %d = %d vs AC %d. Промах!",
                                    target.getName().getString(), attackRoll, strMod + profBonus, totalAttack, targetAC);
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, sp);
                        }
                    }
                }
                if (changed) {
                    sp.getPersistentData().putString("GoatRamHitList", String.join(",", hitSet));
                }
            }
        }

        // Lunging reach modifier logic
        boolean isLungingSelected = false;
        boolean isMasterOfArts = false;
        boolean hasCharges = false;

        if (player.level().isClientSide()) {
            isMasterOfArts = com.dndmod.dndmod.character.SubclassIdentifiers.BATTLE_MASTER
                    .equals(com.dndmod.dndmod.util.ClientBridge.getCharacterSubclass());
            hasCharges = com.dndmod.dndmod.util.ClientBridge.getClassResourceCharges() > 0;
        } else {
            com.dndmod.dndmod.character.CharacterData tickCharData = com.dndmod.dndmod.capability.CharacterCapability
                    .getCharacterData(player);
            if (tickCharData != null && tickCharData.isCharacterCreated()) {
                isMasterOfArts = com.dndmod.dndmod.character.SubclassIdentifiers.BATTLE_MASTER.equals(tickCharData.getCharacterSubclass());
                hasCharges = tickCharData.getClassResourceCharges() > 0;
            }
        }

        if (isMasterOfArts && hasCharges) {
            ItemStack mainHand = player.getInventory().getSelected();
            if (mainHand.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                net.minecraft.world.item.component.CustomData customData = mainHand
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                if ("lunging_attack".equals(maneuverId)) {
                    isLungingSelected = true;
                }
            }
        }

        var reachAttr = player
                .getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
        if (reachAttr != null) {
            boolean hasMod = reachAttr.hasModifier(ModEvents.LUNGING_REACH_MOD_ID);
            if (isLungingSelected != hasMod) {
                if (isLungingSelected) {
                    reachAttr.addOrUpdateTransientModifier(
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    ModEvents.LUNGING_REACH_MOD_ID, 3.0,
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
                } else {
                    reachAttr.removeModifier(ModEvents.LUNGING_REACH_MOD_ID);
                }
            }
        }

        // Evasive footwork tick decrement
        int evasiveTicks = player.getPersistentData().getInt("EvasiveFootworkTicks");
        if (evasiveTicks > 0) {
            player.getPersistentData().putInt("EvasiveFootworkTicks", evasiveTicks - 1);
            if (evasiveTicks - 1 == 0) {
                player.getPersistentData().remove("EvasiveFootworkAcBonus");
            }
        }

        int savedTicks = player.getPersistentData().getInt("JustSavedFromDeath");
        if (savedTicks > 0) {
            player.getPersistentData().putInt("JustSavedFromDeath", savedTicks - 1);
        }
        cleanupLegacyDummyLegs(player);
        player.getPersistentData().remove("JustAttackedSlowdown");

        var attackSpeedAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        if (attackSpeedAttr != null && attackSpeedAttr.hasModifier(ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID)) {
            long expiry = player.getPersistentData().getLong("MeleeSlowdownExpiry");
            String itemKey = player.getPersistentData().getString("MeleeSlowdownItem");
            String currentItemKey = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(player.getMainHandItem().getItem()).toString();
            long remainingTicks = expiry - player.level().getGameTime();

            if (remainingTicks > 0) {
                if (!currentItemKey.equals(itemKey)) {
                    // Item changed! Check default cooldown vs remaining cooldown
                    attackSpeedAttr.removeModifier(ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID);
                    double newBaseAttackSpeed = attackSpeedAttr.getValue();
                    int elapsedTicks = player.attackStrengthTicker;
                    double defaultCooldownTicks = 20.0 / newBaseAttackSpeed;

                    if (remainingTicks > defaultCooldownTicks) {
                        // Apply the larger remaining cooldown as a slowdown modifier on the new item
                        double totalCooldownTicks = Math.max(1.0, elapsedTicks + remainingTicks);
                        double targetSpeed = 20.0 / totalCooldownTicks;

                        net.minecraft.resources.ResourceLocation extraAttackSpeedId = net.minecraft.resources.ResourceLocation
                                .fromNamespaceAndPath("dndmod", "extra_attack_speed");
                        boolean hasExtraAttackSpeedMod = attackSpeedAttr.getModifier(extraAttackSpeedId) != null;

                        double amount;
                        if (hasExtraAttackSpeedMod) {
                            double baseAndAddValue = newBaseAttackSpeed / 2.0;
                            amount = (targetSpeed / 2.0) - baseAndAddValue;
                        } else {
                            amount = targetSpeed - newBaseAttackSpeed;
                        }

                        attackSpeedAttr.addOrUpdateTransientModifier(
                                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                        ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID, amount,
                                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
                        player.getPersistentData().putString("MeleeSlowdownItem", currentItemKey);
                    } else {
                        // Default cooldown is larger, so remove modifier, clean up, and reset ticker
                        player.getPersistentData().remove("MeleeSlowdownExpiry");
                        player.getPersistentData().remove("MeleeSlowdownItem");
                        player.resetAttackStrengthTicker();
                    }
                }
            } else {
                // Cooldown expired!
                attackSpeedAttr.removeModifier(ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID);
                player.getPersistentData().remove("MeleeSlowdownExpiry");
                player.getPersistentData().remove("MeleeSlowdownItem");
            }
        }

        if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
            CharacterData paladinData = CharacterCapability.getCharacterData(sp);
            if (paladinData != null && paladinData.isCharacterCreated()
                    && paladinData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_HEALTH)) {
                if (sp.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)) {
                    sp.removeEffect(net.minecraft.world.effect.MobEffects.WITHER);
                }
            }

            if (sp.getPersistentData().getBoolean("OneWithShadowsActive")) {
                int castTick = sp.getPersistentData().getInt("OneWithShadowsCastTick");
                if (sp.tickCount > castTick + 10) {
                    double startX = sp.getPersistentData().getDouble("OneWithShadowsX");
                    double startY = sp.getPersistentData().getDouble("OneWithShadowsY");
                    double startZ = sp.getPersistentData().getDouble("OneWithShadowsZ");
                    double dx = sp.getX() - startX;
                    double dy = sp.getY() - startY;
                    double dz = sp.getZ() - startZ;
                    if (dx * dx + dz * dz > 0.04 || Math.abs(dy) > 0.08) {
                        com.dndmod.dndmod.spell.SpellRegistry.breakInvisibilityForTarget(sp);
                    }
                }
            }

            int sgCooldown = sp.getPersistentData().getInt("SpiritGuardiansCooldown");
            if (sgCooldown > 0) {
                sp.getPersistentData().putInt("SpiritGuardiansCooldown", sgCooldown - 1);
            }
            checkAndCleanupSpiritGuardians(sp);

            if (sp.getPersistentData().getBoolean("IsInDeathSaves")) {
                if (sp.getPersistentData().getBoolean("SacredWeaponActive")) {
                    sp.getPersistentData().remove("SacredWeaponActive");
                    sp.getPersistentData().remove("SacredWeaponExpiry");
                }
            }

            if ("spirit_guardians".equals(sp.getPersistentData().getString("ActiveConcentrationSpell"))) {
                handleSpiritGuardiansActive(sp);
            }
            com.dndmod.dndmod.spell.BeastSenseManager.tickServer(sp);
            com.dndmod.dndmod.spell.MageHandManager.tickServer(sp);

            // Rage Ticks logic
            boolean wasRageEndedThisTick = false;
            int rageTicks = sp.getPersistentData().getInt("RageTicks");
            if (rageTicks > 0) {
                // If unconscious (IsInDeathSaves), terminate Rage
                if (sp.getPersistentData().getBoolean("IsInDeathSaves")) {
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "RageTicks", 0);
                    sp.getPersistentData().remove("RageTicks");
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Ярость прекратилась из-за потери сознания!",
                            sp);
                    wasRageEndedThisTick = true;
                } else {
                    int idleTicks = sp.getPersistentData().getInt("RageIdleTicks") + 1;
                    sp.getPersistentData().putInt("RageIdleTicks", idleTicks);

                    if (idleTicks >= 240) { // 12 seconds
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "RageTicks", 0);
                        sp.getPersistentData().remove("RageTicks");
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Ярость прекратилась из-за бездействия!",
                                sp);
                        wasRageEndedThisTick = true;
                    } else {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "RageTicks", rageTicks - 1);
                        if (rageTicks - 1 == 0) {
                            sp.getPersistentData().remove("RageTicks");
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Действие ярости закончилось.", sp);
                            wasRageEndedThisTick = true;
                        }
                    }
                }
            }

            if (wasRageEndedThisTick) {
                com.dndmod.dndmod.character.ClassFeatureMechanicsManager.onRageEnd(sp);
                if (sp.getPersistentData().getBoolean("FrenzyActive")) {
                    sp.getPersistentData().remove("FrenzyActive");
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "FrenzyTicks", 0);
                    sp.getPersistentData().remove("FrenzyTicks");
                    // БАГФИКС: Окончание Бешенства могло бесконечно поднимать ExhaustionLevel выше максимума (6).
                    // ПРИЧИНА: Прибавление +1 выполнялось напрямую без ограничения диапазона 0..6.
                    int newExhaust = ExhaustionManager.addExhaustion(sp, 1);
                    com.dndmod.dndmod.combat.CombatLogManager
                            .logAndSync("Бешенство закончилось. Вы получили 1 степень истощения! (Текущая степень: "
                                    + newExhaust + ")", sp);
                }
            }

            // Reckless Attack Ticks logic
            int recklessTicks = sp.getPersistentData().getInt("RecklessAttackTicks");
            if (recklessTicks > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "RecklessAttackTicks", recklessTicks - 1);
                if (recklessTicks - 1 == 0) {
                    sp.getPersistentData().remove("RecklessAttackTicks");
                }
            }

            // Dash Ticks logic
            int dashTicks = sp.getPersistentData().getInt("DashTicks");
            if (dashTicks > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "DashTicks", dashTicks - 1);
                if (dashTicks - 1 == 0) {
                    sp.getPersistentData().remove("DashTicks");
                }
            }

            // БАГФИКС: Убрано выталкивание handleWaterWalkPhysics по Y — теперь хождение по воде
            // обрабатывается нативно через LivingEntityMixin.canStandOnFluid().
            // На сервере отслеживаем только истечение срока действия WaterWalkExpiry и синхронизируем сброс клиенту.
            long wwExpiry = sp.getPersistentData().getLong("WaterWalkExpiry");
            if (wwExpiry > 0 && wwExpiry <= sp.level().getGameTime()) {
                sp.getPersistentData().remove("WaterWalkExpiry");
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "WaterWalkTicks", 0);
            }

            long dwExpiry = sp.getPersistentData().getLong("DeathWardExpiry");
            if (dwExpiry > 0 && dwExpiry <= sp.level().getGameTime()) {
                sp.getPersistentData().remove("DeathWardExpiry");
                sp.getPersistentData().remove("DeathWardTicks");
            }

            int eaTicks = sp.getPersistentData().getInt("ElementalAffinityTicks");
            if (eaTicks > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(sp, "ElementalAffinityTicks", eaTicks - 1);
                if (eaTicks - 1 == 0) {
                    sp.getPersistentData().remove("ElementalAffinityTicks");
                    sp.displayClientMessage(net.minecraft.network.chat.Component
                            .literal("§cДействие эффекта Родство со стихией закончилось!"), true);
                }
            }
            syncFpAbilityStateFlags(sp, false);

            String activeSpell = sp.getPersistentData().getString("ActiveConcentrationSpell");
            if ("dancing_lights".equals(activeSpell)) {
                int duration = sp.getPersistentData().getInt("DancingLightsDuration");
                if (duration > 0) {
                    sp.getPersistentData().putInt("DancingLightsDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.dancing_lights_ended"), true);
                    } else {
                        // ФИКС БАГА: Свет от Пляшущих огоньков появлялся из пустоты, что конфузило игрока.
                        // ПРИЧИНА БАГА: Блок Blocks.LIGHT является невидимым в игре, и отсутствовал визуальный эффект (частицы),
                        // обозначающий местоположение каждого активного огонька во время действия заклинания.
                        // РЕШЕНИЕ: Во время тика концентрации на Пляшущих огоньках раз в 10 тиков спавним светящиеся частицы (GLOW)
                        // на месте каждого блока LIGHT, записанного в координатах заклинания.
                        if (sp.level().getGameTime() % 10 == 0) {
                            net.minecraft.nbt.ListTag list = sp.getPersistentData().getList("DancingLightsPositions", 10);
                            for (int i = 0; i < list.size(); i++) {
                                net.minecraft.nbt.CompoundTag posTag = list.getCompound(i);
                                int x = posTag.getInt("x");
                                int y = posTag.getInt("y");
                                int z = posTag.getInt("z");
                                String dim = posTag.getString("dim");
                                net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
                                if (sp.serverLevel().dimension().location().toString().equals(dim)) {
                                    if (sp.serverLevel().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                                        sp.serverLevel().sendParticles(
                                                net.minecraft.core.particles.ParticleTypes.GLOW,
                                                x + 0.5, y + 0.5, z + 0.5,
                                                2,
                                                0.1, 0.1, 0.1,
                                                0.01
                                        );
                                    }
                                }
                            }
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("vampiric_touch".equals(activeSpell)) {
                int duration = sp.getPersistentData().getInt("VampiricTouchDuration");
                if (duration > 0) {
                    sp.getPersistentData().putInt("VampiricTouchDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.vampiric_touch_ended"), true);
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("moonbeam".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                int duration = tag.getInt("MoonbeamDuration");
                if (duration > 0) {
                    tag.putInt("MoonbeamDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.moonbeam_ended"), true);
                    } else {
                        double curX = tag.getDouble("MoonbeamX");
                        double curY = tag.getDouble("MoonbeamY");
                        double curZ = tag.getDouble("MoonbeamZ");
                        double tarX = tag.getDouble("MoonbeamTargetX");
                        double tarY = tag.getDouble("MoonbeamTargetY");
                        double tarZ = tag.getDouble("MoonbeamTargetZ");
                        
                        net.minecraft.world.phys.Vec3 curr = new net.minecraft.world.phys.Vec3(curX, curY, curZ);
                        net.minecraft.world.phys.Vec3 dest = new net.minecraft.world.phys.Vec3(tarX, tarY, tarZ);
                        
                        if (curr.distanceToSqr(dest) > 0.001) {
                            net.minecraft.world.phys.Vec3 step;
                            if (curr.distanceTo(dest) <= 1.0) {
                                step = dest;
                            } else {
                                step = curr.add(dest.subtract(curr).normalize().scale(1.0));
                            }
                            tag.putDouble("MoonbeamX", step.x);
                            tag.putDouble("MoonbeamY", step.y);
                            tag.putDouble("MoonbeamZ", step.z);
                            curr = step;
                        }

                        // Update light blocks only if the integer block coordinates changed
                        net.minecraft.core.BlockPos currentIntPos = net.minecraft.core.BlockPos.containing(curr);
                        int lastX = tag.getInt("MoonbeamLastX");
                        int lastY = tag.getInt("MoonbeamLastY");
                        int lastZ = tag.getInt("MoonbeamLastZ");
                        
                        boolean forceUpdate = !tag.contains("MoonbeamLastX");
                        if (forceUpdate || currentIntPos.getX() != lastX || currentIntPos.getY() != lastY || currentIntPos.getZ() != lastZ) {
                            tag.putInt("MoonbeamLastX", currentIntPos.getX());
                            tag.putInt("MoonbeamLastY", currentIntPos.getY());
                            tag.putInt("MoonbeamLastZ", currentIntPos.getZ());
                            com.dndmod.dndmod.spell.MoonbeamSpell.placeLightBlocks(sp.level(), curr, tag);
                        }

                        int castLevel = tag.getInt("MoonbeamLevel");
                        if (castLevel <= 0) castLevel = 2;
                        com.dndmod.dndmod.spell.MoonbeamSpell.applyDamage(sp, curr, castLevel);
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("beacon_of_hope".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                int duration = tag.getInt("BeaconOfHopeDuration");
                if (duration > 0) {
                    tag.putInt("BeaconOfHopeDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.beacon_of_hope_ended"), true);
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("crusaders_mantle".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                int duration = tag.getInt("CrusadersMantleDuration");
                if (duration > 0) {
                    tag.putInt("CrusadersMantleDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.crusaders_mantle_ended"), true);
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("invisibility".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("InvisibilityTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("InvisibilityTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                if (le.isAlive() && le.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)
                                        && le.getPersistentData().getBoolean("InvisibleBySpell")) {
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    le.getPersistentData().remove("InvisibleBySpell");
                                    le.getPersistentData().remove("InvisibilityCaster");
                                }
                            } else {
                                newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("InvisibilityTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("InvisibilityTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("greater_invisibility".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("GreaterInvisibilityTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("GreaterInvisibilityTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                if (le.isAlive() && le.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)
                                        && le.getPersistentData().getBoolean("GreaterInvisibleBySpell")) {
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    le.getPersistentData().remove("GreaterInvisibleBySpell");
                                    le.getPersistentData().remove("InvisibilityCaster");
                                }
                            } else {
                                newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("GreaterInvisibilityTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("GreaterInvisibilityTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("enlarge".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("EnlargeTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("EnlargeTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                if (le.isAlive() && le.getPersistentData().getBoolean("EnlargedBySpell")) {
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    com.dndmod.dndmod.spell.SpellRegistry.removeEnlarge(le);
                                }
                            } else {
                                newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("EnlargeTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("EnlargeTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("reduce".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("ReduceTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("ReduceTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                if (le.isAlive() && le.getPersistentData().getBoolean("ReducedBySpell")) {
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    com.dndmod.dndmod.spell.SpellRegistry.removeReduce(le);
                                }
                            } else {
                                newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("ReduceTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("ReduceTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("stoneskin".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("StoneskinTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("StoneskinTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                int stoneskinTicks = le.getPersistentData().getInt("StoneskinTicks");
                                if (le.isAlive() && stoneskinTicks > 0) {
                                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(le, "StoneskinTicks",
                                            stoneskinTicks - 1);
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(le, "StoneskinTicks", 0);
                                    le.getPersistentData().remove("StoneskinCaster");
                                }
                            } else {
                                newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("StoneskinTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("StoneskinTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("spider_climb".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("SpiderClimbTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("SpiderClimbTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                int spiderTicks = le.getPersistentData().getInt("SpiderClimbTicks");
                                if (le.isAlive() && spiderTicks > 0) {
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    le.getPersistentData().remove("SpiderClimbTicks");
                                    le.getPersistentData().remove("SpiderClimbCaster");
                                }
                            } else {
                                changed = true;
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("SpiderClimbTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("SpiderClimbTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("bless".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                if (tag.contains("BlessTargets", 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList("BlessTargets", 8);
                    net.minecraft.nbt.ListTag newList = new net.minecraft.nbt.ListTag();
                    boolean changed = false;
                    for (int i = 0; i < list.size(); i++) {
                        String targetUuidStr = list.getString(i);
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity ent = sp.serverLevel().getEntity(targetUuid);
                            if (ent instanceof net.minecraft.world.entity.LivingEntity le) {
                                int blessTicks = le.getPersistentData().getInt("BlessSpellTicks");
                                if (le.isAlive() && blessTicks > 0) {
                                    newList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
                                } else {
                                    changed = true;
                                    le.getPersistentData().remove("BlessSpellTicks");
                                    le.getPersistentData().remove("BlessCaster");
                                }
                            } else {
                                changed = true;
                            }
                        } catch (Exception e) {
                            changed = true;
                        }
                    }
                    if (changed) {
                        if (newList.isEmpty()) {
                            tag.remove("BlessTargets");
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        } else {
                            tag.put("BlessTargets", newList);
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("polymorph".equals(activeSpell)) {
                // ФИКС БАГА: Концентрация на Превращении (Polymorph) не тикала и длилась вечно.
                // ПРИЧИНА СБОЯ: В тике игрока отсутствовал декремент PolymorphDuration.
                // РЕШЕНИЕ: Уменьшаем оставшееся время заклинания каждую секунду/тик, и по истечении сбрасываем концентрацию.
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                int duration = tag.getInt("PolymorphDuration");
                if (duration > 0) {
                    tag.putInt("PolymorphDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.polymorph_ended"), true);
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            } else if ("far_step".equals(activeSpell)) {
                net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                int duration = tag.getInt("FarStepDuration");
                if (duration > 0) {
                    tag.putInt("FarStepDuration", duration - 1);
                    if (duration - 1 == 0) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.far_step_ended"), true);
                    }
                } else {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(sp);
                }
            }

            // Run structure check once per second (20 ticks)
            if (sp.tickCount % 20 == 0) {
                net.minecraft.server.level.ServerLevel level = sp.serverLevel();
                net.minecraft.core.BlockPos pos = sp.blockPosition();
                java.util.Map<net.minecraft.world.level.levelgen.structure.Structure, it.unimi.dsi.fastutil.longs.LongSet> structures = level
                        .structureManager().getAllStructuresAt(pos);

                if (!structures.isEmpty()) {
                    net.minecraft.nbt.CompoundTag playerTag = HotbarLayoutManager.getPersistedData(sp);
                    net.minecraft.nbt.ListTag discoveredList = playerTag.getList("DndDiscoveredStructures", 8); // 8 is
                                                                                                                // String
                                                                                                                // type

                    java.util.Set<String> discoveredSet = new java.util.HashSet<>();
                    for (int i = 0; i < discoveredList.size(); i++) {
                        discoveredSet.add(discoveredList.getString(i));
                    }

                    boolean updated = false;
                    for (java.util.Map.Entry<net.minecraft.world.level.levelgen.structure.Structure, it.unimi.dsi.fastutil.longs.LongSet> entry : structures
                            .entrySet()) {
                        net.minecraft.world.level.levelgen.structure.Structure structure = entry.getKey();
                        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager()
                                .getStructureAt(pos, structure);

                        if (start == null || !start.isValid())
                            continue;

                        net.minecraft.resources.ResourceLocation structId = level.registryAccess()
                                .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(structure);
                        if (structId == null)
                            continue;

                        String structIdStr = structId.toString();
                        if (discoveredSet.contains(structIdStr))
                            continue;

                        boolean isUnderground = structIdStr.contains("mineshaft") ||
                                structIdStr.contains("stronghold") ||
                                structIdStr.contains("ancient_city") ||
                                structIdStr.contains("trial_chambers") ||
                                structIdStr.contains("fossil");

                        if (isUnderground) {
                            net.minecraft.world.level.levelgen.structure.BoundingBox box = start.getBoundingBox();
                            if (sp.getY() < box.minY() - 10 || sp.getY() > box.maxY() + 10) {
                                continue;
                            }
                        }

                        int xp = WorldInteractionHandler.getStructureXP(structIdStr);
                        if (xp > 0) {
                            CharacterData charData = CharacterCapability.getCharacterData(sp);
                            if (charData != null && charData.isCharacterCreated()) {
                                charData.addXp(xp);
                                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(charData));
                            }
                        }

                        discoveredList.add(net.minecraft.nbt.StringTag.valueOf(structIdStr));
                        discoveredSet.add(structIdStr);
                        updated = true;
                    }

                    if (updated) {
                        playerTag.put("DndDiscoveredStructures", discoveredList);
                    }
                }
            }

            int invuln = sp.getPersistentData().getInt("InvulnerabilityFrames");
            if (invuln > 0) {
                sp.getPersistentData().putInt("InvulnerabilityFrames", invuln - 1);
            }

            int justSaved = sp.getPersistentData().getInt("JustSavedFromDeath");
            if (justSaved > 0) {
                sp.getPersistentData().putInt("JustSavedFromDeath", justSaved - 1);
            }

            int silence = sp.getPersistentData().getInt("SilenceTicks");
            if (silence > 0) {
                sp.getPersistentData().putInt("SilenceTicks", silence - 1);
            }

            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated()) {
                var speedAttr = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (speedAttr != null) {
                    // Barbarian fast movement
                    boolean shouldHaveSpeed = data.hasFeature(
                            com.dndmod.dndmod.character.ClassFeatureType.FAST_MOVEMENT) && !isWearingHeavyArmor(sp);
                    boolean hasSpeedMod = speedAttr.getModifier(ModEvents.BARBARIAN_SPEED_MOD_ID) != null;
                    if (shouldHaveSpeed != hasSpeedMod) {
                        if (shouldHaveSpeed) {
                            speedAttr.addOrUpdateTransientModifier(
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            ModEvents.BARBARIAN_SPEED_MOD_ID, 0.33,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                        } else {
                            speedAttr.removeModifier(ModEvents.BARBARIAN_SPEED_MOD_ID);
                        }
                    }

                    // БАГФИКС: Штраф скорости -10 фт за тяжёлую броню переведён на единый ArmorRegistry.hasHeavyArmorStrengthPenalty
                    // (действует на всех кроме Дварфов даже при владении, строгий порог < 13 железо / < 15 незерит по PHB с. 144).
                    boolean needsHeavyArmorPenalty = com.dndmod.dndmod.item.ArmorRegistry.hasHeavyArmorStrengthPenalty(sp, data);
                    boolean hasPenalty = speedAttr.getModifier(ModEvents.HEAVY_ARMOR_SPEED_PENALTY_MOD_ID) != null;
                    if (needsHeavyArmorPenalty != hasPenalty) {
                        if (needsHeavyArmorPenalty) {
                            speedAttr.addOrUpdateTransientModifier(
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            ModEvents.HEAVY_ARMOR_SPEED_PENALTY_MOD_ID, -0.33,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                        } else {
                            speedAttr.removeModifier(ModEvents.HEAVY_ARMOR_SPEED_PENALTY_MOD_ID);
                        }
                    }

                    // Exhaustion Level speed modifiers
                    int exhaustion = sp.getPersistentData().getInt("ExhaustionLevel");
                    boolean needsSpeedHalved = (exhaustion == 2 || exhaustion == 3 || exhaustion == 4);
                    boolean needsSpeedZero = (exhaustion >= 5);

                    boolean hasSpeedHalvedMod = speedAttr.getModifier(ModEvents.EXHAUSTION_SPEED_HALVED_MOD_ID) != null;
                    if (needsSpeedHalved != hasSpeedHalvedMod) {
                        if (needsSpeedHalved) {
                            speedAttr.addOrUpdateTransientModifier(
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            ModEvents.EXHAUSTION_SPEED_HALVED_MOD_ID, -0.5,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                        } else {
                            speedAttr.removeModifier(ModEvents.EXHAUSTION_SPEED_HALVED_MOD_ID);
                        }
                    }

                    boolean hasSpeedZeroMod = speedAttr.getModifier(ModEvents.EXHAUSTION_SPEED_ZERO_MOD_ID) != null;
                    if (needsSpeedZero != hasSpeedZeroMod) {
                        if (needsSpeedZero) {
                            speedAttr.addOrUpdateTransientModifier(
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            ModEvents.EXHAUSTION_SPEED_ZERO_MOD_ID, -1.0,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        } else {
                            speedAttr.removeModifier(ModEvents.EXHAUSTION_SPEED_ZERO_MOD_ID);
                        }
                    }

                    // Dash speed modifier (+50%, i.e. Operation.ADD_MULTIPLIED_TOTAL by 0.5)
                    boolean needsDashSpeed = sp.getPersistentData().getInt("DashTicks") > 0 && exhaustion < 5;
                    boolean hasDashSpeedMod = speedAttr.getModifier(ModEvents.DASH_SPEED_MOD_ID) != null;
                    if (needsDashSpeed != hasDashSpeedMod) {
                        if (needsDashSpeed) {
                            speedAttr.addOrUpdateTransientModifier(
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            ModEvents.DASH_SPEED_MOD_ID, 0.5,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        } else {
                            speedAttr.removeModifier(ModEvents.DASH_SPEED_MOD_ID);
                        }
                    }

                    // Exhaustion Level Max HP modifier (Level 4)
                    var hpAttr = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                    if (hpAttr != null) {
                        boolean needsHpHalved = (exhaustion >= 4);
                        boolean hasHpHalvedMod = hpAttr.getModifier(ModEvents.EXHAUSTION_HP_HALVED_MOD_ID) != null;
                        if (needsHpHalved != hasHpHalvedMod) {
                            if (needsHpHalved) {
                                hpAttr.addOrUpdateTransientModifier(
                                        new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                                ModEvents.EXHAUSTION_HP_HALVED_MOD_ID, -0.5,
                                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                                float newMaxHealth = sp.getMaxHealth();
                                if (sp.getHealth() > newMaxHealth) {
                                    sp.setHealth(newMaxHealth);
                                }
                            } else {
                                hpAttr.removeModifier(ModEvents.EXHAUSTION_HP_HALVED_MOD_ID);
                            }
                        }
                    }

                    // Exhaustion Level Death (Level 6)
                    // БАГФИКС: Истощение 6 степени убивало игрока в режимах Креатива и Наблюдателя (Spectator).
                    // ПРИЧИНА: Проверка смерти вызывала урон outOfBorder без проверки !sp.isCreative() && !sp.isSpectator().
                    if (exhaustion >= 6 && sp.isAlive() && !sp.isCreative() && !sp.isSpectator()) {
                        sp.hurt(sp.damageSources().outOfBorder(), Float.MAX_VALUE);
                    }
                }
            }
        }

        net.minecraft.nbt.CompoundTag pTag = player.getPersistentData();
        String currentOffhandStr = net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(player.getOffhandItem().getItem()).toString();
        String lastOffhandStr = pTag.getString("LastOffhandItem");
        if (!currentOffhandStr.equals(lastOffhandStr)) {
            pTag.putString("LastOffhandItem", currentOffhandStr);
            pTag.putInt("OffhandCooldown", 0);
            pTag.putInt("OffhandMaxCooldown", 0);
            if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
                HotbarLayoutManager.syncOffhandCooldown(sp, 0, 0);
            }
        }

        int offhandCd = pTag.getInt("OffhandCooldown");
        if (offhandCd > 0) {
            pTag.putInt("OffhandCooldown", offhandCd - 1);
        }

        // Decrement tick values on server side
        if (!player.level().isClientSide()) {
            net.minecraft.nbt.CompoundTag tag = player.getPersistentData();
            if (tag.contains("FadingMoonbeamLights", 9)) {
                net.minecraft.nbt.ListTag fadingList = tag.getList("FadingMoonbeamLights", 10);
                net.minecraft.nbt.ListTag newFadingList = new net.minecraft.nbt.ListTag();
                
                for (int i = 0; i < fadingList.size(); i++) {
                    net.minecraft.nbt.CompoundTag posTag = fadingList.getCompound(i);
                    int tick = posTag.getInt("tick") + 1;
                    int level = posTag.getInt("level");
                    int x = posTag.getInt("x");
                    int y = posTag.getInt("y");
                    int z = posTag.getInt("z");
                    String dim = posTag.getString("dim");
                    
                    net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
                    
                    if (tick >= 4) {
                        tick = 0;
                        level -= 2;
                    }
                    
                    if (level > 0) {
                        posTag.putInt("tick", tick);
                        posTag.putInt("level", level);
                        newFadingList.add(posTag.copy());
                        
                        if (player.level().dimension().location().toString().equals(dim)) {
                            if (player.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                                net.minecraft.world.level.block.state.BlockState lightState = net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, level);
                                player.level().setBlockAndUpdate(pos, lightState);
                            }
                        }
                    } else {
                        if (player.level().dimension().location().toString().equals(dim)) {
                            if (player.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                                player.level().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                }
                
                if (newFadingList.isEmpty()) {
                    tag.remove("FadingMoonbeamLights");
                } else {
                    tag.put("FadingMoonbeamLights", newFadingList);
                }
            }
            int cd1 = tag.getInt("DndLayout1Cooldown");
            if (cd1 > 0) {
                int nextCd1 = cd1 - 1;
                tag.putInt("DndLayout1Cooldown", nextCd1);
                if (nextCd1 <= 0) {
                    tag.putInt("DndLayout1MaxCooldown", 0);
                }
            } else if (tag.getInt("DndLayout1MaxCooldown") > 0) {
                tag.putInt("DndLayout1MaxCooldown", 0);
            }
            // Фикс перезарядки дополнительной атаки для приемов и кары паладина.
            // Причина бага: отсутствие уменьшения боевого кулдауна на сервере.
            // Решение: декрементируем NBT-поле DndLayout1CombatCooldown каждый тик на стороне сервера.
            int cd1Combat = tag.getInt("DndLayout1CombatCooldown");
            if (cd1Combat > 0) {
                int nextCombat = cd1Combat - 1;
                tag.putInt("DndLayout1CombatCooldown", nextCombat);
                if (nextCombat <= 0) {
                    tag.putInt("DndLayout1CombatMaxCooldown", 0);
                }
            } else if (tag.getInt("DndLayout1CombatMaxCooldown") > 0) {
                tag.putInt("DndLayout1CombatMaxCooldown", 0);
            }
            int cd2 = tag.getInt("DndLayout2Cooldown");
            if (cd2 > 0) {
                tag.putInt("DndLayout2Cooldown", cd2 - 1);
            }
            int reactionCd = tag.getInt("DndReactionCooldown");
            if (reactionCd > 0) {
                tag.putInt("DndReactionCooldown", reactionCd - 1);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                com.dndmod.dndmod.combat.ReactionManager.tryTriggerFeatherFallOnTick(serverPlayer);
            }

            boolean inDeathSaves = player.getPersistentData().getBoolean("IsInDeathSaves");
            if (inDeathSaves) {
                if (EntityAiEventHandler.hasTamedMobClose(player)) {
                    var nbt = player.getPersistentData();
                    nbt.putInt("DeathSaveSuccesses", 3);
                    nbt.putInt("DeathSavesResolutionDelay", 1);
                    PacketDistributor.sendToPlayer((ServerPlayer) player,
                            new com.dndmod.dndmod.network.packet.DeathSavePacket(true,
                                    nbt.getIntArray("DeathSaveRolls"), 3, nbt.getInt("DeathSaveFailures")));
                }
            }
            if (inDeathSaves) {
                if (player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)) {
                    player.removeEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
                }
                if (player.getForcedPose() != net.minecraft.world.entity.Pose.SWIMMING) {
                    player.setForcedPose(net.minecraft.world.entity.Pose.SWIMMING);
                }
            } else {
                if (player.getForcedPose() == net.minecraft.world.entity.Pose.SWIMMING) {
                    player.setForcedPose(null);
                }
            }

            if (inDeathSaves) {
                if (player instanceof ServerPlayer sp && sp.containerMenu != sp.inventoryMenu) {
                    sp.closeContainer();
                }

                var nbt = player.getPersistentData();
                int resolutionDelay = nbt.contains("DeathSavesResolutionDelay")
                        ? nbt.getInt("DeathSavesResolutionDelay")
                        : -1;
                if (resolutionDelay > 0) {
                    nbt.putInt("DeathSavesResolutionDelay", resolutionDelay - 1);
                    if (resolutionDelay - 1 == 0) {
                        nbt.putBoolean("IsInDeathSaves", false);
                        nbt.remove("DeathSaveRolls");
                        int successes = nbt.getInt("DeathSaveSuccesses");
                        int failures = nbt.getInt("DeathSaveFailures");
                        nbt.remove("DeathSaveSuccesses");
                        nbt.remove("DeathSaveFailures");
                        nbt.remove("DeathSaveTimer");
                        nbt.remove("DeathSavesResolutionDelay");

                        player.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                        player.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
                        player.removeEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN);
                        player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);

                        if (successes >= 3) {
                            player.setHealth(1.0F);
                            player.getPersistentData().putInt("InvulnerabilityFrames", 20);
                            ModEvents.sendNotification(player, "message.dndmod.stabilized", "");
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                    Component.translatable("message.dndmod.stabilized").getString(), (ServerPlayer) player);

                            // Knock back all creatures within 8.0 blocks
                            var entities = player.level().getEntitiesOfClass(
                                    net.minecraft.world.entity.LivingEntity.class,
                                    player.getBoundingBox().inflate(8.0),
                                    e -> e != player && e.isAlive());
                            for (net.minecraft.world.entity.LivingEntity entity : entities) {
                                net.minecraft.world.phys.Vec3 pushVec = entity.position().subtract(player.position());
                                double dist = pushVec.length();
                                if (dist == 0.0) {
                                    pushVec = new net.minecraft.world.phys.Vec3(1.0, 0.0, 0.0);
                                } else {
                                    pushVec = pushVec.normalize();
                                }
                                entity.setDeltaMovement(pushVec.x * 1.5, 0.4, pushVec.z * 1.5);
                                entity.hurtMarked = true;
                            }

                            // Spawn wind shockwave particles and play burst sound
                            if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.GUST,
                                        player.getX(), player.getY() + 0.5D, player.getZ(),
                                        15, 0.5D, 0.5D, 0.5D, 0.2D);
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                                        player.getX(), player.getY() + 0.2D, player.getZ(),
                                        30, 1.5D, 0.2D, 1.5D, 0.1D);
                                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                                        net.minecraft.sounds.SoundEvents.WIND_CHARGE_BURST,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.5F, 1.0F);
                            }
                        } else if (failures >= 3) {
                            net.minecraft.world.item.ItemStack totemStack = null;
                            net.minecraft.world.InteractionHand handUsed = null;
                            for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand
                                    .values()) {
                                net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
                                if (stack.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
                                    totemStack = stack.copy();
                                    stack.shrink(1);
                                    handUsed = hand;
                                    break;
                                }
                            }

                            if (totemStack != null) {
                                if (player instanceof ServerPlayer sp) {
                                    sp.awardStat(net.minecraft.stats.Stats.ITEM_USED
                                            .get(net.minecraft.world.item.Items.TOTEM_OF_UNDYING), 1);
                                    net.minecraft.advancements.CriteriaTriggers.USED_TOTEM.trigger(sp, totemStack);
                                    sp.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ITEM_INTERACT_FINISH);
                                }

                                nbt.putBoolean("IsInDeathSaves", false);
                                nbt.remove("DeathSaveRolls");
                                nbt.remove("DeathSaveSuccesses");
                                nbt.remove("DeathSaveFailures");
                                nbt.remove("DeathSaveTimer");
                                nbt.remove("DeathSavesResolutionDelay");

                                player.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                                player.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
                                player.removeEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN);
                                player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);

                                player.setHealth(1.0F);
                                player.removeEffectsCuredBy(
                                        net.neoforged.neoforge.common.EffectCures.PROTECTED_BY_TOTEM);
                                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                        net.minecraft.world.effect.MobEffects.REGENERATION, 900, 1));
                                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                        net.minecraft.world.effect.MobEffects.ABSORPTION, 100, 1));
                                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                        net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 800, 0));
                                player.level().broadcastEntityEvent(player, (byte) 35);

                                ModEvents.sendNotification(player, "message.dndmod.totem_saved", "");
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                        Component.translatable("message.dndmod.totem_saved").getString(), (ServerPlayer) player);
                            } else {
                                nbt.putBoolean("IsBeingKilledByDeathSaves", true);
                                player.hurt(player.damageSources().genericKill(), 99999.0F);
                                nbt.remove("IsBeingKilledByDeathSaves");
                            }
                        }

                        PacketDistributor.sendToPlayer((ServerPlayer) player,
                                new com.dndmod.dndmod.network.packet.DeathSavePacket(false, new int[0], 0, 0));
                    }
                } else {
                    int successes = nbt.getInt("DeathSaveSuccesses");
                    int failures = nbt.getInt("DeathSaveFailures");
                    if (successes < 3 && failures < 3) {
                        int timer = nbt.getInt("DeathSaveTimer");
                        timer++;
                        nbt.putInt("DeathSaveTimer", timer);

                        int[] rolls = nbt.getIntArray("DeathSaveRolls");
                        if (rolls.length == 0 && timer == 14) {
                            int roll = WeaponManager.roll(20);

                            if (roll == 20) {
                                successes += 2;
                            } else if (roll == 1) {
                                failures += 2;
                            } else if (roll >= 11) {
                                successes += 1;
                            } else {
                                failures += 1;
                            }

                            nbt.putInt("DeathSaveSuccesses", successes);
                            nbt.putInt("DeathSaveFailures", failures);

                            int[] newRolls = new int[] { roll };
                            nbt.putIntArray("DeathSaveRolls", newRolls);

                            PacketDistributor.sendToPlayer((ServerPlayer) player,
                                    new com.dndmod.dndmod.network.packet.DeathSavePacket(true, newRolls, successes,
                                            failures));

                            if (successes >= 3 || failures >= 3) {
                                nbt.putInt("DeathSavesResolutionDelay", 38);
                            }
                        }
                    }
                }
            }

            int wmRes = player.getPersistentData().getInt("WildMagicAllResistanceTicks");
            if (wmRes > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "WildMagicAllResistanceTicks", wmRes - 1);
            }
            int wmAc = player.getPersistentData().getInt("WildMagicAcBonusTicks");
            if (wmAc > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "WildMagicAcBonusTicks", wmAc - 1);
            }
            int wmSave = player.getPersistentData().getInt("WildMagicSaveDisadvantageTicks");
            if (wmSave > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "WildMagicSaveDisadvantageTicks", wmSave - 1);
            }
            int wmMax = player.getPersistentData().getInt("WildMagicMaxDamageTicks");
            if (wmMax > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "WildMagicMaxDamageTicks", wmMax - 1);
            }
            int wmVerb = player.getPersistentData().getInt("WildMagicVerbalRestrictedTicks");
            if (wmVerb > 0) {
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "WildMagicVerbalRestrictedTicks", wmVerb - 1);
            }

            int shieldTicks = player.getPersistentData().getInt("ShieldSpellTicks");
            if (shieldTicks > 0) {
                player.getPersistentData().putInt("ShieldSpellTicks", shieldTicks - 1);
            }

            int breezeTicks = player.getPersistentData().getInt("BreezeVulnerabilityTicks");
            if (breezeTicks > 0) {
                player.getPersistentData().putInt("BreezeVulnerabilityTicks", breezeTicks - 1);
            }

            int evokerJawsTicks = player.getPersistentData().getInt("EvokerJawsVulnerabilityTicks");
            if (evokerJawsTicks > 0) {
                player.getPersistentData().putInt("EvokerJawsVulnerabilityTicks", evokerJawsTicks - 1);
            }

            int fatigueTicks = player.getPersistentData().getInt("ElderGuardianFatigueTicks");
            if (fatigueTicks > 0) {
                player.getPersistentData().putInt("ElderGuardianFatigueTicks", fatigueTicks - 1);
            }

            if (player.isInWaterOrRain()) {
                if (player.getPersistentData().getInt("WaterVulnerabilityTicks") < 180) {
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "WaterVulnerabilityTicks", 200); // 10s
                } else {
                    player.getPersistentData().putInt("WaterVulnerabilityTicks", 200);
                }
            } else {
                int waterTicks = player.getPersistentData().getInt("WaterVulnerabilityTicks");
                if (waterTicks > 0) {
                    player.getPersistentData().putInt("WaterVulnerabilityTicks", waterTicks - 1);
                }
            }

            int shulkerTicks = player.getPersistentData().getInt("ShulkerBulletVulnerabilityTicks");
            if (shulkerTicks > 0) {
                player.getPersistentData().putInt("ShulkerBulletVulnerabilityTicks", shulkerTicks - 1);
            }

            if (isOnCryingObsidian(player)) {
                if (player.getPersistentData().getInt("ForceVulnerabilityTicks") < 110) {
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "ForceVulnerabilityTicks", 120);
                } else {
                    player.getPersistentData().putInt("ForceVulnerabilityTicks", 120);
                }
            } else {
                int forceTicks = player.getPersistentData().getInt("ForceVulnerabilityTicks");
                if (forceTicks > 0) {
                    player.getPersistentData().putInt("ForceVulnerabilityTicks", forceTicks - 1);
                }
            }
            ServerPlayer sp = (ServerPlayer) player;
            String activeForm = sp.getPersistentData().getString("ActiveWildShape");

            // Blaze Fireball sequence
            int fireballsLeft = sp.getPersistentData().getInt("BlazeFireballsLeft");
            if (fireballsLeft > 0) {
                int timer = sp.getPersistentData().getInt("BlazeFireballTimer");
                if (timer > 0) {
                    sp.getPersistentData().putInt("BlazeFireballTimer", timer - 1);
                    if (timer - 1 == 0) {
                        if (sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                            net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                            double inaccuracy = 0.02;
                            net.minecraft.world.phys.Vec3 shootVec = new net.minecraft.world.phys.Vec3(
                                look.x + sp.getRandom().nextGaussian() * inaccuracy,
                                look.y + sp.getRandom().nextGaussian() * inaccuracy,
                                look.z + sp.getRandom().nextGaussian() * inaccuracy
                            );

                            net.minecraft.world.entity.projectile.SmallFireball fireball = new net.minecraft.world.entity.projectile.SmallFireball(sl, sp, shootVec);
                            fireball.setPos(sp.getX() + look.x * 1.2, sp.getEyeY() + look.y * 0.5, sp.getZ() + look.z * 1.2);
                            sl.addFreshEntity(fireball);

                            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                                    net.minecraft.sounds.SoundEvents.BLAZE_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                        }

                        sp.getPersistentData().putInt("BlazeFireballsLeft", fireballsLeft - 1);
                        if (fireballsLeft - 1 > 0) {
                            sp.getPersistentData().putInt("BlazeFireballTimer", 6);
                        } else {
                            sp.getPersistentData().remove("BlazeFireballTimer");
                            sp.getPersistentData().remove("BlazeFireballsLeft");
                        }
                    }
                }
            }

            // Guardian laser countdown
            int gTicks = sp.getPersistentData().getInt("GuardianAttackTicks");
            if (gTicks > 0) {
                int targetId = sp.getPersistentData().getInt("GuardianAttackTargetId");
                net.minecraft.world.entity.Entity target = sp.level().getEntity(targetId);

                if (target == null || !target.isAlive() || sp.distanceToSqr(target) > 256.0) {
                    sp.getPersistentData().remove("GuardianAttackTicks");
                    sp.getPersistentData().remove("GuardianAttackTargetId");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                            new com.dndmod.dndmod.network.packet.SyncGuardianAttackPacket(sp.getId(), -1, 0)
                    );
                } else {
                    sp.getPersistentData().putInt("GuardianAttackTicks", gTicks - 1);
                    if (gTicks - 1 == 0) {
                        sp.getPersistentData().remove("GuardianAttackTicks");
                        sp.getPersistentData().remove("GuardianAttackTargetId");
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                                new com.dndmod.dndmod.network.packet.SyncGuardianAttackPacket(sp.getId(), -1, 0)
                        );

                        CharacterData data = CharacterCapability.getCharacterData(sp);
                        if (data != null && target instanceof net.minecraft.world.entity.LivingEntity le) {
                            int attackMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                            com.dndmod.dndmod.weapon.D20RollResult attackRollResult = WeaponManager.rollD20(sp, com.dndmod.dndmod.weapon.RollType.NORMAL, data.hasFeat("lucky"));
                            int attackRoll = attackRollResult.getFinalRoll();
                            int profBonus = data.getProficiencyBonus();
                            int totalAttack = attackRoll + attackMod + profBonus;

                            int targetAC = 10;
                            if (le instanceof Player targetPlayer) {
                                targetAC = com.dndmod.dndmod.combat.CombatSystem.calculateAC(targetPlayer, CharacterCapability.getCharacterData(targetPlayer).getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY));
                            } else {
                                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(le);
                                targetAC = mobScores != null ? mobScores.getArmorClass() : 10 + le.getArmorValue();
                            }

                            boolean hit = attackRollResult.isCritSuccess() || (!attackRollResult.isCritFailure() && totalAttack >= targetAC);
                            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), net.minecraft.sounds.SoundEvents.GUARDIAN_ATTACK, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

                            if (hit) {
                                int r1 = WeaponManager.roll(8), r2 = WeaponManager.roll(8);
                                if (attackRollResult.isCritSuccess()) {
                                    r1 += r1;
                                    r2 += r2;
                                }
                                int dmg = r1 + r2 + 2;
                                com.dndmod.dndmod.weapon.DamageType dmgType = DamageType.LIGHTNING;
                                if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PRIMAL_STRIKE)) {
                                    if (com.dndmod.dndmod.combat.DamageRelations.isResistant(le, dmgType) 
                                            || com.dndmod.dndmod.combat.DamageRelations.isImmune(le, dmgType)
                                            || com.dndmod.dndmod.combat.DamageRelations.isVulnerable(le, com.dndmod.dndmod.weapon.DamageType.FORCE, null)) {
                                        dmgType = com.dndmod.dndmod.weapon.DamageType.FORCE;
                                    }
                                }
                                com.dndmod.dndmod.combat.DamageRelations.Result res = com.dndmod.dndmod.combat.DamageRelations.calculate(le, dmgType, dmg);
                                le.hurt(sp.damageSources().indirectMagic(sp, sp), res.finalDamage);
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Страж: Попадание лазером по " + le.getName().getString() + "! Урон: " + res.finalDamage + " (" + dmgType.name() + ")", sp);
                            } else {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Страж: Промах лазером! (Бросок: " + totalAttack + " vs КД " + targetAC + ")", sp);
                            }
                        }
                    }
                }
            }

            // Dolphin water leaping physics
            if ("dolphin".equals(activeForm)) {
                if (sp.isInWater() && sp.getDeltaMovement().y > 0.05) {
                    net.minecraft.core.BlockPos headPos = net.minecraft.core.BlockPos.containing(sp.getX(), sp.getY() + 1.2, sp.getZ());
                    if (sp.level().getBlockState(headPos).isAir()) {
                        net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                        double speed = 1.2;
                        sp.setDeltaMovement(look.x * speed, 0.55, look.z * speed);
                        sp.hurtMarked = true;
                        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                                net.minecraft.sounds.SoundEvents.DOLPHIN_JUMP, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                    }
                }
            }

            // Armadillo and Creeper movement speed block
            var speedAttr = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speedAttr != null) {
                boolean isHunkered = "armadillo".equals(activeForm) && sp.getPersistentData().getBoolean("ArmadilloHunkered");
                boolean isSwelling = "creeper".equals(activeForm) && sp.getPersistentData().getInt("CreeperSwell") > 0;

                if (isHunkered || isSwelling) {
                    if (speedAttr.getBaseValue() != 0.0) {
                        if (!sp.getPersistentData().contains("OriginalWildShapeSpeed")) {
                            sp.getPersistentData().putDouble("OriginalWildShapeSpeed", speedAttr.getBaseValue());
                        }
                        speedAttr.setBaseValue(0.0);
                    }
                } else {
                    if (sp.getPersistentData().contains("OriginalWildShapeSpeed")) {
                        double originalSpeed = sp.getPersistentData().getDouble("OriginalWildShapeSpeed");
                        sp.getPersistentData().remove("OriginalWildShapeSpeed");
                        if (!activeForm.isEmpty()) {
                            speedAttr.setBaseValue(originalSpeed);
                        }
                    }
                }
            }

            int falseLifeTicks = sp.getPersistentData().getInt("FalseLifeTicks");
            if (falseLifeTicks > 0) {
                sp.getPersistentData().putInt("FalseLifeTicks", falseLifeTicks - 1);
                if (falseLifeTicks - 1 == 0) {
                    com.dndmod.dndmod.character.TempHpManager.clearTempHp(sp);
                }
            }
        }
    }


    private static void handleEntityTickPost(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) {
            if (living instanceof Player || living instanceof net.minecraft.world.entity.Mob) {
                cleanupLegacyDummyLegs(living);
            }
            if (!living.level().isClientSide()) {
                com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.tickEntityBuffs(living);
                if (!(living instanceof Player)) {
                    int sgCooldown = living.getPersistentData().getInt("SpiritGuardiansCooldown");
                    if (sgCooldown > 0) {
                        living.getPersistentData().putInt("SpiritGuardiansCooldown", sgCooldown - 1);
                    }
                    checkAndCleanupSpiritGuardians(living);
                }

                long wwExpiry = living.getPersistentData().getLong("WaterWalkExpiry");
                if (wwExpiry > 0 && wwExpiry <= living.level().getGameTime() && !(living instanceof Player)) {
                    living.getPersistentData().remove("WaterWalkExpiry");
                    living.getPersistentData().remove("WaterWalkTicks");
                }

                int bludg = living.getPersistentData().getInt("BludgeoningVulnerabilityTicks");
                if (bludg > 0) {
                    living.getPersistentData().putInt("BludgeoningVulnerabilityTicks", bludg - 1);
                }
                int pierc = living.getPersistentData().getInt("PiercingVulnerabilityTicks");
                if (pierc > 0) {
                    living.getPersistentData().putInt("PiercingVulnerabilityTicks", pierc - 1);
                }
                int slash = living.getPersistentData().getInt("SlashingVulnerabilityTicks");
                if (slash > 0) {
                    living.getPersistentData().putInt("SlashingVulnerabilityTicks", slash - 1);
                }
                int vmock = living.getPersistentData().getInt("ViciousMockeryTicks");
                if (vmock > 0) {
                    living.getPersistentData().putInt("ViciousMockeryTicks", vmock - 1);
                }

                int summonTicks = living.getPersistentData().getInt("WildMagicSummonTicks");
                if (summonTicks > 0) {
                    if (summonTicks - 1 == 0) {
                        living.discard();
                    } else {
                        living.getPersistentData().putInt("WildMagicSummonTicks", summonTicks - 1);
                    }
                }

                if (isOnCryingObsidian(living)) {
                    if (living.getPersistentData().getInt("ForceVulnerabilityTicks") < 110) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(living, "ForceVulnerabilityTicks", 120);
                    } else {
                        living.getPersistentData().putInt("ForceVulnerabilityTicks", 120);
                    }
                } else {
                    int forceTicks = living.getPersistentData().getInt("ForceVulnerabilityTicks");
                    if (forceTicks > 0) {
                        living.getPersistentData().putInt("ForceVulnerabilityTicks", forceTicks - 1);
                    }
                }

                int healTicks = living.getPersistentData().getInt("WitchHealPotionTicks");
                if (healTicks > 0) {
                    living.getPersistentData().putInt("WitchHealPotionTicks", healTicks - 1);
                }

                if (living.isInWaterOrRain()) {
                    if (living.getPersistentData().getInt("WaterVulnerabilityTicks") < 180) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(living, "WaterVulnerabilityTicks", 200); // 10s
                    } else {
                        living.getPersistentData().putInt("WaterVulnerabilityTicks", 200);
                    }
                } else {
                    int waterTicks = living.getPersistentData().getInt("WaterVulnerabilityTicks");
                    if (waterTicks > 0) {
                        living.getPersistentData().putInt("WaterVulnerabilityTicks", waterTicks - 1);
                    }
                }
            }
            if (living instanceof net.minecraft.world.entity.animal.IronGolem golem) {
                if (!golem.level().isClientSide()) {
                    int cooldown = golem.getPersistentData().getInt("ShockwaveCooldown");
                    if (cooldown > 0) {
                        golem.getPersistentData().putInt("ShockwaveCooldown", cooldown - 1);
                    }

                    var target = golem.getTarget();
                    if (target != null && target.isAlive()) {
                        double dist = golem.distanceTo(target);
                        // БАГФИКС: Ударная волна голема могла срабатывать в воздухе, из-за чего группа големов «летала».
                        // ПРИЧИНА: Отсутствовала проверка golem.onGround() и визуальный эффект удара булавы (частицы земли).
                        if (dist > 3.0 && dist <= 7.0 && cooldown <= 0 && golem.onGround()
                                && !ModEvents.isBonusActionOnCooldown(golem) && !ModEvents.hasJustActedInSameTick(golem)) {
                            golem.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                            ModEvents.triggerBonusAction(golem);
                            golem.getPersistentData().putInt("ShockwaveCooldown", 120); // 6s cooldown
                            if (golem.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                                sl.levelEvent(
                                        net.minecraft.world.level.block.LevelEvent.PARTICLES_SMASH_ATTACK,
                                        golem.blockPosition(),
                                        750
                                );
                                sl.playSound(null, golem.getX(), golem.getY(), golem.getZ(),
                                        net.minecraft.sounds.SoundEvents.MACE_SMASH_GROUND,
                                        net.minecraft.sounds.SoundSource.HOSTILE, 1.2F, 0.85F);
                            }

                            var entities = golem.level().getEntitiesOfClass(
                                    net.minecraft.world.entity.LivingEntity.class,
                                    golem.getBoundingBox().inflate(7.0),
                                    e -> e != golem && e.isAlive());

                            for (net.minecraft.world.entity.LivingEntity victim : entities) {
                                if (victim instanceof ServerPlayer player) {
                                    CharacterData targetData = CharacterCapability.getCharacterData(player);
                                    if (targetData.isCharacterCreated()) {
                                        int dc = 17;
                                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager
                                                .rollSavingThrow(
                                                        player, AbilityType.DEXTERITY, DamageType.BLUDGEONING, false,
                                                        dc);
                                        int saveRoll = saveRollResult.getFinalRoll();
                                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                        boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                                        int saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                                        int saveValue = saveRoll + dexMod + saveProfBonus;
                                        boolean saveSucceeded = saveValue >= dc;
                                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult,
                                                saveValue, saveSucceeded);

                                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                                        if (saveRollResult.isCritSuccess())
                                            saveRollDisplay += " (Критический успех!)";
                                        else if (saveRollResult.isCritFailure())
                                            saveRollDisplay += " (Критический провал!)";

                                        String saveResultStr = saveSucceeded ? "Success (No effect)"
                                                : "Failed (Knocked up and Pulled)";
                                        if (saveRollResult.isCritSuccess())
                                            saveResultStr = "Success (No effect) [Critical Success]";
                                        else if (saveRollResult.isCritFailure())
                                            saveResultStr = "Failed (Knocked up and Pulled) [Critical Failure]";

                                        StringBuilder sbSave = new StringBuilder();
                                        sbSave.append("Iron Golem Shockwave\n");
                                        sbSave.append("Dexterity Saving Throw: ").append(saveRollDisplay).append(" + ")
                                                .append(dexMod).append(" (Dex)");
                                        if (dexProf) {
                                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                                        }
                                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc)
                                                .append("\n");
                                        sbSave.append("Result: ").append(saveResultStr);

                                        if (!saveSucceeded) {
                                            net.minecraft.world.phys.Vec3 pullVec = golem.position()
                                                    .subtract(player.position()).normalize().scale(0.5);
                                            player.setDeltaMovement(
                                                    player.getDeltaMovement().add(pullVec.x, 0.6, pullVec.z));
                                            player.hurtMarked = true;
                                        }

                                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                                        if (!saveSucceeded) {
                                            ModEvents.sendNotification(player, "notification.dndmod.iron_golem_shockwave", "");
                                        }
                                    }
                                } else {
                                    int roll = golem.getRandom().nextInt(20) + 1;
                                    if (roll < 17) {
                                        net.minecraft.world.phys.Vec3 pullVec = golem.position()
                                                .subtract(victim.position()).normalize().scale(0.5);
                                        victim.setDeltaMovement(
                                                victim.getDeltaMovement().add(pullVec.x, 0.6, pullVec.z));
                                        victim.hurtMarked = true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    // Очистка старых фантомных поножей, оставшихся в сохранениях от удалённой системы UnifiedArmorItem.
    public static void cleanupLegacyDummyLegs(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return;
        ItemStack legs = entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS);
        if (legs.isEmpty()) return;
        net.minecraft.world.item.component.CustomData customData = legs
                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null && customData.copyTag().getBoolean("dnd_dummy_legs")) {
            entity.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, ItemStack.EMPTY);
        }
    }


    private static void handleLivingTickPre(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity entity) {
            if (entity.level().isClientSide()) return;

            if (entity instanceof net.minecraft.world.entity.Mob mob) {
                net.minecraft.nbt.CompoundTag tag = mob.getPersistentData();
                int actionCooldown = tag.getInt("DndActionCooldown");
                if (actionCooldown > 0) {
                    tag.putInt("DndActionCooldown", actionCooldown - 1);
                }
                int bonusCooldown = tag.getInt("DndBonusActionCooldown");
                if (bonusCooldown > 0) {
                    tag.putInt("DndBonusActionCooldown", bonusCooldown - 1);
                }

                if (mob instanceof net.minecraft.world.entity.monster.breeze.Breeze breeze) {
                    boolean isJumping = !breeze.onGround() && (breeze.getDeltaMovement().y > 0.1);
                    boolean wasJumping = breeze.getPersistentData().getBoolean("BreezeWasJumping");
                    if (isJumping && !wasJumping) {
                        if (ModEvents.isBonusActionOnCooldown(breeze) || ModEvents.hasJustActedInSameTick(breeze)) {
                            breeze.setDeltaMovement(breeze.getDeltaMovement().x, 0, breeze.getDeltaMovement().z);
                        } else {
                            ModEvents.triggerBonusAction(breeze);
                        }
                    }
                    breeze.getPersistentData().putBoolean("BreezeWasJumping", isJumping);
                }
            }

            // СИСТЕМА СТЕЛСА: Сброс цели моба при получении ею невидимости.
            // ФИКС БАГА: Мобы продолжали преследовать или атаковать игрока после того, как он стал невидимым.
            // ПРИЧИНА СБОЯ: Ванильный ИИ мобов перепроверяет цели только периодически, поэтому мобы не теряли цель мгновенно при наложении невидимости.
            // РЕШЕНИЕ: Принудительно сбрасываем цель в null в каждый тик, если цель имеет эффект невидимости (и это не форсированное знание).
            if (entity instanceof net.minecraft.world.entity.Mob mob
                    && mob.getTarget() != null
                    && mob.getTarget().hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)) {
                if (!(mob.getTarget() instanceof Player player && com.dndmod.dndmod.ai.MobStealthManager.isForceKnowing(mob, player))) {
                    mob.setTarget(null);
                }
            }

            // Warden blindness check
            if (entity instanceof net.minecraft.world.entity.monster.warden.Warden warden) {
                if (!warden.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) {
                    warden.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.BLINDNESS,
                            Integer.MAX_VALUE,
                            0,
                            false,  // ambient
                            false,  // showParticles
                            true    // showIcon
                    ));
                }

                // ФИКС БАГА: Варден слишком долго находился на поверхности, не уходя под землю при отсутствии раздражителей.
                // ПРИЧИНА СБОЯ: Ванильное поведение ожидания (idle) длится целых 60 секунд.
                // РЕШЕНИЕ: Отслеживаем наличие сигналов (цель атаки, цель рева, вибрации или гнев). Если их нет 20 секунд (400 тиков), принудительно заставляем его закопаться.
                if (!warden.level().isClientSide()) {
                    boolean hasSignals = warden.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET)
                            || warden.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.ROAR_TARGET)
                            || warden.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.DISTURBANCE_LOCATION)
                            || warden.getAngerLevel() != net.minecraft.world.entity.monster.warden.AngerLevel.CALM;

                    int noSignalTicks = warden.getPersistentData().getInt("NoSignalTicks");
                    if (hasSignals) {
                        warden.getPersistentData().putInt("NoSignalTicks", 0);
                    } else {
                        noSignalTicks++;
                        warden.getPersistentData().putInt("NoSignalTicks", noSignalTicks);
                    }

                    if (noSignalTicks >= 400) { // 20 seconds = 400 ticks
                        warden.getPersistentData().putInt("NoSignalTicks", 0);
                        warden.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.DIG_COOLDOWN);
                        warden.getBrain().setActiveActivityIfPossible(net.minecraft.world.entity.schedule.Activity.DIG);
                    }
                }
            }

            // СИСТЕМА СТЕЛСА: Обновление LKP пока моб видит игрока-цель
            // ФИКС БАГА: При потере игрока мобы не знали куда идти, стояли на месте.
            // ПРИЧИНА СБОЯ: LKP не записывался во время активного преследования.
            // РЕШЕНИЕ: Каждые 10 тиков обновляем LKP если у моба есть цель-игрок.
            //   Когда моб потеряет цель, LKP будет свежим для активации MobGoToLKPGoal.
            if (entity instanceof net.minecraft.world.entity.Mob mob
                    && mob.getTarget() instanceof ServerPlayer sp3
                    && mob.level().getGameTime() % 10 == 0) {
                if (com.dndmod.dndmod.ai.MobCategoryHelper.isHostileOrNeutral(mob)) {
                    com.dndmod.dndmod.ai.MobStealthManager.updateLastKnownPosition(mob, sp3);
                    // Если была LKP-погоня — моб снова нашёл цель, сбрасываем
                    if (com.dndmod.dndmod.ai.MobStealthManager.getLKPActive(mob)) {
                        com.dndmod.dndmod.ai.MobStealthManager.clearLKP(mob);
                    }
                }
            }

            net.minecraft.nbt.CompoundTag nbt = entity.getPersistentData();


            // Очистка истекших заклинаний Огненный щит и Ледяной щит
            if (nbt.contains("FireShieldExpiry")) {
                long expiry = nbt.getLong("FireShieldExpiry");
                if (entity.level().getGameTime() >= expiry) {
                    nbt.remove("FireShieldExpiry");
                    nbt.remove("dndmod_emits_light");
                    nbt.remove("dndmod_light_level");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                            entity, new com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket(entity.getId(), false, nbt.contains("IceShieldExpiry"))
                    );
                }
            }
            if (nbt.contains("IceShieldExpiry")) {
                long expiry = nbt.getLong("IceShieldExpiry");
                if (entity.level().getGameTime() >= expiry) {
                    nbt.remove("IceShieldExpiry");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                            entity, new com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket(entity.getId(), nbt.contains("FireShieldExpiry"), false)
                    );
                }
            }

            if (nbt.contains("FreedomOfMovementExpiry")) {
                long expiry = nbt.getLong("FreedomOfMovementExpiry");
                if (entity.level().getGameTime() >= expiry) {
                    nbt.remove("FreedomOfMovementExpiry");
                    if (entity instanceof ServerPlayer player) {
                        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.freedom_of_movement_ended"), true);
                    }
                }
            }

            // Ticks for vulnerability and touch cooldowns on mobs/players
            if (nbt.contains("BreezeVulnerabilityTicks")) {
                int ticks = nbt.getInt("BreezeVulnerabilityTicks");
                if (ticks > 0) {
                    nbt.putInt("BreezeVulnerabilityTicks", ticks - 1);
                }
            }
            if (nbt.contains("SlimeTouchCooldown")) {
                int ticks = nbt.getInt("SlimeTouchCooldown");
                if (ticks > 0) {
                    nbt.putInt("SlimeTouchCooldown", ticks - 1);
                }
            }

            // Уменьшение времени действия эффектов Леденящего прикосновения (блокировка лечения и помеха)
            if (nbt.contains("ChillTouchNoHealTicks")) {
                int ticks = nbt.getInt("ChillTouchNoHealTicks");
                if (ticks > 0) {
                    nbt.putInt("ChillTouchNoHealTicks", ticks - 1);
                } else {
                    nbt.remove("ChillTouchNoHealTicks");
                }
            }

            // Уменьшение времени действия заклинания Скороход (Longstrider) и управление модификатором скорости
            if (nbt.contains("LongstriderTicks")) {
                int ticks = nbt.getInt("LongstriderTicks");
                var speedAttr = entity.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (ticks > 0 && entity.isAlive()) {
                    nbt.putInt("LongstriderTicks", ticks - 1);
                    if (speedAttr != null && speedAttr.getModifier(ModEvents.LONGSTRIDER_SPEED_MOD_ID) == null) {
                        speedAttr.addOrUpdateTransientModifier(
                                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                        ModEvents.LONGSTRIDER_SPEED_MOD_ID, 0.33,
                                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                                )
                        );
                    }
                } else {
                    nbt.remove("LongstriderTicks");
                    if (speedAttr != null) {
                        speedAttr.removeModifier(ModEvents.LONGSTRIDER_SPEED_MOD_ID);
                    }
                }
            }

            // Уменьшение времени действия Паука (Spider climb)
            if (nbt.contains("SpiderClimbTicks")) {
                int ticks = nbt.getInt("SpiderClimbTicks");
                if (ticks > 0 && entity.isAlive()) {
                    nbt.putInt("SpiderClimbTicks", ticks - 1);
                } else {
                    nbt.remove("SpiderClimbTicks");
                    nbt.remove("SpiderClimbCaster");
                }
            }

            // Уменьшение времени действия Благословения (Bless)
            if (nbt.contains("BlessSpellTicks")) {
                int ticks = nbt.getInt("BlessSpellTicks");
                if (ticks > 0 && entity.isAlive()) {
                    nbt.putInt("BlessSpellTicks", ticks - 1);
                } else {
                    nbt.remove("BlessSpellTicks");
                    nbt.remove("BlessCaster");
                }
            }

            // Уменьшение времени действия Прыжка (Jump)
            if (nbt.contains("JumpSpellTicks")) {
                int ticks = nbt.getInt("JumpSpellTicks");
                if (ticks > 0 && entity.isAlive()) {
                    nbt.putInt("JumpSpellTicks", ticks - 1);
                } else {
                    nbt.remove("JumpSpellTicks");
                }
            }

            // Уменьшение времени действия замедления от Громовой кары (Thunderous Smite)
            if (nbt.contains("ThunderousSmiteSlowTicks")) {
                int ticks = nbt.getInt("ThunderousSmiteSlowTicks");
                var speedAttr = entity.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (ticks > 0 && entity.isAlive()) {
                    nbt.putInt("ThunderousSmiteSlowTicks", ticks - 1);
                    if (speedAttr != null && speedAttr.getModifier(ModEvents.THUNDEROUS_SMITE_SLOW_MOD_ID) == null) {
                        speedAttr.addOrUpdateTransientModifier(
                                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                        ModEvents.THUNDEROUS_SMITE_SLOW_MOD_ID, -0.5,
                                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                                )
                        );
                    }
                } else {
                    nbt.remove("ThunderousSmiteSlowTicks");
                    if (speedAttr != null) {
                        speedAttr.removeModifier(ModEvents.THUNDEROUS_SMITE_SLOW_MOD_ID);
                    }
                }
            }

            // Ticks для Короны безумия (Crown of Madness)
            if (nbt.contains("CrownOfMadnessTicks")) {
                int ticks = nbt.getInt("CrownOfMadnessTicks");
                int saveTimer = nbt.getInt("CrownOfMadnessSaveTimer");
                java.util.UUID casterUuid = nbt.hasUUID("CrownOfMadnessCaster") ? nbt.getUUID("CrownOfMadnessCaster") : null;
                
                if (ticks > 0 && entity.isAlive()) {
                    nbt.putInt("CrownOfMadnessTicks", ticks - 1);
                    
                    // Spawn particles around the head
                    if (entity.level().getGameTime() % 8 == 0) {
                        if (entity.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER,
                                    entity.getX(), entity.getY() + entity.getEyeHeight() + 0.1, entity.getZ(),
                                    2, 0.2, 0.2, 0.2, 0.0);
                        }
                    }
                    
                    // AI targeting rewrite for Mob entities
                    if (entity instanceof net.minecraft.world.entity.Mob mob) {
                        if (casterUuid != null) {
                            if (mob.getTarget() == null || mob.getTarget().getUUID().equals(casterUuid) || !mob.getTarget().isAlive() || mob.tickCount % 20 == 0) {
                                double range = 16.0;
                                java.util.List<net.minecraft.world.entity.LivingEntity> list = mob.level().getEntitiesOfClass(
                                        net.minecraft.world.entity.LivingEntity.class,
                                        mob.getBoundingBox().inflate(range),
                                        e -> e != mob && e.isAlive() && !e.getUUID().equals(casterUuid)
                                );
                                net.minecraft.world.entity.LivingEntity nearest = null;
                                double nearestDist = Double.MAX_VALUE;
                                for (net.minecraft.world.entity.LivingEntity le : list) {
                                    double d = mob.distanceTo(le);
                                    if (d < nearestDist) {
                                        nearestDist = d;
                                        nearest = le;
                                    }
                                }
                                if (nearest != null) {
                                    mob.setTarget(nearest);
                                }
                            }
                        }
                    }
                    
                    // Decrement saving throw timer
                    if (saveTimer > 0) {
                        nbt.putInt("CrownOfMadnessSaveTimer", saveTimer - 1);
                    } else {
                        // Reset timer to 6 seconds (120 ticks)
                        nbt.putInt("CrownOfMadnessSaveTimer", 120);
                        
                        // Wisdom saving throw vs DC
                        int dc = nbt.getInt("CrownOfMadnessDC");
                        boolean saveSucceeded;
                        int saveRoll;
                        int saveValue;
                        int targetWisMod = 0;
                        int targetProfBonus = 0;
                        String rollFormatted;

                        if (entity instanceof Player targetPlayer) {
                            com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager.rollSavingThrow(targetPlayer, com.dndmod.dndmod.character.AbilityType.WISDOM, null, true, dc);
                            saveRoll = saveRollResult.getFinalRoll();
                            rollFormatted = saveRollResult.getFormattedRolls();
                            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                            if (targetData != null) {
                                targetWisMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                                if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE)) {
                                    targetProfBonus = targetData.getProficiencyBonus();
                                }
                            }
                            saveValue = saveRoll + targetWisMod + targetProfBonus;
                            saveSucceeded = saveValue >= dc;
                        } else {
                            int r1 = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                            saveRoll = r1;
                            rollFormatted = String.valueOf(r1);
                            if (entity.getPersistentData().getBoolean("BeaconOfHopeActive")) {
                                int r2 = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                                saveRoll = Math.max(r1, r2);
                                rollFormatted = saveRoll + " (Преимущество: [" + r1 + ", " + r2 + "])";
                            }
                            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
                            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

                            com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(entity);
                            if (mobScores != null) {
                                targetWisMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                            }
                            saveValue = saveRoll + targetWisMod;
                            saveSucceeded = saveValue >= dc;
                        }
                        
                        String logMsg;
                        if (saveSucceeded) {
                            logMsg = String.format("Корона безумия: %s преуспел в спасброске Мудрости (Мудрость: %s + %d + %d = %d vs СЛ %d). Эффект заклинания спал.",
                                    entity.getName().getString(), rollFormatted, targetWisMod, targetProfBonus, saveValue, dc);
                            
                            // Remove tags and sync removal to clients
                            com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.clearCrownOfMadness(entity);
                            
                            // Break concentration
                            if (casterUuid != null && entity.level().getServer() != null) {
                                net.minecraft.server.level.ServerPlayer caster = (ServerPlayer) entity.level().getServer().getPlayerList().getPlayer(casterUuid);
                                if (caster != null) {
                                    if ("crown_of_madness".equals(caster.getPersistentData().getString("ActiveConcentrationSpell"))) {
                                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(caster);
                                    }
                                }
                            }
                        } else {
                            logMsg = String.format("Корона безумия: %s провалил спасбросок Мудрости (Мудрость: %s + %d + %d = %d vs СЛ %d). Эффект продолжается.",
                                    entity.getName().getString(), rollFormatted, targetWisMod, targetProfBonus, saveValue, dc);
                        }
                        
                        // Send log
                        if (casterUuid != null && entity.level().getServer() != null) {
                            net.minecraft.server.level.ServerPlayer caster = (ServerPlayer) entity.level().getServer().getPlayerList().getPlayer(casterUuid);
                            if (caster != null) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, caster);
                            }
                            if (entity instanceof ServerPlayer targetSp) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetSp);
                            }
                        }
                    }
                } else {
                    com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.clearCrownOfMadness(entity);
                }
            }

            java.util.Set<String> keys = new java.util.HashSet<>(nbt.getAllKeys());
            for (String key : keys) {
                if (key.startsWith("ChillTouchDisadv_")) {
                    int t = nbt.getInt(key);
                    if (t > 0) {
                        nbt.putInt(key, t - 1);
                    } else {
                        nbt.remove(key);
                    }
                }
            }

        }
    }


    private static void handlePlayerLoggedInEffects(
            net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            if (sp.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)) {
                String type = sp.getPersistentData().getString("ResistanceEffectType");
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket(type));
            }
            String activeWildShape = sp.getPersistentData().getString("ActiveWildShape");
            int wildShapeHp = sp.getPersistentData().getInt("WildShapeHp");
            int wildShapeMaxHp = sp.getPersistentData().getInt("WildShapeMaxHp");
            int slimeStage = sp.getPersistentData().getInt("SlimeStage");
            int breezeJumpStatus = sp.getPersistentData().getInt("BreezeJumpStatus");
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                    new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                            sp.getId(), activeWildShape, wildShapeHp, wildShapeMaxHp, slimeStage, breezeJumpStatus));
        }
    }


    @SubscribeEvent
    public static void onStartTracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer targetPlayer) {
            if (targetPlayer.getPersistentData().contains("GaseousFormExpiry")) {
                if (event.getEntity() instanceof ServerPlayer tracker) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(tracker, new com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket(
                            targetPlayer.getId(),
                            true
                    ));
                }
            }

            String activeWildShape = targetPlayer.getPersistentData().getString("ActiveWildShape");
            if (!activeWildShape.isEmpty()) {
                int wildShapeHp = targetPlayer.getPersistentData().getInt("WildShapeHp");
                int wildShapeMaxHp = targetPlayer.getPersistentData().getInt("WildShapeMaxHp");
                int slimeStage = targetPlayer.getPersistentData().getInt("SlimeStage");
                // ФИКС БАГА: Новые подключающиеся/подходящие игроки видели овцу белой вместо ее реального цвета.
                // ПРИЧИНА СБОЯ: В пакете отслеживания на трекинг-клиенты отправлялся SlimeStage по умолчанию (0) вместо PolymorphColor.
                // РЕШЕНИЕ: Если активная форма — овца ("sheep"), пересылаем сохраненный PolymorphColor в поле slimeStage.
                if ("sheep".equals(activeWildShape)) {
                    slimeStage = targetPlayer.getPersistentData().getInt("PolymorphColor");
                }
                int breezeJumpStatus = targetPlayer.getPersistentData().getInt("BreezeJumpStatus");
                if (event.getEntity() instanceof ServerPlayer tracker) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(tracker, new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                            targetPlayer.getId(),
                            activeWildShape,
                            wildShapeHp,
                            wildShapeMaxHp,
                            slimeStage,
                            breezeJumpStatus
                    ));
                }
            }

            // Синхронизация состояния Огненного и Ледяного щита
            boolean hasFire = targetPlayer.getPersistentData().contains("FireShieldExpiry");
            boolean hasIce = targetPlayer.getPersistentData().contains("IceShieldExpiry");
            if ((hasFire || hasIce) && event.getEntity() instanceof ServerPlayer tracker) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(tracker, new com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket(
                        targetPlayer.getId(),
                        hasFire,
                        hasIce
                ));
            }
        }
    }


    private static void handleEntityTickPre(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        net.minecraft.world.entity.Entity entity = event.getEntity();
        if (entity.isRemoved())
            return;

        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            // БАГФИКС: Эффект Опутан (RESTRAINED) не останавливал горизонтальную инерцию/движение мобов и игроков,
            // а сброс цели (setTarget(null)) должен срабатывать только при недееспособности (Incapacitated), чтобы опутанный моб мог атаковать с помехой.
            // ПРИЧИНА: Проверялись только RestrainedVinesTicks, PARALYZED и PETRIFIED без ModEffects.isImmobilized(living).
            if (living.getPersistentData().contains("RestrainedVinesTicks")
                    || com.dndmod.dndmod.effect.ModEffects.isImmobilized(living)) {
                living.setDeltaMovement(0, living.getDeltaMovement().y, 0);
                if (living instanceof net.minecraft.world.entity.Mob mob) {
                    mob.getNavigation().stop();
                    if (com.dndmod.dndmod.effect.ModEffects.isIncapacitated(living)) {
                        mob.setTarget(null);
                    }
                }
            }

            // Petrified ticks tracking (client & server)
            if (living.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED)) {
                int pt = living.getPersistentData().getInt("PetrifiedTicks");
                if (pt < 60) {
                    living.getPersistentData().putInt("PetrifiedTicks", pt + 1);
                }
            } else {
                // Анимация спадания окаменения: когда эффект закончился, ticks постепенно уменьшается до 0.
                // Сущность остается заблокированной, пока ticks > 0, предотвращая движение и действия во время спадания.
                if (living.getPersistentData().contains("PetrifiedTicks")) {
                    int pt = living.getPersistentData().getInt("PetrifiedTicks");
                    if (pt > 0) {
                        living.getPersistentData().putInt("PetrifiedTicks", pt - 1);
                    } else {
                        living.getPersistentData().remove("PetrifiedTicks");
                    }
                }
            }
        }

        if (!entity.level().isClientSide() && entity instanceof net.minecraft.world.entity.LivingEntity living) {
            // Dampen Elements Tick Handling
            for (com.dndmod.dndmod.weapon.DamageType dt : new com.dndmod.dndmod.weapon.DamageType[]{
                com.dndmod.dndmod.weapon.DamageType.ACID,
                com.dndmod.dndmod.weapon.DamageType.COLD,
                com.dndmod.dndmod.weapon.DamageType.FIRE,
                com.dndmod.dndmod.weapon.DamageType.LIGHTNING,
                com.dndmod.dndmod.weapon.DamageType.THUNDER
            }) {
                String key = "DampenElements_" + dt.name() + "_Ticks";
                if (living.getPersistentData().contains(key)) {
                    int ticks = living.getPersistentData().getInt(key);
                    if (ticks > 0) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(living, key, ticks - 1);
                    } else {
                        living.getPersistentData().remove(key);
                    }
                }
            }

            if (living instanceof Player player) {
                if (player.getPersistentData().contains("DampenElementsCooldownTicks")) {
                    int cooldown = player.getPersistentData().getInt("DampenElementsCooldownTicks");
                    if (cooldown > 0) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "DampenElementsCooldownTicks", cooldown - 1);
                    } else {
                        player.getPersistentData().remove("DampenElementsCooldownTicks");
                    }
                }

                // СИСТЕМА ШУМА: ходьба/бег раскрывают позицию игрока мобам вне FOV в радиусе слышимости.
                if (player instanceof ServerPlayer noisePlayer) {
                    NoiseManager.tickMovementNoise(noisePlayer);
                }
            }

            // СИСТЕМА ШУМА: касание хитбоксом игрока мгновенно раскрывает его позицию мобу.
            if (living instanceof Mob touchMob) {
                if (touchMob.getTarget() instanceof ServerPlayer player) {
                    if (com.dndmod.dndmod.ai.MobStealthManager.isPlayerHiddenFromMob(player, touchMob)) {
                        touchMob.setTarget(null);
                    }
                }
                NoiseManager.checkTouchDetection(touchMob);
                // ГРУППОВОЕ ОПОВЕЩЕНИЕ: спустя 6с осведомлённости моб созывает сородичей своей группы.
                MobGroupAlertManager.tick(touchMob);
            }

            // Restrained Vines tick & repeat saves (server only)
            if (living.getPersistentData().contains("RestrainedVinesTicks")) {
                int vinesTicks = living.getPersistentData().getInt("RestrainedVinesTicks");
                if (vinesTicks > 0) {
                    living.getPersistentData().putInt("RestrainedVinesTicks", vinesTicks - 1);
                    int elapsed = 1200 - vinesTicks;
                    if (elapsed > 0 && elapsed % 120 == 0) {
                        // Struggle attempt particles
                        if (living.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                                    living.getX(), living.getY() + 0.5, living.getZ(),
                                    10, 0.3, 0.3, 0.3, 0.05);
                        }
                        living.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                                net.minecraft.sounds.SoundEvents.AZALEA_LEAVES_BREAK,
                                net.minecraft.sounds.SoundSource.PLAYERS,
                                1.0f, 1.2f);

                        // Repeat save!
                        java.util.UUID casterUuid = living.getPersistentData().getUUID("RestrainedCasterUuid");
                        ServerPlayer caster = living.level().getServer().getPlayerList().getPlayer(casterUuid);
                        if (caster != null) {
                            int dc = living.getPersistentData().getInt("RestrainedVinesDC");
                            AbilityType rollStat = AbilityType.STRENGTH;
                            int strVal = 10;
                            int dexVal = 10;
                            if (living instanceof ServerPlayer targetPlayer) {
                                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                if (targetData != null) {
                                    strVal = targetData.getAbilityScore(AbilityType.STRENGTH);
                                    dexVal = targetData.getAbilityScore(AbilityType.DEXTERITY);
                                }
                            } else {
                                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(living);
                                if (mobScores != null) {
                                    strVal = mobScores.getFinalScore(AbilityType.STRENGTH);
                                    dexVal = mobScores.getFinalScore(AbilityType.DEXTERITY);
                                }
                            }
                            // БАГФИКС: Повторный спасбросок от лоз выбирал МЕНЬШУЮ характеристику (dexVal < strVal) вместо БОЛЬШЕЙ и не снимал эффект ModEffects.RESTRAINED.
                            // ПРИЧИНА: Перепутанный знак сравнения и отсутствие синхронизации с эффектом RESTRAINED.
                            if (dexVal > strVal) {
                                rollStat = AbilityType.DEXTERITY;
                            }

                            boolean repeatSaveSucceeded = com.dndmod.dndmod.spell.NaturesWrathSpell
                                    .performSavingThrow(living, caster, rollStat, dc);
                            if (repeatSaveSucceeded) {
                                living.getPersistentData().remove("RestrainedVinesTicks");
                                living.getPersistentData().remove("RestrainedCasterUuid");
                                living.getPersistentData().remove("RestrainedVinesDC");
                                living.removeEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED);

                                living.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                                        net.minecraft.sounds.SoundEvents.ITEM_BREAK,
                                        net.minecraft.sounds.SoundSource.PLAYERS,
                                        1.2f, 1.5f);
                                if (living.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                            living.getX(), living.getY() + 1.0, living.getZ(),
                                            15, 0.4, 0.4, 0.4, 0.15);
                                }
                                String escapeMsg = living.getName().getString()
                                        + " успешно спасся и вырвался из призрачных лоз.";
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(escapeMsg, caster);
                                if (living instanceof ServerPlayer targetPlayer) {
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(escapeMsg, targetPlayer);
                                }
                            } else {
                                String failMsg = living.getName().getString()
                                        + " провалил спасбросок и остается опутанным лозами.";
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(failMsg, caster);
                                if (living instanceof ServerPlayer targetPlayer) {
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(failMsg, targetPlayer);
                                }
                            }
                        }
                    }
                } else {
                    living.getPersistentData().remove("RestrainedVinesTicks");
                    living.getPersistentData().remove("RestrainedCasterUuid");
                    living.getPersistentData().remove("RestrainedVinesDC");
                    living.removeEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED);
                }
            }

            // Turned effect handling
            if (living.getPersistentData().contains("TurnedTicks")) {
                int ticks = living.getPersistentData().getInt("TurnedTicks");
                if (ticks > 0) {
                    living.getPersistentData().putInt("TurnedTicks", ticks - 1);
                    if (living.getPersistentData().hasUUID("TurnedCasterUuid")) {
                        java.util.UUID casterUuid = living.getPersistentData().getUUID("TurnedCasterUuid");
                        ServerPlayer caster = living.level().getServer().getPlayerList().getPlayer(casterUuid);
                        if (caster != null && caster.level() == living.level()
                                && living.distanceToSqr(caster) < 256.0) {
                            if (living instanceof net.minecraft.world.entity.Mob mob) {
                                mob.setTarget(null);
                                net.minecraft.world.phys.Vec3 casterPos = caster.position();
                                net.minecraft.world.phys.Vec3 mobPos = mob.position();
                                net.minecraft.world.phys.Vec3 dir = mobPos.subtract(casterPos);
                                if (dir.horizontalDistanceSqr() > 0.0) {
                                    dir = dir.normalize();
                                    net.minecraft.world.phys.Vec3 targetPos = mobPos.add(dir.scale(16.0));
                                    mob.getNavigation().moveTo(targetPos.x, targetPos.y, targetPos.z, 1.25);
                                }
                            }
                        }
                    }
                } else {
                    living.getPersistentData().remove("TurnedTicks");
                    living.getPersistentData().remove("TurnedCasterUuid");
                }
            }

            // Frightened effect tags cleanup when expired
            if (!living.hasEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED)) {
                if (living.getPersistentData().contains("FrightenedSource")) {
                    living.getPersistentData().remove("FrightenedSource");
                    living.getPersistentData().remove("FrightenedRandomX");
                    living.getPersistentData().remove("FrightenedRandomY");
                    living.getPersistentData().remove("FrightenedRandomZ");
                }
            }

            // Charmed effect tags cleanup, villager penalty, and aggression restoration when expired
            if (!living.hasEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED)) {
                if (living.getPersistentData().contains("CharmedSource")) {
                    java.util.UUID sourceUuid = living.getPersistentData().getUUID("CharmedSource");
                    
                    // 1. Villager reputation penalty: remove bonus and add major negative penalty (bonus + 20% of maximum)
                    if (living instanceof net.minecraft.world.entity.npc.Villager villager) {
                        int bonus = living.getPersistentData().getInt("CharmedGossipBonus");
                        if (bonus > 0) {
                            villager.getGossips().remove(sourceUuid, net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE, bonus);
                            int penalty = bonus + net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_NEGATIVE.max / 5;
                            villager.getGossips().add(sourceUuid, net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_NEGATIVE, penalty);
                        }
                    }
                    
                    // 2. Restoring aggression: hostile and neutral mobs resume anger
                    if (living instanceof net.minecraft.world.entity.Mob mob) {
                        if (mob instanceof net.minecraft.world.entity.monster.Enemy || mob instanceof net.minecraft.world.entity.NeutralMob) {
                            if (living.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                                net.minecraft.world.entity.Entity source = sl.getEntity(sourceUuid);
                                if (source instanceof net.minecraft.world.entity.LivingEntity le) {
                                    mob.setTarget(le);
                                }
                            }
                        }
                    }
                    
                    // 3. Сброс временного приручения AbstractHorse
                    if (living instanceof net.minecraft.world.entity.animal.horse.AbstractHorse horse) {
                        if (living.getPersistentData().getBoolean("WasNotTamedBeforeCharm")) {
                            living.getPersistentData().remove("WasNotTamedBeforeCharm");
                            horse.setTamed(false);
                        }
                    }

                    // 4. Сброс временного приручения TamableAnimal
                    if (living instanceof net.minecraft.world.entity.TamableAnimal tamable) {
                        if (living.getPersistentData().getBoolean("WasNotTamedBeforeCharm")) {
                            living.getPersistentData().remove("WasNotTamedBeforeCharm");
                            tamable.setTame(false, false);
                            tamable.setOwnerUUID(null);
                        }
                    }

                    // 5. Сброс временной доверчивости оцелота
                    if (living instanceof net.minecraft.world.entity.animal.Ocelot ocelot) {
                        if (living.getPersistentData().getBoolean("WasNotTrustingBeforeCharm")) {
                            living.getPersistentData().remove("WasNotTrustingBeforeCharm");
                            com.dndmod.dndmod.effect.CharmedEffect.setOcelotTrusting(ocelot, false);
                        }
                    }

                    // 6. Сброс временного доверия лисы
                    if (living instanceof net.minecraft.world.entity.animal.Fox fox) {
                        if (living.getPersistentData().getBoolean("WasNotFoxTrustedBeforeCharm")) {
                            living.getPersistentData().remove("WasNotFoxTrustedBeforeCharm");
                            com.dndmod.dndmod.effect.CharmedEffect.clearFoxTrusted(fox, sourceUuid);
                        }
                    }

                    // Cleanup tags
                    living.getPersistentData().remove("CharmedSource");
                    living.getPersistentData().remove("CharmedGossipBonus");
                }
            }
        }

        if (entity instanceof net.minecraft.world.entity.monster.Phantom phantom) {
            if (phantom.getPersistentData().getBoolean("IsRangerCompanion")) {
                if (phantom.getRemainingFireTicks() > 0) {
                    phantom.setRemainingFireTicks(0);
                }
            }
        }

        if (entity instanceof Player player) {
            boolean shouldHave;
            if (entity.level().isClientSide()) {
                shouldHave = com.dndmod.dndmod.util.ClientBridge
                        .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
            } else {
                shouldHave = CharacterCapability.getCharacterData(player)
                        .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
            }
            var attackSpeed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            if (attackSpeed != null) {
                net.minecraft.resources.ResourceLocation modifierId = net.minecraft.resources.ResourceLocation
                        .fromNamespaceAndPath("dndmod", "extra_attack_speed");
                boolean hasModifier = attackSpeed.getModifier(modifierId) != null;
                if (shouldHave && !hasModifier) {
                    net.minecraft.world.entity.ai.attributes.AttributeModifier mod = new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            modifierId,
                            1.0,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                    attackSpeed.addOrUpdateTransientModifier(mod);
                } else if (!shouldHave && hasModifier) {
                    attackSpeed.removeModifier(modifierId);
                }
            }
        }
    }


    public static boolean isWearingHeavyArmor(Player player) {
        return isWearingDndHeavyArmor(player);
    }

    public static boolean isWearingDndHeavyArmor(Player player) {
        for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
                net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
            net.minecraft.world.item.Item item = player.getItemBySlot(slot).getItem();
            if (com.dndmod.dndmod.item.ArmorRegistry.getArmorType(item) == com.dndmod.dndmod.item.ArmorType.HEAVY) {
                return true;
            }
        }
        return false;
    }


    public static boolean isOnCryingObsidian(net.minecraft.world.entity.LivingEntity entity) {
        net.minecraft.core.BlockPos pos = entity.blockPosition();
        if (entity.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN)) {
            return true;
        }
        if (entity.level().getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN)) {
            return true;
        }
        return false;
    }


    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        com.dndmod.dndmod.world.EndTowerDestructionManager.tick();

        net.minecraft.server.MinecraftServer server = event.getServer();
        if (server == null) return;

        RestSystemHandler.tickGroupRest(server);
        com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.tickServer(server);

        net.minecraft.server.level.ServerLevel endLevel = server.getLevel(net.minecraft.world.level.Level.END);
        if (endLevel != null && !endLevel.players().isEmpty() && endLevel.getGameTime() % 5 == 0) {
            for (net.minecraft.world.entity.Entity entity : endLevel.getAllEntities()) {
                if (entity instanceof net.minecraft.world.entity.AreaEffectCloud cloud
                        && cloud.getParticle().getType() == net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH) {
                    float radius = cloud.getRadius();
                    net.minecraft.core.BlockPos pos = cloud.blockPosition();
                    int r = (int) Math.ceil(radius);
                    for (int x = -r; x <= r; x++) {
                        for (int y = -2; y <= 1; y++) {
                            for (int z = -r; z <= r; z++) {
                                if (x * x + z * z <= radius * radius) {
                                    net.minecraft.core.BlockPos targetPos = pos.offset(x, y, z);
                                    if (endLevel.getBlockState(targetPos).is(net.minecraft.world.level.block.Blocks.END_STONE)) {
                                        endLevel.setBlockAndUpdate(targetPos, net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN.defaultBlockState());
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPre(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        if (player != null) {
            String activeForm = player.getPersistentData().getString("ActiveWildShape");
            if ("breeze".equals(activeForm)) {
                // Фикс неработающего прыжка Бриза.
                // Причина бага: вся логика зарядки тиков и полета выполнялась только на сервере в onLivingTick.
                // Переместив логику сюда (в onPlayerTickPre, выполняемый на клиенте и сервере),
                // мы обеспечиваем локальный расчет физики на клиенте с мгновенной блокировкой ввода через рефлексию.
                int status = player.getPersistentData().getInt("BreezeJumpStatus");
                if (status == 1) { // Charging
                    int charge = player.getPersistentData().getInt("BreezeJumpCharge");
                    if (charge > 0) {
                        player.getPersistentData().putInt("BreezeJumpCharge", charge - 1);
                        // Фикс зависания в воздухе во время зарядки: разрешаем гравитацию (y < 0), чтобы игрок прижимался к земле, а не висел в воздухе.
                        player.setDeltaMovement(0.0, Math.min(0.0, player.getDeltaMovement().y), 0.0);
                        if (player.level().isClientSide()) {
                            com.dndmod.dndmod.util.ClientBridge.clearLocalPlayerInput();
                        }
                        if (player instanceof ServerPlayer sp) {
                            sp.hurtMarked = true;
                        }
                    } else {
                        // Launch!
                        player.getPersistentData().putInt("BreezeJumpStatus", 2);
                        player.getPersistentData().putInt("BreezeJumpCharge", 5); // 5 тиков грейс-периода в воздухе
                        
                        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
                        // Фикс: увеличиваем силу прыжка ( speed с 1.35 до 1.8, vy с 0.85 до 1.4) для ощущения полноценного прыжка стихийного Бриза
                        double speed = 1.8;
                        double vx = look.x * speed;
                        double vy = 1.4;
                        double vz = look.z * speed;
                        player.setDeltaMovement(vx, vy, vz);
                        
                        if (player instanceof ServerPlayer sp) {
                            sp.hurtMarked = true;
                            // Sync status 2
                            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                                    new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                                            sp.getId(),
                                            "breeze",
                                            sp.getPersistentData().getInt("WildShapeHp"),
                                            sp.getPersistentData().getInt("WildShapeMaxHp"),
                                            0,
                                            2
                                    )
                            );
                            // Play jump sound
                            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                                    net.minecraft.sounds.SoundEvents.BREEZE_JUMP, net.minecraft.sounds.SoundSource.PLAYERS, 1.5f, 1.0f);
                        }
                    }
                } else if (status == 2) { // Airborne
                    int charge = player.getPersistentData().getInt("BreezeJumpCharge");
                    if (charge > 0) {
                        player.getPersistentData().putInt("BreezeJumpCharge", charge - 1);
                    } else if (player.onGround()) {
                        // Landing
                        player.getPersistentData().putInt("BreezeJumpStatus", 0);
                        
                        if (player instanceof ServerPlayer sp) {
                            sp.hurtMarked = true;
                            // Sync status 0
                            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                                    new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                                            sp.getId(),
                                            "breeze",
                                            sp.getPersistentData().getInt("WildShapeHp"),
                                            sp.getPersistentData().getInt("WildShapeMaxHp"),
                                            0,
                                            0
                                    )
                            );
                            // Play land sound
                            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                                    net.minecraft.sounds.SoundEvents.BREEZE_LAND, net.minecraft.sounds.SoundSource.PLAYERS, 1.5f, 1.0f);
                        }
                    }
                }
            }
        }
        if (player != null) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURES_WARD)) {
                if (player.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
                    player.removeEffect(net.minecraft.world.effect.MobEffects.POISON);
                }
                if (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED)) {
                    player.removeEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED);
                }
                if (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED)) {
                    player.removeEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED);
                }
            }
        }
        if (player instanceof ServerPlayer serverPlayer && (serverPlayer.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED) || serverPlayer.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED))) {
            if (!serverPlayer.getPersistentData().contains("ParalyzedYaw")) {
                serverPlayer.getPersistentData().putFloat("ParalyzedYaw", serverPlayer.getYRot());
                serverPlayer.getPersistentData().putFloat("ParalyzedPitch", serverPlayer.getXRot());
            }
            float yaw = serverPlayer.getPersistentData().getFloat("ParalyzedYaw");
            float pitch = serverPlayer.getPersistentData().getFloat("ParalyzedPitch");
            serverPlayer.setYRot(yaw);
            serverPlayer.setXRot(pitch);
            serverPlayer.yRotO = yaw;
            serverPlayer.xRotO = pitch;
            serverPlayer.yHeadRot = yaw;
            serverPlayer.yHeadRotO = yaw;
        } else if (player != null && !player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED) && !player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED)) {
            player.getPersistentData().remove("ParalyzedYaw");
            player.getPersistentData().remove("ParalyzedPitch");
        }
    }


    private static void handlePlayerTickPost(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        if (player instanceof ServerPlayer serverPlayer) {
            // СИСТЕМА СКРЫТНОСТИ И УКРЫТИЙ
            com.dndmod.dndmod.character.CharacterData casterData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(serverPlayer);
            if (casterData != null && casterData.isCharacterCreated()) {
                net.minecraft.nbt.CompoundTag tag = serverPlayer.getPersistentData();
                if (serverPlayer.isShiftKeyDown()) {
                    boolean inCover = serverPlayer.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
                            || com.dndmod.dndmod.ai.MobStealthManager.isVegetationCover(serverPlayer.level().getBlockState(serverPlayer.blockPosition()))
                            || com.dndmod.dndmod.ai.MobStealthManager.isVegetationCover(serverPlayer.level().getBlockState(serverPlayer.blockPosition().above()));
                    
                    if (inCover) {
                        if (!tag.contains("DndStealthActiveRoll")) {
                            int roll = com.dndmod.dndmod.ai.MobStealthManager.getStealthRollValue(serverPlayer, casterData);
                            tag.putInt("DndStealthActiveRoll", roll);
                        }
                        
                        int activeRoll = tag.getInt("DndStealthActiveRoll");
                        
                        // Проверяем всех агрессивных мобов в радиусе 64 блоков (раз в 5 тиков для экономии CPU)
                        double searchRadius = 64.0;
                        double searchRadiusSq = searchRadius * searchRadius;
                        java.util.List<Mob> activeMobs = (serverPlayer.tickCount % 5 == 0)
                                ? serverPlayer.level().getEntitiesOfClass(
                                        Mob.class,
                                        serverPlayer.getBoundingBox().inflate(searchRadius),
                                        m -> m.isAlive() && m.getTarget() == serverPlayer && serverPlayer.distanceToSqr(m) <= searchRadiusSq)
                                : java.util.Collections.emptyList();
                        
                        for (Mob mob : activeMobs) {
                            if (com.dndmod.dndmod.ai.MobStealthManager.isPlayerObscuredFrom(serverPlayer, mob)) {
                                if (!com.dndmod.dndmod.ai.MobStealthManager.isStealthCooldownActive(serverPlayer, mob)) {
                                    // Устанавливаем кулдаун в 6 секунд (120 тиков)
                                    com.dndmod.dndmod.ai.MobStealthManager.setStealthCooldown(serverPlayer, mob, 120);
                                    
                                    int wisMod = com.dndmod.dndmod.ai.MobStealthManager.getMobWisdomModifier(mob);
                                    int passivePerception = 10 + wisMod;
                                    if (activeRoll >= passivePerception) {
                                        mob.setTarget(null);
                                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(mob,
                                                new com.dndmod.dndmod.network.packet.SpawnQuestionMarkPacket(
                                                        mob.getX(), mob.getY() + mob.getBbHeight() + 0.3, mob.getZ()
                                                )
                                        );
                                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                                mob.getName().getString() + " теряет из виду " + serverPlayer.getName().getString() 
                                                + " (Скрытность: " + activeRoll + " vs Внимательность: " + passivePerception + ")",
                                                serverPlayer
                                        );
                                    } else {
                                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                                mob.getName().getString() + " замечает " + serverPlayer.getName().getString() 
                                                + " (Скрытность: " + activeRoll + " vs Внимательность: " + passivePerception + ")",
                                                serverPlayer
                                        );
                                    }
                                }
                            }
                        }
                    } else {
                        tag.remove("DndStealthActiveRoll");
                    }
                } else {
                    tag.remove("DndStealthActiveRoll");
                }
            }

            if (serverPlayer.tickCount % 2 == 0) {
                syncRogueSneakAttackStance(serverPlayer);
            }

            if (serverPlayer.tickCount % 20 == 0) {
                com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability
                        .getCharacterData(serverPlayer);
                if (data != null && data.isCharacterCreated()
                        && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURAL_EXPLORER)) {
                    updateExploredChunk(serverPlayer, serverPlayer.chunkPosition().x, serverPlayer.chunkPosition().z);
                }

                if (serverPlayer.getPersistentData().hasUUID("ActiveTrickeryCloneUuid")) {
                    java.util.UUID cloneUuid = serverPlayer.getPersistentData().getUUID("ActiveTrickeryCloneUuid");
                    net.minecraft.world.entity.Entity cloneEnt = serverPlayer.serverLevel().getEntity(cloneUuid);
                    // ФИКС: Убрали ограничение дальности перемещения клона по запросу пользователя.
                    // Концентрация спадает только если клон погиб или не существует.
                    if (!(cloneEnt instanceof com.dndmod.dndmod.entity.TrickeryCloneEntity && cloneEnt.isAlive())) {
                        com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(serverPlayer);
                    }
                }
            }

            // Quick Charge Auto-Reload Queue
            class CrossbowQueueEntry {
                final ItemStack stack;
                final int priority;
                final int qcLevel;

                CrossbowQueueEntry(ItemStack stack, int priority, int qcLevel) {
                    this.stack = stack;
                    this.priority = priority;
                    this.qcLevel = qcLevel;
                }
            }

            java.util.List<CrossbowQueueEntry> queue = new java.util.ArrayList<>();
            for (int slot = 0; slot < 36; slot++) {
                ItemStack stack = serverPlayer.getInventory().getItem(slot);
                if (!stack.isEmpty() && stack.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                    if (!net.minecraft.world.item.CrossbowItem.isCharged(stack)) {
                        int qcLevel = 0;
                        net.minecraft.world.item.enchantment.ItemEnchantments enchants = stack.getEnchantments();
                        if (enchants != null) {
                            for (net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder : enchants
                                    .keySet()) {
                                if (holder.is(net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE)) {
                                    qcLevel = enchants.getLevel(holder);
                                    break;
                                }
                            }
                        }
                        if (qcLevel > 0) {
                            if (!serverPlayer.getProjectile(stack).isEmpty()) {
                                int row = (slot < 9) ? 3 : (slot - 9) / 9;
                                int col = (slot < 9) ? slot : (slot - 9) % 9;
                                int priority = col * 10 + (3 - row);
                                queue.add(new CrossbowQueueEntry(stack, priority, qcLevel));
                            } else {
                                net.minecraft.world.item.component.CustomData cd = stack
                                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                                if (cd != null && cd.copyTag().contains("QuickChargeReloadTicks")) {
                                    net.minecraft.nbt.CompoundTag tag = cd.copyTag();
                                    tag.remove("QuickChargeReloadTicks");
                                    stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                                            net.minecraft.world.item.component.CustomData.of(tag));
                                }
                            }
                        } else {
                            net.minecraft.world.item.component.CustomData cd = stack
                                    .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                            if (cd != null && cd.copyTag().contains("QuickChargeReloadTicks")) {
                                net.minecraft.nbt.CompoundTag tag = cd.copyTag();
                                tag.remove("QuickChargeReloadTicks");
                                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                                        net.minecraft.world.item.component.CustomData.of(tag));
                            }
                        }
                    } else {
                        net.minecraft.world.item.component.CustomData cd = stack
                                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                        if (cd != null && cd.copyTag().contains("QuickChargeReloadTicks")) {
                            net.minecraft.nbt.CompoundTag tag = cd.copyTag();
                            tag.remove("QuickChargeReloadTicks");
                            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                                    net.minecraft.world.item.component.CustomData.of(tag));
                        }
                    }
                }
            }

            if (!queue.isEmpty()) {
                queue.sort(java.util.Comparator.comparingInt(e -> e.priority));
                CrossbowQueueEntry activeEntry = queue.get(0);
                ItemStack activeCrossbow = activeEntry.stack;

                int maxTicks = 1200;
                if (activeEntry.qcLevel == 2) {
                    maxTicks = 720;
                } else if (activeEntry.qcLevel >= 3) {
                    maxTicks = 360;
                }

                net.minecraft.world.item.component.CustomData customData = activeCrossbow
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                net.minecraft.nbt.CompoundTag tag = (customData != null) ? customData.copyTag()
                        : new net.minecraft.nbt.CompoundTag();
                int progress = tag.getInt("QuickChargeReloadTicks") + 1;

                if (progress >= maxTicks) {
                    ItemStack ammo = serverPlayer.getProjectile(activeCrossbow);
                    if (!ammo.isEmpty()) {
                        java.util.List<ItemStack> projectiles = net.minecraft.world.item.ProjectileWeaponItem
                                .draw(activeCrossbow, ammo, serverPlayer);
                        if (!projectiles.isEmpty()) {
                            activeCrossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
                                    net.minecraft.world.item.component.ChargedProjectiles.of(projectiles));
                            serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(),
                                    serverPlayer.getZ(),
                                    net.minecraft.sounds.SoundEvents.CROSSBOW_LOADING_END,
                                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
                        }
                    }
                    tag.remove("QuickChargeReloadTicks");
                    activeCrossbow.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                            net.minecraft.world.item.component.CustomData.of(tag));
                } else {
                    tag.putInt("QuickChargeReloadTicks", progress);
                    activeCrossbow.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                            net.minecraft.world.item.component.CustomData.of(tag));
                }
            }
        }
    }


    private static final int RANGER_MAP_SYNC_BATCH_SIZE = 128;

    public static void syncExploredChunks(ServerPlayer player) {
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        String dimId = level.dimension().location().toString();
        com.dndmod.dndmod.map.RangerMapSavedData mapData = com.dndmod.dndmod.map.RangerMapSavedData.get(level);
        mapData.migrateLegacyIfNeeded(player);
        com.dndmod.dndmod.map.RangerMapSavedData.PlayerMapState state = mapData.getState(player.getUUID());

        // Очищаем уже сохранённые подземные структуры и старые иконки останков Незера (generic_structure)
        boolean isNetherDim = level.dimension() == net.minecraft.world.level.Level.NETHER;
        if (state.structures.entrySet().removeIf(e ->
                com.dndmod.dndmod.map.RangerMapData.isHiddenStructureType(e.getValue().type())
                        || (isNetherDim && "generic_structure".equals(e.getValue().type())))) {
            mapData.setDirty();
        }

        net.minecraft.nbt.CompoundTag structuresTag = com.dndmod.dndmod.map.RangerMapData.encodeStructures(state.structures.values());
        net.minecraft.nbt.CompoundTag markersTag = com.dndmod.dndmod.map.RangerMapData.encodeMarkers(state.markers);

        java.util.List<com.dndmod.dndmod.map.RangerMapData.ChunkTerrainSnapshot> allChunks = new java.util.ArrayList<>(state.chunks.values());
        if (allChunks.isEmpty()) {
            // Даже для пустого измерения обязательно отправляем fullReset, чтобы клиент очистил карту предыдущего мира.
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncExploredChunksPacket(
                    dimId, true, true, new byte[0], structuresTag, markersTag));
            return;
        }

        for (int i = 0; i < allChunks.size(); i += RANGER_MAP_SYNC_BATCH_SIZE) {
            int end = Math.min(allChunks.size(), i + RANGER_MAP_SYNC_BATCH_SIZE);
            java.util.List<com.dndmod.dndmod.map.RangerMapData.ChunkTerrainSnapshot> batch = allChunks.subList(i, end);
            boolean isFirst = (i == 0);
            byte[] zip = com.dndmod.dndmod.map.RangerMapData.encodeChunksCompressed(batch);
            PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncExploredChunksPacket(
                    dimId,
                    isFirst,
                    isFirst,
                    zip,
                    isFirst ? structuresTag : new net.minecraft.nbt.CompoundTag(),
                    isFirst ? markersTag : new net.minecraft.nbt.CompoundTag()
            ));
        }
    }

    public static void sendMarkersSync(ServerPlayer player) {
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        String dimId = level.dimension().location().toString();
        com.dndmod.dndmod.map.RangerMapSavedData mapData = com.dndmod.dndmod.map.RangerMapSavedData.get(level);
        com.dndmod.dndmod.map.RangerMapSavedData.PlayerMapState state = mapData.getState(player.getUUID());
        net.minecraft.nbt.CompoundTag markersTag = com.dndmod.dndmod.map.RangerMapData.encodeMarkers(state.markers);
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncExploredChunksPacket(
                dimId, false, true, new byte[0], new net.minecraft.nbt.CompoundTag(), markersTag));
    }

    public static void updateExploredChunk(ServerPlayer player, int centerCx, int centerCz) {
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        com.dndmod.dndmod.map.RangerMapSavedData mapData = com.dndmod.dndmod.map.RangerMapSavedData.get(level);
        mapData.migrateLegacyIfNeeded(player);
        com.dndmod.dndmod.map.RangerMapSavedData.ExploreDelta delta = mapData.exploreAround(player, centerCx, centerCz);
        if (delta.isEmpty()) {
            return;
        }

        String dimId = level.dimension().location().toString();
        byte[] zip = com.dndmod.dndmod.map.RangerMapData.encodeChunksCompressed(delta.newChunks());
        net.minecraft.nbt.CompoundTag structuresTag = com.dndmod.dndmod.map.RangerMapData.encodeStructures(delta.newStructures());
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncExploredChunksPacket(
                dimId, false, false, zip, structuresTag, new net.minecraft.nbt.CompoundTag()));
    }

    public static int getBiomeCategory(net.minecraft.core.RegistryAccess access,
            net.minecraft.world.level.biome.Biome biome) {
        net.minecraft.resources.ResourceLocation key = access
                .registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getKey(biome);
        if (key == null)
            return 15;
        String path = key.getPath().toLowerCase();

        if (path.contains("ocean") || path.contains("beach") || path.contains("shore")) {
            return 0;
        } else if (path.contains("forest") || path.contains("taiga") || path.contains("grove") || path.contains("woods")
                || path.contains("orchard")) {
            return 1;
        } else if (path.contains("plains") || path.contains("meadow") || path.contains("cherry_grove")) {
            return 2;
        } else if (path.contains("desert")) {
            return 3;
        } else if (path.contains("mountain") || path.contains("peaks") || path.contains("slopes")
                || path.contains("stony")) {
            return 4;
        } else if (path.contains("swamp") || path.contains("mangrove")) {
            return 5;
        } else if (path.contains("river") || path.contains("lake")) {
            return 6;
        } else if (path.contains("jungle") || path.contains("bamboo")) {
            return 7;
        } else if (path.contains("savanna")) {
            return 8;
        } else if (path.contains("badlands")) {
            return 9;
        } else if (path.contains("snowy") || path.contains("frozen") || path.contains("ice")
                || path.contains("spikes")) {
            return 10;
        } else if (path.contains("crimson") || path.contains("warped") || path.contains("basalt")
                || path.contains("nether") || path.contains("soul")) {
            return 11;
        } else if (path.contains("end")) {
            return 12;
        } else if (path.contains("mushroom")) {
            return 13;
        } else if (path.contains("cave") || path.contains("deep_dark")) {
            return 14;
        }
        return 15;
    }


    @SubscribeEvent
    public static void onPlayerLoggedOut(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            // ФИКС УТЕЧКИ ПАМЯТИ: Очищаем активные состояния взлома и удачи при выходе игрока, чтобы UUID не накапливались.
            MinigameEventHandler.ACTIVE_LOCKPICKS.remove(serverPlayer.getUUID());
            MinigameEventHandler.ACTIVE_FORTUNE_ROLLS.remove(serverPlayer.getUUID());
            com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.clearForPlayer(serverPlayer.getUUID());
            com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.onPlayerLogout(serverPlayer);
            com.dndmod.dndmod.spell.MageHandManager.stopControl(serverPlayer);
            if (serverPlayer.getPersistentData().getBoolean("MisleadSeamlessMode")) {
                com.dndmod.dndmod.entity.TrickeryCloneEntity.removeClone(serverPlayer);
            }
            if (serverPlayer.getPersistentData().getBoolean("IsControllingClone")) {
                com.dndmod.dndmod.entity.TrickeryCloneEntity.removeCloneControl(serverPlayer, true);
            }
            com.dndmod.dndmod.spell.BeastSenseManager.stopBeastSense(serverPlayer, false);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        // ФИКС УТЕЧКИ СОСТОЯНИЯ: Очищаем серверные мапы и глобальный таймер отдыха при остановке сервера/смене мира.
        MinigameEventHandler.ACTIVE_LOCKPICKS.clear();
        MinigameEventHandler.ACTIVE_FORTUNE_ROLLS.clear();
        RestSystemHandler.resetTimer();
        com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.clearAll();
        com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.restoreAllAndClear(event.getServer());
    }


    private static void handleEnderDragonTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon
                && !dragon.level().isClientSide()
                && dragon.getRandom().nextFloat() < 0.005F) {
            EntityAiEventHandler.teleportDragonToRandomSpot(dragon);
        }
    }


}
