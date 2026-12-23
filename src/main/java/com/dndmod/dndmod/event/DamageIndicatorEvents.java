package com.dndmod.dndmod.event;

import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

public class DamageIndicatorEvents {

    @SubscribeEvent
    public void onLivingDamage(LivingDamageEvent.Post event) {
        Entity attacker = event.getSource().getEntity();
        if (event.getEntity().level().isClientSide()) return;

        if (attacker instanceof ServerPlayer player) {
            int amount = (int) Math.ceil(event.getNewDamage());
            if (amount > 0) {
                DamageType dmgType = DamageType.BLUDGEONING;

                String activeShape = player.getPersistentData().getString("ActiveWildShape");
                if (event.getEntity().getPersistentData().contains("LastSpellDamageType")) {
                    String typeStr = event.getEntity().getPersistentData().getString("LastSpellDamageType");
                    event.getEntity().getPersistentData().remove("LastSpellDamageType");
                    try {
                        dmgType = DamageType.valueOf(typeStr);
                    } catch (Exception e) {
                        // fallback
                    }
                } else if (!activeShape.isEmpty()) {
                    com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo form = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(activeShape);
                    if (form != null && form.attackDamageType() != null) {
                        dmgType = form.attackDamageType();
                    }
                } else {
                    Entity direct = event.getSource().getDirectEntity();
                    if (direct instanceof AbstractArrow arrow) {
                        dmgType = DamageType.getArrowDamageType(arrow);
                    } else {
                        ItemStack hand = player.getMainHandItem();
                        dmgType = DamageType.getItemDamageType(hand);
                    }
                }

                boolean isCritical = event.getEntity().getPersistentData().getBoolean("LastAttackWasCritical");
                event.getEntity().getPersistentData().remove("LastAttackWasCritical");

                com.dndmod.dndmod.network.packet.SpawnDamageNumberPacket dmgPacket = new com.dndmod.dndmod.network.packet.SpawnDamageNumberPacket(
                        event.getEntity().getX(),
                        event.getEntity().getY() + event.getEntity().getBbHeight(),
                        event.getEntity().getZ(),
                        amount,
                        dmgType.name(),
                        isCritical
                    );
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(event.getEntity(), dmgPacket);
            }
        }
    }
}
