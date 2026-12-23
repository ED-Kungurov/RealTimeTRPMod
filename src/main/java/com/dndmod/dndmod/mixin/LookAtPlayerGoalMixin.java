package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.ai.MobCategoryHelper;
import com.dndmod.dndmod.ai.MobStealthManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ФИКС: Стоящие/поворачивающиеся агрессивные и нейтральные мобы "замечали" игрока
 *   поворотом головы, даже когда игрок был вне конуса зрения (FOV) моба — например,
 *   подкрадывался сзади. Это визуально путало игроков, будто их обнаружили,
 *   хотя система стелса (MobStealthManager) не считала игрока увиденным.
 *
 * ПРИЧИНА: Ванильный LookAtPlayerGoal.canUse() ищет ближайшего игрока через
 *   TargetingConditions.forNonCombat() без проверки угла обзора (FOV) моба —
 *   он поворачивает голову к любому игроку в радиусе, независимо от текущего
 *   направления взгляда моба.
 *
 * РЕШЕНИЕ: Для агрессивных/нейтральных мобов разрешаем поворот головы к игроку,
 *   только если игрок уже является целью моба, форсированно "виден" или находится
 *   в его конусе зрения (MobStealthManager.isInFOV) — то же условие, что и для аггро.
 */
@Mixin(LookAtPlayerGoal.class)
public class LookAtPlayerGoalMixin {

    @Final @Shadow
    private Mob mob;

    @Shadow
    private Entity lookAt;

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
    private void onCanUse(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        if (!MobCategoryHelper.isHostileOrNeutral(mob)) return;

        if (lookAt instanceof Player player
                && mob.getTarget() != player
                && !MobStealthManager.isForceKnowing(mob, player)
                && !MobStealthManager.isInFOV(mob, player)) {
            this.lookAt = null;
            cir.setReturnValue(false);
        }
    }
}
