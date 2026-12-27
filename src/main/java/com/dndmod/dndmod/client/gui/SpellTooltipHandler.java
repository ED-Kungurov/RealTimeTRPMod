package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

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
                boolean isDataDriven = spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell;
                boolean isRacial = spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddR && ddR.isRacialAbility();
                Component displayName = isDataDriven
                        ? Component.literal(spell.getName())
                        : Component.translatable("spell.dndmod." + spell.getId());
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, displayName.copy().withStyle(ChatFormatting.WHITE));
                }
                tooltip.add(Component.empty());
                tooltip.add(Component.translatable(isRacial ? "tooltip.dndmod.racial_ability_header" : "tooltip.dndmod.class_ability_header")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltip.add(Component.translatable("tooltip.dndmod.name_prefix").withStyle(ChatFormatting.GRAY)
                        .append(displayName.copy().withStyle(ChatFormatting.WHITE)));
                tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                        .append((spell.getRangeFeet() == 0.0
                                ? Component.translatable("tooltip.dndmod.range_self")
                                : Component.translatable("tooltip.dndmod.range_feet_blocks", (int) spell.getRangeFeet(), (int) (spell.getRangeFeet() / 3)))
                                .withStyle(ChatFormatting.WHITE)));
                boolean isWildShapeAbility = "wild_shape".equals(abilityId) || (abilityId != null && abilityId.startsWith("wild_shape_"));
                boolean isBonusWildShape = isWildShapeAbility && com.dndmod.dndmod.client.ClientCharacterData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.COMBAT_WILD_SHAPE);

                boolean isBonusAction;
                if ("rage".equals(abilityId) || "second_wind".equals(abilityId) || isBonusWildShape ||
                    "bardic_inspiration".equals(abilityId) || "combat_inspiration".equals(abilityId) || "cutting_words".equals(abilityId) ||
                    "frenzy".equals(abilityId) || "frenzy_attack".equals(abilityId) || "phantom_eyes".equals(abilityId) ||
                    "action_surge".equals(abilityId) || "war_magic_attack".equals(abilityId) || "vow_of_enmity".equals(abilityId) ||
                    (spell != null && spell.isBonusAction())) {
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
                } else {
                    isBonusAction = false;
                }
                tooltip.add(Component.translatable("tooltip.dndmod.casting_time_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(isBonusAction ? "tooltip.dndmod.bonus_action" : "tooltip.dndmod.action").withStyle(ChatFormatting.WHITE)));

                String featureTooltipKey = "feature_tooltip.dndmod." + abilityId;
                if (net.minecraft.locale.Language.getInstance().has(featureTooltipKey)) {
                    tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable(featureTooltipKey).withStyle(ChatFormatting.WHITE)));
                } else if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddDesc && !ddDesc.getDescription().isEmpty()) {
                    tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(ddDesc.getDescription()).withStyle(ChatFormatting.WHITE)));
                }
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
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("tooltip.dndmod.spell_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            Component displayName = (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell)
                    ? Component.literal(spell.getName())
                    : Component.translatable("spell.dndmod." + spell.getId());
            tooltip.add(Component.translatable("tooltip.dndmod.name_prefix").withStyle(ChatFormatting.GRAY)
                    .append(displayName.copy().withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.translatable("tooltip.dndmod.school_prefix").withStyle(ChatFormatting.GRAY)
                    .append(spell.getSchool().getDisplayComponent().withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.translatable("tooltip.dndmod.level_prefix").withStyle(ChatFormatting.GRAY)
                    .append((spell.getLevel() == 0
                            ? Component.translatable("tooltip.dndmod.cantrip")
                            : Component.literal(String.valueOf(spell.getLevel()))).withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.translatable("tooltip.dndmod.casting_time_prefix").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable(spell.isBonusAction() ? "tooltip.dndmod.bonus_action" : "tooltip.dndmod.action").withStyle(ChatFormatting.WHITE)));
            double rangeFeet = spell.getRangeFeet();
            tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                    .append((rangeFeet == 0.0
                            ? Component.translatable("tooltip.dndmod.range_self")
                            : Component.translatable("tooltip.dndmod.range_feet_blocks", (int) rangeFeet, (int) (rangeFeet / 3)))
                            .withStyle(ChatFormatting.WHITE)));
            String desc = spell.getDescription();
            if (desc != null && !desc.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(desc).withStyle(ChatFormatting.WHITE)));
            }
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
            }
            return;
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
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, Component.translatable("tooltip.dndmod.scroll_name", spell.getName()).withStyle(ChatFormatting.YELLOW));
                }
                tooltip.add(Component.empty());
                tooltip.add(Component.translatable("tooltip.dndmod.spell_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltip.add(Component.translatable("tooltip.dndmod.name_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(spell.getName()).withStyle(ChatFormatting.WHITE)));
                tooltip.add(Component.translatable("tooltip.dndmod.school_prefix").withStyle(ChatFormatting.GRAY)
                        .append(spell.getSchool().getDisplayComponent().withStyle(ChatFormatting.WHITE)));
                tooltip.add(Component.translatable("tooltip.dndmod.level_prefix").withStyle(ChatFormatting.GRAY)
                        .append((spell.getLevel() == 0
                                ? Component.translatable("tooltip.dndmod.cantrip")
                                : Component.literal(String.valueOf(spell.getLevel()))).withStyle(ChatFormatting.WHITE)));
                boolean isBonus = spell.isBonusAction();
                tooltip.add(Component.translatable("tooltip.dndmod.casting_time_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(isBonus ? "tooltip.dndmod.bonus_action" : "tooltip.dndmod.action").withStyle(ChatFormatting.WHITE)));

                StringBuilder compBuilder = new StringBuilder();
                if (spell.isVerbal()) compBuilder.append(Component.translatable("tooltip.dndmod.comp.v").getString());
                if (spell.isSomatic()) compBuilder.append(Component.translatable("tooltip.dndmod.comp.s").getString());
                if (spell.isMaterial()) compBuilder.append(Component.translatable("tooltip.dndmod.comp.m").getString());
                tooltip.add(Component.translatable("tooltip.dndmod.components_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(compBuilder.toString().trim()).withStyle(ChatFormatting.WHITE)));

                if (spell.isRequiresConcentration()) {
                    tooltip.add(Component.translatable("tooltip.dndmod.concentration").withStyle(ChatFormatting.AQUA));
                }
                if (spell.isRitual()) {
                    tooltip.add(Component.translatable("tooltip.dndmod.ritual").withStyle(ChatFormatting.GREEN));
                }
                double rangeFeet = spell.getRangeFeet();
                Spell.AoEShape shape = spell.getAoEShape();
                double aoeSize = spell.getAoESizeFeet();

                if ("dragon_breath".equals(spell.getId())) {
                    com.dndmod.dndmod.character.DragonAncestry ancestry = com.dndmod.dndmod.character.DragonAncestry.fromId(com.dndmod.dndmod.client.ClientCharacterData.dragonAncestry);
                    boolean isLine = (ancestry == com.dndmod.dndmod.character.DragonAncestry.BRONZE ||
                                      ancestry == com.dndmod.dndmod.character.DragonAncestry.BRASS ||
                                      ancestry == com.dndmod.dndmod.character.DragonAncestry.COPPER ||
                                      ancestry == com.dndmod.dndmod.character.DragonAncestry.BLUE ||
                                      ancestry == com.dndmod.dndmod.character.DragonAncestry.BLACK);
                    if (isLine) {
                        rangeFeet = 45.0;
                        shape = Spell.AoEShape.LINE;
                        aoeSize = 45.0;
                    } else {
                        rangeFeet = 24.0;
                        shape = Spell.AoEShape.CONE;
                        aoeSize = 24.0;
                    }
                }

                if (rangeFeet > 0.0) {
                    tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable("tooltip.dndmod.range_feet_blocks", (int) rangeFeet, (int) (rangeFeet / 3)).withStyle(ChatFormatting.WHITE)));
                } else {
                    tooltip.add(Component.translatable("tooltip.dndmod.range_prefix").withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable("tooltip.dndmod.range_touch").withStyle(ChatFormatting.WHITE)));
                }
                if (shape != Spell.AoEShape.NONE) {
                    String shapeName = switch (shape) {
                        case SPHERE -> Component.translatable("tooltip.dndmod.shape.sphere").getString();
                        case CONE -> Component.translatable("tooltip.dndmod.shape.cone").getString();
                        case LINE -> Component.translatable("tooltip.dndmod.shape.line").getString();
                        case CYLINDER -> Component.translatable("tooltip.dndmod.shape.cylinder").getString();
                        default -> "";
                    };
                    tooltip.add(Component.translatable("tooltip.dndmod.area_prefix", shapeName).withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable("tooltip.dndmod.area_feet", (int) aoeSize).withStyle(ChatFormatting.WHITE)));
                }
                if (!spell.getDescription().isEmpty()) {
                    tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(spell.getDescription()).withStyle(ChatFormatting.WHITE)));
                }
            } else {
                tooltip.add(Component.translatable("tooltip.dndmod.unknown_spell", spellId).withStyle(ChatFormatting.RED));
            }
        }

        if (stack.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
            List<Component> tooltip = event.getToolTip();
            net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
            com.dndmod.dndmod.spell.Maneuver maneuver = com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(maneuverId);
            if (maneuver != null) {
                boolean isCustom = maneuver instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver;
                Component nameComp = isCustom
                        ? Component.literal(maneuver.getName())
                        : Component.translatable("spell.dndmod." + maneuver.getId());
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, nameComp.copy().withStyle(ChatFormatting.WHITE));
                }
                tooltip.add(Component.empty());
                tooltip.add(Component.translatable("tooltip.dndmod.maneuver_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltip.add(Component.translatable("tooltip.dndmod.name_prefix").withStyle(ChatFormatting.GRAY)
                        .append(nameComp.copy().withStyle(ChatFormatting.WHITE)));
                tooltip.add(Component.translatable("tooltip.dndmod.casting_time_prefix").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(maneuver.isBonusAction() ? "tooltip.dndmod.bonus_action" : "tooltip.dndmod.action").withStyle(ChatFormatting.WHITE)));

                if (maneuver instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd) {
                    tooltip.add(Component.translatable("tooltip.dndmod.superiority_cost", dd.getSuperiorityDieCost()).withStyle(ChatFormatting.YELLOW));
                    if (!dd.getDescription().isEmpty()) {
                        tooltip.add(Component.translatable("tooltip.dndmod.description_prefix").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(dd.getDescription()).withStyle(ChatFormatting.WHITE)));
                    }
                } else {
                    String descKey = "maneuver_desc.dndmod." + maneuverId;
                    if (net.minecraft.locale.Language.getInstance().has(descKey)) {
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
}
