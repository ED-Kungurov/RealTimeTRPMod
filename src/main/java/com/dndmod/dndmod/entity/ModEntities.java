package com.dndmod.dndmod.entity;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, DnDMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<MagicMissileProjectile>> MAGIC_MISSILE =
            ENTITIES.register("magic_missile",
                    () -> EntityType.Builder.<MagicMissileProjectile>of(
                            (type, level) -> new MagicMissileProjectile(type, level),
                            MobCategory.MISC
                    )
                    .sized(0.3F, 0.3F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("magic_missile")
            );

    public static final DeferredHolder<EntityType<?>, EntityType<TrickeryCloneEntity>> TRICKERY_CLONE =
            ENTITIES.register("trickery_clone",
                    () -> EntityType.Builder.<TrickeryCloneEntity>of(
                            (type, level) -> new TrickeryCloneEntity(type, level),
                            MobCategory.MISC
                    )
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("trickery_clone")
            );

    public static final DeferredHolder<EntityType<?>, EntityType<MageHandEntity>> MAGE_HAND =
            ENTITIES.register("mage_hand",
                    () -> EntityType.Builder.<MageHandEntity>of(
                            (type, level) -> new MageHandEntity(type, level),
                            MobCategory.MISC
                    )
                    .sized(0.45F, 0.35F)
                    .eyeHeight(0.22F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("mage_hand")
            );

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
    }
}
