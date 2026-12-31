package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.Maneuver;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenManeuver;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class SpellTooltipHandler {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        if (stack.is(ModItems.CLASS_ABILITY.get())) {
            List<Component> tooltip = event.getToolTip();
            net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
            if (abilityId.isEmpty() && customData != null) {
                abilityId = customData.copyTag().getString("SpellId");
            }
            if (abilityId.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.empty_ability").withStyle(ChatFormatting.GRAY));
                return;
            }

            Spell spell = SpellRegistry.getSpell(abilityId);
            if (spell != null) {
                SpellDefinition def = (spell instanceof DataDrivenSpell dd) ? dd.getDefinition() : null;
                boolean isDataDriven = def != null;
                Component displayName = isDataDriven
                        ? Component.literal(spell.getName())
                        : Component.translatable("spell.dndmod." + spell.getId());
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, displayName.copy().withStyle(ChatFormatting.WHITE));
                }

                boolean isWildShapeAbility = "wild_shape".equals(abilityId) || (abilityId != null && abilityId.startsWith("wild_shape_"));
                boolean isBonusWildShape = isWildShapeAbility && com.dndmod.dndmod.client.ClientCharacterData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.COMBAT_WILD_SHAPE);
                boolean isBonusAction;
                if (isBonusWildShape) {
                    isBonusAction = true;
                } else if ("dash".equals(abilityId)) {
                    boolean isBonusDash = false;
                    if (com.dndmod.dndmod.client.ClientCharacterData.subclassOption != null) {
                        java.util.List<String> list = java.util.Arrays.asList(com.dndmod.dndmod.client.ClientCharacterData.subclassOption.split(","));
                        if (list.contains("totem_phantom")) {
                            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                            if (mc.player != null && mc.player.getPersistentData().getInt("RageTicks") > 0 &&
                                com.dndmod.dndmod.event.ModEvents.isWearingAccessory(mc.player, com.dndmod.dndmod.item.ModItems.MEMBRANE_NECKLESS.get()) &&
                                !com.dndmod.dndmod.item.ArmorRegistry.isWearingHeavyArmor(mc.player)) {
                                isBonusDash = true;
                            }
                        }
                    }
                    isBonusAction = isBonusDash;
                } else if (def != null) {
                    isBonusAction = def.bonusAction;
                } else if ("rage".equals(abilityId) || "second_wind".equals(abilityId)
                        || "bardic_inspiration".equals(abilityId) || "combat_inspiration".equals(abilityId) || "cutting_words".equals(abilityId)
                        || "frenzy".equals(abilityId) || "frenzy_attack".equals(abilityId) || "phantom_eyes".equals(abilityId)
                        || "action_surge".equals(abilityId) || "war_magic_attack".equals(abilityId) || "vow_of_enmity".equals(abilityId)) {
                    isBonusAction = true;
                } else {
                    isBonusAction = spell.isBonusAction();
                }

                String headerKey = (def != null && def.isRacialAbility())
                        ? "tooltip.dndmod.racial_ability_header"
                        : "tooltip.dndmod.class_ability_header";
                appendConstructorTooltip(tooltip, displayName, headerKey, spell, def, isBonusAction, false, "feature_tooltip.dndmod." + abilityId);
            } else {
                tooltip.add(Component.translatable("tooltip.dndmod.unknown_ability", abilityId).withStyle(ChatFormatting.RED));
            }
        }

        if (stack.getItem() instanceof com.dndmod.dndmod.item.WrittenSpellScrollItem) {
            List<Component> tooltip = event.getToolTip();
            Spell spell = com.dndmod.dndmod.item.WrittenSpellScrollItem.getStoredSpell(stack);
            if (spell == null) {
                tooltip.add(Component.translatable("message.dndmod.scroll_empty").withStyle(ChatFormatting.GRAY));
                return;
            }
            if (!com.dndmod.dndmod.item.ItemIdentificationManager.isIdentified(stack)) {
                return;
            }
            SpellDefinition def = (spell instanceof DataDrivenSpell dd) ? dd.getDefinition() : null;
            Component displayName = (def != null)
                    ? Component.translatableWithFallback("spell.dndmod." + spell.getId(), spell.getName())
                    : Component.translatable("spell.dndmod." + spell.getId());
            appendConstructorTooltip(tooltip, displayName, "tooltip.dndmod.spell_header", spell, def, spell.isBonusAction(), true, null);
            tooltip.add(Component.empty());
            net.minecraft.client.Minecraft mcScroll = net.minecraft.client.Minecraft.getInstance();
            boolean isCreativeScroll = mcScroll.player != null && mcScroll.player.isCreative();
            boolean alreadyKnownScroll = spell.getLevel() == 0
                    ? com.dndmod.dndmod.client.ClientCharacterData.knownCantrips.contains(spell.getId())
                    : com.dndmod.dndmod.client.ClientCharacterData.knownSpells.contains(spell.getId());
            if (alreadyKnownScroll) {
                tooltip.add(Component.translatable("tooltip.dndmod.scroll_already_known").withStyle(ChatFormatting.GREEN));
            } else if (isCreativeScroll) {
                tooltip.add(Component.translatable("tooltip.dndmod.scroll_can_scribe_creative").withStyle(ChatFormatting.AQUA));
            } else if (!com.dndmod.dndmod.client.ClientCharacterData.characterCreated
                    || com.dndmod.dndmod.client.ClientCharacterData.characterClass != com.dndmod.dndmod.character.CharacterClass.WIZARD) {
                tooltip.add(Component.translatable("tooltip.dndmod.scroll_wizard_only").withStyle(ChatFormatting.GRAY));
            } else if (com.dndmod.dndmod.item.WrittenSpellScrollItem.isFeatureSpell(spell)
                    || !spell.getAllowedClasses().contains(com.dndmod.dndmod.character.CharacterClass.WIZARD)) {
                tooltip.add(Component.translatable("tooltip.dndmod.scroll_not_wizard_spell").withStyle(ChatFormatting.RED));
            } else if (spell.getLevel() > 0 && com.dndmod.dndmod.client.ClientCharacterData.getMaxSpellSlots(spell.getLevel()) <= 0) {
                tooltip.add(Component.translatable("tooltip.dndmod.scroll_need_slot_level", spell.getLevel()).withStyle(ChatFormatting.RED));
            } else {
                tooltip.add(Component.translatable("tooltip.dndmod.scroll_can_scribe").withStyle(ChatFormatting.AQUA));
                int copyCost = com.dndmod.dndmod.item.WrittenSpellScrollItem.getCopyCostNuggets(
                        com.dndmod.dndmod.client.ClientCharacterData.characterClass,
                        com.dndmod.dndmod.client.ClientCharacterData.characterSubclass,
                        com.dndmod.dndmod.client.ClientCharacterData.level,
                        spell);
                if (copyCost > 0) {
                    int available = mcScroll.player != null
                            ? com.dndmod.dndmod.item.WrittenSpellScrollItem.countCurrencyInNuggets(mcScroll.player)
                            : 0;
                    boolean discounted = com.dndmod.dndmod.item.WrittenSpellScrollItem.hasSavantDiscount(
                            com.dndmod.dndmod.client.ClientCharacterData.characterClass,
                            com.dndmod.dndmod.client.ClientCharacterData.characterSubclass,
                            com.dndmod.dndmod.client.ClientCharacterData.level,
                            spell);
                    tooltip.add(Component.translatable(
                            discounted ? "tooltip.dndmod.scroll_copy_cost_savant" : "tooltip.dndmod.scroll_copy_cost",
                            copyCost, available
                    ).withStyle(available >= copyCost ? ChatFormatting.GOLD : ChatFormatting.RED));
                }
            }
            return;
        }

        if (com.dndmod.dndmod.character.WizardSchoolMechanicsManager.isConjuredItem(stack)) {
            net.minecraft.client.Minecraft mcConj = net.minecraft.client.Minecraft.getInstance();
            long now = mcConj.level != null ? mcConj.level.getGameTime() : 0L;
            long remainingTicks = com.dndmod.dndmod.character.WizardSchoolMechanicsManager.getConjuredRemainingTicks(stack, now);
            int remainingSec = Math.max(0, (int) ((remainingTicks + 19L) / 20L));
            event.getToolTip().add(Component.translatable("tooltip.dndmod.conjured_item", remainingSec)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        if (com.dndmod.dndmod.character.WizardSchoolMechanicsManager.isTransmutersStone(stack)) {
            String benefit = com.dndmod.dndmod.character.WizardSchoolMechanicsManager.getTransmutersStoneBenefit(stack);
            String elem = com.dndmod.dndmod.character.WizardSchoolMechanicsManager.getTransmutersStoneElement(stack);
            if ("RESISTANCE".equalsIgnoreCase(benefit) && !elem.isEmpty()) {
                Component elemComp = Component.translatable("damage_type.dndmod." + elem.toLowerCase(java.util.Locale.ROOT));
                event.getToolTip().add(Component.translatable("tooltip.dndmod.transmuters_stone.resistance", elemComp)
                        .withStyle(ChatFormatting.AQUA));
            } else if (!benefit.isEmpty()) {
                event.getToolTip().add(Component.translatable("tooltip.dndmod.transmuters_stone." + benefit.toLowerCase(java.util.Locale.ROOT))
                        .withStyle(ChatFormatting.AQUA));
            }
        }

        if (stack.is(ModItems.SPELL_SCROLL.get()) || stack.is(ModItems.FIREBALL_SCROLL.get()) || stack.is(ModItems.FIREBOLT_SCROLL.get()) || stack.is(ModItems.MAGIC_MISSILE_SCROLL.get()) || stack.is(ModItems.MISTY_STEP_SCROLL.get()) || stack.is(ModItems.SCORCHING_RAY_SCROLL.get())) {
            List<Component> tooltip = event.getToolTip();
            String spellId = "";
            if (stack.is(ModItems.FIREBALL_SCROLL.get())) {
                spellId = "fireball";
            } else if (stack.is(ModItems.FIREBOLT_SCROLL.get())) {
                spellId = "firebolt";
            } else if (stack.is(ModItems.MAGIC_MISSILE_SCROLL.get())) {
                spellId = "magic_missile";
            } else if (stack.is(ModItems.MISTY_STEP_SCROLL.get())) {
                spellId = "misty_step";
            } else if (stack.is(ModItems.SCORCHING_RAY_SCROLL.get())) {
                spellId = "scorching_ray";
            } else {
                net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                spellId = (customData != null) ? customData.copyTag().getString("SpellId") : "";
            }
            if (spellId.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.empty_scroll").withStyle(ChatFormatting.GRAY));
                return;
            }

            Spell spell = SpellRegistry.getSpell(spellId);
            if (spell != null) {
                SpellDefinition def = (spell instanceof DataDrivenSpell dd) ? dd.getDefinition() : null;
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, Component.translatable("tooltip.dndmod.scroll_name", spell.getName()).withStyle(ChatFormatting.YELLOW));
                }
                appendConstructorTooltip(tooltip, Component.literal(spell.getName()), "tooltip.dndmod.spell_header", spell, def, spell.isBonusAction(), true, "spell.dndmod." + spell.getId() + ".desc");
            } else {
                tooltip.add(Component.translatable("tooltip.dndmod.unknown_spell", spellId).withStyle(ChatFormatting.RED));
            }
        }

        if (stack.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
            List<Component> tooltip = event.getToolTip();
            net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
            Maneuver maneuver = com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(maneuverId);
            if (maneuver != null) {
                boolean isCustom = maneuver instanceof DataDrivenManeuver;
                Component nameComp = isCustom
                        ? Component.literal(maneuver.getName())
                        : Component.translatable("spell.dndmod." + maneuver.getId());
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, nameComp.copy().withStyle(ChatFormatting.WHITE));
                }
                if (maneuver instanceof DataDrivenManeuver dd) {
                    appendConstructorTooltip(tooltip, nameComp, "tooltip.dndmod.maneuver_header", dd.getDelegate(), dd.getDefinition(), maneuver.isBonusAction(), false, "maneuver_desc.dndmod." + maneuverId);
                } else {
                    tooltip.add(Component.empty());
                    tooltip.add(Component.translatable("tooltip.dndmod.maneuver_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                    tooltip.add(Component.translatable("tooltip.dndmod.name_prefix").withStyle(ChatFormatting.GRAY)
                            .append(nameComp.copy().withStyle(ChatFormatting.WHITE)));
                    tooltip.add(Component.translatable("tooltip.dndmod.casting_time_prefix").withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable(maneuver.isBonusAction() ? "tooltip.dndmod.bonus_action" : "tooltip.dndmod.action").withStyle(ChatFormatting.WHITE)));
                    String descKey = "maneuver_desc.dndmod." + maneuverId;
                    if (Language.getInstance().has(descKey)) {
                        tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                                .append(Component.translatable(descKey).withStyle(ChatFormatting.WHITE)));
                    }
                }
            } else {
                tooltip.add(Component.translatable("tooltip.dndmod.unknown_maneuver", maneuverId).withStyle(ChatFormatting.RED));
            }
        }

        // Creative mode spellbook additions tooltip logic
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && mc.player.isCreative() && mc.screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) {
            String extractedId = null;
            if (stack.is(ModItems.CLASS_ABILITY.get()) || stack.is(ModItems.METAMAGIC_ABILITY.get())) {
                net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                extractedId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
                if (extractedId.isEmpty() && customData != null) {
                    extractedId = customData.copyTag().getString("SpellId");
                }
            } else if (stack.is(ModItems.BATTLE_MANEUVER.get())) {
                net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                extractedId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
            } else if (stack.is(ModItems.SPELL_SCROLL.get()) || stack.is(ModItems.FIREBALL_SCROLL.get()) || stack.is(ModItems.FIREBOLT_SCROLL.get()) || stack.is(ModItems.MAGIC_MISSILE_SCROLL.get()) || stack.is(ModItems.MISTY_STEP_SCROLL.get()) || stack.is(ModItems.SCORCHING_RAY_SCROLL.get())) {
                if (stack.is(ModItems.FIREBALL_SCROLL.get())) {
                    extractedId = "fireball";
                } else if (stack.is(ModItems.FIREBOLT_SCROLL.get())) {
                    extractedId = "firebolt";
                } else if (stack.is(ModItems.MAGIC_MISSILE_SCROLL.get())) {
                    extractedId = "magic_missile";
                } else if (stack.is(ModItems.MISTY_STEP_SCROLL.get())) {
                    extractedId = "misty_step";
                } else if (stack.is(ModItems.SCORCHING_RAY_SCROLL.get())) {
                    extractedId = "scorching_ray";
                } else {
                    net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    extractedId = (customData != null) ? customData.copyTag().getString("SpellId") : "";
                }
            }

            if (extractedId != null && !extractedId.isEmpty()) {
                com.dndmod.dndmod.client.ClientModEvents.hoveredSpellId = extractedId;
                
                List<Component> tooltip = event.getToolTip();
                tooltip.add(Component.empty());
                
                boolean alreadyKnown = com.dndmod.dndmod.client.ClientCharacterData.knownSpells.contains(extractedId)
                        || com.dndmod.dndmod.client.ClientCharacterData.knownCantrips.contains(extractedId)
                        || com.dndmod.dndmod.client.ClientCharacterData.chosenMetamagic.contains(extractedId)
                        || com.dndmod.dndmod.client.ClientCharacterData.eldritchInvocations.contains(extractedId);
                
                if (alreadyKnown) {
                    tooltip.add(Component.translatable("message.dndmod.already_added").withStyle(ChatFormatting.GREEN));
                } else {
                    tooltip.add(Component.translatable("message.dndmod.hold_w_to_add").withStyle(ChatFormatting.YELLOW));
                    int progress = com.dndmod.dndmod.client.ClientModEvents.creativeHoldWProgress;
                    if (progress > 0) {
                        int pct = (progress * 100) / 40;
                        int bars = progress / 4;
                        String barStr = "█".repeat(bars) + "░".repeat(10 - bars);
                        tooltip.add(Component.literal("  [" + barStr + "] " + pct + "%").withStyle(ChatFormatting.GREEN));
                    }
                }
            }
        }
    }

    /**
     * Единый построитель структурного тултипа строго из данных заклинания / конструктора {@link SpellDefinition}.
     * Само текстовое описание подставляется из {@code spell.getDescription()} либо локализации {@code fallbackDescKey}.
     */
    private static void appendConstructorTooltip(List<Component> tooltip,
                                                 Component displayName,
                                                 String headerKey,
                                                 Spell spell,
                                                 @Nullable SpellDefinition def,
                                                 boolean isBonusAction,
                                                 boolean showSchoolAndLevel,
                                                 @Nullable String fallbackDescKey) {
        tooltip.add(Component.empty());
        tooltip.add(Component.translatable(headerKey).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltip.add(Component.translatable("tooltip.dndmod.name_prefix").withStyle(ChatFormatting.GRAY)
                .append(displayName.copy().withStyle(ChatFormatting.WHITE)));

        if (showSchoolAndLevel) {
            tooltip.add(Component.translatable("tooltip.dndmod.school_prefix").withStyle(ChatFormatting.GRAY)
                    .append(spell.getSchool().getDisplayComponent().withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.translatable("tooltip.dndmod.level_prefix").withStyle(ChatFormatting.GRAY)
                    .append((spell.getLevel() == 0
                            ? Component.translatable("tooltip.dndmod.cantrip")
                            : Component.literal(String.valueOf(spell.getLevel()))).withStyle(ChatFormatting.WHITE)));
        } else if (def != null && def.minLevel > 1) {
            tooltip.add(Component.translatable("tooltip.dndmod.min_level_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.valueOf(def.minLevel)).withStyle(ChatFormatting.WHITE)));
        }

        // Время наложения / триггер
        Component castTime = Component.translatable(isBonusAction ? "tooltip.dndmod.bonus_action" : "tooltip.dndmod.action");
        if (def != null && def.isPassiveFeature()) {
            castTime = Component.translatable("tooltip.dndmod.trigger.passive");
        } else if (def != null && def.runtime != null && def.runtime.executionMode != null) {
            String exec = def.runtime.executionMode.toUpperCase(Locale.ROOT);
            if ("ON_WEAPON_HIT".equals(exec)) {
                castTime = castTime.copy().append(" (").append(Component.translatable("tooltip.dndmod.trigger.on_weapon_hit")).append(")");
            } else if ("REACTION_TRIGGER".equals(exec)) {
                castTime = Component.translatable("tooltip.dndmod.trigger.reaction");
            }
        }
        tooltip.add(Component.translatable("tooltip.dndmod.casting_time_prefix").withStyle(ChatFormatting.GRAY)
                .append(castTime.copy().withStyle(ChatFormatting.WHITE)));

        // Затраты (ячейка, ресурсы из конструктора, пользовательские пулы, встроенные траты)
        List<Component> costs = new ArrayList<>();
        boolean isFeatureLike = (def != null && (def.isFeatureLike() || def.isManeuver()));
        if (!isFeatureLike && spell.getLevel() > 0 && showSchoolAndLevel) {
            costs.add(Component.translatable("tooltip.dndmod.cost.spell_slot", spell.getLevel()));
        }
        boolean hasSupDieInCosts = false;
        if (def != null && def.resourceCosts != null) {
            for (SpellDefinition.ResourceCost rc : def.resourceCosts) {
                if (rc == null || rc.resourceType == null || rc.resourceType.isBlank()) continue;
                String rt = rc.resourceType.toUpperCase(Locale.ROOT);
                if ("SUPERIORITY_DIE".equals(rt)) hasSupDieInCosts = true;
                String key = "tooltip.dndmod.cost.res." + rt.toLowerCase(Locale.ROOT);
                if (Language.getInstance().has(key)) {
                    costs.add(Component.translatable(key, Math.max(1, rc.amount)));
                } else {
                    costs.add(Component.literal(Math.max(1, rc.amount) + " " + rt));
                }
            }
        }
        if (def != null && def.isManeuver() && !hasSupDieInCosts && def.maneuver != null && def.maneuver.superiorityDieCost > 0) {
            costs.add(Component.translatable("tooltip.dndmod.cost.res.superiority_die", def.maneuver.superiorityDieCost));
        }
        if (def != null && def.customPools != null) {
            for (SpellDefinition.CustomResourcePoolSpec pool : def.customPools) {
                if (pool == null) continue;
                String rKey = "tooltip.dndmod.pool_recharge." + (pool.recharge != null ? pool.recharge.toLowerCase(Locale.ROOT) : "long_rest");
                Component rechargeComp = "COOLDOWN_SEC".equalsIgnoreCase(pool.recharge)
                        ? Component.translatable(rKey, pool.cooldownSeconds)
                        : Component.translatable(rKey);
                costs.add(Component.translatable("tooltip.dndmod.pool_cost", Math.max(1, pool.cost), pool.maxExpr, rechargeComp));
            }
        }
        if (def == null && "dash".equals(spell.getId())) {
            costs.add(Component.translatable("tooltip.dndmod.cost.res.hunger", 1));
        }
        if (!costs.isEmpty()) {
            var line = Component.translatable("tooltip.dndmod.cost_prefix").withStyle(ChatFormatting.GRAY);
            for (int i = 0; i < costs.size(); i++) {
                if (i > 0) line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
                line.append(costs.get(i).copy().withStyle(ChatFormatting.YELLOW));
            }
            tooltip.add(line);
        }

        // Компоненты V/S/M, Концентрация, Ритуал
        if (spell.isVerbal() || spell.isSomatic() || spell.isMaterial()) {
            StringBuilder compBuilder = new StringBuilder();
            if (spell.isVerbal()) compBuilder.append(Component.translatable("tooltip.dndmod.comp.v").getString());
            if (spell.isSomatic()) compBuilder.append(Component.translatable("tooltip.dndmod.comp.s").getString());
            if (spell.isMaterial()) compBuilder.append(Component.translatable("tooltip.dndmod.comp.m").getString());
            tooltip.add(Component.translatable("tooltip.dndmod.components_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(compBuilder.toString().trim()).withStyle(ChatFormatting.WHITE)));
        }
        if (def != null && def.optionalMaterials != null && !def.optionalMaterials.isEmpty()) {
            String matList = formatMaterials(def.optionalMaterials);
            if (!matList.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.materials_optional").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(matList).withStyle(ChatFormatting.WHITE)));
            }
        }
        if (def != null && def.consumedMaterials != null && !def.consumedMaterials.isEmpty()) {
            String matList = formatMaterials(def.consumedMaterials);
            if (!matList.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.materials_consumed").withStyle(ChatFormatting.RED)
                        .append(Component.literal(matList).withStyle(ChatFormatting.GOLD)));
            }
        } else if (spell.getEmeraldCost() > 0) {
            tooltip.add(Component.translatable("tooltip.dndmod.materials_consumed").withStyle(ChatFormatting.RED)
                    .append(Component.translatable(Items.EMERALD.getDescriptionId()).append(" ×" + spell.getEmeraldCost()).withStyle(ChatFormatting.GOLD)));
        }

        if (spell.isRequiresConcentration()) {
            tooltip.add(Component.translatable("tooltip.dndmod.concentration").withStyle(ChatFormatting.AQUA));
        }
        if (spell.isRitual()) {
            tooltip.add(Component.translatable("tooltip.dndmod.ritual").withStyle(ChatFormatting.GREEN));
        }
        if (spell.isRequiresSight()) {
            tooltip.add(Component.translatable("tooltip.dndmod.requires_sight").withStyle(ChatFormatting.GRAY));
        }

        // Дальность и область (строго из единой геометрии)
        double rangeFeet = spell.getRangeFeet();
        Spell.AoEShape shape = spell.getAoEShape();
        double aoeSize = spell.getAoESizeFeet();

        boolean isSelfMode = def != null && def.targeting != null
                && ("SELF".equalsIgnoreCase(def.targeting.mode) || "AOE_SELF".equalsIgnoreCase(def.targeting.mode));
        if (rangeFeet > 0.0 && !isSelfMode) {
            tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable("tooltip.dndmod.range_feet_blocks", (int) rangeFeet, (int) (rangeFeet / Spell.FEET_PER_BLOCK)).withStyle(ChatFormatting.WHITE)));
        } else if (isSelfMode) {
            tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable("tooltip.dndmod.range_self").withStyle(ChatFormatting.WHITE)));
        } else {
            tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable("tooltip.dndmod.range_touch").withStyle(ChatFormatting.WHITE)));
        }

        if (shape != null && shape != Spell.AoEShape.NONE && aoeSize > 0.0) {
            String shapeName = switch (shape) {
                case SPHERE -> Component.translatable("tooltip.dndmod.shape.sphere").getString();
                case CONE -> Component.translatable("tooltip.dndmod.shape.cone").getString();
                case LINE -> Component.translatable("tooltip.dndmod.shape.line").getString();
                case CYLINDER -> Component.translatable("tooltip.dndmod.shape.cylinder").getString();
                case CUBE -> Component.translatable("tooltip.dndmod.shape.cube").getString();
                default -> "";
            };
            String extra = "";
            if (shape == Spell.AoEShape.CYLINDER && spell.getAoEHeightFeet() > 0.0) {
                extra = " × " + (int) spell.getAoEHeightFeet() + " " + Component.translatable("tooltip.dndmod.unit.ft_short").getString();
            } else if (shape == Spell.AoEShape.LINE && spell.getAoEWidthFeet() > 0.0) {
                extra = " × " + (int) spell.getAoEWidthFeet() + " " + Component.translatable("tooltip.dndmod.unit.ft_short").getString();
            } else if (shape == Spell.AoEShape.CONE && Math.abs(spell.getAoEAngleDeg() - 30.0) > 1.0) {
                extra = " (" + (int) (spell.getAoEAngleDeg() * 2.0) + "°)";
            }
            tooltip.add(Component.translatable("tooltip.dndmod.area_prefix", shapeName).withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable("tooltip.dndmod.area_feet_blocks", (int) aoeSize, (int) Math.round(aoeSize / Spell.FEET_PER_BLOCK))
                            .append(extra).withStyle(ChatFormatting.WHITE)));
        }

        if (def != null && def.targeting != null && shape == Spell.AoEShape.NONE) {
            if (def.targeting.maxTargets > 1 || (def.targeting.maxTargetsExpr != null && !def.targeting.maxTargetsExpr.isBlank() && !"1".equals(def.targeting.maxTargetsExpr.trim()))) {
                String maxStr = (def.targeting.maxTargetsExpr != null && !def.targeting.maxTargetsExpr.isBlank())
                        ? def.targeting.maxTargetsExpr.trim()
                        : String.valueOf(def.targeting.maxTargets);
                tooltip.add(Component.translatable("tooltip.dndmod.max_targets_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(maxStr).withStyle(ChatFormatting.WHITE)));
            }
        }

        // Проверка попадания / спасбросок
        if (def != null && def.resolution != null && "SPELL_ATTACK".equalsIgnoreCase(def.resolution.type)) {
            tooltip.add(Component.translatable("tooltip.dndmod.check_spell_attack").withStyle(ChatFormatting.AQUA));
        } else {
            AbilityType saveStat = spell.getSavingThrowStat();
            if (saveStat == null && def != null && def.resolution != null && "SAVING_THROW".equalsIgnoreCase(def.resolution.type)) {
                saveStat = DataDrivenSpell.parseAbilityPublic(def.resolution.saveStat);
            }
            if (saveStat != null) {
                String onSave = (def != null && def.resolution != null && def.resolution.onSaveSuccess != null)
                        ? def.resolution.onSaveSuccess.toUpperCase(Locale.ROOT)
                        : "NONE";
                Component onSaveComp = onSave.startsWith("HALF")
                        ? Component.translatable("tooltip.dndmod.on_save_half")
                        : Component.translatable("tooltip.dndmod.on_save_none");
                tooltip.add(Component.translatable("tooltip.dndmod.check_saving_throw", saveStat.getDisplayName(), onSaveComp)
                        .withStyle(ChatFormatting.AQUA));
            }
        }

        // Наследие дракона (для расовых способностей драконорождённых)
        if (def != null && def.allowedDragonAncestries != null && !def.allowedDragonAncestries.isEmpty()) {
            String colors = def.allowedDragonAncestries.stream()
                    .filter(id -> id != null && !id.isBlank())
                    .map(id -> com.dndmod.dndmod.character.DragonAncestry.fromId(id.trim().toLowerCase(Locale.ROOT)).getDisplayName())
                    .collect(Collectors.joining(", "));
            if (!colors.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.dragon_ancestry_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(colors).withStyle(ChatFormatting.WHITE)));
            }
        }

        // Опции каста
        if (def != null && def.castOptions != null && !def.castOptions.isEmpty()) {
            String opts = def.castOptions.stream()
                    .filter(o -> o != null && o.label != null && !o.label.isBlank())
                    .map(o -> o.label)
                    .collect(Collectors.joining(" / "));
            if (!opts.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.options_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(opts).withStyle(ChatFormatting.WHITE)));
            }
        }

        // Само текстовое описание
        String textDesc = spell.getDescription();
        if (textDesc != null && !textDesc.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(textDesc).withStyle(ChatFormatting.WHITE)));
        } else if (fallbackDescKey != null && Language.getInstance().has(fallbackDescKey)) {
            tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable(fallbackDescKey).withStyle(ChatFormatting.WHITE)));
        }
    }

    private static String formatMaterials(List<SpellDefinition.MaterialEntry> entries) {
        List<String> parts = new ArrayList<>();
        for (SpellDefinition.MaterialEntry e : entries) {
            if (e == null || e.itemId == null || e.itemId.isBlank()) continue;
            ResourceLocation rl = ResourceLocation.tryParse(e.itemId.trim());
            Item item = rl != null ? BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR) : Items.AIR;
            String name = item != Items.AIR ? Component.translatable(item.getDescriptionId()).getString() : e.itemId;
            parts.add(e.count > 1 ? (name + " ×" + e.count) : name);
        }
        return String.join(", ", parts);
    }
}
