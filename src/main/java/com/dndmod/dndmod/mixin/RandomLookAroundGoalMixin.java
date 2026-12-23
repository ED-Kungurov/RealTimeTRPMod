package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.ai.MobCategoryHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * ФИКС: Уменьшает частоту случайного вращения головы у агрессивных и нейтральных мобов.
 *
 * ПРИЧИНА: Ванильный RandomLookAroundGoal активируется с шансом 2% каждый тик (0.02F),
 *   из-за чего мобы слишком часто вертят головой случайным образом.
 *   Старая реализация через @Inject(HEAD) делала двойную проверку RNG (0.005 * 0.02 = 0.0001 — в 200 раз реже!).
 *
 * РЕШЕНИЕ: Через @ModifyConstant заменяем саму ванильную константу 0.02F на 0.005F (в 4 раза реже)
 *   только для агрессивных и нейтральных мобов. Мирные мобы — без изменений.
 */
@Mixin(RandomLookAroundGoal.class)
public class RandomLookAroundGoalMixin {

    @Final @Shadow
    private Mob mob;

    @ModifyConstant(method = "canUse", constant = @Constant(floatValue = 0.02F))
    private float modifyLookChance(float original) {
        return MobCategoryHelper.isHostileOrNeutral(mob) ? 0.005F : original;
    }
}
