package com.dndmod.dndmod;

import com.dndmod.dndmod.capability.CharacterCapability;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(DnDMod.MOD_ID)
public class DnDMod {

    public static final String MOD_ID = "dndmod";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public DnDMod(IEventBus modEventBus) {
        com.dndmod.dndmod.block.ModBlocks.register(modEventBus);
        com.dndmod.dndmod.entity.ModEntities.register(modEventBus);
        com.dndmod.dndmod.item.ModItems.register(modEventBus);
        com.dndmod.dndmod.item.ModCreativeTabs.register(modEventBus);
        com.dndmod.dndmod.potion.ModPotions.register(modEventBus);
        com.dndmod.dndmod.effect.ModEffects.register(modEventBus);
        CharacterCapability.register(modEventBus);

        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            com.dndmod.dndmod.client.ClientModBusEvents.register(modEventBus);
        }

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(com.dndmod.dndmod.network.ModNetwork::registerPayloads);
        modEventBus.addListener(this::buildContents);
        modEventBus.addListener(this::modifyDefaultComponents);
        modEventBus.addListener(this::registerAttributes);

        // Register custom non-static gameplay events directly
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(new com.dndmod.dndmod.event.DamageIndicatorEvents());
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(new com.dndmod.dndmod.client.DamageIndicatorClientEvents());
        }
    }

    private void registerAttributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(com.dndmod.dndmod.entity.ModEntities.TRICKERY_CLONE.get(), com.dndmod.dndmod.entity.TrickeryCloneEntity.createAttributes().build());
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(com.dndmod.dndmod.util.ModGameRules::register);
        LOGGER.info("DnD Mod initialized!");
    }

    private void buildContents(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.INGREDIENTS) {
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_NUGGET.get());
            event.accept(com.dndmod.dndmod.item.ModItems.EMERALD_NUGGET.get());
            event.accept(com.dndmod.dndmod.item.ModItems.BRILLIANT_DUST.get());
            event.accept(com.dndmod.dndmod.item.ModItems.BEAR_TOOTH.get());
            event.accept(com.dndmod.dndmod.item.ModItems.WOLF_WOOL.get());
        }
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(com.dndmod.dndmod.item.ModItems.MAGIC_WAND.get());
            event.accept(com.dndmod.dndmod.item.ModItems.PILLAGER_MAGIC_WAND.get());
            event.accept(com.dndmod.dndmod.item.ModItems.VILLAGER_MAGIC_WAND.get());
            event.accept(com.dndmod.dndmod.item.ModItems.SPELLBOOK.get());
            event.accept(com.dndmod.dndmod.item.ModItems.WOLF_WOOL_NECKPLACE.get());
            event.accept(com.dndmod.dndmod.item.ModItems.BEAR_TOOTH_NECKPLACE.get());
            event.accept(com.dndmod.dndmod.item.ModItems.MEMBRANE_NECKLESS.get());
        }
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.COMBAT) {
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_SHORT_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_SHORT_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_SHORT_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_SHORT_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_DAGGER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_DAGGER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_DAGGER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_DAGGER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_TWO_HANDED_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_TWO_HANDED_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_TWO_HANDED_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_TWO_HANDED_SWORD.get());
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_SICKLE.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_SICKLE.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_SICKLE.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_SICKLE.get());
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_RAPIER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_RAPIER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_RAPIER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_RAPIER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_SCIMITAR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_SCIMITAR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_SCIMITAR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_SCIMITAR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.CLUB.get());
            event.accept(com.dndmod.dndmod.item.ModItems.LIGHT_HAMMER.get());
            event.accept(com.dndmod.dndmod.item.ModItems.QUARTERSTAFF.get());
            event.accept(com.dndmod.dndmod.item.ModItems.LEATHER_ARMOR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.CHAINMAIL_ARMOR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.IRON_ARMOR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.GOLDEN_ARMOR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.DIAMOND_ARMOR.get());
            event.accept(com.dndmod.dndmod.item.ModItems.NETHERITE_ARMOR.get());
        }
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(com.dndmod.dndmod.item.ModItems.ICE_BARRIER.get());
        }
    }

    private void modifyDefaultComponents(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) {
        event.modify(net.minecraft.world.item.Items.POTION, builder -> builder.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 16));
        event.modify(net.minecraft.world.item.Items.SPLASH_POTION, builder -> builder.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 16));
        event.modify(net.minecraft.world.item.Items.LINGERING_POTION, builder -> builder.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 16));
        event.modify(net.minecraft.world.item.Items.TRIPWIRE_HOOK, builder -> builder.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 16));
        event.modify(net.minecraft.world.item.Items.EMERALD, builder -> builder.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 99));
    }
}
