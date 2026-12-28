package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Отслеживает практическое использование зачарованных предметов (атаки, получение урона в броне,
 * блокирование щитом, добыча блоков, выстрел из лука) для разблокировки повторной проверки Магии
 * с преимуществом и бонусом +1к6.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class ItemIdentificationEvents {
    private ItemIdentificationEvents() {}

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemIdentificationManager.recordItemUse(player, player.getMainHandItem());
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) {
            ItemIdentificationManager.recordItemUse(attacker, attacker.getMainHandItem());
            ItemStack offhand = attacker.getOffhandItem();
            if (!offhand.isEmpty() && (offhand.getItem() instanceof BowItem || offhand.getItem() instanceof CrossbowItem)) {
                ItemIdentificationManager.recordItemUse(attacker, offhand);
            }
        }
        if (event.getEntity() instanceof ServerPlayer victim) {
            for (ItemStack armorStack : victim.getArmorSlots()) {
                ItemIdentificationManager.recordItemUse(victim, armorStack);
            }
            if (victim.isBlocking()) {
                ItemIdentificationManager.recordItemUse(victim, victim.getUseItem());
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            ItemIdentificationManager.recordItemUse(player, player.getMainHandItem());
        }
    }

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemIdentificationManager.recordItemUse(player, event.getBow());
        }
    }
}
