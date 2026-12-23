package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientPacketHandler;
import com.dndmod.dndmod.client.CustomIconRegistry;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.Maneuver;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.util.ClientBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public class GuiGraphicsMixin {

    @Inject(
        method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void onRenderItemCustomIcon(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int guiOffset, CallbackInfo ci) {
        if (stack == null || stack.isEmpty() || !CustomIconRegistry.isCustomizableAbilityItem(stack)) {
            return;
        }
        ResourceLocation customTex = CustomIconRegistry.getIconForStack(stack);
        if (customTex != null) {
            GuiGraphics self = (GuiGraphics) (Object) this;
            self.pose().pushPose();
            self.pose().translate(0.0F, 0.0F, (float) (150 + guiOffset));
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            self.blit(customTex, x, y, 0, 0, 16, 16, 16, 16);
            RenderSystem.disableBlend();
            self.pose().popPose();
            ci.cancel();
        }
    }

    @WrapOperation(
        method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;getCooldownPercent(Lnet/minecraft/world/item/Item;F)F"
        )
    )
    private float wrapGetCooldownPercent(ItemCooldowns tracker, Item item, float partialTicks, Operation<Float> original,
                                         Font font, ItemStack stack, int x, int y, String text) {
        float vanillaCd = original.call(tracker, item, partialTicks);

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return vanillaCd;
        }

        int activeLayout = ClientBridge.getActiveInteractiveLayout();
        if (activeLayout != 1 && activeLayout != 2) {
            return vanillaCd;
        }

        boolean inHotbar = false;
        for (int i = 0; i < 9; i++) {
            if (ItemStack.isSameItemSameComponents(player.getInventory().getItem(i), stack)) {
                inHotbar = true;
                break;
            }
        }
        if (!inHotbar) {
            return vanillaCd;
        }

        // ФИКС БАГА: Убрана мутация player.getPersistentData() внутри рендера GUI (GuiGraphics.renderItemDecorations).
        // Причина сбоя: запись NBT на каждый кадр при рендере каждой иконки создавала ненужную нагрузку и рассинхрон;
        // максимумы кулдаунов теперь отслеживаются на клиенте при обновлении/тике в ClientPacketHandler.
        float layoutCd = 0.0F;
        if (activeLayout == 1) {
            int cd1 = ClientPacketHandler.layout1Cooldown;
            int cd1Combat = ClientPacketHandler.layout1CombatCooldown;

            boolean isCombat = false;
            if (stack.is(ModItems.SPELL_SCROLL.get())) {
                CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
                String spellId = (customData != null) ? customData.copyTag().getString("SpellId") : "";
                if ("divine_punishment".equals(spellId)) {
                    isCombat = true;
                }
            } else if (stack.is(ModItems.BATTLE_MANEUVER.get())) {
                CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
                String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                Maneuver maneuver = ManeuverRegistry.getManeuver(maneuverId);
                if (maneuver != null && !maneuver.isBonusAction()) {
                    isCombat = true;
                }
            }

            if (isCombat) {
                if (cd1Combat > 0) {
                    int maxCd = Math.max(cd1Combat, ClientPacketHandler.layout1CombatMaxCooldown);
                    layoutCd = (float) cd1Combat / (float) maxCd;
                }
            } else if (cd1 > 0) {
                int maxCd = Math.max(cd1, ClientPacketHandler.layout1DynamicMaxCooldown);
                layoutCd = (float) cd1 / (float) maxCd;
            }
        } else if (ClientPacketHandler.layout2Cooldown > 0) {
            layoutCd = (float) ClientPacketHandler.layout2Cooldown / (float) ClientPacketHandler.layout2MaxCooldown;
        }
        return Math.max(vanillaCd, layoutCd);
    }
}
