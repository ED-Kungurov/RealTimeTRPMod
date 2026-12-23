package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerMixin {

    @Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
    private void onGetItemBySlot(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> cir) {
        Player player = (Player) (Object) this;
        if (slot == EquipmentSlot.MAINHAND) {
            int activeLayout;
            if (player.level().isClientSide()) {
                if (player.isLocalPlayer()) {
                    activeLayout = com.dndmod.dndmod.util.ClientLayoutHelper.getActiveInteractiveLayout();
                } else {
                    activeLayout = 0;
                }
            } else {
                activeLayout = ModEvents.getActiveLayout(player);
            }
            if (activeLayout != 0) {
                int normalSelectedSlot;
                if (player.level().isClientSide()) {
                    normalSelectedSlot = com.dndmod.dndmod.util.ClientLayoutHelper.loadSelectedSlot(0);
                } else {
                    normalSelectedSlot = ModEvents.loadLayoutSelectedSlot(player, 0);
                }
                ItemStack normalItem = ModEvents.getNormalHotbarItem(player, normalSelectedSlot);
                cir.setReturnValue(normalItem);
            }
        }
    }

    @Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
    private void onSetItemSlot(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (slot == EquipmentSlot.MAINHAND) {
            int activeLayout;
            if (player.level().isClientSide()) {
                if (player.isLocalPlayer()) {
                    activeLayout = com.dndmod.dndmod.util.ClientLayoutHelper.getActiveInteractiveLayout();
                } else {
                    activeLayout = 0;
                }
            } else {
                activeLayout = ModEvents.getActiveLayout(player);
            }
            if (activeLayout != 0) {
                int normalSelectedSlot;
                if (player.level().isClientSide()) {
                    normalSelectedSlot = com.dndmod.dndmod.util.ClientLayoutHelper.loadSelectedSlot(0);
                } else {
                    normalSelectedSlot = ModEvents.loadLayoutSelectedSlot(player, 0);
                }
                // Redirect active layout write to Layout 0 normal hotbar NBT/cache
                ModEvents.setSlotInLayout(player, 0, normalSelectedSlot, stack);
                ci.cancel();
            }
        }
    }

    @Inject(method = "resetAttackStrengthTicker", at = @At("HEAD"), cancellable = true)
    private void onResetAttackStrengthTicker(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        ItemStack held = player.getMainHandItem();
        if (held.is(net.minecraft.world.item.Items.BOW) || held.is(net.minecraft.world.item.Items.CROSSBOW)) {
            return;
        }

        // Фикс перезарядки дополнительной атаки для приемов и кары паладина.
        // Причина бага: обычные атаки привязывались к общей перезарядке Layout 1.
        // Решение: проверяем боевой кулдаун DndLayout1CombatCooldown вместо общего.
        int layout1CombatCd = player.getPersistentData().getInt("DndLayout1CombatCooldown");
        int layout2Cd = player.getPersistentData().getInt("DndLayout2Cooldown");
        if ((layout1CombatCd > 0 || layout2Cd > 0) && !player.getPersistentData().getBoolean("JustAttackedSlowdown")) {
            ci.cancel();
            return;
        }

        if (player.getPersistentData().contains("MeleeSlowdownExpiry")) {
            if (player.getPersistentData().getBoolean("JustAttackedSlowdown")) {
                // Allowed during attack tick
            } else {
                ci.cancel();
            }
        }
    }

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void onUpdatePlayerPose(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (player.getForcedPose() != null) {
            player.setPose(player.getForcedPose());
            ci.cancel();
        }
    }

    @Inject(method = "getAttackStrengthScale", at = @At("RETURN"), cancellable = true)
    private void onGetAttackStrengthScale(float partialTicks, CallbackInfoReturnable<Float> cir) {
        Player player = (Player) (Object) this;
        ItemStack held = player.getMainHandItem();
        if (held.is(net.minecraft.world.item.Items.BOW) || held.is(net.minecraft.world.item.Items.CROSSBOW)) {
            return;
        }
        
        // ФИКС БАГА: Убрана мутация player.getPersistentData() внутри геттера getAttackStrengthScale.
        // Причина сбоя: запись NBT при каждом вызове шкалы атаки на клиенте вызывала побочные эффекты во время рендера/проверок;
        // максимум кулдауна хранится в ClientBridge/ClientPacketHandler (на клиенте) или выставляется при запуске кулдауна (на сервере).
        if (player.level().isClientSide() && com.dndmod.dndmod.util.ClientBridge.isLocalPlayer(player)) {
            int combatCd = com.dndmod.dndmod.util.ClientBridge.getLayout1CombatCooldown();
            if (combatCd > 0) {
                if (player.getPersistentData().getBoolean("JustAttackedSlowdown")) {
                    cir.setReturnValue(1.0F);
                    return;
                }
                int maxCd = Math.max(combatCd, com.dndmod.dndmod.util.ClientBridge.getLayout1CombatMaxCooldown());
                float scale = 1.0F - ((float) combatCd / (float) maxCd);
                cir.setReturnValue(Math.max(0.0F, Math.min(1.0F, scale)));
            } else {
                cir.setReturnValue(1.0F);
            }
            return;
        }

        int combatCd = player.getPersistentData().getInt("DndLayout1CombatCooldown");
        if (combatCd > 0) {
            if (player.getPersistentData().getBoolean("JustAttackedSlowdown")) {
                cir.setReturnValue(1.0F);
                return;
            }
            int maxCd = player.getPersistentData().getInt("DndLayout1CombatMaxCooldown");
            if (maxCd <= 0) {
                maxCd = Math.max(combatCd, 120);
            }
            float scale = 1.0F - ((float) combatCd / (float) Math.max(combatCd, maxCd));
            cir.setReturnValue(Math.max(0.0F, Math.min(1.0F, scale)));
        } else {
            cir.setReturnValue(1.0F);
        }
    }
}
