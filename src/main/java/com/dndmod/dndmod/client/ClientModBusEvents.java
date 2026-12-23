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
            }
        }
        for (net.minecraft.world.entity.EntityType<?> entityType : event.getEntityTypes()) {
            net.minecraft.client.renderer.entity.EntityRenderer<?> renderer = event.getRenderer(entityType);
            if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer livingRenderer) {
                livingRenderer.addLayer(new com.dndmod.dndmod.client.renderer.PetrifiedRenderLayer<>(livingRenderer));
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
