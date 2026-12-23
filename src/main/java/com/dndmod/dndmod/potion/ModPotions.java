package com.dndmod.dndmod.potion;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModPotions {
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, DnDMod.MOD_ID);

    public static final DeferredHolder<Potion, Potion> STRONG_INVISIBILITY = POTIONS.register("strong_invisibility",
            () -> new Potion("invisibility", new MobEffectInstance(MobEffects.INVISIBILITY, 1200, 1))); // 1 minute (1200 ticks), amplifier 1 (Level II)

    public static void register(IEventBus eventBus) {
        POTIONS.register(eventBus);
    }
}
