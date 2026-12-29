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
        modEventBus.addListener(ClientModBusEvents::registerEntityLayers);
        modEventBus.addListener(ClientModBusEvents::registerReloadListeners);
        modEventBus.addListener(ClientInputHandler::registerKeyMappings);
        modEventBus.addListener(ClientModBusEvents::clientSetup);
        modEventBus.addListener(ClientModBusEvents::registerClientExtensions);
        modEventBus.addListener(ClientModBusEvents::registerTooltipComponents);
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
                if (player.isUsingItem() && player.getUseItem() == itemInHand) {
                    float side = (arm == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0F : -1.0F;
                    float ticks = (itemInHand.getUseDuration(player) - player.getUseItemRemainingTicks()) + partialTick;

                    // Плавный вход (ease-out за первые 6 тиков)
                    float intro = net.minecraft.util.Mth.clamp(ticks / 6.0F, 0.0F, 1.0F);
                    intro = 1.0F - (1.0F - intro) * (1.0F - intro);

                    // Плавное покачивание + ритмичный щипок каждые 6 тиков (в такт мелодии LuteItem)
                    float sway = net.minecraft.util.Mth.sin(ticks * 0.35F) * 0.03F * intro;
                    float strumPhase = (ticks % 6.0F) / 6.0F;
                    float strumDip = net.minecraft.util.Mth.sin(strumPhase * (float) Math.PI) * (1.0F - strumPhase) * intro;

                    poseStack.translate(
                            side * (0.48F - 0.58F * intro + strumDip * 0.03F),
                            -0.46F + 0.16F * intro + sway - strumDip * 0.03F,
                            -0.68F + 0.06F * intro
                    );
                    poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * (-28.0F * intro)));
                    poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * (34.0F * intro + strumDip * 8.0F)));
                    poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-12.0F * intro + net.minecraft.util.Mth.cos(ticks * 0.35F) * 3.0F * intro));
                    return true;
                }
                return false;
            }

            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(
                    net.minecraft.world.entity.LivingEntity entityLiving,
                    net.minecraft.world.InteractionHand hand,
                    net.minecraft.world.item.ItemStack itemStack) {
                return net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
            }
        }, com.dndmod.dndmod.item.ModItems.LUTE.get());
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
            default: return 0.0F;
        }
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MAGIC_MISSILE.get(), MagicMissileRenderer::new);
        event.registerEntityRenderer(ModEntities.TRICKERY_CLONE.get(), TrickeryCloneRenderer::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerEntityLayers(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            net.minecraft.client.renderer.entity.EntityRenderer<? extends net.minecraft.world.entity.player.Player> renderer = event.getSkin(skin);
            if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.PetrifiedRenderLayer<>(livingRenderer));
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.CobwebRestrainedRenderLayer<>(livingRenderer));
            }
        }
        for (net.minecraft.world.entity.EntityType<?> entityType : event.getEntityTypes()) {
            net.minecraft.client.renderer.entity.EntityRenderer<?> renderer = event.getRenderer(entityType);
            if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.PetrifiedRenderLayer<>(livingRenderer));
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.CobwebRestrainedRenderLayer<>(livingRenderer));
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
