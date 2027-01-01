package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterSubrace;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.character.RacialTraitsHelper;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.ClientMageHandController;
import com.dndmod.dndmod.combat.ReactionManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.MetamagicRegistry;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.LightLayer;

import java.util.Set;

/**
 * Единый клиентский валидатор предусловий активации FP-анимаций (заклинания и все 80 классовых способностей).
 *
 * БАГФИКС: Анимации подготовки и применения запускались даже при нехватке ресурсов/ячеек/зарядов,
 * активном кулдауне раскладки, отсутствии нужного оружия или обязательного состояния (Ярость, Бешенство, Боевая магия).
 * ПРИЧИНА: Контроллеры FpClassAbilityController и FpSpellCastController проверяли только наличие профиля,
 * игнорируя игровые условия активации.
 *
 * В режиме Креатива (player.isCreative()) проверки ресурсов и кулдаунов пропускаются,
 * но требования к экипированному оружию и обязательному состоянию сохраняются.
 */
public final class FpAbilityPreconditionChecker {

    private static final Set<String> ALLOWED_DURING_RAGE = Set.of(
            "rage", "frenzy", "frenzy_attack", "reckless_attack", "intimidating_presence",
            "phantom_eyes", "spirit_walker", "dash", "second_wind", "action_surge",
            "uncanny_dodge", "giant_slayer", "protection",
            "lunging_attack", "pushing_attack", "precision_attack", "goading_attack",
            "disarming_attack", "distracting_strike", "sweeping_attack", "rally",
            "feinting_attack", "evasive_footwork", "parry", "riposte"
    );

    private static final Set<String> NO_LAYOUT_COOLDOWN_ABILITIES = Set.of(
            "action_surge", "revert_form", "metamagic", "phantom_eyes"
    );

    private static final Set<String> COMBAT_ACTION_ABILITIES = Set.of(
            "divine_punishment", "reckless_attack", "guided_strike", "giant_slayer",
            "lunging_attack", "pushing_attack", "precision_attack", "goading_attack",
            "disarming_attack", "distracting_strike", "sweeping_attack"
    );

    private static final Set<String> BATTLE_MASTER_MANEUVERS = Set.of(
            "lunging_attack", "pushing_attack", "precision_attack", "goading_attack",
            "disarming_attack", "distracting_strike", "sweeping_attack", "rally",
            "feinting_attack", "evasive_footwork", "parry", "riposte"
    );

    private static final Set<String> CHANNEL_DIVINITY_ABILITIES = Set.of(
            "sacred_weapon", "turn_the_unholy", "turn_the_faithless", "abjure_enemy",
            "vow_of_enmity", "natures_wrath", "turn_undead", "preserve_life",
            "radiance_of_the_dawn", "guided_strike", "war_gods_blessing",
            "cloak_of_shadows", "charm_animals_and_plants"
    );

    private static final Set<String> SPELL_BACKED_CLASS_ABILITIES = Set.of(
            "hail_of_thorns", "lightning_arrow", "hunters_mark",
            "shield", "feather_fall", "hellish_rebuke"
    );

    private FpAbilityPreconditionChecker() {
    }

    public static boolean canPrepareSpell(LocalPlayer player, Spell spell) {
        if (spell == null || isHardIncapacitated(player)) {
            return false;
        }
        boolean isCreative = player.isCreative();
        CompoundTag nbt = player.getPersistentData();
        String id = spell.getId();

        // Ярость всегда блокирует наложение заклинаний (включая Креатив)
        if (nbt.getInt(NbtKeys.RAGE_TICKS) > 0) {
            return false;
        }
        if (!isCreative && wearsNonProficientArmorClient(player)) {
            return false;
        }
        if (spell.isVerbal() && isVerbalBlocked(player)) {
            return false;
        }
        if (!isCreative) {
            boolean isExitingMageHand = "mage_hand".equals(id) && ClientMageHandController.isActive();
            if (ReactionManager.isReactionAbility(id)) {
                if (nbt.getInt(ReactionManager.NBT_REACTION_COOLDOWN) > 0) {
                    return false;
                }
            } else if (!isExitingMageHand) {
                int layout = ModEvents.getActiveLayout(player);
                if (layout == 1 || (layout == 0 && !spell.isBonusAction())) {
                    if (nbt.getInt(NbtKeys.DND_LAYOUT1_COOLDOWN) > 0) {
                        return false;
                    }
                }
                if (layout == 2 || (layout == 0 && spell.isBonusAction())) {
                    if (nbt.getInt(NbtKeys.DND_LAYOUT2_COOLDOWN) > 0) {
                        return false;
                    }
                }
            }

            if ("mending".equals(id) && player.totalExperience < 100) {
                return false;
            }
            if (spell.getLevel() > 0 && !isFreeSlotSpellException(player, spell, nbt)) {
                if (!hasAnySpellSlotAtOrAbove(spell.getLevel())) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean canTriggerSpellCast(LocalPlayer player, Spell spell) {
        return canPrepareSpell(player, spell);
    }

    public static boolean canPrepareClassAbility(LocalPlayer player, String rawAbilityId) {
        if (rawAbilityId == null || rawAbilityId.isEmpty() || isHardIncapacitated(player)) {
            return false;
        }
        String normId = FpClassAbilityProfile.normalizeId(rawAbilityId);
        if (normId == null || FpClassAbilityProfile.get(normId) == null) {
            return false;
        }

        boolean isCreative = player.isCreative();
        CompoundTag nbt = player.getPersistentData();
        int mask = nbt.getInt(NbtKeys.FP_ABILITY_STATE_MASK);
        int rageTicks = nbt.getInt(NbtKeys.RAGE_TICKS);
        int frenzyTicks = nbt.getInt("FrenzyTicks");
        int activeLayout = ModEvents.getActiveLayout(player);
        ItemStack combatWeapon = resolveActiveCombatWeapon(player);

        // Активная Ярость блокирует магические/небоевые умения (как в FeatureAbilityHandler)
        if (rageTicks > 0 && !ALLOWED_DURING_RAGE.contains(normId)) {
            return false;
        }

        // Кулдауны раскладок и реакции (пропускаются в Креативе)
        if (!isCreative) {
            if (ReactionManager.isReactionAbility(rawAbilityId) || ReactionManager.isReactionAbility(normId)) {
                if (nbt.getInt(ReactionManager.NBT_REACTION_COOLDOWN) > 0) {
                    return false;
                }
            } else if (!NO_LAYOUT_COOLDOWN_ABILITIES.contains(normId)) {
                if (COMBAT_ACTION_ABILITIES.contains(normId)) {
                    if (nbt.getInt(NbtKeys.DND_LAYOUT1_COMBAT_COOLDOWN) > 0) {
                        return false;
                    }
                    if (activeLayout == 1 && nbt.getInt(NbtKeys.DND_LAYOUT1_COOLDOWN) > 0) {
                        return false;
                    }
                } else if (activeLayout == 1) {
                    if (nbt.getInt(NbtKeys.DND_LAYOUT1_COOLDOWN) > 0) {
                        return false;
                    }
                } else if (activeLayout == 2) {
                    if (nbt.getInt(NbtKeys.DND_LAYOUT2_COOLDOWN) > 0) {
                        return false;
                    }
                }
            }
        }

        // Проверки состояния, доспехов и оружия (выполняются ВСЕГДА, включая Креатив)
        if (!checkStateAndWeaponPreconditions(player, normId, nbt, mask, rageTicks, frenzyTicks, activeLayout, combatWeapon)) {
            return false;
        }

        // Проверки ресурсов, зарядов, пулов и владения доспехами (пропускаются в Креативе)
        if (!isCreative && !checkResourcePreconditions(player, rawAbilityId, normId, nbt, mask)) {
            return false;
        }
        return true;
    }

    public static boolean canTriggerClassAbility(LocalPlayer player, String rawAbilityId) {
        return canPrepareClassAbility(player, rawAbilityId);
    }

    private static boolean checkStateAndWeaponPreconditions(
            LocalPlayer player,
            String normId,
            CompoundTag nbt,
            int mask,
            int rageTicks,
            int frenzyTicks,
            int activeLayout,
            ItemStack combatWeapon) {
        return switch (normId) {
            case "rage" -> !ModEvents.isWearingDndHeavyArmor(player) && rageTicks <= 0;
            case "frenzy" -> rageTicks > 0 && frenzyTicks <= 0;
            case "frenzy_attack" -> rageTicks > 0 && frenzyTicks > 0
                    && !isRangedWeapon(combatWeapon)
                    && WeaponManager.isTwoHandedValid(player, combatWeapon);
            case "war_magic_attack" -> (mask & NbtKeys.FP_MASK_WAR_MAGIC_READY) != 0
                    && WeaponManager.isTwoHandedValid(player, combatWeapon);
            case "revert_form" -> !nbt.getString(NbtKeys.ACTIVE_WILD_SHAPE).isEmpty();
            case "weapon_bond" -> {
                int targetSlot = (activeLayout == 0)
                        ? player.getInventory().selected
                        : HotbarLayoutManager.loadLayoutSelectedSlot(player, 0);
                ItemStack slotStack = HotbarLayoutManager.getNormalHotbarItem(player, targetSlot);
                yield isRealCombatWeapon(slotStack)
                        || (slotStack.isEmpty() && (mask & NbtKeys.FP_MASK_HAS_WEAPON_BOND) != 0);
            }
            case "sacred_weapon", "divine_punishment",
                 "lunging_attack", "sweeping_attack", "parry", "riposte", "feinting_attack" ->
                    isMeleeWeapon(combatWeapon) && WeaponManager.isTwoHandedValid(player, combatWeapon);
            case "reckless_attack" ->
                    !isRangedWeapon(combatWeapon) && WeaponManager.isTwoHandedValid(player, combatWeapon);
            case "war_priest_attack", "guided_strike",
                 "pushing_attack", "precision_attack", "goading_attack",
                 "disarming_attack", "distracting_strike" ->
                    isRealCombatWeapon(combatWeapon) && WeaponManager.isTwoHandedValid(player, combatWeapon);
            case "hail_of_thorns", "lightning_arrow" -> isRangedWeapon(combatWeapon);
            case "protection" -> hasShieldEquipped(player);
            case "one_with_shadows" -> {
                BlockPos pos = BlockPos.containing(player.getEyePosition(1.0F));
                int blockLight = player.level().getBrightness(LightLayer.BLOCK, pos);
                int skyLight = player.level().getBrightness(LightLayer.SKY, pos) - player.level().getSkyDarken();
                yield Math.max(blockLight, skyLight) <= 7;
            }
            default -> true;
        };
    }

    private static boolean checkResourcePreconditions(
            LocalPlayer player,
            String rawAbilityId,
            String normId,
            CompoundTag nbt,
            int mask) {
        if (SPELL_BACKED_CLASS_ABILITIES.contains(normId)) {
            if (wearsNonProficientArmorClient(player)) {
                return false;
            }
            Spell s = SpellRegistry.getSpell(rawAbilityId);
            if (s != null && s.isVerbal() && isVerbalBlocked(player)) {
                return false;
            }
            return switch (normId) {
                case "lightning_arrow" -> hasAnySpellSlotAtOrAbove(3);
                case "hunters_mark" -> ClientCharacterData.huntersMarkCanRecast || hasAnySpellSlotAtOrAbove(1);
                default -> hasAnySpellSlotAtOrAbove(1);
            };
        }

        if (BATTLE_MASTER_MANEUVERS.contains(normId)) {
            return ClientCharacterData.classResourceCharges > 0;
        }
        if (CHANNEL_DIVINITY_ABILITIES.contains(normId)) {
            return ClientCharacterData.classResourceCharges > 0;
        }

        return switch (normId) {
            case "divine_punishment" -> hasAnySpellSlotAtOrAbove(1);
            case "rage", "bardic_inspiration", "combat_inspiration", "cutting_words",
                 "elemental_affinity" -> ClientCharacterData.classResourceCharges > 0;
            case "invoke_duplicity" -> ClientCharacterData.classResourceCharges > 0
                    || nbt.getBoolean(NbtKeys.IS_CONTROLLING_CLONE);
            case "combat_inspiration_ac" -> ClientCharacterData.combatInspirationDice > 0;
            case "wild_shape" -> {
                String formId = rawAbilityId.startsWith("wild_shape_")
                        ? rawAbilityId.substring("wild_shape_".length())
                        : "";
                int cost = ("blaze".equals(formId) || "breeze".equals(formId)) ? 2 : 1;
                yield ClientCharacterData.classResourceCharges >= cost;
            }
            case "arcane_recovery" -> ClientCharacterData.classResourceCharges >= 1 && hasAnyMissingSpellSlot();
            case "druid_recovery" -> hasAnyMissingSpellSlot();
            case "slot_to_sorcery_points" -> hasAnySpellSlotAtOrAbove(1);
            case "sorcery_points_to_slot" -> ClientCharacterData.classResourceCharges >= 2;
            case "metamagic" -> {
                MetamagicRegistry.MetamagicInfo info = MetamagicRegistry.getInfo(rawAbilityId);
                int cost = (info != null) ? Math.max(1, info.baseCost()) : 1;
                yield ClientCharacterData.classResourceCharges >= cost;
            }
            case "second_wind" -> (mask & NbtKeys.FP_MASK_SECOND_WIND_USED) == 0;
            case "action_surge" -> (mask & NbtKeys.FP_MASK_ACTION_SURGE_USED) == 0;
            case "dragon_breath" -> (mask & NbtKeys.FP_MASK_DRAGON_BREATH_USED) == 0;
            case "lay_on_hands" -> (mask & NbtKeys.FP_MASK_LAY_ON_HANDS_USED) == 0;
            case "tides_of_chaos" -> (mask & NbtKeys.FP_MASK_TIDES_OF_CHAOS_USED) == 0;
            case "war_priest_attack" -> {
                int maxCharges = Math.max(1, ClientCharacterData.getAbilityModifier(AbilityType.WISDOM));
                yield nbt.getInt(NbtKeys.WAR_PRIEST_SPENT_CHARGES) < maxCharges;
            }
            case "dampen_elements" -> nbt.getInt("DampenElementsCooldownTicks") <= 0;
            case "projected_ward" -> nbt.getInt("ArcaneWardHp") > 0;
            default -> true;
        };
    }

    private static boolean isFreeSlotSpellException(LocalPlayer player, Spell spell, CompoundTag nbt) {
        String id = spell.getId();
        if (RacialTraitsHelper.isRacialInnateSpell(ClientCharacterData.characterSubrace, ClientCharacterData.level, id)) {
            return true;
        }
        if ("false_life".equals(id) && ClientCharacterData.eldritchInvocations.contains("fiendish_vigor")) {
            return true;
        }
        if ("hunters_mark".equals(id) && ClientCharacterData.huntersMarkCanRecast) {
            return true;
        }
        if ("mislead".equals(id) && nbt.getBoolean(NbtKeys.IS_CONTROLLING_CLONE)) {
            return true;
        }
        if (("heat_metal".equals(id) || "moonbeam".equals(id) || "vampiric_touch".equals(id) || "far_step".equals(id))
                && id.equals(ClientCharacterData.activeConcentrationSpell)) {
            return true;
        }
        return spell instanceof DataDrivenSpell dd
                && dd.supportsRecast()
                && dd.isRecastFreeSlot()
                && id.equals(ClientCharacterData.activeConcentrationSpell);
    }

    private static boolean isHardIncapacitated(LocalPlayer player) {
        if (player == null || !ClientCharacterData.characterCreated) {
            return true;
        }
        CompoundTag nbt = player.getPersistentData();
        return ModEffects.isIncapacitated(player)
                || player.hasEffect(ModEffects.PETRIFIED)
                || player.hasEffect(ModEffects.PARALYZED)
                || nbt.contains(NbtKeys.PETRIFIED_TICKS)
                || nbt.getInt("CrownOfMadnessTicks") > 0;
    }

    private static boolean isVerbalBlocked(LocalPlayer player) {
        CompoundTag nbt = player.getPersistentData();
        return player.hasEffect(ModEffects.SILENCED)
                || nbt.getInt("SilenceTicks") > 0
                || player.hasEffect(MobEffects.WITHER)
                || nbt.getInt("WildMagicVerbalRestrictedTicks") > 0;
    }

    /**
     * Клиентская проверка доспехов без владения по ClientCharacterData (не обращаясь к пустому клиентскому capability).
     */
    private static boolean wearsNonProficientArmorClient(LocalPlayer player) {
        CharacterClass cls = ClientCharacterData.characterClass;
        if (player == null || cls == null) {
            return false;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) {
                ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty() && !isProficientClient(cls, ArmorRegistry.getArmorType(stack.getItem()))) {
                    return true;
                }
            }
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.isEmpty()) {
                ArmorType type = ArmorRegistry.getArmorType(stack.getItem());
                if (type == ArmorType.SHIELD && !isProficientClient(cls, type)) {
                    return true;
                }
            }
        }
        int activeLayout = ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            int normalSlot = HotbarLayoutManager.loadLayoutSelectedSlot(player, 0);
            ItemStack normalStack = HotbarLayoutManager.getNormalHotbarItem(player, normalSlot);
            if (!normalStack.isEmpty()) {
                ArmorType type = ArmorRegistry.getArmorType(normalStack.getItem());
                if (type == ArmorType.SHIELD && !isProficientClient(cls, type)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isProficientClient(CharacterClass cls, ArmorType type) {
        if (cls == null || type == null || type == ArmorType.NONE) {
            return true;
        }
        boolean classProf = switch (cls) {
            case WARRIOR, PALADIN -> true;
            case BARBARIAN, RANGER, DRUID, CLERIC ->
                    (type == ArmorType.LIGHT || type == ArmorType.MEDIUM || type == ArmorType.SHIELD);
            case BARD, ROGUE, WARLOCK -> (type == ArmorType.LIGHT);
            case SORCERER, WIZARD -> false;
        };
        if (classProf) {
            return true;
        }
        if (ClientCharacterData.hasFeature(ClassFeatureType.VALOR_BONUS_PROFICIENCIES)
                && (type == ArmorType.MEDIUM || type == ArmorType.SHIELD)) {
            return true;
        }
        String subclass = ClientCharacterData.characterSubclass;
        if (cls == CharacterClass.CLERIC && type == ArmorType.HEAVY
                && (SubclassIdentifiers.TEMPEST_DOMAIN.equals(subclass)
                || SubclassIdentifiers.WAR_DOMAIN.equals(subclass)
                || SubclassIdentifiers.LIFE_DOMAIN.equals(subclass)
                || SubclassIdentifiers.NATURE_DOMAIN.equals(subclass))) {
            return true;
        }
        if (type == ArmorType.LIGHT && ClientCharacterData.hasFeat("lightly_armored")) {
            return true;
        }
        return ClientCharacterData.characterSubrace == CharacterSubrace.MOUNTAIN_DWARF
                && (type == ArmorType.LIGHT || type == ArmorType.MEDIUM);
    }

    private static boolean hasAnySpellSlotAtOrAbove(int minLevel) {
        for (int lvl = Math.max(1, minLevel); lvl <= 5; lvl++) {
            if (ClientCharacterData.getCurrentSpellSlots(lvl) > 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAnyMissingSpellSlot() {
        for (int lvl = 1; lvl <= 5; lvl++) {
            if (ClientCharacterData.getCurrentSpellSlots(lvl) < ClientCharacterData.getMaxSpellSlots(lvl)) {
                return true;
            }
        }
        return false;
    }

    public static ItemStack resolveActiveCombatWeapon(LocalPlayer player) {
        ItemStack actual = ModEvents.getActualCombatWeapon(player, player.getInventory().getSelected());
        if (actual == null || actual.isEmpty()
                || actual.is(ModItems.CLASS_ABILITY.get())
                || actual.is(ModItems.BATTLE_MANEUVER.get())
                || actual.is(ModItems.SPELL_SCROLL.get())) {
            return ItemStack.EMPTY;
        }
        return actual;
    }

    public static boolean isRangedWeapon(ItemStack s) {
        return s != null && !s.isEmpty()
                && (s.is(Items.BOW) || s.is(Items.CROSSBOW)
                || s.getItem() instanceof BowItem
                || s.getItem() instanceof CrossbowItem);
    }

    public static boolean isMeleeWeapon(ItemStack s) {
        return s != null && !s.isEmpty() && !isRangedWeapon(s)
                && (WeaponStatsRegistry.isWeapon(s.getItem())
                || s.getItem() instanceof SwordItem
                || s.getItem() instanceof AxeItem
                || s.getItem() instanceof TridentItem);
    }

    public static boolean isRealCombatWeapon(ItemStack s) {
        return isMeleeWeapon(s) || isRangedWeapon(s);
    }

    public static boolean hasShieldEquipped(LocalPlayer player) {
        if (player == null) {
            return false;
        }
        if (player.getOffhandItem().getItem() instanceof ShieldItem
                || player.getMainHandItem().getItem() instanceof ShieldItem) {
            return true;
        }
        int activeLayout = ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            int normalSlot = HotbarLayoutManager.loadLayoutSelectedSlot(player, 0);
            return HotbarLayoutManager.getNormalHotbarItem(player, normalSlot).getItem() instanceof ShieldItem;
        }
        return false;
    }
}
