package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientSpellTargetingManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side mixin on Entity.
 * Overrides isCurrentlyGlowing() and getTeamColor() to render colored outlines
 * for spell targeting (Magic Missile target selection).
 *
 * All comparisons are done by entity ID (int) — NOT by object reference —
 * because Minecraft can reassign entity object instances between ticks.
 *
 * Glow colors:
 *   - Candidate (in cone, not selected): 0x00CCFF (cyan-blue)
 *   - Selected 1x: 0xFF2222 (bright red)
 *   - Selected 2x: 0xBB0000 (medium red)
 *   - Selected 3x+: 0x7A0000 (dark red)
 */
@Mixin(Entity.class)
public class EntityGlowMixin {

    /**
     * Make the entity appear glowing when it is a candidate or selected target.
     * We override isCurrentlyGlowing so the outline is drawn even without
     * the vanilla Spectral Arrow effect.
     */
    @Inject(method = "isCurrentlyGlowing", at = @At("RETURN"), cancellable = true)
    private void dndmod$onIsCurrentlyGlowing(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof LivingEntity le && le.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) {
            cir.setReturnValue(false);
            return;
        }
        if (!ClientSpellTargetingManager.isTargetingActive()) return;

        // Already glowing — no need to set to true again
        if (Boolean.TRUE.equals(cir.getReturnValue())) return;

        int entityId = ((Entity) (Object) this).getId();

        // Selected targets always glow (red)
        if (ClientSpellTargetingManager.isSelected(entityId)) {
            cir.setReturnValue(true);
            return;
        }
        // Only the single recommended target glows (cyan) — other candidates do NOT
        if (entityId == ClientSpellTargetingManager.recommendedTargetId && entityId != -1) {
            cir.setReturnValue(true);
        }
    }

    /**
     * Override the outline color for spell targeting.
     * Called by the renderer when it needs the team color for the glow outline.
     */
    @Inject(method = "getTeamColor", at = @At("RETURN"), cancellable = true)
    private void dndmod$onGetTeamColor(CallbackInfoReturnable<Integer> cir) {
        if (!ClientSpellTargetingManager.isTargetingActive()) return;

        int entityId = ((Entity) (Object) this).getId();

        // 1. Selected — red shades based on count
        int selectCount = ClientSpellTargetingManager.getSelectCount(entityId);
        if (selectCount > 0) {
            if (selectCount == 1) cir.setReturnValue(0xFF2222);
            else if (selectCount == 2) cir.setReturnValue(0xBB0000);
            else cir.setReturnValue(0x7A0000);
            return;
        }

        // 2. Only the recommended target glows cyan — other candidates do NOT glow
        if (entityId == ClientSpellTargetingManager.recommendedTargetId && entityId != -1) {
            cir.setReturnValue(0x00FFFF);
        }
    }
}
