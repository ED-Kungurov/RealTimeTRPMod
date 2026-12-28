package com.dndmod.dndmod.effect;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, DnDMod.MOD_ID);

    public static final DeferredHolder<MobEffect, MobEffect> FRIGHTENED = MOB_EFFECTS.register("frightened",
            () -> new FrightenedEffect(MobEffectCategory.HARMFUL, 0x5C246E));

    public static final DeferredHolder<MobEffect, MobEffect> CHARMED = MOB_EFFECTS.register("charmed",
            () -> new CharmedEffect(MobEffectCategory.HARMFUL, 0xE589C7));

    public static final DeferredHolder<MobEffect, MobEffect> DEAFENED = MOB_EFFECTS.register("deafened",
            () -> new DeafenedEffect(MobEffectCategory.HARMFUL, 0x808080));

    public static final DeferredHolder<MobEffect, MobEffect> SILENCED = MOB_EFFECTS.register("silenced",
            () -> new SilencedEffect(MobEffectCategory.HARMFUL, 0x505050));

    public static final DeferredHolder<MobEffect, MobEffect> PARALYZED = MOB_EFFECTS.register("paralyzed",
            () -> new ParalyzedEffect(MobEffectCategory.HARMFUL, 0xFFC0CB));

    public static final DeferredHolder<MobEffect, MobEffect> PETRIFIED = MOB_EFFECTS.register("petrified",
            () -> new PetrifiedEffect(MobEffectCategory.HARMFUL, 0x808080));

    public static final DeferredHolder<MobEffect, MobEffect> RESTRAINED = MOB_EFFECTS.register("restrained",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0x6B8E23)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "effect.restrained_speed"),
                            -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final DeferredHolder<MobEffect, MobEffect> PRONE = MOB_EFFECTS.register("prone",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0x8B7355)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "effect.prone_speed"),
                            -0.50D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final DeferredHolder<MobEffect, MobEffect> STUNNED = MOB_EFFECTS.register("stunned",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0xE6C229)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "effect.stunned_speed"),
                            -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final DeferredHolder<MobEffect, MobEffect> UNCONSCIOUS = MOB_EFFECTS.register("unconscious",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0x3B3B58)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "effect.unconscious_speed"),
                            -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final DeferredHolder<MobEffect, MobEffect> INCAPACITATED = MOB_EFFECTS.register("incapacitated",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0x7A6F7D));

    public static final DeferredHolder<MobEffect, MobEffect> FAERIE_FIRE = MOB_EFFECTS.register("faerie_fire",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0xB86BFF));

    public static final DeferredHolder<MobEffect, MobEffect> SLEEP = MOB_EFFECTS.register("sleep",
            () -> new SimpleConditionEffect(MobEffectCategory.HARMFUL, 0x4A558A)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "effect.sleep_speed"),
                            -1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final net.minecraft.tags.TagKey<net.minecraft.sounds.SoundEvent> VOCAL_SOUNDS = net.minecraft.tags.TagKey
            .create(net.minecraft.core.registries.Registries.SOUND_EVENT,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "vocal"));

    public static boolean canSee(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return false;
        if (entity.getPersistentData().getBoolean("DndBeastSenseBlindBody")) {
            return false;
        }
        if (entity instanceof net.minecraft.world.entity.monster.warden.Warden) {
            return false;
        }
        return !entity.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
    }

    public static boolean canHear(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return false;
        if (entity.getPersistentData().getBoolean("DndBeastSenseBlindBody")) {
            return false;
        }
        return !entity.hasEffect(DEAFENED);
    }

    /**
     * Проверяет, недееспособен ли персонаж (PARALYZED, PETRIFIED, STUNNED, UNCONSCIOUS, INCAPACITATED).
     */
    public static boolean isIncapacitated(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return false;
        return entity.hasEffect(PARALYZED)
                || entity.hasEffect(PETRIFIED)
                || entity.hasEffect(STUNNED)
                || entity.hasEffect(UNCONSCIOUS)
                || entity.hasEffect(SLEEP)
                || entity.hasEffect(INCAPACITATED)
                || entity.getPersistentData().getInt(com.dndmod.dndmod.character.WizardSchoolMechanicsManager.KEY_HYPNOTIC_TICKS) > 0
                || entity.getPersistentData().contains("PetrifiedTicks");
    }

    /**
     * Проверяет, обездвижен ли персонаж (скорость 0): RESTRAINED, PARALYZED, PETRIFIED, STUNNED, UNCONSCIOUS, SLEEP.
     */
    public static boolean isImmobilized(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return false;
        return entity.hasEffect(RESTRAINED)
                || entity.hasEffect(PARALYZED)
                || entity.hasEffect(PETRIFIED)
                || entity.hasEffect(STUNNED)
                || entity.hasEffect(UNCONSCIOUS)
                || entity.hasEffect(SLEEP)
                || entity.getPersistentData().contains("PetrifiedTicks");
    }

    public static void register(IEventBus eventBus) {
        MOB_EFFECTS.register(eventBus);
    }
}
