package com.dndmod.dndmod.client;

import com.dndmod.dndmod.character.*;
import com.dndmod.dndmod.client.gui.CharacterCreationScreen;
import com.dndmod.dndmod.network.packet.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

public class ClientPacketHandler {
    // Фикс перезарядки дополнительной атаки для приемов и кары паладина.
    // Причина бага: отсутствие раздельного учета боевого кулдауна на клиенте.
    // Решение: Добавляем статическое поле layout1CombatCooldown и синхронизируем NBT-параметр DndLayout1CombatCooldown.
    public static int layout1Cooldown = 0;
    public static int layout1DynamicMaxCooldown = 0;
    public static int layout1CombatCooldown = 0;
    public static int layout1CombatMaxCooldown = 0;
    public static int layout2Cooldown = 0;
    public static int reactionCooldown = 0;
    public static final int layout1MaxCooldown = 120;
    public static final int layout2MaxCooldown = 120;
    public static final int reactionMaxCooldown = 120;

    public static void resetSessionState() {
        layout1Cooldown = 0;
        layout1DynamicMaxCooldown = 0;
        layout1CombatCooldown = 0;
        layout1CombatMaxCooldown = 0;
        layout2Cooldown = 0;
        reactionCooldown = 0;
        toastQueue.clear();
        toastCooldownTicks = 0;
    }

    public static void updateLayout1DynamicMaxes(int cd1, int cd1Combat) {
        layout1DynamicMaxCooldown = cd1 > 0 ? Math.max(layout1DynamicMaxCooldown, cd1) : 0;
        if (cd1Combat >= 0) {
            layout1CombatMaxCooldown = cd1Combat > 0 ? Math.max(layout1CombatMaxCooldown, cd1Combat) : 0;
        }
    }

    public static void handleSyncLayoutCooldowns(SyncLayoutCooldownsPacket packet) {
        layout1Cooldown = packet.cd1();
        layout2Cooldown = packet.cd2();
        layout1CombatCooldown = packet.cd1Combat();
        if (packet.reactionCd() >= 0) {
            reactionCooldown = packet.reactionCd();
        }
        updateLayout1DynamicMaxes(packet.cd1(), packet.cd1Combat());
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.getPersistentData().putInt("DndLayout1Cooldown", packet.cd1());
            mc.player.getPersistentData().putInt("DndLayout2Cooldown", packet.cd2());
            mc.player.getPersistentData().putInt("DndLayout1CombatCooldown", packet.cd1Combat());
            if (packet.reactionCd() >= 0) {
                mc.player.getPersistentData().putInt(com.dndmod.dndmod.combat.ReactionManager.NBT_REACTION_COOLDOWN, packet.reactionCd());
            }
        }
        String triggeredId = packet.triggeredReactionId();
        if (triggeredId != null && !triggeredId.isEmpty()) {
            // БАГФИКС: Подтверждённая сервером реакция могла не проигрываться, так как этот же пакет
            // только что выставил DndReactionCooldown = 120 на клиенте.
            // ПРИЧИНА: triggerAbility() повторно проверяет клиентский КД реакции.
            com.dndmod.dndmod.client.fp.FpClassAbilityController.get().triggerServerConfirmedAbility(triggeredId);
            if ("parry".equals(triggeredId)
                    || "uncanny_dodge".equals(triggeredId)
                    || "giant_slayer".equals(triggeredId)
                    || "protection".equals(triggeredId)
                    || "shield".equals(triggeredId)) {
                com.dndmod.dndmod.client.fp.FpClassAbilityController.get().onAttackHitFeedback(true, false);
            }
        }
    }

    public static void handleSyncOffhandCooldown(SyncOffhandCooldownPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.getPersistentData().putInt("OffhandCooldown", packet.cooldown());
            mc.player.getPersistentData().putInt("OffhandMaxCooldown", packet.maxCooldown());
        }
    }

    public static void handleSyncVulnerabilityTicks(SyncVulnerabilityTicksPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            int oldVal = mc.player.getPersistentData().getInt(packet.key());
            mc.player.getPersistentData().putInt(packet.key(), packet.value());
            if (packet.value() > oldVal && packet.value() > 1000) {
                if ("StoneskinTicks".equals(packet.key())) {
                    com.dndmod.dndmod.client.ClientModEvents.stoneskinOverlayTicks = 20;
                } else if ("DeathWardTicks".equals(packet.key())) {
                    com.dndmod.dndmod.client.ClientModEvents.deathWardOverlayTicks = 20;
                } else if ("WaterWalkTicks".equals(packet.key())) {
                    com.dndmod.dndmod.client.ClientModEvents.waterWalkOverlayTicks = 20;
                }
            }
        }
    }

    public static void handleSyncResistanceEffectType(SyncResistanceEffectTypePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (packet.effectType().isEmpty()) {
                mc.player.getPersistentData().remove("ResistanceEffectType");
            } else {
                mc.player.getPersistentData().putString("ResistanceEffectType", packet.effectType());
            }
        }
    }

    public static void handleSyncCrownOfMadness(SyncCrownOfMadnessPacket packet) {
        // БАГФИКС: Клиент игрока не получал CrownOfMadnessTicks и CrownOfMadnessCaster,
        // из-за чего не рендерилась корона и не включалось принудительное поведение игрока.
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.world.entity.Entity entity = mc.level != null ? mc.level.getEntity(packet.entityId()) : null;
        if (entity == null && mc.player != null && mc.player.getId() == packet.entityId()) {
            entity = mc.player;
        }
        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            if (packet.ticks() > 0) {
                living.getPersistentData().putInt("CrownOfMadnessTicks", packet.ticks());
                if (packet.casterUuid() != null && !packet.casterUuid().isEmpty()) {
                    try {
                        living.getPersistentData().putUUID("CrownOfMadnessCaster", java.util.UUID.fromString(packet.casterUuid()));
                    } catch (IllegalArgumentException ignored) {
                        living.getPersistentData().remove("CrownOfMadnessCaster");
                    }
                } else {
                    living.getPersistentData().remove("CrownOfMadnessCaster");
                }
            } else {
                living.getPersistentData().remove("CrownOfMadnessTicks");
                living.getPersistentData().remove("CrownOfMadnessCaster");
                if (living == mc.player) {
                    ClientInputHandler.resetCrownOfMadnessState();
                }
            }
        }
    }

    public static void handleSyncAttackRoll(SyncAttackRollPacket packet) {
        com.dndmod.dndmod.client.ClientAttackRollData.setAttackRoll(packet.leftValue(), packet.rightValue(), packet.hit());
        java.util.List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> dice = new java.util.ArrayList<>(2);
        dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(20, Math.max(1, Math.min(20, packet.leftValue())), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_PRIMARY));
        if (packet.rightValue() != -1) {
            dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(20, Math.max(1, Math.min(20, packet.rightValue())), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_DISCARDED));
        }
        int outcome = packet.hit()
                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL;
        com.dndmod.dndmod.client.dice.HudDiceTrayManager.pushRoll(
                com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_HUD_PRIMARY, outcome, false, dice);
        com.dndmod.dndmod.client.fp.FpClassAbilityController.get().onAttackHitFeedback(
                packet.hit(), packet.leftValue() == 20);
    }

    public static void handleSyncSavingThrow(SyncSavingThrowPacket packet) {
        com.dndmod.dndmod.client.ClientSavingThrowData.setSavingThrow(packet.leftValue(), packet.rightValue(), packet.success());
        java.util.List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> dice = new java.util.ArrayList<>(2);
        dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(20, Math.max(1, Math.min(20, packet.leftValue())), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_PRIMARY));
        if (packet.rightValue() != -1) {
            dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(20, Math.max(1, Math.min(20, packet.rightValue())), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_DISCARDED));
        }
        int outcome = packet.success()
                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL;
        com.dndmod.dndmod.client.dice.HudDiceTrayManager.pushRoll(
                com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_HUD_SAVING_THROW, outcome, false, dice);
    }

    public static void handleSyncDiceRoll(SyncDiceRollPacket packet) {
        com.dndmod.dndmod.client.dice.HudDiceTrayManager.pushRoll(
                packet.slot(), packet.outcome(), packet.showOverScreens(), packet.dice());
        if (packet.slot() == com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_HUD_PRIMARY) {
            boolean isCrit = packet.outcome() == com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_SUCCESS;
            boolean isHit = isCrit || packet.outcome() == com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS;
            com.dndmod.dndmod.client.fp.FpClassAbilityController.get().onAttackHitFeedback(isHit, isCrit);
        }
    }

    public static void handleSyncSneakAttackReady(SyncSneakAttackReadyPacket packet) {
        com.dndmod.dndmod.client.fp.FpSneakAttackState.applyServerSync(
                packet.mainHandReady(), packet.offHandReady(), packet.targetEntityId());
    }

    public static void handleSyncLockpickStart(StartLockpickPacket packet) {
        ClientLockpickData.active = true;
        ClientLockpickData.chestPos = packet.chestPos();
        ClientLockpickData.chestEntityId = packet.chestEntityId();
        ClientLockpickData.roll = packet.roll();
        ClientLockpickData.modifier = packet.modifier();
        ClientLockpickData.dc = packet.dc();
        ClientLockpickData.success = packet.success();
        ClientLockpickData.animationTicks = 0;
        ClientLockpickData.isTaming = packet.isTaming();
        ClientLockpickData.isDoor = packet.isDoor();
        // Отдельное окно LockpickScreen больше не открывается: 3D-куб рисуется в общем слоте HUD.
    }

    public static void handleSyncFortuneStart(StartFortunePacket packet) {
        ClientFortuneData.active = true;
        ClientFortuneData.resourceItem = packet.resourceItem();
        ClientFortuneData.baseDropCount = packet.baseDropCount();
        ClientFortuneData.roll = packet.roll();
        ClientFortuneData.modifier = packet.modifier();
        ClientFortuneData.dc = packet.dc();
        ClientFortuneData.success = packet.success();
        ClientFortuneData.animationTicks = 0;
        ClientFortuneData.skillName = packet.skillName();
        ClientFortuneData.successCount = packet.success() ? 1 : 0;
        ClientFortuneData.fortuneLevel = packet.fortuneLevel();
        // Отдельное окно FortuneScreen больше не открывается: 3D-куб рисуется в общем слоте HUD.
    }

    public static void handleSyncFortuneNextRoll(SyncNextFortuneRollPacket packet) {
        ClientFortuneData.roll = packet.roll();
        ClientFortuneData.dc = packet.dc();
        ClientFortuneData.success = packet.success();
        ClientFortuneData.successCount = packet.successCount();
        ClientFortuneData.animationTicks = 0;
    }

    public static void handleSyncCharacter(SyncCharacterPacket packet) {
        int oldXp = ClientCharacterData.xp;

        ClientCharacterData.characterCreated = packet.characterCreated();
        ClientCharacterData.characterClass   = CharacterClass.fromId(packet.className());
        ClientCharacterData.characterRace    = CharacterRace.fromId(packet.raceName());
        ClientCharacterData.characterSubrace = CharacterSubrace.fromId(packet.subraceName());
        ClientCharacterData.characterName    = packet.characterName();
        ClientCharacterData.abilityScores.setBaseArray(packet.baseScores());
        ClientCharacterData.abilityScores.setChosenBonusAbility(packet.chosenBonusAbility());
        ClientCharacterData.xp    = packet.xp();
        ClientCharacterData.level = packet.level();

        if (XpNotificationManager.hasSyncedBefore) {
            int newXp = packet.xp();
            if (packet.characterCreated() && newXp > oldXp) {
                XpNotificationManager.addNotification(newXp - oldXp);
            }
        } else {
            XpNotificationManager.hasSyncedBefore = true;
        }

        ClientCharacterData.successfulAnalyses.clear();
        ClientCharacterData.successfulAnalyses.addAll(packet.successAnalyses());
        ClientCharacterData.failedAnalyses.clear();
        ClientCharacterData.failedAnalyses.addAll(packet.failAnalyses());
        ClientCharacterData.knownLoreItems.clear();
        ClientCharacterData.knownLoreItems.addAll(packet.knownLoreItems());
        ClientCharacterData.discoveredConjurationItems.clear();
        ClientCharacterData.discoveredConjurationItems.addAll(packet.discoveredConjurationItems());

        ClientCharacterData.characterBackground = CharacterBackground.fromId(packet.backgroundName());
        ClientCharacterData.skillProficiencies.clear();
        for (String sId : packet.skillProficiencies()) {
            Skill skill = Skill.fromId(sId);
            if (skill != null) {
                ClientCharacterData.skillProficiencies.add(skill);
            }
        }
        ClientCharacterData.expertiseSkills.clear();
        for (String sId : packet.expertiseSkills()) {
            Skill skill = Skill.fromId(sId);
            if (skill != null) {
                ClientCharacterData.expertiseSkills.add(skill);
            }
        }
        ClientCharacterData.appliedASICount = packet.appliedASICount();
        ClientCharacterData.characterSubclass = packet.subclass();
        ClientCharacterData.fightingStyle = packet.fightingStyle();
        ClientCharacterData.fightingStyle2 = packet.fightingStyle2();
        ClientCharacterData.dragonAncestry = packet.dragonAncestry();
        ClientCharacterData.subclassOption = packet.subclassOption();
        ClientCharacterData.feats.clear();
        ClientCharacterData.feats.addAll(packet.feats());
        ClientCharacterData.eldritchInvocations.clear();
        ClientCharacterData.eldritchInvocations.addAll(packet.eldritchInvocations());
        ClientCharacterData.chosenMetamagic.clear();
        ClientCharacterData.chosenMetamagic.addAll(packet.chosenMetamagic());
        System.arraycopy(packet.currentSpellSlots(), 0, ClientCharacterData.currentSpellSlots, 0, 6);
        ClientCharacterData.classResourceCharges = packet.classResourceCharges();
        ClientCharacterData.shortRestsTaken = packet.shortRestsTaken();
        ClientCharacterData.isSitting = packet.isSitting();
        ClientModEvents.isSittingClient = packet.isSitting();
        ClientCharacterData.bardicInspirationDice = packet.bardicInspirationDice();
        ClientCharacterData.combatInspirationDice = packet.combatInspirationDice();
        ClientCharacterData.fiendishResilienceType = packet.fiendishResilienceType();
        ClientCharacterData.thirdEyeState = packet.thirdEyeState();
        ClientCharacterData.portentRolls.clear();
        for (int r : packet.portentRolls()) {
            ClientCharacterData.portentRolls.add(r);
        }
        ClientCharacterData.rolledHpRolls.clear();
        for (int r : packet.rolledHpRolls()) {
            ClientCharacterData.rolledHpRolls.add(r);
        }
        ClientCharacterData.pendingHpRollLevel = packet.pendingHpRollLevel();
        ClientCharacterData.pendingHpRollValue = packet.pendingHpRollValue();
        ClientCharacterData.reactionPriorityOrder.clear();
        ClientCharacterData.reactionPriorityOrder.addAll(packet.reactionPriorityOrder());
        ClientCharacterData.disabledReactions.clear();
        ClientCharacterData.disabledReactions.addAll(packet.disabledReactions());
        ClientCharacterData.artisanTools.clear();
        for (String toolId : packet.artisanTools()) {
            com.dndmod.dndmod.character.ArtisanTool tool = com.dndmod.dndmod.character.ArtisanTool.fromId(toolId);
            if (tool != null) {
                ClientCharacterData.artisanTools.add(tool);
            }
        }
 
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (!packet.isSitting()) {
                if (mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SITTING) {
                    mc.player.setForcedPose(null);
                    mc.player.refreshDimensions();
                }
            }
            com.dndmod.dndmod.character.CharacterData clientData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(mc.player);
            if (clientData != null) {
                // ФИКС СИНХРОНИЗАЦИИ: устанавливаем класс, подкласс, уровень и фиты ДО baseScores и classResourceCharges,
                // чтобы setLevel не сбрасывал очки и getMaxClassResource считался корректно; а также синхронизируем
                // chosenMetamagic, knownCantrips, knownSpells и анализы мобов.
                clientData.setCharacterCreated(packet.characterCreated());
                clientData.setCharacterClass(com.dndmod.dndmod.character.CharacterClass.fromId(packet.className()));
                clientData.setCharacterSubclass(packet.subclass());
                clientData.setLevel(packet.level());
                clientData.setCharacterRace(com.dndmod.dndmod.character.CharacterRace.fromId(packet.raceName()));
                clientData.setCharacterSubrace(com.dndmod.dndmod.character.CharacterSubrace.fromId(packet.subraceName()));
                clientData.setCharacterName(packet.characterName());
                clientData.getAbilityScores().setBaseArray(packet.baseScores());
                clientData.getAbilityScores().setChosenBonusAbility(packet.chosenBonusAbility());
                clientData.setXp(packet.xp());
                clientData.getSuccessfulAnalyses().clear();
                clientData.getSuccessfulAnalyses().addAll(packet.successAnalyses());
                clientData.getFailedAnalyses().clear();
                clientData.getFailedAnalyses().addAll(packet.failAnalyses());
                clientData.getKnownLoreItems().clear();
                clientData.getKnownLoreItems().addAll(packet.knownLoreItems());
                clientData.getDiscoveredConjurationItems().clear();
                clientData.getDiscoveredConjurationItems().addAll(packet.discoveredConjurationItems());
                clientData.getArtisanTools().clear();
                for (String toolId : packet.artisanTools()) {
                    com.dndmod.dndmod.character.ArtisanTool tool = com.dndmod.dndmod.character.ArtisanTool.fromId(toolId);
                    if (tool != null) {
                        clientData.getArtisanTools().add(tool);
                    }
                }
                clientData.setCharacterBackground(com.dndmod.dndmod.character.CharacterBackground.fromId(packet.backgroundName()));
                clientData.getSkillProficiencies().clear();
                for (String sId : packet.skillProficiencies()) {
                    com.dndmod.dndmod.character.Skill skill = com.dndmod.dndmod.character.Skill.fromId(sId);
                    if (skill != null) {
                        clientData.getSkillProficiencies().add(skill);
                    }
                }
                clientData.getExpertiseSkills().clear();
                for (String sId : packet.expertiseSkills()) {
                    com.dndmod.dndmod.character.Skill skill = com.dndmod.dndmod.character.Skill.fromId(sId);
                    if (skill != null) {
                        clientData.getExpertiseSkills().add(skill);
                    }
                }
                clientData.setAppliedASICount(packet.appliedASICount());
                clientData.setFightingStyle(com.dndmod.dndmod.character.FightingStyle.fromId(packet.fightingStyle()));
                clientData.setFightingStyle2(com.dndmod.dndmod.character.FightingStyle.fromId(packet.fightingStyle2()));
                clientData.setDragonAncestry(packet.dragonAncestry());
                clientData.replaceSubclassOption(packet.subclassOption());
                clientData.getFeats().clear();
                clientData.getFeats().addAll(packet.feats());
                clientData.getEldritchInvocations().clear();
                clientData.getEldritchInvocations().addAll(packet.eldritchInvocations());
                clientData.getChosenMetamagic().clear();
                clientData.getChosenMetamagic().addAll(packet.chosenMetamagic());
                clientData.setKnownCantrips(packet.knownCantrips());
                clientData.setKnownSpells(packet.knownSpells());
                ClientCharacterData.knownCantrips.clear();
                ClientCharacterData.knownCantrips.addAll(packet.knownCantrips());
                ClientCharacterData.knownSpells.clear();
                ClientCharacterData.knownSpells.addAll(packet.knownSpells());
                System.arraycopy(packet.currentSpellSlots(), 0, clientData.getCurrentSpellSlots(), 0, 6);
                clientData.setClassResourceCharges(packet.classResourceCharges());
                clientData.setShortRestsTaken(packet.shortRestsTaken());
                clientData.setSitting(packet.isSitting());
                clientData.setBardicInspirationDice(packet.bardicInspirationDice());
                clientData.setCombatInspirationDice(packet.combatInspirationDice());
                clientData.setFiendishResilienceType(packet.fiendishResilienceType());
                clientData.setThirdEyeState(packet.thirdEyeState());
                clientData.getPortentRolls().clear();
                for (int r : packet.portentRolls()) {
                    clientData.getPortentRolls().add(r);
                }
                clientData.setReactionPriorityOrder(packet.reactionPriorityOrder());
                clientData.setDisabledReactions(packet.disabledReactions());
                clientData.getRolledHpRolls().clear();
                for (int r : packet.rolledHpRolls()) {
                    clientData.getRolledHpRolls().add(r);
                }
                clientData.setPendingHpRoll(packet.pendingHpRollLevel(), packet.pendingHpRollValue());
            }
        }
        if (!packet.characterCreated() && mc.player != null && !(mc.screen instanceof CharacterCreationScreen)) {
            mc.setScreen(new CharacterCreationScreen());
        }

        if (packet.characterCreated() && mc.player != null) {
            int expected = ClassFeatureRegistry.getExpectedASICount(ClientCharacterData.characterClass, ClientCharacterData.level);
            boolean hasPendingASI = ClientCharacterData.appliedASICount < expected;
            if (mc.screen instanceof com.dndmod.dndmod.client.gui.LevelUpScreen lus) {
                if (lus.isAwaitingInlineHpRoll()
                        && packet.pendingHpRollLevel() == ClientCharacterData.level + 1
                        && packet.pendingHpRollValue() > 0) {
                    lus.onInlineHpRollReceived(packet.pendingHpRollValue());
                } else if (lus.isAwaitingHpRoll()) {
                    if (packet.level() > lus.getLevelBeforeRoll()) {
                        int[] arr = packet.rolledHpRolls();
                        int hitDie = CharacterRules.getHitDieSize(ClientCharacterData.characterClass);
                        int rolled = (arr != null && arr.length > 0) ? arr[arr.length - 1] : 1;
                        int conMod = AbilityType.modifier(ClientCharacterData.abilityScores.getBase(AbilityType.CONSTITUTION)
                                + ClientCharacterData.characterSubrace.getTotalBonus(
                                        AbilityType.CONSTITUTION, ClientCharacterData.abilityScores.getChosenBonusType()));
                        lus.startHpRollAnimation(hitDie, rolled, conMod);
                    } else {
                        // Сервер отклонил повышение уровня (например, рядом монстры) — не показываем старый куб.
                        lus.clearAwaitingHpRoll();
                        lus.onClose();
                    }
                } else if (ClientCharacterData.level >= LevelSystem.MAX_LEVEL && !hasPendingASI) {
                    lus.onClose();
                } else {
                    mc.setScreen(new com.dndmod.dndmod.client.gui.LevelUpScreen(lus.getParentSheet()));
                }
            } else if (hasPendingASI) {
                mc.setScreen(new com.dndmod.dndmod.client.gui.LevelUpScreen(mc.screen instanceof com.dndmod.dndmod.client.gui.CharacterSheetScreen ? mc.screen : null));
            }
        }
    }

    public static void handleSpawnDamageNumber(SpawnDamageNumberPacket packet) {
        com.dndmod.dndmod.weapon.DamageType type = com.dndmod.dndmod.weapon.DamageType.BLUDGEONING;
        try {
            type = com.dndmod.dndmod.weapon.DamageType.valueOf(packet.damageTypeName());
        } catch (Exception e) {
            // Fallback
        }
        com.dndmod.dndmod.client.DamageIndicatorRenderer.spawn(
                packet.x(),
                packet.y(),
                packet.z(),
                packet.amount(),
                type,
                packet.isCritical()
        );
    }

    public static void handleSpawnQuestionMark(com.dndmod.dndmod.network.packet.SpawnQuestionMarkPacket packet) {
        com.dndmod.dndmod.client.DamageIndicatorRenderer.spawnQuestionMark(
                packet.x(),
                packet.y(),
                packet.z()
        );
    }

    public static void handleCombatLog(CombatLogPacket packet) {
        ClientCombatLog.addLog(packet.entry());
    }

    public static void handleDeathSave(DeathSavePacket packet) {
        boolean wasActive = com.dndmod.dndmod.client.ClientDeathSaveData.active;
        com.dndmod.dndmod.client.ClientDeathSaveData.active = packet.active();
        
        int[] oldRolls = com.dndmod.dndmod.client.ClientDeathSaveData.rolls;
        int oldLen = oldRolls == null ? 0 : oldRolls.length;
        int newLen = packet.rolls() == null ? 0 : packet.rolls().length;
        
        com.dndmod.dndmod.client.ClientDeathSaveData.rolls = packet.rolls();
        com.dndmod.dndmod.client.ClientDeathSaveData.successes = packet.successes();
        com.dndmod.dndmod.client.ClientDeathSaveData.failures = packet.failures();
        
        if (packet.active() && newLen > oldLen && packet.rolls() != null) {
            long nowMs = net.minecraft.Util.getMillis();
            for (int i = 0; i < newLen - 1 && i < 5; i++) {
                if (com.dndmod.dndmod.client.ClientDeathSaveData.rollStartMs[i] == 0L) {
                    com.dndmod.dndmod.client.ClientDeathSaveData.rollStartMs[i] = nowMs - 2000L;
                }
            }
            if (newLen - 1 < 5) {
                com.dndmod.dndmod.client.ClientDeathSaveData.animationTicks[newLen - 1] = 0;
                com.dndmod.dndmod.client.ClientDeathSaveData.rollStartMs[newLen - 1] = nowMs;
            }
        }

        Minecraft mc = Minecraft.getInstance();
        if (packet.active() && !wasActive) {
            if (mc.screen == null) {
                mc.setScreen(new com.dndmod.dndmod.client.gui.DeathSaveChatScreen());
            }
        } else if (!packet.active() && wasActive) {
            com.dndmod.dndmod.client.ClientDeathSaveData.reset();
            if (mc.screen instanceof com.dndmod.dndmod.client.gui.DeathSaveChatScreen) {
                mc.setScreen(null);
            }
        }
    }

    public static void handleSyncLayout0Cache(SyncLayout0CachePacket packet) {
        for (int i = 0; i < 9; i++) {
            if (i < packet.items().size()) {
                com.dndmod.dndmod.client.HotbarAnimationManager.layout0Cache.set(i, packet.items().get(i).copy());
            }
        }
    }

    public static void handleSyncHotbars(com.dndmod.dndmod.network.packet.SyncHotbarsPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new com.dndmod.dndmod.client.gui.SpellbookScreen(packet.layout1Items(), packet.layout2Items()));
        }
    }

    public static void handleSyncConcentration(com.dndmod.dndmod.network.packet.SyncConcentrationPacket packet) {
        ClientCharacterData.activeConcentrationSpell = packet.activeSpell();
        if ("heat_metal".equals(packet.activeSpell())) {
            ClientCharacterData.heatMetalTargetUuid = packet.markedUuid();
        } else {
            ClientCharacterData.huntersMarkTargetUuid = packet.markedUuid();
        }
        ClientCharacterData.huntersMarkCanRecast     = packet.canRecast();
    }

    public static void handleSyncCrystalHp(com.dndmod.dndmod.network.packet.SyncCrystalHpPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            net.minecraft.world.entity.Entity entity = mc.level.getEntity(packet.entityId());
            if (entity != null) {
                entity.getPersistentData().putInt("CrystalHP", packet.currentHp());
            }
        }
    }

    public static void handleSyncAnalyzedTargetHp(com.dndmod.dndmod.network.packet.SyncAnalyzedTargetHpPacket packet) {
        ClientHudRenderer.updateLiveTargetHp(packet.entityId(), packet.currentHp(), packet.maxHp(), packet.tempHp());
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(packet.entityId()) instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal crystal) {
            crystal.getPersistentData().putInt("CrystalHP", Math.round(packet.currentHp()));
        }
    }

    public static void handleSyncNotification(com.dndmod.dndmod.network.packet.SyncNotificationPacket packet) {
        XpNotificationManager.addNotification(packet.text(), packet.iconId());
    }

    public static void handleSyncExploredChunks(com.dndmod.dndmod.network.packet.SyncExploredChunksPacket packet) {
        com.dndmod.dndmod.client.map.ClientRangerMapData.applyPacket(packet);
    }

    public static void handleSyncCloneTransition(SyncCloneTransitionPacket packet) {
        ClientModEvents.transitionStartX = packet.startX();
        ClientModEvents.transitionStartY = packet.startY() + 1.62;
        ClientModEvents.transitionStartZ = packet.startZ();
        ClientModEvents.transitionEndX = packet.endX();
        ClientModEvents.transitionEndY = packet.endY() + 1.62;
        ClientModEvents.transitionEndZ = packet.endZ();
        ClientModEvents.transitionStartTime = System.currentTimeMillis();

        // ФИКС БАГА: При телепортации взгляда игрока (переносе сознания) происходила задержка и сглаживание поворота, ломавшие бесшовность.
        // ПРИЧИНА СБОЯ: На стороне клиента предыдущие значения углов поворота (yRotO, xRotO и т.д.) интерполировались в течение кадра.
        // РЕШЕНИЕ: Принудительно устанавливаем текущие и предыдущие углы (yRotO, xRotO, yHeadRotO, yBodyRotO, yBodyRot) в целевые значения yaw и pitch, обходя интерполяцию.
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            float yaw = packet.endYaw();
            float pitch = packet.endPitch();
            
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.player.setYHeadRot(yaw);
            mc.player.yRotO = yaw;
            mc.player.xRotO = pitch;
            mc.player.yHeadRotO = yaw;
            mc.player.yBodyRot = yaw;
            mc.player.yBodyRotO = yaw;
        }
    }

    public static void handleSyncCloneAnimation(com.dndmod.dndmod.network.packet.SyncCloneAnimationPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            net.minecraft.world.entity.Entity entity = mc.level.getEntity(packet.entityId());
            if (entity instanceof com.dndmod.dndmod.entity.TrickeryCloneEntity clone) {
                clone.walkAnimation.setSpeed(packet.speed());
                clone.walkAnimation.position(packet.position());
            }
        }
    }

    public static void handleSyncCloneControl(SyncCloneControlPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.getPersistentData().putBoolean("IsControllingClone", packet.isControlling());
            mc.player.getPersistentData().putFloat("PhysicalBodyHp", packet.bodyHp());
            mc.player.getPersistentData().putFloat("PhysicalBodyMaxHp", packet.bodyMaxHp());
            mc.player.getPersistentData().putFloat("PhysicalBodyAbsorption", packet.bodyAbs());
        }
    }

    private static final java.util.Queue<String> toastQueue = new java.util.ArrayDeque<>();
    private static int toastCooldownTicks = 0;

    public static void tickToastQueue() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            toastQueue.clear();
            toastCooldownTicks = 0;
            return;
        }
        if (toastCooldownTicks > 0) {
            toastCooldownTicks--;
            return;
        }
        if (toastQueue.isEmpty()) {
            return;
        }
        String id = toastQueue.poll();
        if (id != null && mc.getToasts() != null) {
            net.minecraft.network.chat.Component title = net.minecraft.network.chat.Component.translatable("tutorial.dndmod." + id + ".title");
            net.minecraft.network.chat.Component desc = net.minecraft.network.chat.Component.translatable("tutorial.dndmod." + id + ".toast");

            net.minecraft.world.item.Item item;
            if ("attack".equals(id)) {
                item = net.minecraft.world.item.Items.DIAMOND_SWORD;
            } else if ("lockpicking".equals(id)) {
                item = net.minecraft.world.item.Items.TRIPWIRE_HOOK;
            } else if ("chest_breaking".equals(id)) {
                item = net.minecraft.world.item.Items.CHEST;
            } else if ("mage_hand".equals(id)) {
                item = net.minecraft.world.item.Items.AMETHYST_SHARD;
            } else {
                item = net.minecraft.world.item.Items.SHIELD;
            }

            mc.getToasts().addToast(new com.dndmod.dndmod.client.gui.TutorialToast(title, desc, new net.minecraft.world.item.ItemStack(item)));
            toastCooldownTicks = 110; // ~5.5 seconds between consecutive tutorial toasts
        }
    }

    public static void handleSyncTutorialUnlock(com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket packet) {
        String id = packet.tutorialId();
        if (packet.unlocked()) {
            ClientCharacterData.unlockedTutorials.add(id);

            if (packet.showToast()) {
                toastQueue.add(id);
            }
        } else {
            ClientCharacterData.unlockedTutorials.remove(id);
        }
    }

    public static void handleSyncCustomSpells(com.dndmod.dndmod.network.packet.SyncCustomSpellsPacket packet) {
        com.dndmod.dndmod.spell.custom.CustomSpellManager.applySyncedFromServer(packet.spellJsons());
        if (Minecraft.getInstance().screen instanceof com.dndmod.dndmod.client.gui.SpellEditorScreen editor) {
            editor.onSpellsSynced();
        }
    }

    public static void handleSyncEditorAccess(com.dndmod.dndmod.network.packet.SyncEditorAccessPacket packet) {
        ClientEditorState.setEditorEnabled(packet.enabled());
    }

    public static void handleSyncCustomSound(com.dndmod.dndmod.network.packet.SyncCustomSoundPacket packet) {
        String completedId = com.dndmod.dndmod.spell.custom.CustomSoundManager.acceptSyncedChunk(
                packet.soundId(),
                packet.ext(),
                packet.chunkIndex(),
                packet.totalChunks(),
                packet.chunkData()
        );
        if (completedId != null) {
            ClientCustomSoundPlayer.invalidate(completedId);
        }
    }

    public static void handlePlayCustomSound(com.dndmod.dndmod.network.packet.PlayCustomSoundPacket packet) {
        ClientCustomSoundPlayer.play(
                packet.soundId(),
                packet.x(),
                packet.y(),
                packet.z(),
                packet.volume(),
                packet.pitch(),
                packet.relative(),
                packet.muffle(),
                packet.distortDrive()
        );
    }

    public static void handleSyncConditionVisual(com.dndmod.dndmod.network.packet.SyncConditionVisualPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.world.entity.Entity entity = mc.level != null ? mc.level.getEntity(packet.entityId()) : null;
        if (entity == null && mc.player != null && mc.player.getId() == packet.entityId()) {
            entity = mc.player;
        }
        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            var nbt = living.getPersistentData();
            nbt.putBoolean(com.dndmod.dndmod.event.ConditionHandler.NBT_COBWEB_VISUAL, packet.cobwebRestrained());
            nbt.putByte(com.dndmod.dndmod.event.ConditionHandler.NBT_COBWEB_VARIANT, packet.cobwebVariant());
            nbt.putBoolean(com.dndmod.dndmod.event.ConditionHandler.NBT_PRONE_POSE_ACTIVE, packet.pronePose());
            nbt.putBoolean(com.dndmod.dndmod.event.ConditionHandler.NBT_FANGS_VISUAL, packet.fangsRestrained());

            if (living instanceof net.minecraft.world.entity.player.Player p) {
                if (packet.pronePose()) {
                    if (p.getForcedPose() != net.minecraft.world.entity.Pose.SWIMMING) {
                        p.setForcedPose(net.minecraft.world.entity.Pose.SWIMMING);
                        p.refreshDimensions();
                    }
                } else if (p.getForcedPose() == net.minecraft.world.entity.Pose.SWIMMING) {
                    p.setForcedPose(null);
                    p.refreshDimensions();
                }
            }
        }
    }

    public static void handleSyncWorldRules(com.dndmod.dndmod.network.packet.SyncWorldRulesPacket packet) {
        ClientCharacterData.worldGenMode = packet.generationMode();
        ClientCharacterData.isWorldHost = packet.isHost();
        ClientCharacterData.hasPendingRolledPool = packet.hasRolledPool();
        java.util.Arrays.fill(ClientCharacterData.pendingRolledScores, 0);
        java.util.Arrays.fill(ClientCharacterData.pendingRolledDiceFlat, 0);
        if (packet.hasRolledPool()) {
            for (int i = 0; i < Math.min(6, packet.rolledScores().length); i++) {
                ClientCharacterData.pendingRolledScores[i] = packet.rolledScores()[i];
            }
            for (int i = 0; i < Math.min(24, packet.rolledDiceFlat().length); i++) {
                ClientCharacterData.pendingRolledDiceFlat[i] = packet.rolledDiceFlat()[i];
            }
        }
        if (Minecraft.getInstance().screen instanceof com.dndmod.dndmod.client.gui.CharacterCreationScreen ccs) {
            ccs.onWorldRulesSynced();
        }
    }

    public static void handleSyncItemIdCooldown(com.dndmod.dndmod.network.packet.SyncItemIdCooldownPacket packet) {
        ClientModEvents.updateItemIdCooldown(packet.cooldownKey(), packet.expiryGameTime());
    }

    public static void handleSyncIdentifyRollResult(com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket packet) {
        com.dndmod.dndmod.client.gui.ClientIdentifyRollOverlay.show(packet);
    }

    public static void handleSyncFearSource(com.dndmod.dndmod.network.packet.SyncFearSourcePacket packet) {
        ClientInputHandler.updateFearSource(packet.sourceEntityId(), packet.x(), packet.y(), packet.z(), packet.active());
    }

    public static void handleSyncBeastSense(com.dndmod.dndmod.network.packet.SyncBeastSensePacket packet) {
        ClientBeastSenseController.update(
                packet.targetEntityId(), packet.active(),
                packet.targetBlind(), packet.targetDeaf(), packet.targetDarkvision());
    }

    public static void handleSyncMerchantSalePreview(
            com.dndmod.dndmod.network.packet.SyncMerchantSalePreviewPacket packet) {
        ClientMerchantSaleState.update(
                packet.containerId(), packet.previewStack(), packet.blockReason(), packet.remainingBudgetEn());
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
                && mc.player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu mm
                && mm.containerId == packet.containerId()
                && mm instanceof com.dndmod.dndmod.economy.IMerchantMenuAccess access) {
            access.dndmod$setClientPreview(packet.previewStack().copy());
        }
    }

    public static void handleSyncMageHandControl(
            com.dndmod.dndmod.network.packet.SyncMageHandControlPacket packet) {
        ClientMageHandController.update(packet.handEntityId(), packet.controlling());
    }

    public static void handleSyncMisleadBody(
            com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket packet) {
        ClientMisleadController.update(
                packet.bodyEntityId(),
                packet.activeSeamless(),
                packet.controllingInvisible(),
                packet.decoyForward(),
                packet.decoyStrafe(),
                packet.decoyJumping(),
                packet.decoySprinting(),
                packet.decoySneaking()
        );
    }

    public static void handleSyncSoftenedBlock(
            com.dndmod.dndmod.network.packet.SyncSoftenedBlockPacket packet) {
        com.dndmod.dndmod.character.MinorAlchemyManager.applyClientSync(packet.pos(), packet.active());
    }
}
