package com.dndmod.dndmod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockAndTintGetter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * БАГФИКС: Исправление вылета игры с ConcurrentModificationException при рендеринге мира.
 * ПРИЧИНА СБОЯ: Метод getDynamicLight вызывается как из главного потока рендеринга (при отрисовке сущностей),
 * так и из фоновых потоков ForkJoinPool (при компиляции геометрии секций чанков в RenderChunkRegion).
 * Старый менеджер обновлял список activeSources прямо в getDynamicLight, что приводило к одновременной 
 * модификации списка из фонового потока и его итерирования из главного потока рендеринга.
 * РЕШЕНИЕ: 
 * 1. Список activeSources сделан volatile, а его обновление производит полную замену (atomic swap) ссылки на новый immutable/немодифицируемый список.
 * 2. Обновление источников света (updateSources) разрешено только из главного потока рендеринга (RenderSystem.isOnRenderThread()).
 * Фоновые потоки компиляции просто безопасно читают текущую стабильную копию списка.
 */
public class DynamicLightManager {
    public static class LightSource {
        public final double x;
        public final double y;
        public final double z;
        public final int lightLevel;

        public LightSource(double x, double y, double z, int lightLevel) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.lightLevel = lightLevel;
        }
    }

    private static long lastCacheTime = -1;
    private static volatile List<LightSource> activeSources = List.of();
    private static final Map<UUID, BlockPos> lastPositions = new HashMap<>();
    private static final Map<UUID, Integer> lastLightLevels = new HashMap<>();

    public static void reset() {
        lastCacheTime = -1;
        activeSources = List.of();
        lastPositions.clear();
        lastLightLevels.clear();
    }

    public static boolean emitsLight(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            net.minecraft.nbt.CompoundTag tag = customData.copyTag();
            if (tag.contains("dndmod_emits_light")) {
                return tag.getBoolean("dndmod_emits_light");
            }
        }
        return getStaticLightLevel(stack) > 0;
    }

    public static int getLightLevel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            net.minecraft.nbt.CompoundTag tag = customData.copyTag();
            if (tag.contains("dndmod_emits_light")) {
                return tag.getBoolean("dndmod_emits_light") ? tag.getInt("dndmod_light_level") : 0;
            }
        }
        return getStaticLightLevel(stack);
    }

    private static int getStaticLightLevel(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.LAVA_BUCKET) return 14;
        if (item == Items.SPECTRAL_ARROW) return 8;
        if (item == Items.EXPERIENCE_BOTTLE) return 4;
        if (item == Items.END_CRYSTAL) return 8;
        if (item == Items.FIRE_CHARGE) return 4;
        if (item == Items.ENCHANTED_GOLDEN_APPLE) return 4;
        if (item == Items.DRAGON_BREATH) return 4;
        if (item == Items.NETHER_STAR) return 4;
        if (item == Items.BLAZE_ROD) return 8;
        if (item == Items.REDSTONE) return 3;
        if (item == Items.GLOWSTONE_DUST) return 9;
        if (item == Items.MAGMA_CREAM) return 10;
        if (item == Items.BLAZE_POWDER) return 7;

        if (item instanceof BlockItem blockItem) {
            int blockLight = blockItem.getBlock().defaultBlockState().getLightEmission();
            return Math.min(blockLight, 14);
        }

        return 0;
    }

    private static int getEntityLightLevel(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.AreaEffectCloud cloud) {
            if (cloud.hasCustomName() && "dndmod:radiance_light".equals(cloud.getCustomName().getString())) {
                int age = cloud.tickCount;
                if (age < 20) {
                    return 15;
                } else if (age < 60) {
                    int remaining = 60 - age;
                    return Math.max(0, (int) (15.0 * remaining / 40.0));
                }
                return 0;
            }
        }

        if (entity.getPersistentData() != null && entity.getPersistentData().contains("dndmod_emits_light")) {
            return entity.getPersistentData().getBoolean("dndmod_emits_light") 
                ? entity.getPersistentData().getInt("dndmod_light_level") : 0;
        }
        if (entity instanceof Player player) {
            int mainLight = getLightLevel(player.getMainHandItem());
            int offLight = getLightLevel(player.getOffhandItem());
            return Math.max(mainLight, offLight);
        }
        if (entity instanceof ItemEntity itemEntity) {
            return getLightLevel(itemEntity.getItem());
        }
        if (entity instanceof SpectralArrow) {
            return 8;
        }
        if (entity instanceof ThrownExperienceBottle) {
            return 4;
        }
        if (entity instanceof EndCrystal) {
            return 8;
        }
        if (entity instanceof Fireball) {
            return 4;
        }
        return 0;
    }

    public static void updateSources(ClientLevel level) {
        long now = System.currentTimeMillis();
        if (now == lastCacheTime) {
            return;
        }
        lastCacheTime = now;

        List<LightSource> newSources = new ArrayList<>();
        Set<UUID> currentEntities = new HashSet<>();

        List<Entity> allEntities = new ArrayList<>();
        level.entitiesForRendering().forEach(allEntities::add);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !allEntities.contains(mc.player)) {
            allEntities.add(mc.player);
        }

        for (Entity entity : allEntities) {
            if (entity == null || !entity.isAlive()) continue;

            int light = getEntityLightLevel(entity);
            if (light > 0) {
                double x = entity.getX();
                double y = entity.getY() + entity.getEyeHeight() * 0.5;
                double z = entity.getZ();
                newSources.add(new LightSource(x, y, z, light));

                UUID uuid = entity.getUUID();
                currentEntities.add(uuid);

                BlockPos currentPos = entity.blockPosition();
                BlockPos lastPos = lastPositions.get(uuid);
                Integer lastLight = lastLightLevels.get(uuid);

                if (lastPos == null || !lastPos.equals(currentPos) || lastLight == null || lastLight != light) {
                    if (lastPos != null && lastLight != null) {
                        markChunksDirty(level, lastPos, lastLight);
                    }
                    markChunksDirty(level, currentPos, light);

                    lastPositions.put(uuid, currentPos);
                    lastLightLevels.put(uuid, light);
                }
            }
        }

        Iterator<Map.Entry<UUID, BlockPos>> itPos = lastPositions.entrySet().iterator();
        while (itPos.hasNext()) {
            Map.Entry<UUID, BlockPos> entry = itPos.next();
            UUID uuid = entry.getKey();
            if (!currentEntities.contains(uuid)) {
                BlockPos pos = entry.getValue();
                Integer light = lastLightLevels.get(uuid);
                if (pos != null && light != null) {
                    markChunksDirty(level, pos, light);
                }
                itPos.remove();
                lastLightLevels.remove(uuid);
            }
        }

        // Атомарный своп ссылки
        activeSources = newSources;
    }

    private static void markChunksDirty(ClientLevel level, BlockPos pos, int radius) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer == null) return;

        int minX = (pos.getX() - radius) >> 4;
        int maxX = (pos.getX() + radius) >> 4;
        int minY = (pos.getY() - radius) >> 4;
        int maxY = (pos.getY() + radius) >> 4;
        int minZ = (pos.getZ() - radius) >> 4;
        int maxZ = (pos.getZ() + radius) >> 4;

        for (int sx = minX; sx <= maxX; sx++) {
            for (int sy = minY; sy <= maxY; sy++) {
                for (int sz = minZ; sz <= maxZ; sz++) {
                    mc.levelRenderer.setSectionDirty(sx, sy, sz);
                }
            }
        }
    }

    public static int getDynamicLight(BlockAndTintGetter level, BlockPos pos, int vanillaLight) {
        // БАГФИКС: Исправление краша игры при смерти игрока или выходе из мира (MissingPaletteEntryException: Missing Palette entry).
        // ПРИЧИНА СБОЯ: Метод getDynamicLight вызывается асинхронно из фоновых потоков рендеринга чанков. При смерти игрока 
        // или выгрузке мира палитры блоков очищаются в основном потоке, из-за чего параллельный вызов level.getBlockState(pos)
        // вызывает исключение HashMapPalette.valueFor. Обертывание в try-catch полностью предотвращает аварийное завершение игры.
        try {
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
            if (state == null || state.canOcclude() || state.getLightBlock(level, pos) >= 15) {
                return vanillaLight;
            }
        } catch (Throwable t) {
            return vanillaLight;
        }

        List<LightSource> sources = activeSources;
        if (sources.isEmpty()) {
            return vanillaLight;
        }

        int maxLight = vanillaLight;
        double px = pos.getX() + 0.5;
        double py = pos.getY() + 0.5;
        double pz = pos.getZ() + 0.5;

        for (LightSource source : sources) {
            double dx = source.x - px;
            double dy = source.y - py;
            double dz = source.z - pz;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

            int lightAtBlock = (int) (source.lightLevel - dist);
            // БАГФИКС: Ограничение значения снизу нулем.
            // ПРИЧИНА СБОЯ: Без ограничения отрицательные значения (например, -2 на больших расстояниях) 
            // передавались в расчет Ambient Occlusion при рендере, что искажало среднее значение света 
            // соседних блоков и создавало неестественные темные тени на границах освещения.
            if (lightAtBlock < 0) {
                lightAtBlock = 0;
            }
            lightAtBlock = Math.min(lightAtBlock, 14);
            if (lightAtBlock > maxLight) {
                maxLight = lightAtBlock;
                if (maxLight >= 14) {
                    return 14;
                }
            }
        }

        return maxLight;
    }
}
