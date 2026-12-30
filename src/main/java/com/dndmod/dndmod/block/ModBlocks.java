package com.dndmod.dndmod.block;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, DnDMod.MOD_ID);

    public static final DeferredHolder<Block, IceBarrierBlock> ICE_BARRIER = BLOCKS.register("ice_barrier",
            () -> new IceBarrierBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.ICE)
                    .noOcclusion()
                    .noCollission()
                    .strength(0.5f)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
            )
    );

    // Блок-эффект огненной волны для AoE-заклинаний (не добавляется в креатив)
    public static final DeferredHolder<Block, FireWaveBlock> FIRE_WAVE = BLOCKS.register("fire_wave",
            () -> new FireWaveBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.FIRE)
                    .noOcclusion()
                    .noCollission()
                    .replaceable()
                    .instabreak()
                    .noLootTable()
                    .lightLevel(state -> 15)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
            )
    );

    // Блок-эффект морозной/снежной волны для ледяных AoE-заклинаний (не добавляется в креатив, отбрасывает тень)
    // ФИКС БАГА: без .noOcclusion() блок считался полностью непрозрачным для внутреннего света, из-за чего
    // диагональные волнистые плоскости становились чёрными.
    public static final DeferredHolder<Block, FrostWaveBlock> FROST_WAVE = BLOCKS.register("frost_wave",
            () -> new FrostWaveBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .sound(SoundType.POWDER_SNOW)
                    .noOcclusion()
                    .noCollission()
                    .replaceable()
                    .instabreak()
                    .noLootTable()
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
            )
    );

    // Блок клубящейся магической тьмы для заклинания «Тьма» (в цветах чернильного мешочка, без меню креатива)
    public static final DeferredHolder<Block, DarknessSmokeBlock> DARKNESS_SMOKE = BLOCKS.register("darkness_smoke",
            () -> new DarknessSmokeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.WOOL)
                    .noOcclusion()
                    .noCollission()
                    .replaceable()
                    .instabreak()
                    .noLootTable()
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
            )
    );

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
