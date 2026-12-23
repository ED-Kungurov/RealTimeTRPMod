package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.ai.MobCategoryHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * ФИКС: Устраняет резкие развороты на ~180° при случайном патрулировании мобов.
 *
 * ПРИЧИНА: Ванильный RandomStrollGoal генерирует случайную точку назначения
 *   функцией DefaultRandomPos.getPos() без учёта текущего направления движения.
 *   В результате моб мог внезапно развернуться на 180° и пойти обратно,
 *   что выглядело неестественно и ломало читаемость паттернов патруля.
 *
 * РЕШЕНИЕ: После генерации точки назначения проверяем угол между текущим взглядом
 *   моба и вектором на предложенную точку. Если угол > 135° (почти разворот)
 *   — отклоняем точку, Goal перегенерирует на следующем тике.
 *
 *   Это НЕ затрагивает структурных мобов (Pillager, Hoglin, Vindicator):
 *   их PatrolGoal/StrollToPOIGoal имеют БОЛЕЕ ВЫСОКИЙ приоритет чем RandomStrollGoal
 *   и управляют маршрутом, не давая мобу уйти от структуры.
 *
 * Применяется только к агрессивным и нейтральным мобам.
 */
@Mixin(RandomStrollGoal.class)
public class RandomStrollGoalMixin {

    // ФИКС БАГА: Сбой инициализации Mixin / краш при запуске игры с MixinTransformerError.
    // ПРИЧИНА СБОЯ: Поле 'mob' в классе RandomStrollGoal имеет тип PathfinderMob, а не Mob. Mixin не мог сопоставить теневое поле из-за неверной сигнатуры типа.
    @Final @Shadow
    protected PathfinderMob mob;

    @Inject(method = "getPosition", at = @At("RETURN"), cancellable = true)
    private void onGetPosition(CallbackInfoReturnable<Vec3> cir) {
        // ФИКС БАГА: ClassCastException (Vec3 cannot be cast to Optional) при тике сущностей (мобов).
        // ПРИЧИНА СБОЯ: В версии 1.21.1 метод getPosition() в RandomStrollGoal возвращает тип Vec3 (или null), а не Optional<Vec3>.
        // РЕШЕНИЕ: Изменили CallbackInfoReturnable на тип Vec3 и возвращаем null вместо Optional.empty().
        Vec3 proposed = cir.getReturnValue();
        if (proposed == null) return;
        if (!MobCategoryHelper.isHostileOrNeutral(mob)) return;

        Vec3 mobPos   = mob.position();

        // Текущее направление взгляда или последнего движения
        Vec3 facing = mob.getLookAngle();
        // Если моб стоит (facing почти нулевой по XZ), не фильтруем
        if (facing.horizontalDistanceSqr() < 0.01) return;

        Vec3 toTarget = proposed.subtract(mobPos).normalize();
        // Скалярное произведение: < -0.7 означает угол > ~135° (почти разворот)
        double dot = facing.dot(toTarget);
        if (dot < -0.7) {
            // Отклоняем: Goal попробует снова на следующем тике
            cir.setReturnValue(null);
        }
    }
}
