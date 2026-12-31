package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record CastSpellPacket(
        String spellId,
        List<Integer> targetEntityIds,
        BlockPos targetBlockPos,
        int castLevel,
        String chosenOption,
        float xxa,
        float zza,
        boolean jumping,
        boolean sprinting,
        boolean sneaking,
        boolean swimming
) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "cast_spell");
    public static final Type<CastSpellPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, CastSpellPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUtf(p.spellId());
                b.writeInt(p.targetEntityIds().size());
                for (int id : p.targetEntityIds()) {
                    b.writeInt(id);
                }
                b.writeBoolean(p.targetBlockPos() != null);
                if (p.targetBlockPos() != null) {
                    b.writeBlockPos(p.targetBlockPos());
                }
                b.writeInt(p.castLevel());
                b.writeUtf(p.chosenOption() != null ? p.chosenOption() : "");
                b.writeFloat(p.xxa());
                b.writeFloat(p.zza());
                b.writeBoolean(p.jumping());
                b.writeBoolean(p.sprinting());
                b.writeBoolean(p.sneaking());
                b.writeBoolean(p.swimming());
            },
            b -> {
                String spellId = b.readUtf(64);
                int size = b.readInt();
                if (size < 0 || size > 1024) {
                    throw new IllegalArgumentException("Invalid targetEntityIds count: " + size);
                }
                java.util.List<Integer> targetEntityIds = new java.util.ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    targetEntityIds.add(b.readInt());
                }
                BlockPos targetBlockPos = null;
                if (b.readBoolean()) {
                    targetBlockPos = b.readBlockPos();
                }
                int castLevel = b.readInt();
                String chosenOption = b.readUtf(64);
                float xxa = b.readFloat();
                float zza = b.readFloat();
                boolean jumping = b.readBoolean();
                boolean sprinting = b.readBoolean();
                boolean sneaking = b.readBoolean();
                boolean swimming = b.readBoolean();
                return new CastSpellPacket(spellId, targetEntityIds, targetBlockPos, castLevel, chosenOption, xxa, zza, jumping, sprinting, sneaking, swimming);
            }
    );

    // Вторичные конструкторы для автоматического сбора пользовательского ввода на стороне клиента.
    public CastSpellPacket(String spellId, List<Integer> targetEntityIds, BlockPos targetBlockPos, int castLevel) {
        this(spellId, targetEntityIds, targetBlockPos, castLevel, "");
    }

    public CastSpellPacket(String spellId, List<Integer> targetEntityIds, BlockPos targetBlockPos, int castLevel, String chosenOption) {
        this(
            spellId, targetEntityIds, targetBlockPos, castLevel,
            chosenOption != null ? chosenOption : "",
            ClientBridge.getLocalXxa(),
            ClientBridge.getLocalZza(),
            ClientBridge.isLocalJumping(),
            ClientBridge.isLocalSprinting(),
            ClientBridge.isLocalSneaking(),
            ClientBridge.isLocalSwimming()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CastSpellPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                // БАГФИКС: Состояние «Испуган» полностью блокировало применение заклинаний игроком.
                // ПРИЧИНА: По правилам PHB 5e испуганное существо может атаковать и колдовать, но с помехой на броски атаки и проверки характеристик.
                if (com.dndmod.dndmod.effect.ModEffects.isIncapacitated(player)) {
                    player.displayClientMessage(Component.translatable("message.dndmod.verbal_restricted_generic"), true);
                    return;
                }
                if (player.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
                    return;
                }
                // ФИКС БАГА: При повторном касте Фальшивого двойника (Mislead) для переноса сознания, у игрока пропадал клон и не переносилось сознание.
                // ПРИЧИНА СБОЯ: Каст заклинания вызывал безусловный breakInvisibilityForTarget(player). Для Mislead это снимало невидимость,
                // что автоматически прерывало концентрацию и удаляло клона до вызова метода cast().
                // РЕШЕНИЕ: Вызываем breakInvisibilityForTarget только если кастуемое заклинание не является "mislead".
                // Фиксируем состояние скрытности/невидимости для Магической засады ДО снятия невидимости/стелса.
                CharacterData preCastData = CharacterCapability.getCharacterData(player);
                com.dndmod.dndmod.character.ClassFeatureMechanicsManager.captureMagicalAmbushSnapshot(player, preCastData);
                if (!"mislead".equals(packet.spellId())) {
                    // В бесшовном режиме Mislead каст любого другого заклинания возвращает игрока в позицию невидимого тела.
                    if (com.dndmod.dndmod.entity.TrickeryCloneEntity.isInMisleadSeamlessMode(player)) {
                        SpellRegistry.terminateConcentration(player);
                    }
                    SpellRegistry.breakInvisibilityForTarget(player);
                    player.getPersistentData().remove("DndStealthActiveRoll");
                }

                Spell spell = SpellRegistry.getSpell(packet.spellId());
                if (spell == null) return;

                // Ведьмин снаряд прерывается, если заклинатель совершает другое основное действие.
                if (!"witch_bolt".equals(spell.getId()) && !spell.isBonusAction()) {
                    com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager.onCasterPerformedOtherAction(player);
                }

                CharacterData data = CharacterCapability.getCharacterData(player);
                if (data == null || !data.isCharacterCreated()) return;

                boolean isCreative = player.isCreative();

                if (!isCreative && !com.dndmod.dndmod.character.AbilityAccessManager.isAbilityKnown(data, spell.getId())) {
                    return;
                }

                boolean isBeastSenseRecast = "beast_sense".equals(spell.getId())
                        && player.getPersistentData().getBoolean(com.dndmod.dndmod.spell.BeastSenseManager.NBT_ACTIVE);
                if (!isBeastSenseRecast && spell.isRequiresSight() && !com.dndmod.dndmod.effect.ModEffects.canSee(player)) {
                    player.displayClientMessage(Component.translatable("message.dndmod.cannot_see_target"), true);
                    return;
                }

                if (spell.isVerbal()) {
                    // БАГФИКС: Ранее проверка вербального компонента не учитывала NBT-флаг SilenceTicks (от способностей/эффектов тишины).
                    if (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.SILENCED) 
                            || player.getPersistentData().getInt("SilenceTicks") > 0
                            || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED) 
                            || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED)
                            || player.getPersistentData().contains("PetrifiedTicks")) {
                        player.displayClientMessage(Component.translatable("message.dndmod.verbal_restricted_generic"), true);
                        return;
                    }
                    if (player.getPersistentData().getInt("WildMagicVerbalRestrictedTicks") > 0) {
                        player.displayClientMessage(Component.translatable("message.dndmod.verbal_restricted"), true);
                        return;
                    }
                }

                int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);

                // БАГФИКС: Сообщения о неверном уровне ячейки для arcane_recovery, slot_to_sorcery_points и sorcery_points_to_slot
                // были захардкожены на русском через Component.literal.
                // ПРИЧИНА СБОЯ: Отсутствовал ключ локализации message.dndmod.invalid_slot_level в ru_ru.json и en_us.json.
                if ("arcane_recovery".equals(spell.getId())) {
                    int targetLevel = packet.castLevel();
                    if (targetLevel < 1 || targetLevel > 5) {
                        player.displayClientMessage(Component.translatable("message.dndmod.invalid_slot_level"), true);
                        return;
                    }
                    int charges = data.getClassResourceCharges();
                    if (!isCreative && charges < targetLevel) {
                        player.displayClientMessage(Component.translatable("message.dndmod.no_arcane_recovery_charges"), true);
                        return;
                    }
                    int currentSlots = data.getCurrentSpellSlots(targetLevel);
                    int maxSlots = data.getMaxSpellSlots(targetLevel);
                    if (currentSlots >= maxSlots) {
                        player.displayClientMessage(Component.translatable("message.dndmod.spell_slots_full"), true);
                        return;
                    }
                    // ФИКС БАГА: Списание зарядов arcane_recovery перенесено после всех проверок валидации (canCast/дальность/метамагия),
                    // чтобы при провале проверок заряды не терялись впустую.
                }

                if ("slot_to_sorcery_points".equals(spell.getId())) {
                    int targetLevel = packet.castLevel();
                    if (targetLevel < 1 || targetLevel > 5) {
                        player.displayClientMessage(Component.translatable("message.dndmod.invalid_slot_level"), true);
                        return;
                    }
                    int currentSlots = data.getCurrentSpellSlots(targetLevel);
                    if (!isCreative && currentSlots <= 0) {
                        player.displayClientMessage(Component.translatable("message.dndmod.no_slots_remaining"), true);
                        return;
                    }
                }

                if ("sorcery_points_to_slot".equals(spell.getId())) {
                    int targetLevel = packet.castLevel();
                    if (targetLevel < 1 || targetLevel > 5) {
                        player.displayClientMessage(Component.translatable("message.dndmod.invalid_slot_level"), true);
                        return;
                    }
                    int pointsCost = switch (targetLevel) {
                        case 1 -> 2;
                        case 2 -> 3;
                        case 3 -> 5;
                        case 4 -> 6;
                        case 5 -> 7;
                        default -> 999;
                    };
                    int currentPoints = data.getClassResourceCharges();
                    if (!isCreative && currentPoints < pointsCost) {
                        player.displayClientMessage(Component.translatable("message.dndmod.no_sorcery_points"), true);
                        return;
                    }
                }

                if ("second_wind".equals(spell.getId()) || "action_surge".equals(spell.getId())) {
                    com.dndmod.dndmod.spell.FeatureAbilityHandler.tryHandle(player, data, spell, activeLayout, isCreative);
                    return;
                }
                // ФИКС БАГА: Друид не мог вернуться из дикого облика (revert_form) во время перезарядки раскладки C/Z.
                // ПРИЧИНА СБОЯ: Проверка DndLayout1Cooldown/DndLayout2Cooldown срабатывала раньше вызова FeatureAbilityHandler.tryHandle.
                if ("revert_form".equals(spell.getId())) {
                    if (!(spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddRev
                            && ddRev.getDefinition().script != null && !ddRev.getDefinition().script.isEmpty())) {
                        com.dndmod.dndmod.spell.FeatureAbilityHandler.tryHandle(player, data, spell, activeLayout, isCreative);
                        return;
                    }
                }

                boolean isExitingMageHand = "mage_hand".equals(spell.getId())
                        && com.dndmod.dndmod.spell.MageHandManager.hasActiveHand(player);
                boolean isReactionSpell = com.dndmod.dndmod.combat.ReactionManager.isReactionAbility(spell.getId());
                if (isReactionSpell) {
                    if (!isCreative && !com.dndmod.dndmod.combat.ReactionManager.canTakeReaction(player)) {
                        player.displayClientMessage(Component.translatable("message.dndmod.reaction_recharging"), true);
                        return;
                    }
                } else if (!isExitingMageHand) {
                    if (activeLayout == 1 && !isCreative && player.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                        player.displayClientMessage(Component.translatable("message.dndmod.action_recharging"), true);
                        return;
                    }
                    if (activeLayout == 2 && !isCreative && player.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                        player.displayClientMessage(Component.translatable("message.dndmod.bonus_recharging"), true);
                        return;
                    }
                }

                boolean isManeuverSpell = "rally".equals(spell.getId()) || "feinting_attack".equals(spell.getId());
                boolean isBardicInspiration = "bardic_inspiration".equals(spell.getId()) || "combat_inspiration".equals(spell.getId());
                boolean isChannelDivinitySpell = "sacred_weapon".equals(spell.getId()) || "turn_the_unholy".equals(spell.getId()) || "natures_wrath".equals(spell.getId()) || "turn_the_faithless".equals(spell.getId()) || "abjure_enemy".equals(spell.getId()) || "vow_of_enmity".equals(spell.getId()) || "turn_undead".equals(spell.getId()) || "war_gods_blessing".equals(spell.getId()) || "preserve_life".equals(spell.getId()) || "radiance_of_the_dawn".equals(spell.getId()) || "invoke_duplicity".equals(spell.getId()) || "cloak_of_shadows".equals(spell.getId()) || "charm_animals_and_plants".equals(spell.getId());

                if (isBardicInspiration) {
                    if (packet.targetEntityIds().isEmpty()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
                        return;
                    }
                    int targetId = packet.targetEntityIds().get(0);
                    if (targetId == player.getId()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.cant_inspire_self"), true);
                        return;
                    }
                    net.minecraft.world.entity.Entity entity = player.level().getEntity(targetId);
                    if (entity instanceof LivingEntity le) {
                        // БАГФИКС 1: При применении вдохновения на оглохшую цель ранее тратились заряд Вдохновения барда и кулдаун Layout 2.
                        // ПРИЧИНА СБОЯ: Проверка ModEffects.canHear(target) выполнялась только внутри cast(), уже ПОСЛЕ списания ресурсов в CastSpellPacket.
                        if (!com.dndmod.dndmod.effect.ModEffects.canHear(le)) {
                            player.displayClientMessage(Component.translatable("message.dndmod.target_deafened"), true);
                            return;
                        }
                        // БАГФИКС 2: Истёкшие NBT-теги BardicInspirationDice / CombatInspirationDice навсегда блокировали повторное наложение вдохновения,
                        // а проверка не учитывала другой вид вдохновения на той же цели.
                        // ПРИЧИНА СБОЯ: В CastSpellPacket проверялось только contains("*InspirationDice") без сверки срока Expiry.
                        long nowTick = le.level().getGameTime();
                        net.minecraft.nbt.CompoundTag tNbt = le.getPersistentData();
                        boolean syncedTarget = false;
                        CharacterData targetDataCheck = (le instanceof ServerPlayer)
                                ? CharacterCapability.getCharacterData((ServerPlayer) le)
                                : null;
                        if (tNbt.contains("BardicInspirationDice") && nowTick > tNbt.getLong("BardicInspirationExpiry")) {
                            tNbt.remove("BardicInspirationDice");
                            tNbt.remove("BardicInspirationCaster");
                            tNbt.remove("BardicInspirationExpiry");
                            if (targetDataCheck != null) {
                                targetDataCheck.setBardicInspirationDice(0);
                                syncedTarget = true;
                            }
                        }
                        if (tNbt.contains("CombatInspirationDice") && nowTick > tNbt.getLong("CombatInspirationExpiry")) {
                            tNbt.remove("CombatInspirationDice");
                            tNbt.remove("CombatInspirationCaster");
                            tNbt.remove("CombatInspirationExpiry");
                            if (targetDataCheck != null) {
                                targetDataCheck.setCombatInspirationDice(0);
                                syncedTarget = true;
                            }
                        }
                        if (syncedTarget && le instanceof ServerPlayer targetSp) {
                            PacketDistributor.sendToPlayer(targetSp, SyncCharacterPacket.from(targetDataCheck));
                        }
                        if (tNbt.contains("BardicInspirationDice") || tNbt.contains("CombatInspirationDice")) {
                            return;
                        }
                    } else {
                        return;
                    }
                }

                // БАГФИКС: При касте «Метки охотника» (hunters_mark) без цели ранее тратились ячейка 1-го уровня и кулдаун Layout 2.
                // ПРИЧИНА СБОЯ: Проверка targets.isEmpty() выполнялась только внутри HuntersMarkSpell.cast(), уже ПОСЛЕ списания ячейки в CastSpellPacket.
                if ("hunters_mark".equals(spell.getId()) && packet.targetEntityIds().isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.dndmod.no_target_mark"), true);
                    return;
                }

                // БАГФИКС: Сообщения war_gods_blessing и war_priest_attack были захардкожены на русском через Component.literal.
                // ПРИЧИНА: Отсутствовали ключи локализации message.dndmod.war_gods_blessing_* и war_priest_*.
                if ("war_gods_blessing".equals(spell.getId())) {
                    if (packet.targetEntityIds().isEmpty()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.war_gods_blessing_no_target"), true);
                        return;
                    }
                    int targetId = packet.targetEntityIds().get(0);
                    if (targetId == player.getId()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.war_gods_blessing_self"), true);
                        return;
                    }
                }

                if ("war_priest_attack".equals(spell.getId())) {
                    if (packet.targetEntityIds().isEmpty()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.war_priest_no_target"), true);
                        return;
                    }
                    int targetId = packet.targetEntityIds().get(0);
                    net.minecraft.world.entity.Entity entity = player.level().getEntity(targetId);
                    if (!(entity instanceof LivingEntity) || !entity.isAlive()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.war_priest_invalid_target"), true);
                        return;
                    }
                    int wisMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                    int maxCharges = Math.max(1, wisMod);
                    int spent = player.getPersistentData().getInt("WarPriestSpentCharges");
                    if (!isCreative && spent >= maxCharges) {
                        player.displayClientMessage(Component.translatable("message.dndmod.war_priest_no_charges"), true);
                        return;
                    }
                }

                if (com.dndmod.dndmod.spell.FeatureAbilityHandler.tryHandle(player, data, spell, activeLayout, isCreative)) {
                    return;
                }

                boolean hasActiveClone = false;
                if ("invoke_duplicity".equals(spell.getId()) || "mislead".equals(spell.getId())) {
                    hasActiveClone = com.dndmod.dndmod.entity.TrickeryCloneEntity.hasActiveClone(player);
                }

                // ФИКС БАГА: Заряды маневров/барда/жреца, ячейки заклинаний, материалы и очки чародейства
                // ранее списывались ДО проверок canCast, дальности Touch/Point, SP и Charmed, а кулдаун срабатывал дважды.
                // ПРИЧИНА СБОЯ: Списание и triggerCooldown были перемешаны с проверками в линейном потоке.
                // РЕШЕНИЕ: Выполняем ВСЕ проверки (заряды, слоты, canCast, дальность, метамагия, Charmed) ДО мутации ресурсов и КД.
                boolean needsClassChargeSpend = (isManeuverSpell || isBardicInspiration || isChannelDivinitySpell) && !hasActiveClone;
                if (needsClassChargeSpend && !isCreative) {
                    int charges = data.getClassResourceCharges();
                    if (charges <= 0) {
                        if (isManeuverSpell) {
                            player.displayClientMessage(Component.translatable("message.dndmod.no_superiority_dice"), true);
                        } else if (isBardicInspiration) {
                            player.displayClientMessage(Component.translatable("message.dndmod.no_inspiration_charges"), true);
                        } else {
                            player.displayClientMessage(Component.translatable("message.dndmod.no_channel_divinity"), true);
                        }
                        return;
                    }
                }
                boolean isCustomRecast = spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddRecastCheck
                        && ddRecastCheck.supportsRecast()
                        && ddRecastCheck.getId().equals(player.getPersistentData().getString(com.dndmod.dndmod.util.NbtKeys.ACTIVE_CONCENTRATION_SPELL))
                        && !player.isShiftKeyDown();
                int preCheckLevel = packet.castLevel() > 0 ? packet.castLevel() : spell.getLevel();
                if (!isCreative && !isCustomRecast && spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddCheck
                        && (ddCheck.hasCustomResourceCosts() || ddCheck.isSpellSlotRestoreSelector())) {
                    if (!ddCheck.hasRequiredResources(player, data, preCheckLevel)) {
                        return;
                    }
                }

                // Validate ritual casting and slot availability
                boolean isRacialInnate = com.dndmod.dndmod.character.RacialTraitsHelper.isRacialInnateSpell(
                        data.getCharacterSubrace(), data.getLevel(), spell.getId());
                String racialUsedKey = isRacialInnate
                        ? com.dndmod.dndmod.character.RacialTraitsHelper.getRacialInnateUsedKey(data.getCharacterSubrace(), spell.getId())
                        : "";
                boolean racialFreeAvailable = isRacialInnate
                        && (racialUsedKey.isEmpty() || !player.getPersistentData().getBoolean(racialUsedKey));
                boolean isRitual = spell.isRitual();
                boolean useSlot = spell.getLevel() > 0 && !isManeuverSpell && !isBardicInspiration && !isChannelDivinitySpell && !"arcane_recovery".equals(spell.getId()) && !"slot_to_sorcery_points".equals(spell.getId()) && !"sorcery_points_to_slot".equals(spell.getId())
                        && !(spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddF && ddF.isFeatureLike());
                if (racialFreeAvailable) {
                    useSlot = false;
                }
                if (spell.getId().equals("hunters_mark") && player.getPersistentData().getBoolean("HuntersMarkCanRecast")) {
                    useSlot = false;
                }
                if (spell.getId().equals("heat_metal") && "heat_metal".equals(player.getPersistentData().getString("ActiveConcentrationSpell")) && !player.isShiftKeyDown()) {
                    useSlot = false;
                }
                if (spell.getId().equals("moonbeam") && "moonbeam".equals(player.getPersistentData().getString("ActiveConcentrationSpell")) && !player.isShiftKeyDown()) {
                    useSlot = false;
                }
                if (spell.getId().equals("false_life") && data.hasEldritchInvocation("fiendish_vigor")) {
                    useSlot = false;
                }
                if (spell.getId().equals("vampiric_touch") && "vampiric_touch".equals(player.getPersistentData().getString("ActiveConcentrationSpell"))) {
                    useSlot = false;
                }
                if (spell.getId().equals("mislead") && com.dndmod.dndmod.entity.TrickeryCloneEntity.hasActiveClone(player)) {
                    useSlot = false;
                }
                if (spell.getId().equals("far_step") && "far_step".equals(player.getPersistentData().getString("ActiveConcentrationSpell"))) {
                    useSlot = false;
                }
                if (isCustomRecast && ((com.dndmod.dndmod.spell.custom.DataDrivenSpell) spell).isRecastFreeSlot()) {
                    useSlot = false;
                }
                if (isBeastSenseRecast) {
                    useSlot = false;
                }

                // Перевёртыш (Школа Преобразования, 10 ур.): Превращение на себя без траты ячейки 1 раз за короткий/долгий отдых.
                boolean isShapechangerFreeSelfCast = false;
                if ("polymorph".equals(spell.getId())
                        && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SHAPECHANGER)
                        && packet.targetEntityIds().size() == 1
                        && packet.targetEntityIds().get(0) == player.getId()
                        && !com.dndmod.dndmod.event.HotbarLayoutManager.getPersistedData(player).getBoolean("ShapechangerUsed")) {
                    isShapechangerFreeSelfCast = true;
                    useSlot = false;
                }

                boolean spiritSeekerRitualOnly = !isBeastSenseRecast
                        && "beast_sense".equals(spell.getId())
                        && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SPIRIT_SEEKER)
                        && data.getMaxSpellSlots(2) <= 0;
                if (spiritSeekerRitualOnly) {
                    double radius = 32.0;
                    net.minecraft.world.phys.AABB area = player.getBoundingBox().inflate(radius);
                    List<net.minecraft.world.entity.Mob> hostiles = player.level().getEntitiesOfClass(
                            net.minecraft.world.entity.Mob.class,
                            area,
                            mob -> mob.isAlive() && (mob.getTarget() == player || mob instanceof net.minecraft.world.entity.monster.Enemy)
                    );
                    boolean isNether = player.level().dimension() == net.minecraft.world.level.Level.NETHER;
                    if (!isCreative && (!hostiles.isEmpty() || isNether)) {
                        player.displayClientMessage(Component.translatable("message.dndmod.ritual_only_blocked"), true);
                        return;
                    }
                    useSlot = false;
                    CombatLogManager.logAndSync("Каст как Ритуал: Рядом нет врагов и вы не в Незере, ячейка заклинания не тратится.", player);
                }

                // ФИКС БАГА: ранее бесплатный каст ритуалом был доступен всем классам без умения «Ритуальное колдовство».
                // По PHB ритуалом могут пользоваться только Бард, Жрец, Друид и Волшебник (исключение — Искатель духов для Животных чувств).
                if (isRitual && useSlot && com.dndmod.dndmod.character.AbilityAccessManager.hasRitualCasting(data)) {
                    double radius = 32.0;
                    net.minecraft.world.phys.AABB area = player.getBoundingBox().inflate(radius);
                    List<net.minecraft.world.entity.Mob> hostiles = player.level().getEntitiesOfClass(
                            net.minecraft.world.entity.Mob.class,
                            area,
                            mob -> mob.isAlive() && (mob.getTarget() == player || mob instanceof net.minecraft.world.entity.monster.Enemy)
                    );
                    boolean isNether = player.level().dimension() == net.minecraft.world.level.Level.NETHER;
                    if (hostiles.isEmpty() && !isNether) {
                        useSlot = false; // Ritual success: no slot spent!
                        CombatLogManager.logAndSync("Каст как Ритуал: Рядом нет врагов и вы не в Незере, ячейка заклинания не тратится.", player);
                    }
                }

                int neededLevel = packet.castLevel() > 0 ? packet.castLevel() : spell.getLevel();
                if (racialFreeAvailable) {
                    int innateLevel = com.dndmod.dndmod.character.RacialTraitsHelper.getRacialInnateCastLevel(
                            data.getCharacterSubrace(), spell.getId());
                    if (innateLevel > neededLevel) {
                        neededLevel = innateLevel;
                    }
                }
            if (spell.getId().equals("heat_metal") && "heat_metal".equals(player.getPersistentData().getString("ActiveConcentrationSpell")) && !player.isShiftKeyDown()) {
                neededLevel = player.getPersistentData().getInt("HeatMetalLevel");
                if (neededLevel <= 0) neededLevel = 2;
            }
            if (spell.getId().equals("moonbeam") && "moonbeam".equals(player.getPersistentData().getString("ActiveConcentrationSpell")) && !player.isShiftKeyDown()) {
                neededLevel = player.getPersistentData().getInt("MoonbeamLevel");
                if (neededLevel <= 0) neededLevel = 2;
            }
            if (spell.getId().equals("vampiric_touch") && "vampiric_touch".equals(player.getPersistentData().getString("ActiveConcentrationSpell"))) {
                neededLevel = player.getPersistentData().getInt("VampiricTouchLevel");
                if (neededLevel <= 0) neededLevel = 3;
            }
            if (isCustomRecast) {
                int savedLvl = player.getPersistentData().getInt("CustomConcLevel_" + spell.getId());
                if (savedLvl > 0) neededLevel = savedLvl;
            }
                if (spell.getId().equals("false_life") && data.hasEldritchInvocation("fiendish_vigor")) {
                    neededLevel = 1;
                }

                int currentSlotsBeforeCast = 0;
                if (useSlot) {
                    if (!isCreative && neededLevel < spell.getLevel()) {
                        player.displayClientMessage(Component.translatable("message.dndmod.slot_too_low"), true);
                        return;
                    }
                    currentSlotsBeforeCast = data.getCurrentSpellSlots(neededLevel);
                    if (!isCreative && currentSlotsBeforeCast <= 0) {
                        player.displayClientMessage(Component.translatable(
                                isRacialInnate && !racialUsedKey.isEmpty()
                                        ? "message.dndmod.racial_spell_used"
                                        : "message.dndmod.no_spell_slots"), true);
                        return;
                    }
                }

                // Validate components and materials before consuming any resources
                if (!isCreative && !spell.canCast(player, data)) {
                    return;
                }

                // Resolve targets from entity IDs
                List<LivingEntity> targets = new java.util.ArrayList<>();
                boolean heatMetalConcentrationCast = spell.getId().equals("heat_metal") 
                        && "heat_metal".equals(player.getPersistentData().getString("ActiveConcentrationSpell")) 
                        && !player.isShiftKeyDown();
                
                if (heatMetalConcentrationCast) {
                    String targetUuidStr = player.getPersistentData().getString("HeatMetalTarget");
                    if (!targetUuidStr.isEmpty()) {
                        try {
                            java.util.UUID targetUuid = java.util.UUID.fromString(targetUuidStr);
                            net.minecraft.world.entity.Entity entity = player.serverLevel().getEntity(targetUuid);
                            if (entity instanceof LivingEntity le) {
                                targets.add(le);
                            }
                        } catch (Exception e) {
                            // ignore
                        }
                    }
                } else {
                    for (int id : packet.targetEntityIds()) {
                        net.minecraft.world.entity.Entity entity = (id == player.getId()) ? player : player.level().getEntity(id);
                        if (entity instanceof LivingEntity le) {
                            // Check range
                            double rangeBlocks = Spell.getSpellRange(player, spell);
                            double dist = player.distanceTo(le);

                            // Melee reach check for Touch (exclude self-spells and feature spells)
                            if (spell.getRangeFeet() == 0.0 && !spell.getId().equals("shield") && !spell.getId().equals("false_life") && !spell.getId().equals("cloak_of_shadows") && !spell.getId().equals("crusaders_mantle") && !(spell instanceof com.dndmod.dndmod.spell.FeatureSpell)) {
                                double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
                                if (dist > reach) {
                                    player.displayClientMessage(Component.translatable("message.dndmod.target_too_far_touch"), true);
                                    return;
                                }
                            } else if (dist > rangeBlocks) {
                                if (!spell.getId().equals("magic_missile") && !spell.getId().equals("eldritch_blast") && !spell.getId().equals("scorching_ray") && !spell.getId().equals("water_walk")) {
                                    continue;
                                }
                            }
                            targets.add(le);
                        }
                    }
                }

                BlockPos resolvedBlockPos = packet.targetBlockPos();
                if (resolvedBlockPos != null && !spell.getId().equals("mending") && !spell.getId().equals("shield") && !spell.getId().equals("false_life") && !spell.getId().equals("spirit_guardians") && !spell.getId().equals("one_with_shadows") && !spell.getId().equals("cloak_of_shadows")) {
                    double rangeBlocks = Spell.getSpellRange(player, spell);
                    if (rangeBlocks > 0.0) {
                        net.minecraft.world.phys.Vec3 playerPos = player.position();
                        net.minecraft.world.phys.Vec3 targetCenter = net.minecraft.world.phys.Vec3.atCenterOf(resolvedBlockPos);
                        double dist = playerPos.distanceTo(targetCenter);
                        if (dist > rangeBlocks) {
                            net.minecraft.world.phys.Vec3 dir = targetCenter.subtract(playerPos);
                            if (dir.lengthSqr() > 1e-4) {
                                net.minecraft.world.phys.Vec3 newTargetPos = playerPos.add(dir.normalize().scale(rangeBlocks));
                                resolvedBlockPos = BlockPos.containing(newTargetPos);
                            }
                        }
                    } else {
                        double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
                        double dist = player.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(resolvedBlockPos));
                        if (dist > reach) {
                            player.displayClientMessage(Component.translatable("message.dndmod.target_point_too_far"), true);
                            return;
                        }
                    }
                }

                // Validate Active Metamagic SP cost BEFORE spending any slot/materials
                String activeMeta = player.getPersistentData().getString("ActiveMetamagic");
                long activeMetaExpiry = player.getPersistentData().getLong("ActiveMetamagicExpiryTick");
                boolean hasActiveMetamagic = !activeMeta.isEmpty() && player.level().getGameTime() <= activeMetaExpiry && !(spell instanceof com.dndmod.dndmod.spell.FeatureSpell);

                boolean isQuickenedCast = false;
                int spCost = 0;
                if (hasActiveMetamagic) {
                    spCost = 1;
                    if ("twinned_spell".equals(activeMeta)) {
                        spCost = Math.max(1, spell.getLevel());
                    } else if ("quickened_spell".equals(activeMeta)) {
                        spCost = 2;
                        isQuickenedCast = true;
                    } else if ("heightened_spell".equals(activeMeta)) {
                        spCost = 3;
                    }

                    if (!isCreative && data.getClassResourceCharges() < spCost) {
                        player.displayClientMessage(Component.translatable("message.dndmod.not_enough_sp", spCost), true);
                        return;
                    }
                }

                // Validate Charmed target check BEFORE spending any resources
                if (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED) && spell.isHarmful()) {
                    if (player.getPersistentData().hasUUID("CharmedSource")) {
                        java.util.UUID charmedSourceUuid = player.getPersistentData().getUUID("CharmedSource");
                        boolean targetsFriend = false;
                        
                        for (LivingEntity target : targets) {
                            if (target.getUUID().equals(charmedSourceUuid)) {
                                targetsFriend = true;
                                break;
                            }
                        }
                        
                        if (!targetsFriend && spell.getAoEShape() != com.dndmod.dndmod.spell.Spell.AoEShape.NONE) {
                            com.dndmod.dndmod.spell.Spell.AoEShape shape = spell.getAoEShape();
                            net.minecraft.world.phys.Vec3 origin = (shape == com.dndmod.dndmod.spell.Spell.AoEShape.CONE
                                    || shape == com.dndmod.dndmod.spell.Spell.AoEShape.LINE)
                                    ? player.getEyePosition()
                                    : ((resolvedBlockPos != null)
                                            ? net.minecraft.world.phys.Vec3.atCenterOf(resolvedBlockPos)
                                            : player.position());
                            net.minecraft.world.phys.Vec3 direction = player.getLookAngle();
                            java.util.List<LivingEntity> aoeTargets = spell.getAoETargets(player, origin, direction, false);
                            for (LivingEntity target : aoeTargets) {
                                if (target.getUUID().equals(charmedSourceUuid)) {
                                    targetsFriend = true;
                                    break;
                                }
                            }
                        }
                        
                        if (targetsFriend) {
                            player.displayClientMessage(Component.translatable("message.dndmod.charmed_friend"), true);
                            return;
                        }
                    }
                }

                // --- ALL VALIDATIONS PASSED: NOW CONSUME RESOURCES ---
                boolean characterSynced = false;
                if (racialFreeAvailable && !isCreative && !racialUsedKey.isEmpty()) {
                    player.getPersistentData().putBoolean(racialUsedKey, true);
                }
                if (isShapechangerFreeSelfCast && !isCreative) {
                    com.dndmod.dndmod.event.HotbarLayoutManager.getPersistedData(player).putBoolean("ShapechangerUsed", true);
                    CombatLogManager.logAndSync("[Умение] Перевёртыш: Превращение применено на себя без траты ячейки (1/отдых).", player);
                }
                if ("arcane_recovery".equals(spell.getId()) && !isCreative) {
                    data.setClassResourceCharges(data.getClassResourceCharges() - packet.castLevel());
                    characterSynced = true;
                }
                if (needsClassChargeSpend && !isCreative) {
                    data.setClassResourceCharges(data.getClassResourceCharges() - 1);
                    characterSynced = true;
                }
                if (!isCreative && !isCustomRecast && spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddSpend && ddSpend.hasCustomResourceCosts()) {
                    ddSpend.consumeCustomResources(player, data, neededLevel);
                    characterSynced = true;
                }

                if (useSlot) {
                    if (!isCreative) {
                        data.setCurrentSpellSlots(neededLevel, currentSlotsBeforeCast - 1);
                        characterSynced = true;
                    }

                    // EXPERT DIVINATION: 6th level wizard of school of divination, casting divination spell level >= 2
                    if (!isCreative && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXPERT_DIVINATION) 
                            && spell.getSchool() == com.dndmod.dndmod.spell.MagicSchool.DIVINATION 
                            && neededLevel >= 2) {
                        
                        int restoreLevel = -1;
                        for (int lvl = Math.min(5, neededLevel - 1); lvl >= 1; lvl--) {
                            if (data.getCurrentSpellSlots(lvl) < data.getMaxSpellSlots(lvl)) {
                                restoreLevel = lvl;
                                break;
                            }
                        }
                        
                        if (restoreLevel != -1) {
                            int currentRestored = data.getCurrentSpellSlots(restoreLevel);
                            data.setCurrentSpellSlots(restoreLevel, currentRestored + 1);
                            CombatLogManager.logAndSync("Эксперт прорицания: восстановлена израсходованная ячейка заклинания " + restoreLevel + "-го уровня!", player);
                        }
                    }
                }

                if (!isCreative && !isCustomRecast) {
                    spell.consumeMaterials(player);
                }

                if (hasActiveMetamagic) {
                    if (!isCreative) {
                        data.setClassResourceCharges(data.getClassResourceCharges() - spCost);
                        characterSynced = true;
                    }

                    // Set transient NBT flags for spell effect processing
                    player.getPersistentData().putString("CurrentCastingMetamagic", activeMeta);

                    // Auto-deactivate active metamagic after consume
                    player.getPersistentData().remove("ActiveMetamagic");
                    player.getPersistentData().remove("ActiveMetamagicExpiryTick");
                    PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket("", 0));
                }

                if (characterSynced) {
                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                }

                player.getPersistentData().remove("BlessedHealerTriggeredThisCast");
                player.getPersistentData().putInt("ActiveCastSpellLevel", neededLevel);
                if (spell.getSchool() != null) {
                    player.getPersistentData().putString("ActiveCastSpellSchool", spell.getSchool().name());
                } else {
                    player.getPersistentData().putString("ActiveCastSpellSchool", "NONE");
                }
                // Arcane Ward (Магическая защита)
                if (spell.getSchool() == com.dndmod.dndmod.spell.MagicSchool.ABJURATION && spell.getLevel() >= 1) {
                    if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.ARCANE_WARD)) {
                        int currentWard = player.getPersistentData().getInt("ArcaneWardHp");
                        int maxWard = player.getPersistentData().getInt("ArcaneWardMaxHp");
                        int wizardLevel = data.getLevel();
                        int intMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.INTELLIGENCE);
                        int limit = 2 * wizardLevel + intMod;

                        if (currentWard <= 0) {
                            currentWard = limit;
                            maxWard = limit;
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Магическая защита активирована: " + limit + " ОЗ.", player);
                        } else {
                            int healAmt = 2 * neededLevel;
                            currentWard = Math.min(limit, currentWard + healAmt);
                            maxWard = limit;
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Магическая защита восстановила " + healAmt + " ОЗ. Текущее значение: " + currentWard + "/" + limit, player);
                        }

                        player.getPersistentData().putInt("ArcaneWardHp", currentWard);
                        player.getPersistentData().putInt("ArcaneWardMaxHp", maxWard);

                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                                player,
                                new com.dndmod.dndmod.network.packet.SyncArcaneWardPacket(player.getId(), currentWard, maxWard)
                        );
                    }
                }

                // Безопасное перемещение (Школа Вызова, 6 ур.): перезаряжается при наложении заклинания Вызова 1+ ур.
                if (spell.getSchool() == com.dndmod.dndmod.spell.MagicSchool.CONJURATION
                        && spell.getLevel() >= 1
                        && !(spell instanceof com.dndmod.dndmod.spell.FeatureSpell)
                        && !(spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddConj && ddConj.isFeatureLike())
                        && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.BENIGN_TRANSPOSITION)) {
                    if (com.dndmod.dndmod.spell.custom.CustomAbilityResourceManager.restorePool(player, "benign_transposition", 1)) {
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Безопасное перемещение перезаряжено!", player);
                    }
                }

                // Сохраняем вводы движения из пакета в NBT игрока перед вызовом cast() и гарантированно очищаем в finally
                player.getPersistentData().putFloat("MisleadCastXxa", packet.xxa());
                player.getPersistentData().putFloat("MisleadCastZza", packet.zza());
                player.getPersistentData().putBoolean("MisleadCastJumping", packet.jumping());
                player.getPersistentData().putBoolean("MisleadCastSprinting", packet.sprinting());
                player.getPersistentData().putBoolean("MisleadCastSneaking", packet.sneaking());
                player.getPersistentData().putBoolean("MisleadCastSwimming", packet.swimming());
                if (packet.chosenOption() != null && !packet.chosenOption().isBlank()) {
                    player.getPersistentData().putString("ActiveCastChosenOption", packet.chosenOption());
                } else {
                    player.getPersistentData().remove("ActiveCastChosenOption");
                }

                try {
                    spell.cast(player, targets, resolvedBlockPos, neededLevel);
                } finally {
                    player.getPersistentData().remove("ActiveCastChosenOption");
                    player.getPersistentData().remove("MisleadCastXxa");
                    player.getPersistentData().remove("MisleadCastZza");
                    player.getPersistentData().remove("MisleadCastJumping");
                    player.getPersistentData().remove("MisleadCastSprinting");
                    player.getPersistentData().remove("MisleadCastSneaking");
                    player.getPersistentData().remove("MisleadCastSwimming");

                    player.getPersistentData().remove("ActiveCastSpellLevel");
                    player.getPersistentData().remove("ActiveCastSpellSchool");
                    player.getPersistentData().remove("BlessedHealerTriggeredThisCast");
                    player.getPersistentData().remove("CurrentCastingMetamagic");
                }

                com.dndmod.dndmod.magic.WildMagicManager.checkAndTriggerSurge(player, spell);
                com.dndmod.dndmod.event.ModEvents.sendNotification(player, "spell.dndmod." + spell.getId(), spell.getId());

                // БАГФИКС: Классовые способности Жреца 0-го уровня (наследующие Spell напрямую, например turn_undead, preserve_life)
                // ошибочно обновляли LastCantripCastTime, позволяя активировать «Боевую магию» без каста заговора.
                // ПРИЧИНА: Дублировалась ручная проверка вместо единого источника истины SpellSelectionRules.isCantrip(spell).
                if (com.dndmod.dndmod.character.SpellSelectionRules.isCantrip(spell)) {
                    player.getPersistentData().putLong("LastCantripCastTime", player.level().getGameTime());
                }

                if (spell.isVerbal()) {
                    player.gameEvent(net.minecraft.world.level.gameevent.GameEvent.INSTRUMENT_PLAY);
                }

                // Фикс перезарядки дополнительной атаки для приемов и кары паладина.
                // Причина бага: При касте кары ("divine_punishment") или приемов-заклинаний, кулдаун хардкодился в 120 тиков.
                // Решение: Если это кара или боевой прием (casting time action), запускаем triggerLayout1Cooldown(player, isCombatAction).
                // Для заклинаний Layout 2 (бонусных) используем triggerLayout2Cooldown.
                boolean isCombatAction = "divine_punishment".equals(spell.getId()) || (com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(spell.getId()) != null && !spell.isBonusAction());
                
                // ФИКС БАГА: Пляшущие огоньки не перезаряжались, если кастовать их подряд 4 раза, и перезарядка срабатывала только при смене заклинания.
                // ПРИЧИНА БАГА: Для "dancing_lights" кулдаун откладывался (pending = true), чтобы игрок мог выставить до 4 огоньков без КД.
                // Но логика не проверяла, достиг ли игрок лимита в 4 огонька прямо во время каста подряд, из-за чего после 4 каста КД не запускался автоматически.
                // РЕШЕНИЕ: После каста проверяем количество огоньков в NBT ("DancingLightsPositions"). Если их 4 или больше, запускаем кулдаун
                // немедленно и сбрасываем флаг отложенной перезарядки (pending).
                if ("dancing_lights".equals(spell.getId())) {
                    net.minecraft.nbt.ListTag posList = player.getPersistentData().getList("DancingLightsPositions", 10);
                    if (posList.size() >= 4) {
                        if (!isCreative) {
                            if (isQuickenedCast || activeLayout == 2) {
                                com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(player);
                            } else if (activeLayout == 1) {
                                com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(player, false);
                            }
                        }
                        player.getPersistentData().remove("dndmod_dancing_lights_cast_pending");
                        player.getPersistentData().remove("dndmod_dancing_lights_cast_layout");
                    } else {
                        player.getPersistentData().putBoolean("dndmod_dancing_lights_cast_pending", true);
                        player.getPersistentData().putInt("dndmod_dancing_lights_cast_layout", activeLayout);
                    }
                } else if (!isCreative) {
                    if (isReactionSpell) {
                        com.dndmod.dndmod.combat.ReactionManager.consumeReaction(player, spell.getId());
                    } else if (isQuickenedCast || activeLayout == 2) {
                        com.dndmod.dndmod.event.ModEvents.triggerLayout2Cooldown(player);
                    } else if (activeLayout == 1) {
                        com.dndmod.dndmod.event.ModEvents.triggerLayout1Cooldown(player, isCombatAction);
                    }
                }
            }
        });
    }
}

