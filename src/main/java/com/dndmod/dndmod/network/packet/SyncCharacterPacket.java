package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.character.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Пакет: сервер → клиент.
 * Синхронизирует все данные персонажа включая характеристики и подкласс.
 */
public record SyncCharacterPacket(
        boolean characterCreated,
        String className,
        String raceName,
        String subraceName,
        String characterName,
        int[] baseScores,
        String chosenBonusAbility,
        int xp,
        int level,
        java.util.Collection<java.util.UUID> successAnalyses,
        java.util.Collection<java.util.UUID> failAnalyses,
        String backgroundName,
        java.util.Collection<String> skillProficiencies,
        int appliedASICount,
        String subclass,
        String fightingStyle,
        String fightingStyle2,
        java.util.Collection<String> expertiseSkills,
        String dragonAncestry,
        String subclassOption,
        java.util.Collection<String> feats,
        java.util.Collection<String> eldritchInvocations,
        java.util.Collection<String> chosenMetamagic,
        java.util.Collection<String> knownCantrips,
        java.util.Collection<String> knownSpells,
        int[] currentSpellSlots,
        int classResourceCharges,
        int shortRestsTaken,
        boolean isSitting,
        int bardicInspirationDice,
        int combatInspirationDice,
        String fiendishResilienceType,
        int thirdEyeState,
        int[] portentRolls,
        java.util.Collection<String> reactionPriorityOrder,
        java.util.Collection<String> disabledReactions,
        int[] rolledHpRolls,
        java.util.Collection<String> knownLoreItems,
        java.util.Collection<String> artisanTools,
        java.util.Collection<String> discoveredConjurationItems,
        int pendingHpRollLevel,
        int pendingHpRollValue
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sync_character");

    public static final Type<SyncCharacterPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCharacterPacket> CODEC =
            StreamCodec.of(SyncCharacterPacket::encode, SyncCharacterPacket::decode);

    public static SyncCharacterPacket from(CharacterData data) {
        java.util.List<String> skills = new java.util.ArrayList<>();
        for (Skill s : data.getSkillProficiencies()) {
            skills.add(s.getId());
        }
        java.util.List<String> expertise = new java.util.ArrayList<>();
        for (Skill s : data.getExpertiseSkills()) {
            expertise.add(s.getId());
        }
        int[] portents = new int[data.getPortentRolls().size()];
        for (int i = 0; i < portents.length; i++) {
            portents[i] = data.getPortentRolls().get(i);
        }
        int[] hpRolls = new int[data.getRolledHpRolls().size()];
        for (int i = 0; i < hpRolls.length; i++) {
            hpRolls[i] = data.getRolledHpRolls().get(i);
        }
        java.util.List<String> toolIds = new java.util.ArrayList<>();
        for (ArtisanTool t : data.getArtisanTools()) {
            toolIds.add(t.getId());
        }
        return new SyncCharacterPacket(
                data.isCharacterCreated(),
                data.getCharacterClass().getId(),
                data.getCharacterRace().getId(),
                data.getCharacterSubrace().getId(),
                data.getCharacterName(),
                data.getAbilityScores().getBaseArray(),
                data.getAbilityScores().getChosenBonusAbility(),
                data.getXp(),
                data.getLevel(),
                new java.util.ArrayList<>(data.getSuccessfulAnalyses()),
                new java.util.ArrayList<>(data.getFailedAnalyses()),
                data.getCharacterBackground().getId(),
                skills,
                data.getAppliedASICount(),
                data.getCharacterSubclass(),
                data.getFightingStyle().getId(),
                data.getFightingStyle2().getId(),
                expertise,
                data.getDragonAncestry(),
                data.getSubclassOption(),
                data.getFeats(),
                data.getEldritchInvocations(),
                data.getChosenMetamagic(),
                data.getKnownCantrips(),
                data.getKnownSpells(),
                data.getCurrentSpellSlots(),
                data.getClassResourceCharges(),
                data.getShortRestsTaken(),
                data.isSitting(),
                data.getBardicInspirationDice(),
                data.getCombatInspirationDice(),
                data.getFiendishResilienceType(),
                data.getThirdEyeState(),
                portents,
                new java.util.ArrayList<>(data.getReactionPriorityOrder()),
                new java.util.ArrayList<>(data.getDisabledReactions()),
                hpRolls,
                new java.util.ArrayList<>(data.getKnownLoreItems()),
                toolIds,
                new java.util.ArrayList<>(data.getDiscoveredConjurationItems()),
                data.getPendingHpRollLevel(),
                data.getPendingHpRollValue()
        );
    }

    private static void encode(FriendlyByteBuf buf, SyncCharacterPacket p) {
        buf.writeBoolean(p.characterCreated);
        buf.writeUtf(p.className);
        buf.writeUtf(p.raceName);
        buf.writeUtf(p.subraceName);
        buf.writeUtf(p.characterName);
        for (int i = 0; i < AbilityType.COUNT; i++) {
            buf.writeInt(i < p.baseScores.length ? p.baseScores[i] : AbilityScores.MIN_SCORE);
        }
        buf.writeUtf(p.chosenBonusAbility);
        buf.writeInt(p.xp);
        buf.writeInt(p.level);
        buf.writeCollection(p.successAnalyses, (b, uuid) -> b.writeUUID(uuid));
        buf.writeCollection(p.failAnalyses, (b, uuid) -> b.writeUUID(uuid));
        buf.writeUtf(p.backgroundName);
        buf.writeCollection(p.skillProficiencies, (b, s) -> b.writeUtf(s));
        buf.writeInt(p.appliedASICount);
        buf.writeUtf(p.subclass);
        buf.writeUtf(p.fightingStyle);
        buf.writeUtf(p.fightingStyle2);
        buf.writeCollection(p.expertiseSkills, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.dragonAncestry);
        buf.writeUtf(p.subclassOption);
        buf.writeCollection(p.feats, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.eldritchInvocations, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.chosenMetamagic, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.knownCantrips, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.knownSpells, (b, s) -> b.writeUtf(s));
        for (int i = 0; i < 6; i++) {
            buf.writeInt(p.currentSpellSlots.length > i ? p.currentSpellSlots[i] : 0);
        }
        buf.writeInt(p.classResourceCharges);
        buf.writeInt(p.shortRestsTaken);
        buf.writeBoolean(p.isSitting);
        buf.writeInt(p.bardicInspirationDice);
        buf.writeInt(p.combatInspirationDice);
        buf.writeUtf(p.fiendishResilienceType);
        buf.writeInt(p.thirdEyeState);
        buf.writeInt(p.portentRolls.length);
        for (int r : p.portentRolls) {
            buf.writeInt(r);
        }
        buf.writeCollection(p.reactionPriorityOrder, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.disabledReactions, (b, s) -> b.writeUtf(s));
        buf.writeInt(p.rolledHpRolls.length);
        for (int r : p.rolledHpRolls) {
            buf.writeInt(r);
        }
        buf.writeCollection(p.knownLoreItems, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.artisanTools, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.discoveredConjurationItems, (b, s) -> b.writeUtf(s));
        buf.writeInt(p.pendingHpRollLevel);
        buf.writeInt(p.pendingHpRollValue);
    }

    private static SyncCharacterPacket decode(FriendlyByteBuf buf) {
        boolean created = buf.readBoolean();
        String cls = buf.readUtf();
        String race = buf.readUtf();
        String subrace = buf.readUtf();
        String name = buf.readUtf();
        int[] scores = new int[AbilityType.COUNT];
        for (int i = 0; i < AbilityType.COUNT; i++) {
            scores[i] = buf.readInt();
        }
        String chosen = buf.readUtf();
        int xp = buf.readInt();
        int level = buf.readInt();
        java.util.List<java.util.UUID> successList = buf.readCollection(java.util.ArrayList::new, b -> b.readUUID());
        java.util.List<java.util.UUID> failList = buf.readCollection(java.util.ArrayList::new, b -> b.readUUID());
        String background = buf.readUtf();
        java.util.List<String> skills = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        int appliedASI = buf.readInt();
        String subclass = buf.readUtf();
        String fightingStyle = buf.readUtf();
        String fightingStyle2 = buf.readUtf();
        java.util.List<String> expertise = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        String dragonAncestry = buf.readUtf();
        String subclassOption = buf.readUtf();
        java.util.List<String> feats = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> eldritchInvocations = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> chosenMetamagic = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> knownCantrips = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> knownSpells = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        int[] spellSlots = new int[6];
        for (int i = 0; i < 6; i++) {
            spellSlots[i] = buf.readInt();
        }
        int classResourceCharges = buf.readInt();
        int shortRestsTaken = buf.readInt();
        boolean isSitting = buf.readBoolean();
        int bardicInspirationDice = buf.readInt();
        int combatInspirationDice = buf.readInt();
        String fiendishResilienceType = buf.readUtf();
        int thirdEyeState = buf.readInt();
        int len = buf.readInt();
        int[] portentRolls = new int[len];
        for (int i = 0; i < len; i++) {
            portentRolls[i] = buf.readInt();
        }
        java.util.List<String> reactionPriorityOrder = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> disabledReactions = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        int hpLen = Math.max(0, Math.min(32, buf.readInt()));
        int[] rolledHpRolls = new int[hpLen];
        for (int i = 0; i < hpLen; i++) {
            rolledHpRolls[i] = buf.readInt();
        }
        java.util.List<String> knownLoreItems = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> artisanTools = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        java.util.List<String> discoveredConjurationItems = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        int pendingHpRollLevel = buf.readInt();
        int pendingHpRollValue = buf.readInt();
        return new SyncCharacterPacket(created, cls, race, subrace, name, scores, chosen, xp, level, successList, failList, background, skills, appliedASI, subclass, fightingStyle, fightingStyle2, expertise, dragonAncestry, subclassOption, feats, eldritchInvocations, chosenMetamagic, knownCantrips, knownSpells, spellSlots, classResourceCharges, shortRestsTaken, isSitting, bardicInspirationDice, combatInspirationDice, fiendishResilienceType, thirdEyeState, portentRolls, reactionPriorityOrder, disabledReactions, rolledHpRolls, knownLoreItems, artisanTools, discoveredConjurationItems, pendingHpRollLevel, pendingHpRollValue);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Обработчик на стороне клиента */
    public static void handle(SyncCharacterPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
