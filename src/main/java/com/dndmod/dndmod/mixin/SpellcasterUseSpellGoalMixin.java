package com.dndmod.dndmod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.entity.monster.SpellcasterIllager$SpellcasterUseSpellGoal")
public abstract class SpellcasterUseSpellGoalMixin {

    @org.spongepowered.asm.mixin.Shadow(aliases = "this$0")
    @org.spongepowered.asm.mixin.Final
    private net.minecraft.world.entity.monster.SpellcasterIllager this$0;

    @org.spongepowered.asm.mixin.Shadow
    protected abstract net.minecraft.world.entity.monster.SpellcasterIllager.IllagerSpell getSpell();

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void onCanUse(CallbackInfoReturnable<Boolean> cir) {
        net.minecraft.world.entity.monster.SpellcasterIllager illager = this.this$0;
        net.minecraft.world.entity.monster.SpellcasterIllager.IllagerSpell spell = this.getSpell();
        String spellName = spell != null ? spell.name() : "NONE";
        
        if ("SUMMON_VEX".equals(spellName)) {
            if (com.dndmod.dndmod.event.ModEvents.isBonusActionOnCooldown(illager) ||
                com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(illager)) {
                cir.setReturnValue(false);
            }
        } else if ("FANGS".equals(spellName)) {
            boolean hasAction = !com.dndmod.dndmod.event.ModEvents.isActionOnCooldown(illager) &&
                                !com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(illager);
            
            boolean hasBonusAction = false;
            if (!hasAction) {
                boolean hasVexes = !illager.level().getEntitiesOfClass(
                        net.minecraft.world.entity.monster.Vex.class,
                        illager.getBoundingBox().inflate(32.0),
                        vex -> vex.getOwner() == illager
                ).isEmpty();
                
                if (hasVexes &&
                    !com.dndmod.dndmod.event.ModEvents.isBonusActionOnCooldown(illager) &&
                    !com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(illager)) {
                    hasBonusAction = true;
                }
            }
            
            if (!hasAction && !hasBonusAction) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "getCastWarmupTime", at = @At("HEAD"), cancellable = true)
    private void onGetCastWarmupTime(CallbackInfoReturnable<Integer> cir) {
        String className = this.getClass().getName();
        if (className.equals("net.minecraft.world.entity.monster.Evoker$EvokerAttackSpellGoal")) {
            cir.setReturnValue(10); // 0.5 seconds = 10 ticks
        }
    }
}
