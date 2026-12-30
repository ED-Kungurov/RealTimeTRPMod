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


public class MinigameEventHandler {

    public static final java.util.Map<java.util.UUID, ServerLockpickState> ACTIVE_LOCKPICKS = new java.util.concurrent.ConcurrentHashMap<>();
    public static final java.util.Map<java.util.UUID, ServerFortuneState> ACTIVE_FORTUNE_ROLLS = new java.util.concurrent.ConcurrentHashMap<>();
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> ORES_TAG = net.minecraft.tags.TagKey
            .create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ores"));

    public static class ServerLockpickState {
        public final net.minecraft.core.BlockPos chestPos;
        public final int chestEntityId;
        public final int roll;
        public final int modifier;
        public final int dc;
        public final boolean success;
        public final boolean isTaming;
        public final boolean isDoor;
        public final boolean viaMageHand;

        public ServerLockpickState(net.minecraft.core.BlockPos chestPos, int chestEntityId, int roll, int modifier,
                int dc, boolean success, boolean isTaming) {
            this(chestPos, chestEntityId, roll, modifier, dc, success, isTaming, false, false);
        }

        public ServerLockpickState(net.minecraft.core.BlockPos chestPos, int chestEntityId, int roll, int modifier,
                int dc, boolean success, boolean isTaming, boolean isDoor) {
            this(chestPos, chestEntityId, roll, modifier, dc, success, isTaming, isDoor, false);
        }

        public ServerLockpickState(net.minecraft.core.BlockPos chestPos, int chestEntityId, int roll, int modifier,
                int dc, boolean success, boolean isTaming, boolean isDoor, boolean viaMageHand) {
            this.chestPos = chestPos;
            this.chestEntityId = chestEntityId;
            this.roll = roll;
            this.modifier = modifier;
            this.dc = dc;
            this.success = success;
            this.isTaming = isTaming;
            this.isDoor = isDoor;
            this.viaMageHand = viaMageHand;
        }
    }

    public static class ServerFortuneState {
        public final net.minecraft.world.item.Item resourceItem;
        public final int baseDropCount;
        public int successCount;
        public int currentDC;
        public final int modifier;
        public final int fortuneLevel;
        public final int fortuneBonus;
        public int lastRoll;
        public boolean lastSuccess;
        public final String skillName;

        public ServerFortuneState(net.minecraft.world.item.Item resourceItem, int baseDropCount, int successCount,
                int currentDC, int modifier, int fortuneLevel, int fortuneBonus, int lastRoll, boolean lastSuccess,
                String skillName) {
            this.resourceItem = resourceItem;
            this.baseDropCount = baseDropCount;
            this.successCount = successCount;
            this.currentDC = currentDC;
            this.modifier = modifier;
            this.fortuneLevel = fortuneLevel;
            this.fortuneBonus = fortuneBonus;
            this.lastRoll = lastRoll;
            this.lastSuccess = lastSuccess;
            this.skillName = skillName;
        }
    }


    public static int getChestLockDC(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> lootTable) {
        java.util.Map<net.minecraft.world.level.levelgen.structure.Structure, ?> structures = level.structureManager()
                .getAllStructuresAt(pos);
        if (!structures.isEmpty()) {
            for (net.minecraft.world.level.levelgen.structure.Structure structure : structures.keySet()) {
                net.minecraft.resources.ResourceLocation structId = level.registryAccess()
                        .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(structure);
                if (structId != null) {
                    String path = structId.toString();
                    if (path.equals("minecraft:igloo") || path.equals("minecraft:trial_chambers")) {
                        return 0; // Always open
                    }
                    if (path.contains("village")) {
                        return 8;
                    }
                    if (path.contains("shipwreck") || path.contains("ocean_ruin") || path.contains("ruined_portal")) {
                        return 12;
                    }
                    if (path.contains("desert_pyramid") || path.contains("pillager_outpost") ||
                            path.contains("fortress") || path.contains("mineshaft") || path.contains("jungle_pyramid")
                            || path.contains("jungle_temple")) {
                        return 16;
                    }
                    if (path.contains("buried_treasure") || path.contains("bastion_remnant")
                            || path.contains("end_city")) {
                        return 20;
                    }
                    if (path.contains("ancient_city")) {
                        return 25;
                    }
                }
            }
        }

        if (lootTable != null) {
            net.minecraft.resources.ResourceLocation tableId = lootTable.location();
            String path = tableId.getPath();
            if (path.contains("simple_dungeon")) {
                return 16;
            }
            if (path.contains("village"))
                return 8;
            if (path.contains("shipwreck") || path.contains("ocean_ruin") || path.contains("ruined_portal"))
                return 12;
            if (path.contains("desert_pyramid") || path.contains("pillager_outpost") ||
                    path.contains("fortress") || path.contains("mineshaft") || path.contains("jungle_temple")
                    || path.contains("jungle_pyramid"))
                return 16;
            if (path.contains("buried_treasure") || path.contains("bastion") || path.contains("end_city"))
                return 20;
            if (path.contains("ancient_city"))
                return 25;
            if (path.contains("igloo") || path.contains("trial_chambers"))
                return 0;
            return 16;
        }

        return 0;
    }

    public static void startLockpickProcess(ServerPlayer player, net.minecraft.core.BlockPos pos, int entityId,
            int dc) {
        startLockpickProcess(player, pos, entityId, dc, false, false);
    }

    public static void startLockpickProcess(ServerPlayer player, net.minecraft.core.BlockPos pos, int entityId,
            int dc, boolean isDoor) {
        startLockpickProcess(player, pos, entityId, dc, isDoor, false);
    }

    public static void startLockpickProcess(ServerPlayer player, net.minecraft.core.BlockPos pos, int entityId,
            int dc, boolean isDoor, boolean viaMageHand) {
        if (ACTIVE_LOCKPICKS.containsKey(player.getUUID())) {
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null)
            return;

        int modifier = data.getSkillModifier(Skill.SLEIGHT_OF_HAND);
        int baseRoll = player.getRandom().nextInt(20) + 1;
        int darkLuckBonus = 0;
        boolean success = (baseRoll + modifier) >= dc;

        if (!success && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
            if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                darkLuckBonus = player.getRandom().nextInt(10) + 1;
                int newTotal = baseRoll + darkLuckBonus + modifier;
                success = newTotal >= dc;
                String luckLogMsg = "Удача Темнейшего: Проверка Взлома провалена (Итог: " + (baseRoll + modifier)
                        + " vs DC " + dc + "). Вы добавляете 1d10 к броску! Новый бросок: " + baseRoll + " + " + darkLuckBonus
                        + " = " + (baseRoll + darkLuckBonus) + " (Итог: " + newTotal + "). Результат: "
                        + (success ? "Успех" : "Провал") + ".";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(luckLogMsg, player);
            }
        }

        int finalTotal = baseRoll + darkLuckBonus + modifier;
        String lockLog = (isDoor ? "Проверка Взлома двери" : "Проверка Взлома сундука")
                + " (Ловкость рук) vs DC " + dc + ". Бросок: " + baseRoll
                + (darkLuckBonus > 0 ? " + " + darkLuckBonus + " (1d10)" : "")
                + (modifier >= 0 ? " + " : " - ") + Math.abs(modifier)
                + " = " + finalTotal + " (" + (success ? "Успех" : "Провал") + ")";
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(lockLog, player);

        ServerLockpickState state = new ServerLockpickState(pos, entityId, baseRoll + darkLuckBonus, modifier, dc, success, false, isDoor, viaMageHand);
        ACTIVE_LOCKPICKS.put(player.getUUID(), state);
        ModEvents.handleD20RollTutorial(player, baseRoll, false);

        sendHudCheckDice(player, baseRoll, darkLuckBonus, success);
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.StartLockpickPacket(pos, entityId,
                baseRoll + darkLuckBonus, modifier, dc, success, false, isDoor));
    }

    public static void startTamingProcess(ServerPlayer player, net.minecraft.world.entity.Entity target, int dc) {
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null)
            return;

        int modifier = data.getSkillModifier(Skill.ANIMAL_HANDLING);
        int baseRoll = player.getRandom().nextInt(20) + 1;
        int darkLuckBonus = 0;
        boolean success = (baseRoll + modifier) >= dc;

        if (!success && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
            if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                darkLuckBonus = player.getRandom().nextInt(10) + 1;
                int newTotal = baseRoll + darkLuckBonus + modifier;
                success = newTotal >= dc;
                String luckLogMsg = "Удача Темнейшего: Проверка Приручения провалена (Итог: " + (baseRoll + modifier)
                        + " vs DC " + dc + "). Вы добавляете 1d10 к броску! Новый бросок: " + baseRoll + " + " + darkLuckBonus
                        + " = " + (baseRoll + darkLuckBonus) + " (Итог: " + newTotal + "). Результат: "
                        + (success ? "Успех" : "Провал") + ".";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(luckLogMsg, player);
            }
        }

        int finalTotal = baseRoll + darkLuckBonus + modifier;
        String tameLog = "Проверка Приручения (Уход за животными) vs DC " + dc + ". Бросок: " + baseRoll
                + (darkLuckBonus > 0 ? " + " + darkLuckBonus + " (1d10)" : "")
                + (modifier >= 0 ? " + " : " - ") + Math.abs(modifier)
                + " = " + finalTotal + " (" + (success ? "Успех" : "Провал") + ")";
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(tameLog, player);

        ServerLockpickState state = new ServerLockpickState(null, target.getId(), baseRoll + darkLuckBonus, modifier, dc, success, true);
        ACTIVE_LOCKPICKS.put(player.getUUID(), state);
        ModEvents.handleD20RollTutorial(player, baseRoll, false);

        sendHudCheckDice(player, baseRoll, darkLuckBonus, success);
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.StartLockpickPacket(null,
                target.getId(), baseRoll + darkLuckBonus, modifier, dc, success, true, false));
    }

    private static void sendHudCheckDice(ServerPlayer player, int baseD20, int darkLuckD10, boolean success) {
        java.util.List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> dice = new java.util.ArrayList<>(2);
        dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(
                20, Math.max(1, Math.min(20, baseD20)), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_PRIMARY));
        if (darkLuckD10 > 0) {
            dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(
                    10, Math.max(1, Math.min(10, darkLuckD10)), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_BONUS));
        }
        int outcome;
        if (baseD20 == 20) {
            outcome = com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_SUCCESS;
        } else if (baseD20 == 1) {
            outcome = com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_FAIL;
        } else {
            outcome = success
                    ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                    : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL;
        }
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncDiceRollPacket(
                com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_HUD_PRIMARY, outcome, false, dice));
    }

    public static void handleLockpickFinish(ServerPlayer player) {
        ServerLockpickState state = ACTIVE_LOCKPICKS.remove(player.getUUID());
        if (state == null)
            return;

        if (state.isTaming) {
            net.minecraft.world.entity.Entity target = player.level().getEntity(state.chestEntityId);
            if (target != null) {
                if (state.success) {
                    if (target instanceof net.minecraft.world.entity.TamableAnimal tamable) {
                        tamable.tame(player);
                    } else if (target instanceof net.minecraft.world.entity.animal.Bee bee) {
                        net.minecraft.nbt.CompoundTag nbt = bee.getPersistentData();
                        nbt.putBoolean("TamedByGnome", true);
                        nbt.putUUID("GnomeOwner", player.getUUID());
                        bee.setRemainingPersistentAngerTime(0);
                        bee.setPersistentAngerTarget(null);
                        bee.goalSelector.addGoal(1, new CompanionGoals.BeeFollowOwnerGoal(bee));
                        bee.goalSelector.addGoal(2, new CompanionGoals.BeeMeleeAttackGoal(bee));
                        bee.targetSelector.addGoal(1, new CompanionGoals.BeeOwnerHurtByTargetGoal(bee));
                    }
                    player.level().broadcastEntityEvent(target, (byte) 7); // Heart particles
                } else {
                    player.level().broadcastEntityEvent(target, (byte) 6); // Smoke particles
                }
            }
            return;
        }

        if (state.isDoor && state.success) {
            if (state.chestPos != null && player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.minecraft.world.level.block.state.BlockState bs = serverLevel.getBlockState(state.chestPos);
                if (bs.getBlock() instanceof net.minecraft.world.level.block.DoorBlock doorBlock) {
                    net.minecraft.core.BlockPos basePos =
                            com.dndmod.dndmod.world.TrialChamberDoorLockData.normalizeDoorPos(bs, state.chestPos);
                    net.minecraft.world.level.block.state.BlockState baseState = serverLevel.getBlockState(basePos);
                    com.dndmod.dndmod.world.TrialChamberDoorLockData.get(serverLevel).markUnlocked(basePos);
                    doorBlock.setOpen(player, serverLevel, baseState, basePos, true);
                    serverLevel.playSound(null, basePos, net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN,
                            net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.1f);
                }
            }
            return;
        }

        if (state.success) {
            if (state.chestPos != null) {
                net.minecraft.world.level.block.entity.BlockEntity be = player.level().getBlockEntity(state.chestPos);
                if (be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rc) {
                    be.getPersistentData().putBoolean("DndChestUnlocked", true);
                    be.setChanged();

                    net.minecraft.world.level.block.state.BlockState bs = player.level().getBlockState(state.chestPos);
                    player.level().sendBlockUpdated(state.chestPos, bs, bs, 3);

                    // Check for double chest partner and unlock it too
                    if (bs.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE)) {
                        net.minecraft.world.level.block.state.properties.ChestType chestType = bs
                                .getValue(net.minecraft.world.level.block.ChestBlock.TYPE);
                        if (chestType != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                            net.minecraft.core.Direction connectedDir = net.minecraft.world.level.block.ChestBlock
                                    .getConnectedDirection(bs);
                            net.minecraft.core.BlockPos otherPos = state.chestPos.relative(connectedDir);
                            net.minecraft.world.level.block.entity.BlockEntity otherBe = player.level()
                                    .getBlockEntity(otherPos);
                            if (otherBe != null) {
                                otherBe.getPersistentData().putBoolean("DndChestUnlocked", true);
                                otherBe.setChanged();
                                net.minecraft.world.level.block.state.BlockState otherBs = player.level()
                                        .getBlockState(otherPos);
                                player.level().sendBlockUpdated(otherPos, otherBs, otherBs, 3);
                            }
                        }
                    }

                    if (state.viaMageHand) {
                        com.dndmod.dndmod.entity.MageHandEntity hand = com.dndmod.dndmod.spell.MageHandManager.getActiveHand(player);
                        if (hand != null) {
                            com.dndmod.dndmod.spell.MageHandManager.openRemoteBlockContainer(player, hand, state.chestPos);
                        } else {
                            player.openMenu(rc);
                            WorldInteractionHandler.applyChestInteractionPenalty(player, net.minecraft.world.phys.Vec3.atCenterOf(state.chestPos), 2);
                        }
                    } else {
                        player.openMenu(rc);
                        WorldInteractionHandler.applyChestInteractionPenalty(player, net.minecraft.world.phys.Vec3.atCenterOf(state.chestPos), 2);
                    }
                }
            } else if (state.chestEntityId != -1) {
                net.minecraft.world.entity.Entity entity = player.level().getEntity(state.chestEntityId);
                if (entity instanceof net.minecraft.world.entity.vehicle.AbstractMinecartContainer mc) {
                    mc.getPersistentData().putBoolean("DndChestUnlocked", true);
                    if (state.viaMageHand) {
                        com.dndmod.dndmod.entity.MageHandEntity hand = com.dndmod.dndmod.spell.MageHandManager.getActiveHand(player);
                        if (hand != null) {
                            com.dndmod.dndmod.spell.MageHandManager.openRemoteMinecartContainer(player, hand, mc);
                        } else {
                            player.openMenu(mc);
                            WorldInteractionHandler.applyChestInteractionPenalty(player, mc.position(), 2);
                        }
                    } else {
                        player.openMenu(mc);
                        WorldInteractionHandler.applyChestInteractionPenalty(player, mc.position(), 2);
                    }
                }
            }
        } else {
            if (state.viaMageHand) {
                // При провале взлома «Улучшенной волшебной рукой» расходуем крюк из слота самой руки
                com.dndmod.dndmod.entity.MageHandEntity hand = com.dndmod.dndmod.spell.MageHandManager.getActiveHand(player);
                if (hand != null) {
                    ItemStack held = hand.getHeldItem();
                    if (held.is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)) {
                        ItemStack updated = held.copy();
                        updated.shrink(1);
                        hand.setHeldItem(updated);
                    }
                }
                return;
            }
            boolean removed = false;
            for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)) {
                    stack.shrink(1);
                    removed = true;
                    break;
                }
            }
            if (!removed) {
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (stack.is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)) {
                        stack.shrink(1);
                        break;
                    }
                }
            }
        }
    }

    public static void startFortuneProcess(ServerPlayer player, net.minecraft.world.item.ItemStack firstDrop,
            int fortuneLevel) {
        // ФИКС БАГА: При быстром разрушении следующей руды предыдущая сессия Удачи перезаписывалась
        // в ACTIVE_FORTUNE_ROLLS без выдачи накопленного дропа.
        if (ACTIVE_FORTUNE_ROLLS.containsKey(player.getUUID())) {
            handleFortuneFinish(player);
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null)
            return;

        int survivalMod = data.getSkillModifier(com.dndmod.dndmod.character.Skill.SURVIVAL);
        int arcanaMod = data.getSkillModifier(com.dndmod.dndmod.character.Skill.ARCANA);
        int modifier = Math.max(survivalMod, arcanaMod);
        String skillName = (survivalMod >= arcanaMod) ? "Выживание" : "Магия";

        int fortuneBonus = (fortuneLevel == 2) ? 1 : (fortuneLevel == 3 ? 3 : 0);

        int dc = 14;
        int baseRoll = player.getRandom().nextInt(20) + 1;
        int darkLuckBonus = 0;
        int total = baseRoll + modifier + fortuneBonus;
        boolean success = total >= dc;

        if (!success && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
            if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                darkLuckBonus = player.getRandom().nextInt(10) + 1;
                int newRoll = baseRoll + darkLuckBonus;
                total = newRoll + modifier + fortuneBonus;
                success = total >= dc;
                String luckLogMsg = "Удача Темнейшего: Проверка Раскопок провалена (Итог: "
                        + (baseRoll + modifier + fortuneBonus) + " vs DC " + dc
                        + "). Вы добавляете 1d10 к броску! Новый бросок: " + baseRoll + " + " + darkLuckBonus + " = " + newRoll
                        + " (Итог: " + total + "). Результат: " + (success ? "Успех" : "Провал") + ".";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(luckLogMsg, player);
            }
        }

        int roll = baseRoll + darkLuckBonus;
        int baseDropCount = firstDrop.getCount();
        int successCount = success ? 1 : 0;

        ServerFortuneState state = new ServerFortuneState(
                firstDrop.getItem(),
                baseDropCount,
                successCount,
                dc,
                modifier,
                fortuneLevel,
                fortuneBonus,
                roll,
                success,
                skillName);

        ACTIVE_FORTUNE_ROLLS.put(player.getUUID(), state);
        ModEvents.handleD20RollTutorial(player, baseRoll, false);

        String logMsg = "Проверка Раскопок (" + skillName + ") vs DC " + dc + ". Бросок: " + baseRoll
                + (darkLuckBonus > 0 ? " + " + darkLuckBonus + " (1d10)" : "")
                + (modifier >= 0 ? " + " : " - ") + Math.abs(modifier)
                + (fortuneBonus > 0 ? " + " + fortuneBonus + " (удача)" : "") + " = " + total + " ("
                + (success ? "Успех" : "Провал") + ")";
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);

        sendHudCheckDice(player, baseRoll, darkLuckBonus, success);
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.StartFortunePacket(
                firstDrop,
                baseDropCount,
                roll,
                modifier,
                dc,
                success,
                skillName,
                fortuneLevel));
    }

    public static void handleFortuneNextRoll(ServerPlayer player) {
        ServerFortuneState state = ACTIVE_FORTUNE_ROLLS.get(player.getUUID());
        if (state == null)
            return;

        state.currentDC += 4;
        int baseRoll = player.getRandom().nextInt(20) + 1;
        int darkLuckBonus = 0;
        int total = baseRoll + state.modifier + state.fortuneBonus;
        boolean success = total >= state.currentDC;

        if (!success) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                    && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
                if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                    player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                    darkLuckBonus = player.getRandom().nextInt(10) + 1;
                    int newRoll = baseRoll + darkLuckBonus;
                    total = newRoll + state.modifier + state.fortuneBonus;
                    success = total >= state.currentDC;
                    String luckLogMsg = "Удача Темнейшего: Проверка Раскопок провалена (Итог: "
                            + (baseRoll + state.modifier + state.fortuneBonus) + " vs DC " + state.currentDC
                            + "). Вы добавляете 1d10 к броску! Новый бросок: " + baseRoll + " + " + darkLuckBonus + " = "
                            + newRoll + " (Итог: " + total + "). Результат: " + (success ? "Успех" : "Провал") + ".";
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(luckLogMsg, player);
                }
            }
        }

        int roll = baseRoll + darkLuckBonus;
        if (success) {
            state.successCount += 1;
        }

        state.lastRoll = roll;
        state.lastSuccess = success;
        ModEvents.handleD20RollTutorial(player, baseRoll, false);

        String logMsg = "Проверка Раскопок (" + state.skillName + ") vs DC " + state.currentDC + ". Бросок: " + baseRoll
                + (darkLuckBonus > 0 ? " + " + darkLuckBonus + " (1d10)" : "")
                + (state.modifier >= 0 ? " + " : " - ") + Math.abs(state.modifier)
                + (state.fortuneBonus > 0 ? " + " + state.fortuneBonus + " (удача)" : "") + " = " + total + " ("
                + (success ? "Успех" : "Провал") + ")";
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);

        sendHudCheckDice(player, baseRoll, darkLuckBonus, success);
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncNextFortuneRollPacket(
                roll,
                state.currentDC,
                success,
                state.successCount));
    }

    public static void handleFortuneFinish(ServerPlayer player) {
        ServerFortuneState state = ACTIVE_FORTUNE_ROLLS.remove(player.getUUID());
        if (state == null)
            return;

        int totalCount = state.baseDropCount + state.successCount;
        if (totalCount > 0) {
            net.minecraft.world.item.ItemStack dropStack = new net.minecraft.world.item.ItemStack(state.resourceItem,
                    totalCount);
            if (!player.getInventory().add(dropStack)) {
                player.drop(dropStack, false);
            }
        }
    }


}
