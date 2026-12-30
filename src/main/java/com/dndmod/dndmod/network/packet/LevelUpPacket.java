package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Пакет: клиент → сервер.
 * Запрос на повышение уровня с передачей выбранных очков ASI (если есть) и выбранного подкласса (если есть).
 */
public record LevelUpPacket(
        int[] newBaseScores,
        String subclass,
        String fightingStyle,
        String chosenFeat,
        java.util.Collection<String> chosenExpertise,
        java.util.Collection<String> chosenSkills,
        String subclassOption,
        java.util.Collection<String> chosenSpells,
        java.util.Collection<String> chosenInvocations,
        String replacedInvocation,
        String replacementInvocation,
        java.util.Collection<String> chosenCantrips,
        String replacedSpell,
        String replacementSpell,
        java.util.Collection<String> chosenMetamagic,
        String chosenArtisanTool
) implements CustomPacketPayload {

    public LevelUpPacket(int[] newBaseScores, String subclass, String fightingStyle, String chosenFeat,
                          java.util.Collection<String> chosenExpertise, java.util.Collection<String> chosenSkills,
                          String subclassOption, java.util.Collection<String> chosenSpells,
                          java.util.Collection<String> chosenInvocations, String replacedInvocation,
                          String replacementInvocation, java.util.Collection<String> chosenCantrips,
                          String replacedSpell, String replacementSpell, java.util.Collection<String> chosenMetamagic) {
        this(newBaseScores, subclass, fightingStyle, chosenFeat, chosenExpertise, chosenSkills, subclassOption, chosenSpells,
                chosenInvocations, replacedInvocation, replacementInvocation, chosenCantrips, replacedSpell, replacementSpell, chosenMetamagic, "");
    }

    public LevelUpPacket(int[] newBaseScores, String subclass, String fightingStyle) {
        this(newBaseScores, subclass, fightingStyle, "none", java.util.Collections.emptyList(), java.util.Collections.emptyList(), "none", java.util.Collections.emptyList(), java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList());
    }

    public LevelUpPacket(int[] newBaseScores, String subclass, String fightingStyle, String chosenFeat) {
        this(newBaseScores, subclass, fightingStyle, chosenFeat, java.util.Collections.emptyList(), java.util.Collections.emptyList(), "none", java.util.Collections.emptyList(), java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList());
    }

    public LevelUpPacket(int[] newBaseScores, String subclass, String fightingStyle, String chosenFeat, java.util.Collection<String> chosenExpertise) {
        this(newBaseScores, subclass, fightingStyle, chosenFeat, chosenExpertise, java.util.Collections.emptyList(), "none", java.util.Collections.emptyList(), java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList());
    }

    public LevelUpPacket(int[] newBaseScores, String subclass, String fightingStyle, String chosenFeat,
                          java.util.Collection<String> chosenExpertise, java.util.Collection<String> chosenSkills,
                          String subclassOption, java.util.Collection<String> chosenSpells) {
        this(newBaseScores, subclass, fightingStyle, chosenFeat, chosenExpertise, chosenSkills, subclassOption, chosenSpells, java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList(), "none", "none", java.util.Collections.emptyList());
    }

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "level_up");
    public static final Type<LevelUpPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, LevelUpPacket> CODEC =
            StreamCodec.of(LevelUpPacket::encode, LevelUpPacket::decode);

    private static void encode(FriendlyByteBuf buf, LevelUpPacket p) {
        buf.writeInt(p.newBaseScores.length);
        for (int score : p.newBaseScores) {
            buf.writeInt(score);
        }
        buf.writeUtf(p.subclass);
        buf.writeUtf(p.fightingStyle);
        buf.writeUtf(p.chosenFeat);
        buf.writeCollection(p.chosenExpertise, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.chosenSkills, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.subclassOption);
        buf.writeCollection(p.chosenSpells, (b, s) -> b.writeUtf(s));
        buf.writeCollection(p.chosenInvocations, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.replacedInvocation);
        buf.writeUtf(p.replacementInvocation);
        buf.writeCollection(p.chosenCantrips, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.replacedSpell);
        buf.writeUtf(p.replacementSpell);
        buf.writeCollection(p.chosenMetamagic, (b, s) -> b.writeUtf(s));
        buf.writeUtf(p.chosenArtisanTool != null ? p.chosenArtisanTool : "");
    }

    private static LevelUpPacket decode(FriendlyByteBuf buf) {
        int len = buf.readInt();
        if (len < 0 || len > AbilityType.COUNT) {
            throw new IllegalArgumentException("Invalid base scores length: " + len);
        }
        int[] scores = new int[len];
        for (int i = 0; i < len; i++) {
            scores[i] = buf.readInt();
        }
        String subclass = buf.readUtf(64);
        String fightingStyle = buf.readUtf(64);
        String chosenFeat = buf.readUtf(64);
        java.util.List<String> chosenExpertise = readCappedStringList(buf, 32, 64);
        java.util.List<String> chosenSkills = readCappedStringList(buf, 32, 64);
        String subclassOption = buf.readUtf(64);
        java.util.List<String> chosenSpells = readCappedStringList(buf, 64, 64);
        java.util.List<String> chosenInvocations = readCappedStringList(buf, 32, 64);
        String replacedInvocation = buf.readUtf(64);
        String replacementInvocation = buf.readUtf(64);
        java.util.List<String> chosenCantrips = readCappedStringList(buf, 32, 64);
        String replacedSpell = buf.readUtf(64);
        String replacementSpell = buf.readUtf(64);
        java.util.List<String> chosenMetamagic = readCappedStringList(buf, 32, 64);
        String chosenArtisanTool = buf.readUtf(64);
        return new LevelUpPacket(scores, subclass, fightingStyle, chosenFeat, chosenExpertise, chosenSkills, subclassOption, chosenSpells, chosenInvocations, replacedInvocation, replacementInvocation, chosenCantrips, replacedSpell, replacementSpell, chosenMetamagic, chosenArtisanTool);
    }

    private static java.util.List<String> readCappedStringList(FriendlyByteBuf buf, int maxCount, int maxStrLen) {
        int count = Math.max(0, Math.min(maxCount, buf.readVarInt()));
        java.util.List<String> list = new java.util.ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(buf.readUtf(maxStrLen));
        }
        return list;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LevelUpPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player instanceof ServerPlayer sp)) return;

            CharacterData data = CharacterCapability.getCharacterData(sp);

            String activeShape = sp.getPersistentData().getString("ActiveWildShape");
            if (!activeShape.isEmpty()) {
                com.dndmod.dndmod.event.ModEvents.sendNotification(sp, "message.dndmod.cannot_levelup_in_wild_shape", "");
                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                return;
            }

            double x = sp.getX();
            double y = sp.getY();
            double z = sp.getZ();
            net.minecraft.world.phys.AABB checkArea = new net.minecraft.world.phys.AABB(x - 8.0, y - 5.0, z - 8.0, x + 8.0, y + 5.0, z + 8.0);
            java.util.List<net.minecraft.world.entity.monster.Monster> monsters = sp.level().getEntitiesOfClass(
                net.minecraft.world.entity.monster.Monster.class,
                checkArea,
                (monster) -> monster.isPreventingPlayerRest(sp)
            );
            if (!monsters.isEmpty()) {
                com.dndmod.dndmod.event.ModEvents.sendNotification(sp, "message.dndmod.levelup_monsters_nearby", "");
                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                return;
            }

            // Валидация: персонаж создан, уровень < MAX_LEVEL и достаточно XP для следующего уровня
            if (!data.isCharacterCreated() || data.getLevel() >= LevelSystem.MAX_LEVEL
                    || !LevelSystem.canLevelUp(data.getLevel(), data.getXp())) {
                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                return;
            }

            int nextLevel = data.getLevel() + 1;
            boolean nextLevelHasASI = ClassFeatureRegistry.getFeaturesForLevel(data.getCharacterClass(), nextLevel)
                    .stream()
                    .anyMatch(f -> f.getType() == ClassFeatureType.ABILITY_SCORE_IMPROVEMENT);

            if (nextLevelHasASI) {
                if (!LevelUpValidator.validateAndApplyASI(sp, data, packet.newBaseScores(), packet.chosenFeat(), packet.chosenExpertise(), nextLevel)) {
                    PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                    return;
                }
            } else {
                LevelUpValidator.applyExpertise(data, packet.chosenExpertise(), nextLevel);
            }

            // Применяем подкласс, если пришел в пакете
            if (packet.subclass() != null && !packet.subclass().isEmpty() && data.getCharacterSubclass().isEmpty()) {
                data.setCharacterSubclass(packet.subclass());
                com.dndmod.dndmod.event.ModEvents.unlockTutorial(sp, "subclass", true);
            }

            if (nextLevel == 3 && data.getCharacterClass() == CharacterClass.WARRIOR
                    && SubclassIdentifiers.BATTLE_MASTER.equals(data.getCharacterSubclass())) {
                ArtisanTool chosenTool = ArtisanTool.fromId(packet.chosenArtisanTool());
                if (chosenTool != null) {
                    data.addArtisanTool(chosenTool);
                }
            }

            if (packet.subclassOption() != null && !packet.subclassOption().isEmpty() && !packet.subclassOption().equals("none")) {
                data.setSubclassOption(packet.subclassOption());
            }

            // Применяем боевой стиль, если пришел в пакете
            if (packet.fightingStyle() != null && !packet.fightingStyle().isEmpty() && !packet.fightingStyle().equals("none")) {
                if (data.getCharacterClass() == CharacterClass.WARRIOR || data.getCharacterClass() == CharacterClass.PALADIN || data.getCharacterClass() == CharacterClass.RANGER) {
                    boolean nextLevelHasAdditionalStyle = ClassFeatureRegistry.getFeaturesForLevel(data.getCharacterClass(), nextLevel, data.getCharacterSubclass())
                            .stream()
                            .anyMatch(f -> f.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE);
                    boolean nextLevelHasFightingStyle = ClassFeatureRegistry.getFeaturesForLevel(data.getCharacterClass(), nextLevel)
                            .stream()
                            .anyMatch(f -> f.getType() == ClassFeatureType.FIGHTING_STYLE);
                    if (nextLevelHasAdditionalStyle) {
                        data.setFightingStyle2(FightingStyle.fromId(packet.fightingStyle()));
                    } else if (nextLevelHasFightingStyle || nextLevelHasASI || data.getFightingStyle() == FightingStyle.NONE) {
                        data.setFightingStyle(FightingStyle.fromId(packet.fightingStyle()));
                    }
                }
            }

            if (packet.chosenSkills() != null && !packet.chosenSkills().isEmpty()) {
                String sub = (packet.subclass() != null && !packet.subclass().isEmpty()) ? packet.subclass() : data.getCharacterSubclass();
                if (nextLevel == 3 && com.dndmod.dndmod.character.SubclassIdentifiers.COLLEGE_OF_LORE.equals(sub)) {
                    int count = 0;
                    for (String sId : packet.chosenSkills()) {
                        Skill skill = Skill.fromId(sId);
                        if (skill != null && !skill.isSavingThrow() && !data.hasProficiency(skill)) {
                            data.getSkillProficiencies().add(skill);
                            count++;
                            if (count >= 3) break;
                        }
                    }
                } else if (nextLevel == 6
                        && data.getCharacterClass() == CharacterClass.BARBARIAN
                        && SubclassIdentifiers.TOTEM_WARRIOR.equals(sub)
                        && "aspect_tiger".equals(packet.subclassOption())) {
                    java.util.Set<Skill> tigerPool = java.util.Set.of(
                            Skill.ACROBATICS, Skill.ATHLETICS, Skill.SURVIVAL, Skill.STEALTH);
                    int count = 0;
                    for (String sId : packet.chosenSkills()) {
                        Skill skill = Skill.fromId(sId);
                        if (skill != null && tigerPool.contains(skill) && !data.hasProficiency(skill)) {
                            data.getSkillProficiencies().add(skill);
                            count++;
                            if (count >= 2) break;
                        }
                    }
                }
            }
            if (packet.chosenCantrips() != null) {
                for (String c : packet.chosenCantrips()) {
                    if (c != null && !c.isEmpty() && !c.equals("none") && !data.getKnownCantrips().contains(c)) {
                        data.getKnownCantrips().add(c);
                    }
                }
            }

            if (packet.replacedSpell() != null && !packet.replacedSpell().isEmpty() && !packet.replacedSpell().equals("none")) {
                data.getKnownSpells().remove(packet.replacedSpell());
            }

            if (packet.replacementSpell() != null && !packet.replacementSpell().isEmpty() && !packet.replacementSpell().equals("none")) {
                if (!data.getKnownSpells().contains(packet.replacementSpell())) {
                    data.getKnownSpells().add(packet.replacementSpell());
                }
            }

            if (packet.chosenSpells() != null) {
                String subForSpells = (packet.subclass() != null && !packet.subclass().isEmpty()) ? packet.subclass() : data.getCharacterSubclass();
                boolean isLoreSecrets = (data.getCharacterClass() == CharacterClass.BARD
                        && nextLevel == 6
                        && SubclassIdentifiers.COLLEGE_OF_LORE.equals(subForSpells));
                int secretsAdded = 0;
                for (String s : packet.chosenSpells()) {
                    if (s == null || s.isEmpty() || s.equals("none")) continue;
                    com.dndmod.dndmod.spell.Spell spObj = com.dndmod.dndmod.spell.SpellRegistry.getSpell(s);
                    if (isLoreSecrets) {
                        if (secretsAdded >= 2 || spObj == null || spObj instanceof com.dndmod.dndmod.spell.FeatureSpell) continue;
                        if (spObj instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && (dd.isFeatureLike() || dd.isPassiveFeature())) continue;
                        if (spObj.getLevel() < 0 || spObj.getLevel() > 3) continue;
                        var allowed = spObj.getAllowedClasses();
                        if (allowed == null || allowed.isEmpty()
                                || (allowed.size() == 1 && allowed.contains(CharacterClass.PALADIN))) {
                            continue;
                        }
                        if (spObj.getLevel() == 0) {
                            if (!data.getKnownCantrips().contains(s)) {
                                data.getKnownCantrips().add(s);
                                secretsAdded++;
                            }
                        } else {
                            if (!data.getKnownSpells().contains(s)) {
                                data.getKnownSpells().add(s);
                                secretsAdded++;
                            }
                        }
                    } else if (spObj != null && spObj.getLevel() == 0) {
                        // БАГФИКС: Ранее заговоры (уровень 0), переданные в chosenSpells, ошибочно добавлялись в knownSpells вместо knownCantrips.
                        if (!data.getKnownCantrips().contains(s)) {
                            data.getKnownCantrips().add(s);
                        }
                    } else if (!data.getKnownSpells().contains(s)) {
                        data.getKnownSpells().add(s);
                    }
                }
            }

            if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK) {
                if (nextLevel == 2 || nextLevel == 5 || nextLevel == 7 || nextLevel == 9) {
                    if (packet.replacedInvocation() != null && !packet.replacedInvocation().equals("none") && !packet.replacedInvocation().isEmpty()) {
                        data.getEldritchInvocations().remove(packet.replacedInvocation());
                    }
                    if (packet.replacementInvocation() != null && !packet.replacementInvocation().equals("none") && !packet.replacementInvocation().isEmpty()) {
                        data.getEldritchInvocations().add(packet.replacementInvocation());
                    }
                    if (packet.chosenInvocations() != null) {
                        for (String inv : packet.chosenInvocations()) {
                            if (inv != null && !inv.equals("none") && !inv.isEmpty()) {
                                data.getEldritchInvocations().add(inv);
                            }
                        }
                    }
                }
            }

            if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.SORCERER && nextLevel >= 3) {
                for (com.dndmod.dndmod.spell.MetamagicRegistry.MetamagicInfo meta : com.dndmod.dndmod.spell.MetamagicRegistry.getAll()) {
                    data.getChosenMetamagic().add(meta.id());
                }
            }

            // Перевёртыш (Школа Преобразования, 10 ур.): автоматически добавляем Превращение в книгу заклинаний.
            if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD
                    && SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION.equals(data.getCharacterSubclass())
                    && nextLevel >= 10
                    && !data.getKnownSpells().contains("polymorph")) {
                data.getKnownSpells().add("polymorph");
            }

            // Если в мире выбран режим «Кубы», при повышении на уровень >= 2 бросаем кость хитов класса.
            if (nextLevel >= 2 && sp.getServer() != null) {
                com.dndmod.dndmod.world.WorldCharacterRulesData rules = com.dndmod.dndmod.world.WorldCharacterRulesData.get(sp.getServer());
                if (rules.isDiceMode()) {
                    int hitDie = CharacterRules.getHitDieSize(data.getCharacterClass());
                    int rolled;
                    if (data.getPendingHpRollLevel() == nextLevel && data.getPendingHpRollValue() > 0) {
                        rolled = data.getPendingHpRollValue();
                        data.clearPendingHpRoll();
                    } else {
                        rolled = com.dndmod.dndmod.weapon.WeaponManager.roll(hitDie);
                    }
                    data.recordRolledHpForLevel(nextLevel, rolled);
                    int conMod = data.getAbilityModifier(AbilityType.CONSTITUTION);
                    int gained = Math.max(1, rolled + conMod);
                    String modPart = conMod >= 0 ? (" + " + conMod) : (" - " + Math.abs(conMod));
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                            "[Уровень] Повышение до " + nextLevel + " ур.: бросок ХП d" + hitDie
                                    + " = " + rolled + modPart + " (CON) = +" + gained + " HP",
                            sp
                    );
                }
            }

            data.setLevel(nextLevel);
            data.restoreAllSpellSlots();

            // Обновляем HP спутника следопыта при повышении уровня
            for (net.minecraft.world.entity.LivingEntity comp : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(128.0))) {
                if (comp.getPersistentData().getBoolean("IsRangerCompanion") && sp.getUUID().equals(comp.getPersistentData().getUUID("RangerOwner"))) {
                    double newCompMax = 4.0 * nextLevel;
                    var attr = comp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                    if (attr != null) {
                        attr.setBaseValue(newCompMax);
                        comp.setHealth((float) newCompMax);
                    }
                }
            }

            // Звук повышения уровня
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                    1.0f, 1.0f);
            
            float prevMax = sp.getMaxHealth();
            com.dndmod.dndmod.event.ModEvents.applyRacialModifiers(sp, data);
            float newMax = sp.getMaxHealth();
            if (newMax > prevMax && sp.isAlive()) {
                sp.setHealth(sp.getHealth() + (newMax - prevMax));
            }

            PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
        });
    }
}
