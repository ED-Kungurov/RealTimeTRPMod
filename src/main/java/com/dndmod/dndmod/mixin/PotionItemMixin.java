package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PotionItem.class)
public class PotionItemMixin {

    @Inject(method = "finishUsingItem", at = @At("HEAD"), cancellable = true)
    private void onFinishUsingItem(ItemStack stack, Level level, LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        if (ModEvents.isElixir(stack)) {
            Player player = entity instanceof Player ? (Player) entity : null;
            if (player instanceof ServerPlayer) {
                CriteriaTriggers.CONSUME_ITEM.trigger((ServerPlayer) player, stack);
            }

            if (!level.isClientSide) {
                PotionContents potioncontents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                potioncontents.forEachEffect(effect -> {
                    entity.addEffect(new MobEffectInstance(
                            effect.getEffect(),
                            MobEffectInstance.INFINITE_DURATION,
                            effect.getAmplifier(),
                            effect.isAmbient(),
                            effect.isVisible(),
                            effect.showIcon()
                    ));
                });
            }

            if (player != null) {
                player.awardStat(Stats.ITEM_USED.get((PotionItem) (Object) this));
                stack.consume(1, player);
            }

            if (player == null || !player.hasInfiniteMaterials()) {
                if (stack.isEmpty()) {
                    cir.setReturnValue(new ItemStack(Items.GLASS_BOTTLE));
                    return;
                }

                if (player != null) {
                    player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE));
                }
            }

            entity.gameEvent(GameEvent.DRINK);
            cir.setReturnValue(stack);
        }
    }
}
