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
public class RestSystemHandler {

    public static final long SHORT_REST_COOLDOWN_TICKS = 600L; // 30 секунд

    private static final java.util.Map<java.util.UUID, Integer> PLAYER_REST_TIMERS = new java.util.HashMap<>();

    public static void resetTimer() {
        PLAYER_REST_TIMERS.clear();
    }

    public static boolean isOnShortRestCooldown(ServerPlayer player) {
        if (player == null) return false;
        return player.getPersistentData().getLong(com.dndmod.dndmod.util.NbtKeys.SHORT_REST_COOLDOWN_UNTIL)
                > player.level().getGameTime();
    }

    public static boolean canTriggerShortRestThisSitting(ServerPlayer player) {
        if (player == null) return false;
        var rootTag = player.getPersistentData();
        if (!rootTag.getBoolean(com.dndmod.dndmod.util.NbtKeys.IS_SITTING)) return false;
        if (rootTag.getBoolean(com.dndmod.dndmod.util.NbtKeys.HAS_RESTED_THIS_SITTING)) return false;
        if (isOnShortRestCooldown(player)) return false;
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.getShortRestsTaken() < 2;
    }

    public static void sitDown(ServerPlayer sp) {
        if (sp == null) return;
        var rootTag = sp.getPersistentData();
        rootTag.putBoolean(com.dndmod.dndmod.util.NbtKeys.IS_SITTING, true);
        // ФИКС БАГА: Повторная посадка во время кулдауна или долгое сидение не должны активировать короткий отдых.
        // ПРИЧИНА СБОЯ: Ранее при каждой посадке безусловно ставилось HasRestedThisSitting = false.
        // РЕШЕНИЕ: Если при посадке идёт кулдаун короткого отдыха, эта посадка сразу помечается как уже отдохнувшая —
        // отдых сработает только если игрок встанет и сядет заново ПОСЛЕ окончания кулдауна.
        rootTag.putBoolean(com.dndmod.dndmod.util.NbtKeys.HAS_RESTED_THIS_SITTING, isOnShortRestCooldown(sp));
        sp.setForcedPose(net.minecraft.world.entity.Pose.SITTING);
        sp.refreshDimensions();
        CharacterData data = CharacterCapability.getCharacterData(sp);
        if (data != null) {
            data.setSitting(true);
            PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
        }
    }

    public static void standUp(ServerPlayer sp) {
        if (sp == null) return;
        PLAYER_REST_TIMERS.remove(sp.getUUID());
        var rootTag = sp.getPersistentData();
        rootTag.putBoolean(com.dndmod.dndmod.util.NbtKeys.IS_SITTING, false);
        rootTag.putBoolean(com.dndmod.dndmod.util.NbtKeys.HAS_RESTED_THIS_SITTING, false);
        sp.setForcedPose(null);
        sp.refreshDimensions();
        CharacterData data = CharacterCapability.getCharacterData(sp);
        if (data != null) {
            data.setSitting(false);
            PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
        }
        sp.displayClientMessage(Component.literal(""), true);
    }

    public static void tickGroupRest(net.minecraft.server.MinecraftServer server) {
        if (server == null) return;
        java.util.List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) {
            PLAYER_REST_TIMERS.clear();
            return;
        }
        java.util.Set<java.util.UUID> onlineIds = new java.util.HashSet<>();
        for (ServerPlayer sp : players) {
            java.util.UUID id = sp.getUUID();
            onlineIds.add(id);
            if (canTriggerShortRestThisSitting(sp)) {
                int t = PLAYER_REST_TIMERS.getOrDefault(id, 0) + 1;
                if (t == 1) {
                    sp.displayClientMessage(Component.literal(""), true);
                }
                if (t >= 60) {
                    PLAYER_REST_TIMERS.remove(id);
                    CharacterData data = CharacterCapability.getCharacterData(sp);
                    if (data != null && data.isCharacterCreated()) {
                        performShortRest(sp, data);
                    }
                    // ФИКС БАГА: После завершения короткого отдыха игрок автоматически вставал.
                    // ПРИЧИНА СБОЯ: Здесь принудительно сбрасывались IsSitting, ForcedPose и data.setSitting(false).
                    // РЕШЕНИЕ: Оставляем игрока сидеть; флаг HasRestedThisSitting и кулдаун не дают активировать отдых повторно.
                    sp.displayClientMessage(Component.literal(""), true);
                } else {
                    PLAYER_REST_TIMERS.put(id, t);
                }
            } else {
                PLAYER_REST_TIMERS.remove(id);
            }
        }
        PLAYER_REST_TIMERS.keySet().retainAll(onlineIds);
    }


    @SubscribeEvent
    public static void onPlayerWakeUp(net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!event.wakeImmediately()) {
                CharacterData data = CharacterCapability.getCharacterData(player);
                if (data.isCharacterCreated()) {
                    performLongRest(player, data);
                }
            }
        }
    }


    public static void performShortRest(ServerPlayer player, com.dndmod.dndmod.character.CharacterData data) {
        performShortRest(player, data, false);
    }

    public static void performShortRest(ServerPlayer player, com.dndmod.dndmod.character.CharacterData data,
            boolean bypassLimits) {
        player.getPersistentData().putBoolean(com.dndmod.dndmod.util.NbtKeys.HAS_RESTED_THIS_SITTING, true);
        if (!bypassLimits && (data.getShortRestsTaken() >= 2 || isOnShortRestCooldown(player))) {
            return;
        }

        // Короткий отдых: бросаем половину Костей Хитов (1-й отдых — округление вверх, 2-й — вниз)
        int level = Math.max(1, data.getLevel());
        int shortRestsTaken = data.getShortRestsTaken();
        int diceToRoll = (shortRestsTaken % 2 == 0) ? (level + 1) / 2 : level / 2;
        int hitDie = com.dndmod.dndmod.character.CharacterRules.getHitDieSize(data.getCharacterClass());
        int conMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION);

        int hitDiceHeal = 0;
        java.util.List<String> rollParts = new java.util.ArrayList<>();
        for (int i = 0; i < diceToRoll; i++) {
            int r = com.dndmod.dndmod.weapon.WeaponManager.roll(hitDie);
            int singleHeal = Math.max(1, r + conMod);
            hitDiceHeal += singleHeal;
            rollParts.add(String.valueOf(r));
        }

        // Song of Rest (Песнь отдыха, PHB с. 54): бард 2+ ур. в пределах 20 блоков (дружественный, живой, не недееспособный и не в Тишине).
        // Срабатывает у каждого игрока (включая самого барда), кто не оглох и потратил Кости Хитов в коротком отдыхе.
        int songBonus = 0;
        int songDieSize = 0;
        if (diceToRoll > 0) {
            net.minecraft.server.level.ServerLevel serverLevel = player.serverLevel();
            ServerPlayer bestBard = null;
            int highestBardLevel = 0;
            if (com.dndmod.dndmod.effect.ModEffects.canHear(player)) {
                for (ServerPlayer other : serverLevel.players()) {
                    if (!other.isAlive() || other.isSpectator() || other.getHealth() <= 0.0F) {
                        continue;
                    }
                    if (player.distanceTo(other) > 20.0) {
                        continue;
                    }
                    if (other != player && !ModEvents.isFriendlyTo(other, player)) {
                        continue;
                    }
                    if (com.dndmod.dndmod.effect.ModEffects.isIncapacitated(other)) {
                        continue;
                    }
                    boolean bardSilenced = other.hasEffect(com.dndmod.dndmod.effect.ModEffects.SILENCED)
                            || other.getPersistentData().getBoolean("Silenced")
                            || other.getPersistentData().getInt("SilenceTicks") > 0;
                    if (bardSilenced) {
                        continue;
                    }
                    com.dndmod.dndmod.character.CharacterData otherData = CharacterCapability.getCharacterData(other);
                    if (otherData != null && otherData.isCharacterCreated()
                            && otherData.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.BARD
                            && otherData.getLevel() >= 2) {
                        if (otherData.getLevel() > highestBardLevel) {
                            highestBardLevel = otherData.getLevel();
                            bestBard = other;
                        }
                    }
                }
            }
            if (bestBard != null) {
                // ФИКС БАГА: Ранее Песнь отдыха использовала прогрессию кости Бардовского вдохновения (1d6/1d8@5/1d10@10).
                // ПРИЧИНА СБОЯ: Перепутана таблица масштабирования — по PHB (с. 54) Песнь отдыха даёт 1d6 (2–8), 1d8 (9–12), 1d10 (13–16), 1d12 (17+).
                if (highestBardLevel >= 17) {
                    songDieSize = 12;
                } else if (highestBardLevel >= 13) {
                    songDieSize = 10;
                } else if (highestBardLevel >= 9) {
                    songDieSize = 8;
                } else {
                    songDieSize = 6;
                }
                songBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(songDieSize);
                if (songBonus > 0) {
                    bestBard.level().playSound(null, bestBard.getX(), bestBard.getY(), bestBard.getZ(),
                            net.minecraft.sounds.SoundEvents.NOTE_BLOCK_GUITAR.value(),
                            net.minecraft.sounds.SoundSource.PLAYERS, 0.75F, 1.0F);
                    int cd1 = bestBard.getPersistentData().getInt("DndLayout1Cooldown");
                    int cd2 = bestBard.getPersistentData().getInt("DndLayout2Cooldown");
                    int cd1Combat = bestBard.getPersistentData().getInt("DndLayout1CombatCooldown");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                            bestBard,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, cd2, cd1Combat, -1, "song_of_rest")
                    );
                }
            }
        }

        int totalHeal = hitDiceHeal + songBonus;
        if (totalHeal > 0) {
            player.heal((float) totalHeal);
        }

        if (diceToRoll > 0) {
            String conStr = (conMod >= 0 ? "+" : "") + conMod;
            String restLog = "Короткий отдых [" + player.getName().getString() + "]: "
                    + diceToRoll + "d" + hitDie + " [" + String.join(", ", rollParts) + "] (ТЕЛ " + conStr + " за кость) = +"
                    + hitDiceHeal + " ОЗ";
            if (songBonus > 0) {
                restLog += ", Песнь отдыха (1d" + songDieSize + "): +" + songBonus + " ОЗ";
            }
            restLog += ". Итого: +" + totalHeal + " ОЗ.";
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(restLog, player);
        } else {
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                    "Короткий отдых [" + player.getName().getString() + "]: Костей Хитов на этот отдых не осталось (0 ОЗ).",
                    player);
        }

        HotbarLayoutManager.getPersistedData(player).putBoolean("SecondWindUsed", false);
        HotbarLayoutManager.getPersistedData(player).putBoolean("ActionSurgeUsed", false);
        HotbarLayoutManager.getPersistedData(player).putBoolean("DragonBreathUsed", false);
        HotbarLayoutManager.getPersistedData(player).putBoolean("ShapechangerUsed", false);
        com.dndmod.dndmod.spell.custom.CustomAbilityResourceManager.onShortRest(player);

        // Restore resources
        boolean restoredResource = false;
        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.CLERIC ||
                data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.DRUID ||
                data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.PALADIN ||
                data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD ||
                (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.BARD && data.getLevel() >= 5) ||
                (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARRIOR
                        && com.dndmod.dndmod.character.SubclassIdentifiers.BATTLE_MASTER.equals(data.getCharacterSubclass()))) {
            data.restoreClassResourceCharges();
            restoredResource = true;
        }

        if (data.hasFeat("martial_adept") && !restoredResource) {
            data.setClassResourceCharges(Math.min(data.getClassResourceCharges() + 1, data.getMaxClassResource()));
        }

        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK) {
            int[] maxSlots = data.getMaxSpellSlotsArray();
            System.arraycopy(maxSlots, 1, data.getCurrentSpellSlots(), 1, 5);
            resetWarlockRestFeatures(player, data);
        }

        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.DRUID 
                && com.dndmod.dndmod.character.SubclassIdentifiers.CIRCLE_OF_LAND.equals(data.getCharacterSubclass())
                && data.getLevel() >= 2
                && !HotbarLayoutManager.getPersistedData(player).getBoolean("NaturalRecoveryUsed")) {
            
            int maxRecoveryPoints = (int) Math.ceil(data.getLevel() / 2.0);
            int remainingPoints = maxRecoveryPoints;
            java.util.List<String> restoredList = new java.util.ArrayList<>();
            
            while (remainingPoints > 0) {
                int bestLevelToRestore = -1;
                for (int slotLvl = 5; slotLvl >= 1; slotLvl--) {
                    if (slotLvl <= remainingPoints) {
                        int max = data.getMaxSpellSlots(slotLvl);
                        int cur = data.getCurrentSpellSlots(slotLvl);
                        if (cur < max) {
                            bestLevelToRestore = slotLvl;
                            break;
                        }
                    }
                }
                
                if (bestLevelToRestore == -1) {
                    break;
                }
                
                int cur = data.getCurrentSpellSlots(bestLevelToRestore);
                data.setCurrentSpellSlots(bestLevelToRestore, cur + 1);
                remainingPoints -= bestLevelToRestore;
                restoredList.add(String.valueOf(bestLevelToRestore));
            }
            
            if (!restoredList.isEmpty()) {
                HotbarLayoutManager.getPersistedData(player).putBoolean("NaturalRecoveryUsed", true);
                String slotsStr = String.join(", ", restoredList);
                String logMsg = "Естественное восстановление [" + player.getName().getString() + "]: восстановлены ячейки: " + slotsStr;
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
            }
        }

        if (!bypassLimits) {
            data.setShortRestsTaken(data.getShortRestsTaken() + 1);
            player.getPersistentData().putLong(
                    com.dndmod.dndmod.util.NbtKeys.SHORT_REST_COOLDOWN_UNTIL,
                    player.level().getGameTime() + SHORT_REST_COOLDOWN_TICKS
            );
        }

        // Sync to client
        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));

        // Visual effects: particles
        net.minecraft.server.level.ServerLevel world = player.serverLevel();
        world.sendParticles(
                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 0.5, player.getZ(),
                30, 0.5, 0.5, 0.5, 0.15);
    }

    public static void performLongRest(ServerPlayer player, com.dndmod.dndmod.character.CharacterData data) {
        player.setHealth(player.getMaxHealth());
        int currentFood = player.getFoodData().getFoodLevel();
        int foodAfterRest = Math.max(0, currentFood - 6);
        player.getFoodData().setFoodLevel(foodAfterRest);
        player.removeAllEffects();
        com.dndmod.dndmod.character.TempHpManager.clearTempHp(player);

        ExhaustionManager.onLongRest(player, foodAfterRest);

        data.restoreAllSpellSlots();
        data.setRelentlessEnduranceUsed(false);
        data.clearAnalysisLog();
        data.setShortRestsTaken(0);
        // ФИКС БАГА: Долгий отдых не сбрасывал 12+ способностей (TidesOfChaos, WrathOfTheStorm, WarPriest, DivineStrike, WardingFlare, ColossusSlayer, ArcaneWard, ProjectedWard).
        // ПРИЧИНА СБОЯ: Эти ключи хранятся в корневом player.getPersistentData(), а performLongRest удалял их из getPersistedData(player) (PlayerPersisted).
        net.minecraft.nbt.CompoundTag pTag = HotbarLayoutManager.getPersistedData(player);
        pTag.putBoolean("SecondWindUsed", false);
        pTag.putBoolean("ActionSurgeUsed", false);
        pTag.putBoolean("IndomitableUsed", false);
        pTag.putBoolean("LayOnHandsUsed", false);
        pTag.putBoolean("DragonBreathUsed", false);
        pTag.putBoolean("NaturalRecoveryUsed", false);
        pTag.putBoolean("ShapechangerUsed", false);
        com.dndmod.dndmod.spell.custom.CustomAbilityResourceManager.onLongRest(player);
        com.dndmod.dndmod.character.RacialTraitsHelper.clearRacialInnateCooldowns(player);
        com.dndmod.dndmod.character.ClassFeatureMechanicsManager.applyInfiltrationExpertiseOnLongRest(player, data);
        com.dndmod.dndmod.character.WizardSchoolMechanicsManager.clearLongRestImmunities(player);

        net.minecraft.nbt.CompoundTag rootTag = player.getPersistentData();
        rootTag.remove(com.dndmod.dndmod.util.NbtKeys.SHORT_REST_COOLDOWN_UNTIL);
        rootTag.putBoolean("TidesOfChaosUsed", false);
        rootTag.remove("TidesOfChaosActive");
        rootTag.remove("WrathOfTheStormSpentCharges");
        rootTag.remove("WarPriestSpentCharges");
        rootTag.remove("DivineStrikeWarUsedThisTurn");
        rootTag.remove("DivineStrikeLifeUsedThisTurn");
        rootTag.remove("DivineStrikeTrickeryUsedThisTurn");
        rootTag.remove("DivineStrikeNatureUsedThisTurn");
        rootTag.remove("ColossusSlayerHits");
        rootTag.remove("WardingFlareCharges");
        data.restoreClassResourceCharges();

        // Сброс Магической защиты (Arcane Ward) при долгом отдыхе
        if (rootTag.contains("ArcaneWardHp")) {
            rootTag.remove("ArcaneWardHp");
            rootTag.remove("ArcaneWardMaxHp");
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                    player,
                    new com.dndmod.dndmod.network.packet.SyncArcaneWardPacket(player.getId(), 0, 0)
            );
        }
        if (rootTag.contains("ProjectedWardSharedTarget")) {
            java.util.UUID targetUuid = rootTag.getUUID("ProjectedWardSharedTarget");
            for (net.minecraft.server.level.ServerLevel serverLevel : player.server.getAllLevels()) {
                net.minecraft.world.entity.Entity targetEnt = serverLevel.getEntity(targetUuid);
                if (targetEnt != null) {
                    targetEnt.getPersistentData().remove("ProjectedWardSharedWith");
                    targetEnt.getPersistentData().remove("ProjectedWardTicks");
                    break;
                }
            }
        }
        rootTag.remove("ProjectedWardSharedTarget");
        rootTag.remove("ProjectedWardSharedWith");
        rootTag.remove("ProjectedWardTicks");

        if (com.dndmod.dndmod.character.SubclassIdentifiers.BEAST_MASTER.equals(data.getCharacterSubclass())) {
            String option = data.getSubclassOption();
            String companionType = "";
            if (option != null && !option.isEmpty()) {
                for (String opt : option.split(",")) {
                    if (opt.equals("beast_companion_wolf") || opt.equals("beast_companion_phantom")) {
                        companionType = opt;
                        break;
                    }
                }
            }

            if (!companionType.isEmpty()) {
                boolean companionExists = false;
                for (net.minecraft.world.entity.LivingEntity comp : player.serverLevel().getEntitiesOfClass(
                        net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(128.0))) {
                    if (comp.getPersistentData().getBoolean("IsRangerCompanion")
                            && player.getUUID().equals(comp.getPersistentData().getUUID("RangerOwner"))) {
                        companionExists = comp.isAlive();
                        break;
                    }
                }

                if (!companionExists) {
                    EntityAiEventHandler.spawnCompanion(player, companionType);
                }
            }
        }

        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK) {
            resetWarlockRestFeatures(player, data);
        }
        com.dndmod.dndmod.spell.LightSpell.removeActiveLight(player);

        // Portent (Знамение) generation for Divination Wizards >= Level 2
        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD 
                && com.dndmod.dndmod.character.SubclassIdentifiers.SCHOOL_OF_DIVINATION.equals(data.getCharacterSubclass())
                && data.getLevel() >= 2) {
            int r1 = WeaponManager.roll(20);
            int r2 = WeaponManager.roll(20);
            data.setPortentRolls(java.util.List.of(r1, r2));
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Знамение: После отдыха получены новые результаты прорицания: " + r1 + " и " + r2 + ".", player);
        }

        // The Third Eye (Третий глаз) cycle for Divination Wizards >= Level 10
        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD 
                && com.dndmod.dndmod.character.SubclassIdentifiers.SCHOOL_OF_DIVINATION.equals(data.getCharacterSubclass())
                && data.getLevel() >= 10) {
            int oldState = data.getThirdEyeState();
            int newState = (oldState == 1) ? 2 : 1;
            data.setThirdEyeState(newState);
            String stateName = (newState == 1) ? "Тёмное зрение" : "Видение невидимого";
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Третий глаз: Получено умение \"" + stateName + "\" до следующего продолжительного отдыха.", player);
        }

        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
    }


    public static void resetWarlockRestFeatures(Player player, CharacterData data) {
        if (data != null && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK) {
            net.minecraft.nbt.CompoundTag tag = player.getPersistentData();
            tag.putBoolean("MistyEscapeUsed", false);
            tag.putBoolean("DarkOnesOwnLuckUsed", false);
            tag.remove("FiendishResilienceType");
            data.setFiendishResilienceType("");
            tag.putBoolean("EntropicWardUsed", false);
            tag.remove("EntropicWardAdvantageActive");
            tag.remove("EntropicWardTargetUuid");
            tag.remove("EntropicWardAdvantageExpiry");
        }
    }


    @SubscribeEvent
    public static void onPlayerSleep(net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        if (!activeShape.isEmpty()) {
            var data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null) {
                com.dndmod.dndmod.event.WildShapeManager.revertWildShape(player, data);
            }
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
        }
    }


}
