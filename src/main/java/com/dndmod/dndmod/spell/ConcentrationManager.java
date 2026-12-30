package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.entity.TrickeryCloneEntity;
import com.dndmod.dndmod.network.packet.SyncConcentrationPacket;
import com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Единый менеджер концентрации и связанных длительных эффектов заклинаний.
 * Выделен из {@link SpellRegistry} в рамках декомпозиции.
 */
public final class ConcentrationManager {

    public static final ResourceLocation ENLARGE_SCALE_MOD_ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "spell_enlarge");
    public static final ResourceLocation REDUCE_SCALE_MOD_ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "spell_reduce");

    private ConcentrationManager() {
    }

    public static void startConcentration(ServerPlayer player, Spell spell) {
        String active = player.getPersistentData().getString("ActiveConcentrationSpell");
        if (!active.isEmpty() && !active.equals(spell.getId())) {
            terminateConcentration(player);
        }
        player.getPersistentData().putString("ActiveConcentrationSpell", spell.getId());
        syncConcentration(player);
    }

    public static void terminateConcentration(ServerPlayer player) {
        String active = player.getPersistentData().getString("ActiveConcentrationSpell");
        if (active.isEmpty()) {
            return;
        }

        CompoundTag tag = player.getPersistentData();
        tag.remove("ActiveConcentrationSpell");
        tag.remove("HuntersMarkTarget");
        tag.remove("HuntersMarkCanRecast");
        tag.remove("HeatMetalTarget");
        tag.remove("HeatMetalLevel");

        Spell spell = SpellRegistry.getSpell(active);
        if (spell != null) {
            spell.onConcentrationEnd(player);
        }
        cleanupSpellSpecificConcentration(player, tag, active);

        String spellName = spell != null ? spell.getName() : active;
        player.displayClientMessage(Component.translatable("message.dndmod.concentration_lost", spellName), true);
        syncConcentration(player);
    }

    private static void cleanupSpellSpecificConcentration(ServerPlayer player, CompoundTag tag, String active) {
        if (tag.getBoolean("MisleadSeamlessMode") && !"mislead".equals(active)) {
            TrickeryCloneEntity.removeClone(player);
        }
        switch (active) {
            case "beast_sense" -> BeastSenseManager.stopBeastSense(player, false);
            case "moonbeam" -> {
                MoonbeamSpell.startFadingLightBlocks(player.level(), tag);
                tag.remove("MoonbeamDuration");
                tag.remove("MoonbeamLevel");
                tag.remove("MoonbeamX");
                tag.remove("MoonbeamY");
                tag.remove("MoonbeamZ");
                tag.remove("MoonbeamTargetX");
                tag.remove("MoonbeamTargetY");
                tag.remove("MoonbeamTargetZ");
                tag.remove("MoonbeamLastX");
                tag.remove("MoonbeamLastY");
                tag.remove("MoonbeamLastZ");
            }
            case "beacon_of_hope" -> {
                forEachTrackedTarget(player, tag, "BeaconOfHopeTargets", le -> {
                    le.getPersistentData().remove("BeaconOfHopeActive");
                    le.getPersistentData().remove("BeaconOfHopeCaster");
                });
                tag.remove("BeaconOfHopeDuration");
            }
            case "crusaders_mantle" -> tag.remove("CrusadersMantleDuration");
            case "vampiric_touch" -> {
                tag.remove("VampiricTouchDuration");
                tag.remove("VampiricTouchLevel");
            }
            case "lightning_arrow" -> tag.remove("LightningArrowCastLevel");
            case "far_step" -> tag.remove("FarStepDuration");
            case "gaseous_form" -> {
                tag.remove("GaseousFormDuration");
                String targetUuidStr = tag.getString("GaseousFormTarget");
                tag.remove("GaseousFormTarget");
                LivingEntity target = resolveEntityByUuidString(player.serverLevel(), targetUuidStr);
                if (target != null) {
                    target.getPersistentData().remove("GaseousFormExpiry");
                    target.getPersistentData().remove("GaseousFormCaster");
                    if (target instanceof ServerPlayer targetPlayer) {
                        targetPlayer.refreshDimensions();
                        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                                targetPlayer,
                                new SyncPlayerGaseousFormPacket(targetPlayer.getId(), false)
                        );
                    }
                }
            }
            case "polymorph" -> {
                // ФИКС БАГА: при завершении концентрации на Polymorph возвращаем цель в исходный облик
                String targetUuidStr = tag.getString("PolymorphTarget");
                tag.remove("PolymorphTarget");
                LivingEntity target = resolveEntityByUuidString(player.serverLevel(), targetUuidStr);
                if (target != null) {
                    PolymorphSpell.revertPolymorph(target);
                }
            }
            case "invisibility" -> forEachTrackedTarget(player, tag, "InvisibilityTargets", le -> {
                le.getPersistentData().remove("InvisibleBySpell");
                le.getPersistentData().remove("InvisibilityCaster");
                le.removeEffect(MobEffects.INVISIBILITY);
                if (le instanceof Player targetPlayer) {
                    targetPlayer.displayClientMessage(Component.translatable("message.dndmod.invisibility_ended"), true);
                }
            });
            case "greater_invisibility" -> forEachTrackedTarget(player, tag, "GreaterInvisibilityTargets", le -> {
                le.getPersistentData().remove("GreaterInvisibleBySpell");
                le.getPersistentData().remove("InvisibilityCaster");
                le.removeEffect(MobEffects.INVISIBILITY);
                if (le instanceof Player targetPlayer) {
                    targetPlayer.displayClientMessage(Component.translatable("message.dndmod.greater_invisibility_ended"), true);
                }
            });
            case "enlarge" -> forEachTrackedTarget(player, tag, "EnlargeTargets", ConcentrationManager::removeEnlarge);
            case "reduce" -> forEachTrackedTarget(player, tag, "ReduceTargets", ConcentrationManager::removeReduce);
            case "stoneskin" -> forEachTrackedTarget(player, tag, "StoneskinTargets", le -> {
                DamageRelations.setStatusTick(le, "StoneskinTicks", 0);
                le.getPersistentData().remove("StoneskinCaster");
                if (le instanceof Player targetPlayer) {
                    targetPlayer.displayClientMessage(Component.translatable("message.dndmod.stoneskin_ended"), true);
                }
            });
            case "spider_climb" -> forEachTrackedTarget(player, tag, "SpiderClimbTargets", le -> {
                le.getPersistentData().remove("SpiderClimbTicks");
                le.getPersistentData().remove("SpiderClimbCaster");
                if (le instanceof Player targetPlayer) {
                    targetPlayer.displayClientMessage(Component.translatable("message.dndmod.spider_climb_ended"), true);
                }
            });
            case "bless" -> forEachTrackedTarget(player, tag, "BlessTargets", le -> {
                le.getPersistentData().remove("BlessSpellTicks");
                le.getPersistentData().remove("BlessCaster");
                if (le instanceof Player targetPlayer) {
                    targetPlayer.displayClientMessage(Component.translatable("message.dndmod.bless_ended"), true);
                }
            });
            case "thunderous_smite" -> tag.remove("ThunderousSmiteActive");
            case "crown_of_madness" -> forEachTrackedTarget(player, tag, "CrownOfMadnessTargets", le -> {
                com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.clearCrownOfMadness(le);
                if (le instanceof Player targetPlayer) {
                    targetPlayer.displayClientMessage(Component.translatable("message.dndmod.crown_of_madness_ended"), true);
                }
            });
            case "invoke_duplicity" -> TrickeryCloneEntity.removeClone(player);
            case "mislead" -> {
                TrickeryCloneEntity.removeClone(player);
                player.removeEffect(MobEffects.INVISIBILITY);
            }
            case "dancing_lights" -> {
                if (tag.contains("DancingLightsPositions", 9)) {
                    ListTag list = tag.getList("DancingLightsPositions", 10);
                    ServerLevel level = player.serverLevel();
                    for (int i = 0; i < list.size(); i++) {
                        CompoundTag posTag = list.getCompound(i);
                        String dim = posTag.getString("dim");
                        if (level.dimension().location().toString().equals(dim)) {
                            BlockPos pos = new BlockPos(posTag.getInt("x"), posTag.getInt("y"), posTag.getInt("z"));
                            if (level.getBlockState(pos).is(Blocks.LIGHT)) {
                                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                    tag.remove("DancingLightsPositions");
                }
                tag.remove("DancingLightsDuration");
            }
            default -> {
            }
        }
    }

    private static LivingEntity resolveEntityByUuidString(ServerLevel level, String uuidStr) {
        if (uuidStr == null || uuidStr.isEmpty()) {
            return null;
        }
        try {
            Entity entity = level.getEntity(UUID.fromString(uuidStr));
            return entity instanceof LivingEntity le ? le : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void forEachTrackedTarget(ServerPlayer caster, CompoundTag tag, String listKey, Consumer<LivingEntity> action) {
        if (!tag.contains(listKey, 9)) {
            return;
        }
        ListTag list = tag.getList(listKey, 8);
        ServerLevel level = caster.serverLevel();
        for (int i = 0; i < list.size(); i++) {
            LivingEntity le = resolveEntityByUuidString(level, list.getString(i));
            if (le != null) {
                action.accept(le);
            }
        }
        tag.remove(listKey);
    }

    public static void breakInvisibilityForTarget(LivingEntity target) {
        if (target == null) return;
        CompoundTag tag = target.getPersistentData();
        if (tag.getBoolean("MisleadSwapping")) return;

        if (target instanceof ServerPlayer sp && sp.getPersistentData().getBoolean("MisleadInvisibilityActive")) {
            return;
        }
        if (target instanceof TrickeryCloneEntity cloneCheck) {
            Player ownerCheck = cloneCheck.getOwner();
            if (ownerCheck instanceof ServerPlayer ownerSp
                    && ownerSp.getPersistentData().getBoolean("MisleadInvisibilityActive")
                    && ownerSp.getPersistentData().getBoolean("IsControllingClone")) {
                return;
            }
        }

        if (target instanceof ServerPlayer sp && tag.getBoolean("IsControllingClone")) {
            if (tag.hasUUID("ActiveTrickeryCloneUuid")) {
                Entity cloneEnt = sp.serverLevel().getEntity(tag.getUUID("ActiveTrickeryCloneUuid"));
                if (cloneEnt instanceof LivingEntity clone) {
                    breakInvisibilityForTarget(clone);
                    return;
                }
            }
        }

        if (tag.getBoolean("GreaterInvisibleBySpell")) return;
        if (!tag.getBoolean("InvisibleBySpell")) return;

        tag.remove("InvisibleBySpell");
        target.removeEffect(MobEffects.INVISIBILITY);

        if (target instanceof ServerPlayer sp) {
            sp.getPersistentData().putBoolean("MisleadInvisibilityActive", false);
        } else if (target instanceof TrickeryCloneEntity clone) {
            if (clone.getOwner() instanceof ServerPlayer sp) {
                sp.getPersistentData().putBoolean("MisleadInvisibilityActive", false);
            }
        }

        boolean isOneWithShadows = tag.getBoolean("OneWithShadowsActive");
        boolean isMistyEscape = tag.getBoolean("MistyEscapeInvisActive");

        if (isOneWithShadows) {
            tag.remove("OneWithShadowsActive");
            tag.remove("OneWithShadowsX");
            tag.remove("OneWithShadowsY");
            tag.remove("OneWithShadowsZ");
            if (target instanceof ServerPlayer sp) {
                CombatLogManager.logAndSync("Один среди теней: Невидимость спала.", sp);
            }
        }

        if (isMistyEscape) {
            tag.remove("MistyEscapeInvisActive");
        }

        if (tag.contains("InvisibilityCaster")) {
            String casterUuidStr = tag.getString("InvisibilityCaster");
            tag.remove("InvisibilityCaster");
            if (target.level() instanceof ServerLevel serverLevel) {
                try {
                    Entity casterEnt = serverLevel.getEntity(UUID.fromString(casterUuidStr));
                    if (casterEnt instanceof ServerPlayer casterPlayer) {
                        removeTargetFromCaster(casterPlayer, target.getStringUUID());
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private static void removeTargetFromCaster(ServerPlayer caster, String targetUuid) {
        CompoundTag tag = caster.getPersistentData();
        if (tag.contains("InvisibilityTargets", 9)) {
            ListTag list = tag.getList("InvisibilityTargets", 8);
            ListTag newList = new ListTag();
            boolean removed = false;
            for (int i = 0; i < list.size(); i++) {
                String val = list.getString(i);
                if (val.equals(targetUuid)) {
                    removed = true;
                } else {
                    newList.add(StringTag.valueOf(val));
                }
            }
            if (removed) {
                if (newList.isEmpty()) {
                    tag.remove("InvisibilityTargets");
                    if (!"mislead".equals(tag.getString("ActiveConcentrationSpell"))) {
                        terminateConcentration(caster);
                    }
                } else {
                    tag.put("InvisibilityTargets", newList);
                }
            }
        }
    }

    public static void huntersMarkTargetDied(ServerPlayer player) {
        String active = player.getPersistentData().getString("ActiveConcentrationSpell");
        if (!"hunters_mark".equals(active)) return;

        player.getPersistentData().remove("HuntersMarkTarget");
        player.getPersistentData().putBoolean("HuntersMarkCanRecast", true);
        player.displayClientMessage(Component.translatable("message.dndmod.hunters_mark_target_dead"), true);
        syncConcentration(player);
    }

    public static void rollConcentrationSave(ServerPlayer player, float damage) {
        String active = player.getPersistentData().getString("ActiveConcentrationSpell");
        if (active.isEmpty()) return;

        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null) return;

        Spell spell = SpellRegistry.getSpell(active);
        String spellName = spell != null ? spell.getName() : active;

        // Фокусированный вызов (Школа Вызова, 10 ур.): концентрация на заклинаниях Вызова не нарушается уроном.
        if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.FOCUSED_CONJURATION)
                && spell != null && spell.getSchool() == MagicSchool.CONJURATION) {
            CombatLogManager.logAndSync("Фокусированный вызов: концентрация на «" + spellName + "» не нарушена уроном.", player);
            return;
        }

        int dc = Math.max(10, (int) Math.floor(damage / 2.0f));
        D20RollResult saveRollResult =
                WeaponManager.rollSavingThrow(player, AbilityType.CONSTITUTION, DamageType.FORCE, true, dc);

        int saveRoll = saveRollResult.getFinalRoll();
        int conMod = data.getAbilityModifier(AbilityType.CONSTITUTION);
        boolean stoneConProf = com.dndmod.dndmod.character.WizardSchoolMechanicsManager.hasTransmutersStoneBenefit(player, "CON_SAVE");
        int profBonus = (data.hasProficiency(Skill.CONSTITUTION_SAVE) || stoneConProf) ? data.getProficiencyBonus() : 0;
        int total = saveRoll + conMod + profBonus;
        boolean success = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && total >= dc);

        WeaponManager.syncSavingThrow(player, saveRollResult, total, success);

        String rollFormatted = saveRollResult.getFormattedRolls();
        if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
        else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

        String msg = String.format("§7Концентрация (%s): Телосложение %s %+d %+d = %d vs DC %d — %s",
                spellName, rollFormatted, conMod, profBonus, total, dc,
                success ? "§aУспех" : "§cПровал");

        CombatLogManager.logAndSync(msg, player);

        if (!success) {
            terminateConcentration(player);
        }
    }

    public static void syncConcentration(ServerPlayer player) {
        String active = player.getPersistentData().getString("ActiveConcentrationSpell");
        String marked = player.getPersistentData().getString("HuntersMarkTarget");
        if ("heat_metal".equals(active)) {
            marked = player.getPersistentData().getString("HeatMetalTarget");
        }
        boolean recast = player.getPersistentData().getBoolean("HuntersMarkCanRecast");
        PacketDistributor.sendToPlayer(player, new SyncConcentrationPacket(active, marked, recast));
    }

    public static void removeEnlarge(LivingEntity target) {
        if (target == null) return;
        target.getPersistentData().remove("EnlargedBySpell");
        target.getPersistentData().remove("EnlargeCaster");
        var scaleAttr = target.getAttribute(Attributes.SCALE);
        if (scaleAttr != null) {
            scaleAttr.removeModifier(ENLARGE_SCALE_MOD_ID);
        }
        if (target instanceof ServerPlayer targetPlayer) {
            targetPlayer.displayClientMessage(Component.translatable("message.dndmod.enlarge_ended"), true);
        }
    }

    public static void removeReduce(LivingEntity target) {
        if (target == null) return;
        target.getPersistentData().remove("ReducedBySpell");
        target.getPersistentData().remove("ReduceCaster");
        var scaleAttr = target.getAttribute(Attributes.SCALE);
        if (scaleAttr != null) {
            scaleAttr.removeModifier(REDUCE_SCALE_MOD_ID);
        }
        if (target instanceof ServerPlayer targetPlayer) {
            targetPlayer.displayClientMessage(Component.translatable("message.dndmod.reduce_ended"), true);
        }
    }
}
