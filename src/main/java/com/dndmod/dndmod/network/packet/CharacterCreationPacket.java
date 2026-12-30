package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Пакет: клиент → сервер.
 * Отправляется когда игрок завершает создание персонажа.
 * Включает класс, расу, подрасу, имя, характеристики и подкласс (если выбран на 1 уровне).
 */
public record CharacterCreationPacket(
        String className,
        String raceName,
        String subraceName,
        String backgroundName,
        String characterName,
        int[] baseScores,
        String chosenBonusAbility,
        java.util.Collection<String> selectedSkills,
        String subclass,
        String fightingStyle,
        java.util.Collection<String> selectedExpertiseSkills,
        String dragonAncestry,
        java.util.Collection<String> selectedCantrips,
        java.util.Collection<String> selectedSpells,
        int chosenGenMode,
        String selectedArtisanTool
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "character_creation");

    public static final Type<CharacterCreationPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, CharacterCreationPacket> CODEC =
            StreamCodec.of(CharacterCreationPacket::encode, CharacterCreationPacket::decode);

    private static void encode(FriendlyByteBuf buf, CharacterCreationPacket p) {
        buf.writeUtf(p.className);
        buf.writeUtf(p.raceName);
        buf.writeUtf(p.subraceName);
        buf.writeUtf(p.backgroundName);
        buf.writeUtf(p.characterName);
        for (int i = 0; i < AbilityType.COUNT; i++) {
            buf.writeInt(i < p.baseScores.length ? p.baseScores[i] : AbilityScores.MIN_SCORE);
        }
        buf.writeUtf(p.chosenBonusAbility);
        buf.writeCollection(p.selectedSkills, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.subclass);
        buf.writeUtf(p.fightingStyle);
        buf.writeCollection(p.selectedExpertiseSkills, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.dragonAncestry);
        buf.writeCollection(p.selectedCantrips, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.selectedSpells, (b, s) -> b.writeUtf(s));
        buf.writeVarInt(p.chosenGenMode);
        buf.writeUtf(p.selectedArtisanTool != null ? p.selectedArtisanTool : "");
    }

    private static CharacterCreationPacket decode(FriendlyByteBuf buf) {
        String cls = buf.readUtf(64);
        String race = buf.readUtf(64);
        String subrace = buf.readUtf(64);
        String background = buf.readUtf(64);
        String name = buf.readUtf(64);
        int[] scores = new int[AbilityType.COUNT];
        for (int i = 0; i < AbilityType.COUNT; i++) {
            scores[i] = buf.readInt();
        }
        String chosen = buf.readUtf(64);
        java.util.List<String> selected = readCappedList(buf, 16, 64);
        String subclass = buf.readUtf(64);
        String fightingStyle = buf.readUtf(64);
        java.util.List<String> expertise = readCappedList(buf, 16, 64);
        String dragonAncestry = buf.readUtf(64);
        java.util.List<String> selectedCantrips = readCappedList(buf, 16, 64);
        java.util.List<String> selectedSpells = readCappedList(buf, 32, 64);
        int chosenGenMode = buf.readVarInt();
        String selectedArtisanTool = buf.readUtf(64);
        return new CharacterCreationPacket(cls, race, subrace, background, name, scores, chosen, selected, subclass, fightingStyle, expertise, dragonAncestry, selectedCantrips, selectedSpells, chosenGenMode, selectedArtisanTool);
    }

    private static java.util.List<String> readCappedList(FriendlyByteBuf buf, int maxCount, int maxLen) {
        int count = Math.max(0, Math.min(maxCount, buf.readVarInt()));
        java.util.List<String> list = new java.util.ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(buf.readUtf(maxLen));
        }
        return list;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Обработчик на стороне сервера с валидацией. */
    public static void handle(CharacterCreationPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data == null || data.isCharacterCreated()) {
                if (data != null) {
                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                }
                return;
            }

            // --- Валидация ---
            CharacterSubrace subrace = CharacterSubrace.fromId(packet.subraceName());
            // Проверяем что подраса принадлежит расе
            CharacterRace race = CharacterRace.fromId(packet.raceName());
            if (subrace.getParentRace() != race) {
                subrace = CharacterSubrace.getDefaultFor(race);
            }

            // Проверяем мировой режим генерации характеристик (фиксируется хостом на весь мир)
            com.dndmod.dndmod.world.WorldCharacterRulesData rules = player.getServer() != null
                    ? com.dndmod.dndmod.world.WorldCharacterRulesData.get(player.getServer())
                    : null;
            if (rules != null && !rules.isLocked()) {
                if (com.dndmod.dndmod.world.WorldCharacterRulesData.isHostOrOp(player)) {
                    int lockTarget = (packet.chosenGenMode() == com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE)
                            ? com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_DICE
                            : com.dndmod.dndmod.world.WorldCharacterRulesData.MODE_QUOTA;
                    rules.tryLockMode(player, lockTarget);
                } else {
                    com.dndmod.dndmod.world.WorldCharacterRulesData.syncToPlayer(player);
                    return;
                }
            }

            // Проверяем базовые значения в соответствии с выбранным хостом режимом
            int[] scores = packet.baseScores();
            if (rules != null && rules.isDiceMode()) {
                int[] serverPool = rules.getPendingCreationRolls(player.getUUID());
                if (serverPool == null || serverPool.length != AbilityType.COUNT) {
                    com.dndmod.dndmod.world.WorldCharacterRulesData.syncToPlayer(player);
                    return;
                }
                int[] sortedSubmitted = java.util.Arrays.copyOf(scores, AbilityType.COUNT);
                int[] sortedServer = java.util.Arrays.copyOf(serverPool, AbilityType.COUNT);
                java.util.Arrays.sort(sortedSubmitted);
                java.util.Arrays.sort(sortedServer);
                if (!java.util.Arrays.equals(sortedSubmitted, sortedServer)) {
                    com.dndmod.dndmod.world.WorldCharacterRulesData.syncToPlayer(player);
                    return;
                }
            } else {
                int totalSpent = 0;
                for (int i = 0; i < AbilityType.COUNT; i++) {
                    if (scores[i] < AbilityScores.MIN_SCORE) scores[i] = AbilityScores.MIN_SCORE;
                    if (scores[i] > AbilityScores.MAX_SCORE) scores[i] = AbilityScores.MAX_SCORE;
                    totalSpent += (scores[i] - AbilityScores.MIN_SCORE);
                }
                if (totalSpent > AbilityScores.POINTS_TO_DISTRIBUTE) {
                    // Сбрасываем к дефолту если читерство
                    for (int i = 0; i < AbilityType.COUNT; i++) scores[i] = AbilityScores.MIN_SCORE;
                }
            }

            // Проверяем выбор бонуса (+1 к двум разным характеристикам кроме ХАР для Полуэльфа)
            String chosenBonus = "";
            if (subrace.hasPlayerChoice()) {
                int maxChoices = subrace.getPlayerChoiceCount();
                java.util.Set<String> validIds = new java.util.LinkedHashSet<>();
                String rawChosen = packet.chosenBonusAbility();
                if (rawChosen != null && !rawChosen.isEmpty()) {
                    for (String part : rawChosen.split(",")) {
                        if (validIds.size() >= maxChoices) break;
                        String trimmed = part.trim();
                        if (trimmed.isEmpty()) continue;
                        AbilityType chosenType = AbilityType.fromId(trimmed);
                        if (chosenType != null && subrace.canChoose(chosenType)) {
                            validIds.add(chosenType.getId());
                        }
                    }
                }
                chosenBonus = String.join(",", validIds);
            }

            // --- Применяем ---
            CharacterClass cls = CharacterClass.fromId(packet.className());
            data.setCharacterClass(cls);
            data.setCharacterRace(race);
            data.setCharacterSubrace(subrace);
            String cleanName = packet.characterName() != null ? packet.characterName().trim() : "";
            if (cleanName.length() > 32) {
                cleanName = cleanName.substring(0, 32);
            }
            data.setCharacterName(cleanName);
            data.getAbilityScores().setBaseArray(scores);
            data.getAbilityScores().setChosenBonusAbility(chosenBonus);

            // Подкласс на 1 уровне выбирается только для Жреца, Чародея и Колдуна
            String validSubclass = (cls == CharacterClass.CLERIC || cls == CharacterClass.SORCERER || cls == CharacterClass.WARLOCK)
                    && packet.subclass() != null ? packet.subclass() : "";
            data.setCharacterSubclass(validSubclass);
            if (data.getCharacterClass() == CharacterClass.WARRIOR) {
                data.setFightingStyle(FightingStyle.fromId(packet.fightingStyle()));
            } else {
                data.setFightingStyle(FightingStyle.NONE);
            }
            if (data.getCharacterRace() == CharacterRace.DRAGONBORN || (data.getCharacterClass() == CharacterClass.SORCERER && com.dndmod.dndmod.character.SubclassIdentifiers.DRACONIC_BLOODLINE.equals(data.getCharacterSubclass()))) {
                data.setDragonAncestry(packet.dragonAncestry());
            } else {
                data.setDragonAncestry("");
            }

            CharacterBackground background = CharacterBackground.fromId(packet.backgroundName());
            data.setCharacterBackground(background);

            data.getSkillProficiencies().clear();
            data.getSkillProficiencies().add(background.getSkill1());
            data.getSkillProficiencies().add(background.getSkill2());
            data.getSkillProficiencies().addAll(subrace.getFixedRacialSkills());
            data.getSkillProficiencies().addAll(data.getCharacterClass().getSavingThrows());
            data.getSkillProficiencies().addAll(data.getCharacterClass().getFixedSkills());
            int maxSkillChoices = data.getCharacterClass().getSkillChoiceCount()
                    + (subrace == CharacterSubrace.HALF_ELF_DEFAULT ? 2 : 0)
                    + (cls == CharacterClass.CLERIC && SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(validSubclass) ? 2 : 0)
                    + (cls == CharacterClass.CLERIC && SubclassIdentifiers.NATURE_DOMAIN.equals(validSubclass) ? 1 : 0);
            int addedSkills = 0;
            for (String sId : packet.selectedSkills()) {
                if (addedSkills >= maxSkillChoices) break;
                Skill s = Skill.fromId(sId);
                if (s != null && !s.isSavingThrow() && data.getSkillProficiencies().add(s)) {
                    addedSkills++;
                }
            }

            data.getExpertiseSkills().clear();
            if (data.getCharacterClass() == CharacterClass.ROGUE || (data.getCharacterClass() == CharacterClass.CLERIC && com.dndmod.dndmod.character.SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(data.getCharacterSubclass()))) {
                int maxExp = (cls == CharacterClass.CLERIC && SubclassIdentifiers.KNOWLEDGE_DOMAIN.equals(validSubclass))
                        ? 2
                        : ClassFeatureRegistry.getExpectedExpertiseCount(data.getCharacterClass(), 1);
                int addedExp = 0;
                for (String sId : packet.selectedExpertiseSkills()) {
                    if (addedExp >= maxExp) break;
                    Skill s = Skill.fromId(sId);
                    if (s != null && data.getSkillProficiencies().contains(s) && !s.isSavingThrow() && data.getExpertiseSkills().add(s)) {
                        addedExp++;
                    }
                }
            }

            int cantripQuota = SpellSelectionRules.getKnownCantripsQuota(cls, validSubclass, 1)
                    + (subrace == CharacterSubrace.HIGH_ELF ? 1 : 0)
                    + (cls == CharacterClass.CLERIC && (SubclassIdentifiers.NATURE_DOMAIN.equals(validSubclass)
                    || SubclassIdentifiers.LIGHT_DOMAIN.equals(validSubclass)) ? 1 : 0);
            java.util.List<String> validCantrips = new java.util.ArrayList<>();
            for (String cId : packet.selectedCantrips()) {
                if (validCantrips.size() >= cantripQuota) break;
                var sp = com.dndmod.dndmod.spell.SpellRegistry.getSpell(cId);
                if (sp != null && SpellSelectionRules.isCantrip(sp) && !validCantrips.contains(cId)) {
                    validCantrips.add(cId);
                }
            }
            data.setKnownCantrips(validCantrips);

            int spellQuota = SpellSelectionRules.getKnownSpellsQuota(cls, validSubclass, 1);
            java.util.List<String> validSpells = new java.util.ArrayList<>();
            if (spellQuota > 0) {
                for (String spId : packet.selectedSpells()) {
                    if (validSpells.size() >= spellQuota) break;
                    var sp = com.dndmod.dndmod.spell.SpellRegistry.getSpell(spId);
                    if (sp != null && sp.getLevel() == 1 && !validSpells.contains(spId)) {
                        validSpells.add(spId);
                    }
                }
            }
            data.setKnownSpells(validSpells);
            data.getChosenMetamagic().clear();
            data.getArtisanTools().clear();
            if (data.getCharacterBackground().grantsArtisanToolChoice()) {
                ArtisanTool chosenTool = ArtisanTool.fromId(packet.selectedArtisanTool());
                if (chosenTool != null) {
                    data.addArtisanTool(chosenTool);
                }
            }

            data.setCharacterCreated(true);
            data.setAppliedASICount(0);
            data.getAsiHistory().clear();
            data.getRolledHpRolls().clear();
            data.restoreAllSpellSlots();
            com.dndmod.dndmod.character.RacialTraitsHelper.clearRacialInnateCooldowns(player);
            com.dndmod.dndmod.event.ExhaustionManager.resetTracking(player);
            if (rules != null) {
                rules.clearPendingRolls(player.getUUID());
                com.dndmod.dndmod.world.WorldCharacterRulesData.syncToPlayer(player);
            }

            net.minecraft.nbt.CompoundTag pTag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            pTag.putBoolean("SecondWindUsed", false);
            pTag.putBoolean("ActionSurgeUsed", false);
            pTag.putBoolean("IndomitableUsed", false);
            pTag.putBoolean("LayOnHandsUsed", false);
            pTag.putBoolean("DragonBreathUsed", false);
            // BUGFIX: Фикс бага сохранения неактуальных предметов хотбаров и метамагии при создании нового персонажа
            // ПРИЧИНА: Сохраненные макеты хотбаров DndHotbarAction, DndHotbarBonus, DndHotbarNormal не очищались при CharacterCreation,
            // а TidesOfChaos/ActiveMetamagic чистились не в том NBT-хранилище (PlayerPersisted вместо root).
            pTag.remove("DndHotbarAction");
            pTag.remove("DndHotbarBonus");
            pTag.remove("DndHotbarNormal");
            pTag.remove("DndActiveHotbarLayout");

            net.minecraft.nbt.CompoundTag rootTag = player.getPersistentData();
            rootTag.putBoolean("TidesOfChaosUsed", false);
            rootTag.remove("TidesOfChaosActive");
            rootTag.remove("ActiveMetamagic");
            rootTag.remove("ActiveMetamagicExpiryTick");
            rootTag.putInt("DndLayout1Cooldown", 0);
            rootTag.putInt("DndLayout2Cooldown", 0);
            rootTag.putInt("DndReactionCooldown", 0);

            if (player instanceof ServerPlayer serverPlayer) {
                com.dndmod.dndmod.character.ClassFeatureMechanicsManager.clearWeaponBond(serverPlayer);
                com.dndmod.dndmod.character.ClassFeatureMechanicsManager.clearSuspendedMindlessRage(serverPlayer);
                com.dndmod.dndmod.spell.BeastSenseManager.stopBeastSense(serverPlayer, false);
                com.dndmod.dndmod.spell.MageHandManager.dismissHand(serverPlayer);
                com.dndmod.dndmod.spell.custom.CustomAbilityResourceManager.clearAll(serverPlayer);
                com.dndmod.dndmod.event.ModEvents.applyRacialModifiers(serverPlayer, data);
                PacketDistributor.sendToPlayer(serverPlayer, SyncCharacterPacket.from(data));
                PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket("", 0));
                PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(0, 0, 0, 0));
                if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURAL_EXPLORER)) {
                    com.dndmod.dndmod.event.ModEvents.updateExploredChunk(serverPlayer, serverPlayer.chunkPosition().x, serverPlayer.chunkPosition().z);
                }
                com.dndmod.dndmod.event.ModEvents.syncExploredChunks(serverPlayer);
                com.dndmod.dndmod.event.ModEvents.unlockTutorial(serverPlayer, "class", false);
                com.dndmod.dndmod.event.ModEvents.unlockTutorial(serverPlayer, "races", false);
                if (packet.subclass() != null && !packet.subclass().isEmpty()) {
                    com.dndmod.dndmod.event.ModEvents.unlockTutorial(serverPlayer, "subclass", true);
                }
            }
        });
    }
}
