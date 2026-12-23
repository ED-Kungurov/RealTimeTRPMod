package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.monster.warden.Warden;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// ФИКС БАГА: Железные Големы, Разрушители, Хоглины, Зоглины и некоторые другие сложные мобы продолжали атаковать и воспроизводить свои уникальные анимации атак (взмах рук Голема, удар головой Разрушителя) в обход кулдауна ходов.
// ПРИЧИНА СБОЯ: В ванильном коде эти мобы полностью переопределяют метод doHurtTarget и не вызывают super.doHurtTarget(). Из-за этого миксин, наложенный только на базовый класс Mob, для них игнорировался.
// РЕШЕНИЕ: Расширяем массив таргетов аннотации @Mixin всеми ключевыми подклассами ванильных мобов, которые переопределяют doHurtTarget.
// Для предотвращения падения при отсутствии переопределений у некоторых классов (например, Spider использует наследуемый метод) установлен параметр require = 0.
//
// ДОП. ФИКС БАГА: Подклассы, вызывающие super.doHurtTarget() (например PolarBear, Bee), отменяли собственную атаку.
// ПРИЧИНА СБОЯ: Инъекция на подклассе ставила кулдаун на текущем тике, затем super.doHurtTarget() попадал в инъекцию на Mob,
// видел hasJustActedInSameTick == true и отменял атаку. Используем счётчик глубины рекурсии dndmod$hurtDepth.
@Mixin({
    Mob.class,
    IronGolem.class,
    Ravager.class,
    Hoglin.class,
    Zoglin.class,
    Spider.class,
    PolarBear.class,
    Panda.class,
    Bee.class,
    Warden.class
})
public class MobMixin {

    @Unique
    private static final ThreadLocal<Integer> dndmod$hurtDepth = ThreadLocal.withInitial(() -> 0);

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true, require = 0)
    private void onDoHurtTarget(Entity target, CallbackInfoReturnable<Boolean> cir) {
        int depth = dndmod$hurtDepth.get() + 1;
        dndmod$hurtDepth.set(depth);
        if (depth > 1) {
            return;
        }

        Mob self = (Mob) (Object) this;
        if (!(self instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
              self instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)) {
            
            boolean isMeleeBonus = (self instanceof net.minecraft.world.entity.monster.Drowned && 
                                    self.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).is(net.minecraft.world.item.Items.TRIDENT))
                                   || self instanceof net.minecraft.world.entity.monster.Blaze;
            
            if (isMeleeBonus) {
                if (com.dndmod.dndmod.event.ModEvents.isBonusActionOnCooldown(self) ||
                    com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(self)) {
                    dndmod$hurtDepth.set(0);
                    cir.setReturnValue(false);
                } else {
                    self.getPersistentData().putBoolean("IsPerformingLegitimateAttack", true);
                    com.dndmod.dndmod.event.ModEvents.triggerBonusAction(self);
                }
            } else {
                if (com.dndmod.dndmod.event.ModEvents.isActionOnCooldown(self) ||
                    com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(self)) {
                    dndmod$hurtDepth.set(0);
                    cir.setReturnValue(false);
                } else {
                    self.getPersistentData().putBoolean("IsPerformingLegitimateAttack", true);
                    com.dndmod.dndmod.event.ModEvents.triggerAction(self);
                }
            }
        }
    }

    @Inject(method = "doHurtTarget", at = @At("TAIL"), require = 0)
    private void onDoHurtTargetTail(Entity target, CallbackInfoReturnable<Boolean> cir) {
        int depth = Math.max(0, dndmod$hurtDepth.get() - 1);
        dndmod$hurtDepth.set(depth);
        if (depth == 0) {
            Mob self = (Mob) (Object) this;
            self.getPersistentData().remove("IsPerformingLegitimateAttack");
        }
    }
}
