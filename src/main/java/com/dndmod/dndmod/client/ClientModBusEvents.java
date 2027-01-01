package com.dndmod.dndmod.client;

import com.dndmod.dndmod.client.renderer.MagicMissileRenderer;
import com.dndmod.dndmod.client.renderer.TrickeryCloneRenderer;
import com.dndmod.dndmod.entity.ModEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public class ClientModBusEvents {
    public static void register(IEventBus modEventBus) {
        ClientBridgeImpl.register();
        modEventBus.addListener(ClientModBusEvents::registerRenderers);
        modEventBus.addListener(ClientModBusEvents::registerLayerDefinitions);
        modEventBus.addListener(ClientModBusEvents::registerEntityLayers);
        modEventBus.addListener(ClientModBusEvents::registerReloadListeners);
        modEventBus.addListener(ClientInputHandler::registerKeyMappings);
        modEventBus.addListener(ClientModBusEvents::clientSetup);
        modEventBus.addListener(ClientModBusEvents::registerClientExtensions);
        modEventBus.addListener(ClientModBusEvents::registerTooltipComponents);
        modEventBus.addListener(ClientModBusEvents::registerMenuScreens);
    }

    private static void registerMenuScreens(
            net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(
                com.dndmod.dndmod.inventory.ModMenus.MAGE_HAND_CONTAINER.get(),
                com.dndmod.dndmod.client.gui.MageHandContainerScreen::new
        );
    }

    private static void registerTooltipComponents(
            net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(
                com.dndmod.dndmod.item.CoinPurseTooltip.class,
                com.dndmod.dndmod.client.gui.ClientCoinPurseTooltip::new
        );
    }

    private static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(
                    com.mojang.blaze3d.vertex.PoseStack poseStack,
                    net.minecraft.client.player.LocalPlayer player,
                    net.minecraft.world.entity.HumanoidArm arm,
                    net.minecraft.world.item.ItemStack itemInHand,
                    float partialTick,
                    float equipProcess,
                    float swingProcess) {
                // Багфикс: старая синусоидальная анимация без 3D-рук заменена на Punchy! 2.5+ (CALM SLE)
                // с видимыми обеими руками и хватом за гриф в FpHandRenderHandler / FpLuteController.
                return false;
            }

            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(
                    net.minecraft.world.entity.LivingEntity entityLiving,
                    net.minecraft.world.InteractionHand hand,
                    net.minecraft.world.item.ItemStack itemStack) {
                return net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
            }
        }, com.dndmod.dndmod.item.ModItems.LUTE.get(),
                com.dndmod.dndmod.item.ModItems.LYRE.get(),
                com.dndmod.dndmod.item.ModItems.FLUTE.get());
    }

    private static void clientSetup(final net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            com.dndmod.dndmod.spell.custom.CustomSoundManager.loadGlobalFromDisk();
            net.minecraft.client.renderer.item.ItemProperties.register(
                net.minecraft.world.item.Items.BOW,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("pull"),
                (stack, level, entity, seed) -> {
                    if (entity == null) {
                        return 0.0F;
                    } else {
                        net.minecraft.world.item.ItemStack useItem = entity.getUseItem();
                        if (useItem != stack) {
                            return 0.0F;
                        } else {
                            int maxDrawTicks = com.dndmod.dndmod.util.ExtraAttackHelper.getWeaponChargeDurationTicks(entity);
                            return (float) (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / (float) maxDrawTicks;
                        }
                    }
                }
            );

            // Регистрация свойства dndmod:spell_id для отображения уникальных текстур свитков заклинаний
            net.minecraft.client.renderer.item.ItemProperties.register(
                com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "spell_id"),
                (stack, level, entity, seed) -> {
                    net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    if (customData != null) {
                        String spellId = customData.copyTag().getString("SpellId");
                        return getSpellPropertyVal(spellId);
                    }
                    return 0.0F;
                }
            );

            // Регистрация свойства dndmod:ability_id для отображения уникальных текстур классовых способностей
            net.minecraft.client.renderer.item.ItemProperties.register(
                com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "ability_id"),
                (stack, level, entity, seed) -> {
                    net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    if (customData != null) {
                        String abilityId = customData.copyTag().getString("AbilityId");
                        if (abilityId.isEmpty()) {
                            abilityId = customData.copyTag().getString("SpellId");
                        }
                        return getAbilityPropertyVal(abilityId);
                    }
                    return 0.0F;
                }
            );

            // Регистрация свойства dndmod:maneuver_id для уникальных текстур боевых приёмов (кости превосходства)
            net.minecraft.client.renderer.item.ItemProperties.register(
                com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "maneuver_id"),
                (stack, level, entity, seed) -> {
                    net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    if (customData != null) {
                        String maneuverId = customData.copyTag().getString("ManeuverId");
                        if (maneuverId.isEmpty()) {
                            maneuverId = customData.copyTag().getString("AbilityId");
                        }
                        return getManeuverPropertyVal(maneuverId);
                    }
                    return 0.0F;
                }
            );

            // Регистрация свойства dndmod:metamagic_id для уникальных текстур метамагии (очки чародейства)
            net.minecraft.client.renderer.item.ItemProperties.register(
                com.dndmod.dndmod.item.ModItems.METAMAGIC_ABILITY.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "metamagic_id"),
                (stack, level, entity, seed) -> {
                    net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    if (customData != null) {
                        String metaId = customData.copyTag().getString("AbilityId");
                        if (metaId.isEmpty()) {
                            metaId = customData.copyTag().getString("SpellId");
                        }
                        return getMetamagicPropertyVal(metaId);
                    }
                    return 0.0F;
                }
            );
        });
    }

    private static float getSpellPropertyVal(String spellId) {
        if (spellId == null) return 0.0F;
        switch (spellId) {
            case "chill_touch": return 0.01F;
            case "cone_of_cold": return 0.02F;
            case "dancing_lights": return 0.03F;
            case "death_ward": return 0.04F;
            case "eldritch_blast": return 0.05F;
            case "enlarge": return 0.06F;
            case "fire_shield": return 0.07F;
            case "greater_invisibility": return 0.08F;
            case "invisibility": return 0.09F;
            case "jump": return 0.10F;
            case "light": return 0.11F;
            case "lightning_arrow": return 0.12F;
            case "lightning_bolt": return 0.13F;
            case "magic_missile": return 0.14F;
            case "mending": return 0.15F;
            case "mislead": return 0.16F;
            case "moonbeam": return 0.17F;
            case "polymorph": return 0.18F;
            case "reduce": return 0.19F;
            case "sacred_flame": return 0.20F;
            case "shield": return 0.21F;
            case "spider_climb": return 0.22F;
            case "stoneskin": return 0.23F;
            case "divine_punishment": return 0.24F;
            case "poison_spray": return 0.25F;
            case "thorn_whip": return 0.26F;
            case "vicious_mockery": return 0.27F;
            case "burning_hands": return 0.28F;
            case "cure_wounds": return 0.29F;
            case "feather_fall": return 0.30F;
            case "hunters_mark": return 0.31F;
            case "ice_knife": return 0.32F;
            case "thunderwave": return 0.33F;
            case "crown_of_madness": return 0.34F;
            case "far_step": return 0.35F;
            case "ice_storm": return 0.36F;
            case "shatter": return 0.37F;
            case "druidcraft": return 0.38F;
            case "bless": return 0.39F;
            case "healing_word": return 0.40F;
            case "false_life": return 0.41F;
            case "longstrider": return 0.42F;
            case "heat_metal": return 0.43F;
            case "vampiric_touch": return 0.44F;
            case "water_walk": return 0.45F;
            case "water_breathing": return 0.46F;
            case "gaseous_form": return 0.47F;
            case "blight": return 0.48F;
            case "hail_of_thorns": return 0.49F;
            case "spirit_guardians": return 0.50F;
            case "mass_cure_wounds": return 0.51F;
            case "thunderous_smite": return 0.52F;
            case "freedom_of_movement": return 0.53F;
            case "beacon_of_hope": return 0.54F;
            case "crusaders_mantle": return 0.55F;
            case "ice_shield": return 0.56F;
            case "darkness": return 0.57F;
            case "faerie_fire": return 0.58F;
            case "hellish_rebuke": return 0.59F;
            case "mage_hand": return 0.60F;
            case "beast_sense": return 0.61F;
            case "inflict_wounds": return 0.62F;
            case "witch_bolt": return 0.63F;
            case "cloud_of_daggers": return 0.64F;
            case "melfs_acid_arrow": return 0.65F;
            case "prayer_of_healing": return 0.66F;
            case "call_lightning": return 0.67F;
            case "phantasmal_killer": return 0.68F;
            case "flame_strike": return 0.69F;
            case "minor_illusion": return 0.70F;
            default: {
                com.dndmod.dndmod.spell.Spell spell = com.dndmod.dndmod.spell.SpellRegistry.getSpell(spellId);
                if (spell != null && !spell.getIconPreset().isEmpty() && !spellId.equals(spell.getIconPreset())) {
                    return getSpellPropertyVal(spell.getIconPreset());
                }
                return 0.0F;
            }
        }
    }

    private static float getAbilityPropertyVal(String abilityId) {
        if (abilityId == null) return 0.0F;
        switch (abilityId) {
            case "cloak_of_shadows": return 0.01F;
            case "invoke_duplicity": return 0.02F;
            case "divine_punishment": return 0.03F;
            case "turn_undead": return 0.04F;
            case "preserve_life": return 0.05F;
            case "spirit_walker": return 0.06F;
            case "transmuters_stone_darkvision":
            case "transmuters_stone_speed":
            case "transmuters_stone_con_save":
            case "transmuters_stone_resistance": return 0.07F;
            case "rage": return 0.08F;
            case "reckless_attack": return 0.09F;
            case "frenzy": return 0.10F;
            case "sacred_weapon": return 0.11F;
            case "radiance_of_the_dawn": return 0.12F;
            case "vow_of_enmity": return 0.13F;
            case "bardic_inspiration": return 0.14F;
            case "cutting_words": return 0.15F;
            case "revert_form": return 0.16F;
            case "dash": return 0.17F;
            case "second_wind": return 0.18F;
            case "action_surge": return 0.19F;
            case "uncanny_dodge": return 0.20F;
            case "weapon_bond": return 0.21F;
            case "minor_alchemy": return 0.22F;
            case "frenzy_attack": return 0.23F;
            case "guided_strike": return 0.24F;
            case "turn_the_unholy": return 0.25F;
            case "natures_wrath": return 0.26F;
            case "abjure_enemy": return 0.27F;
            case "combat_inspiration": return 0.28F;
            case "slot_to_sorcery_points": return 0.29F;
            case "sorcery_points_to_slot": return 0.30F;
            case "arcane_recovery": return 0.31F;
            case "druid_recovery": return 0.32F;
            case "lay_on_hands": return 0.33F;
            case "turn_the_faithless": return 0.34F;
            case "war_gods_blessing": return 0.35F;
            case "charm_animals_and_plants": return 0.36F;
            case "elemental_affinity": return 0.37F;
            case "blessing_of_the_trickster": return 0.38F;
            case "phantom_eyes": return 0.39F;
            case "war_magic_attack": return 0.40F;
            case "indomitable": return 0.41F;
            case "eldritch_strike": return 0.42F;
            case "war_priest_attack": return 0.43F;
            case "one_with_shadows": return 0.44F;
            case "projected_ward": return 0.45F;
            case "benign_transposition": return 0.46F;
            case "hypnotic_gaze": return 0.47F;
            case "illusory_self": return 0.48F;
            case "instinctive_charm": return 0.49F;
            case "intimidating_presence": return 0.50F;
            case "tides_of_chaos": return 0.51F;
            case "dragon_breath":
            case "dragon_breath_fire_cone": return 0.52F;
            case "dragon_breath_fire_line": return 0.53F;
            case "dragon_breath_cold_cone": return 0.54F;
            case "dragon_breath_acid_line": return 0.55F;
            case "dragon_breath_lightning_line": return 0.56F;
            case "dragon_breath_poison_cone": return 0.57F;
            case "minor_conjuration_brush": return 0.58F;
            case "minor_conjuration_compass": return 0.59F;
            case "minor_conjuration_flint_and_steel": return 0.60F;
            case "minor_conjuration_shears": return 0.61F;
            case "minor_conjuration_spyglass": return 0.62F;
            case "wild_shape_armadillo": return 0.63F;
            case "wild_shape_cat": return 0.64F;
            case "wild_shape_goat": return 0.65F;
            case "wild_shape_dolphin": return 0.66F;
            case "wild_shape_spider": return 0.67F;
            case "wild_shape_allay": return 0.68F;
            case "wild_shape_wolf": return 0.69F;
            case "wild_shape_guardian": return 0.70F;
            case "wild_shape_strider": return 0.71F;
            case "wild_shape_hoglin": return 0.72F;
            case "wild_shape_creeper": return 0.73F;
            case "wild_shape_ravager": return 0.74F;
            case "wild_shape_blaze": return 0.75F;
            case "wild_shape_parrot": return 0.76F;
            case "wild_shape_slime": return 0.77F;
            case "wild_shape_polar_bear": return 0.78F;
            case "wild_shape_breeze": return 0.79F;
            default: return 0.0F;
        }
    }

    private static float getManeuverPropertyVal(String maneuverId) {
        if (maneuverId == null) return 0.0F;
        switch (maneuverId) {
            case "riposte": return 0.01F;
            case "parry": return 0.02F;
            case "precision_attack": return 0.03F;
            case "pushing_attack": return 0.04F;
            case "disarming_attack": return 0.05F;
            case "lunging_attack": return 0.06F;
            case "rally": return 0.07F;
            case "goading_attack": return 0.08F;
            case "feinting_attack": return 0.09F;
            case "distracting_strike": return 0.10F;
            case "sweeping_attack": return 0.11F;
            case "evasive_footwork": return 0.12F;
            default: return 0.0F;
        }
    }

    private static float getMetamagicPropertyVal(String metaId) {
        if (metaId == null) return 0.0F;
        switch (metaId) {
            case "quickened_spell": return 0.01F;
            case "twinned_spell": return 0.02F;
            case "distant_spell": return 0.03F;
            case "subtle_spell": return 0.04F;
            case "careful_spell": return 0.05F;
            case "heightened_spell": return 0.06F;
            case "extended_spell": return 0.07F;
            case "empowered_spell": return 0.08F;
            default: return 0.0F;
        }
    }

    private static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(
                com.dndmod.dndmod.client.model.MageHandModel.LAYER_LOCATION,
                com.dndmod.dndmod.client.model.MageHandModel::createBodyLayer
        );
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MAGIC_MISSILE.get(), MagicMissileRenderer::new);
        event.registerEntityRenderer(ModEntities.TRICKERY_CLONE.get(), TrickeryCloneRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGE_HAND.get(), com.dndmod.dndmod.client.renderer.MageHandRenderer::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerEntityLayers(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            net.minecraft.client.renderer.entity.EntityRenderer<? extends net.minecraft.world.entity.player.Player> renderer = event.getSkin(skin);
            if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.PetrifiedRenderLayer<>(livingRenderer));
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.CobwebRestrainedRenderLayer<>(livingRenderer));
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.EvokerFangsRestrainedRenderLayer<>(livingRenderer, event.getEntityModels()));
            }
        }
        for (net.minecraft.world.entity.EntityType<?> entityType : event.getEntityTypes()) {
            net.minecraft.client.renderer.entity.EntityRenderer<?> renderer = event.getRenderer(entityType);
            if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.PetrifiedRenderLayer<>(livingRenderer));
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.CobwebRestrainedRenderLayer<>(livingRenderer));
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.EvokerFangsRestrainedRenderLayer<>(livingRenderer, event.getEntityModels()));
            }
        }
    }

    private static void registerReloadListeners(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
            PetrifiedTextureRegistry.reset();
            CustomIconRegistry.reset();
            ClientCustomSoundPlayer.reset();
            com.dndmod.dndmod.client.gui.vector.StudioFont.reset();
        });
    }
}
