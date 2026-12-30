package com.dndmod.dndmod.map;

import com.dndmod.dndmod.event.PlayerTickEventHandler;
import com.dndmod.dndmod.map.RangerMapData.ChunkTerrainSnapshot;
import com.dndmod.dndmod.map.RangerMapData.DiscoveredStructure;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Сэмплирует верхний ПРИРОДНЫЙ слой чанка 16x16 и обнаруживает структуры для карты следопыта.
 * Все рукотворные/строительные блоки (доски, кирпичи, булыжник, стекло, дороги деревень и т.п.)
 * пропускаются спуском вниз до естественного рельефа, чтобы не было диссонанса с иконками структур.
 */
public final class RangerMapTerrainSampler {

    private RangerMapTerrainSampler() {
    }

    public static ChunkTerrainSnapshot sampleChunk(ServerLevel level, LevelChunk chunk) {
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        int baseBlockX = cx << 4;
        int baseBlockZ = cz << 4;
        int minBuildY = level.getMinBuildHeight();
        int maxBuildY = level.getMaxBuildHeight();
        boolean hasCeiling = level.dimensionType().hasCeiling();
        ResourceKey<Level> dimension = level.dimension();
        boolean allowNaturalWater = (dimension != Level.NETHER && dimension != Level.END);

        byte[] categories = new byte[RangerMapData.CHUNK_AREA];
        int[] rawHeights = new int[RangerMapData.CHUNK_AREA];
        int minY = Integer.MAX_VALUE;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int lz = 0; lz < 16; lz++) {
            int wz = baseBlockZ + lz;
            for (int lx = 0; lx < 16; lx++) {
                int wx = baseBlockX + lx;
                int idx = (lz << 4) | lx;

                int startY;
                if (hasCeiling) {
                    // В измерениях с потолком (Незер) спускаемся ниже бедрока крыши до первого воздуха
                    startY = Math.min(122, maxBuildY - 2);
                    while (startY > minBuildY + 4) {
                        mpos.set(wx, startY, wz);
                        BlockState s = chunk.getBlockState(mpos);
                        if (s.isAir() || s.getFluidState().isEmpty() && !s.blocksMotion()) {
                            break;
                        }
                        startY--;
                    }
                } else {
                    startY = Math.min(maxBuildY - 1, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz) + 1);
                }

                byte foundCat = RangerMapData.CAT_UNEXPLORED;
                int foundY = 0;

                for (int y = startY; y >= minBuildY; y--) {
                    mpos.set(wx, y, wz);
                    BlockState state = chunk.getBlockState(mpos);
                    if (state.isAir()) {
                        continue;
                    }

                    // Вода — фиксируем высоту поверхности и глубину водоёма (только в мирах с природной водой)
                    if (allowNaturalWater && state.getFluidState().is(FluidTags.WATER)) {
                        Holder<Biome> biomeHolder = level.getBiome(mpos);
                        String biomePath = getBiomePath(biomeHolder);
                        if (biomePath.contains("swamp") || biomePath.contains("mangrove")) {
                            foundCat = RangerMapData.CAT_WATER_SWAMP;
                        } else {
                            int depth = measureWaterDepth(chunk, wx, wz, y, minBuildY, mpos);
                            if (depth <= 3) {
                                foundCat = RangerMapData.CAT_WATER_SHALLOW;
                            } else if (depth <= 9) {
                                foundCat = RangerMapData.CAT_WATER_MEDIUM;
                            } else {
                                foundCat = RangerMapData.CAT_WATER_DEEP;
                            }
                        }
                        foundY = y;
                        break;
                    }

                    Holder<Biome> biomeHolder = level.getBiome(mpos);
                    byte cat = classifyNaturalBlock(state, biomeHolder, dimension);
                    if (cat != RangerMapData.CAT_UNEXPLORED) {
                        foundCat = cat;
                        foundY = y;
                        break;
                    }
                }

                categories[idx] = (foundCat == RangerMapData.CAT_UNEXPLORED) ? RangerMapData.CAT_VOID : foundCat;
                rawHeights[idx] = (foundCat == RangerMapData.CAT_UNEXPLORED) ? 0 : foundY;
                if (foundCat != RangerMapData.CAT_UNEXPLORED && foundY < minY) {
                    minY = foundY;
                }
            }
        }

        short baseY = (minY == Integer.MAX_VALUE) ? 0 : (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, minY));
        byte[] relHeights = new byte[RangerMapData.CHUNK_AREA];
        for (int i = 0; i < RangerMapData.CHUNK_AREA; i++) {
            if (categories[i] == RangerMapData.CAT_UNEXPLORED) {
                relHeights[i] = 0;
            } else {
                int rel = rawHeights[i] - baseY;
                relHeights[i] = (byte) Math.max(0, Math.min(255, rel));
            }
        }

        BlockPos centerPos = new BlockPos(baseBlockX + 8, Math.max(minBuildY, Math.min(maxBuildY - 1, baseY + 16)), baseBlockZ + 8);
        Biome centerBiome = level.getBiome(centerPos).value();
        byte biomeCat = (byte) PlayerTickEventHandler.getBiomeCategory(level.registryAccess(), centerBiome);

        return new ChunkTerrainSnapshot(cx, cz, biomeCat, baseY, categories, relHeights);
    }

    private static int measureWaterDepth(LevelChunk chunk, int wx, int wz, int surfaceY, int minBuildY, BlockPos.MutableBlockPos mpos) {
        int depth = 0;
        int limit = Math.max(minBuildY, surfaceY - 24);
        for (int y = surfaceY; y >= limit; y--) {
            mpos.set(wx, y, wz);
            BlockState s = chunk.getBlockState(mpos);
            if (s.getFluidState().is(FluidTags.WATER)
                    || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
                    || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS)) {
                depth++;
            } else {
                break;
            }
        }
        return Math.max(1, depth);
    }

    /**
     * Строгий белый список природных блоков с учётом текущего измерения.
     * Любой строительный/рукотворный блок, а также природные блоки чужих измерений (например, незерак/чернит/эндерняк
     * в Обычном мире), возвращают {@link RangerMapData#CAT_UNEXPLORED} и прозрачно пропускаются ниже.
     */
    private static byte classifyNaturalBlock(BlockState state, Holder<Biome> biomeHolder, ResourceKey<Level> dimension) {
        Block block = state.getBlock();

        // ── НЕЗЕР: только природные блоки Незера с раздельными цветами лесов и долин песка душ ──
        if (dimension == Level.NETHER) {
            if (state.getFluidState().is(FluidTags.LAVA) || block == Blocks.MAGMA_BLOCK) {
                return RangerMapData.CAT_LAVA;
            }
            if (block == Blocks.CRIMSON_NYLIUM || block == Blocks.NETHER_WART_BLOCK) {
                return RangerMapData.CAT_CRIMSON_FOREST;
            }
            if (block == Blocks.WARPED_NYLIUM || block == Blocks.WARPED_WART_BLOCK) {
                return RangerMapData.CAT_WARPED_FOREST;
            }
            if (block == Blocks.SOUL_SAND || block == Blocks.SOUL_SOIL) {
                return RangerMapData.CAT_SOUL_VALLEY;
            }
            if (state.is(BlockTags.LOGS) && (block == Blocks.CRIMSON_STEM || block == Blocks.WARPED_STEM)) {
                if (!state.hasProperty(RotatedPillarBlock.AXIS)
                        || state.getValue(RotatedPillarBlock.AXIS) == net.minecraft.core.Direction.Axis.Y) {
                    return block == Blocks.CRIMSON_STEM
                            ? RangerMapData.CAT_CRIMSON_FOREST
                            : RangerMapData.CAT_WARPED_FOREST;
                }
                return RangerMapData.CAT_UNEXPLORED;
            }
            if (block == Blocks.NETHERRACK || block == Blocks.NETHER_QUARTZ_ORE
                    || block == Blocks.NETHER_GOLD_ORE || block == Blocks.ANCIENT_DEBRIS) {
                return RangerMapData.CAT_NETHER_TERRAIN;
            }
            // Чернокамень (BLACKSTONE, GILDED_BLACKSTONE) намеренно исключён: из него состоят бастионы.
            if (block == Blocks.BASALT || block == Blocks.SMOOTH_BASALT || block == Blocks.BEDROCK) {
                return RangerMapData.CAT_DEEPSLATE;
            }
            if (block == Blocks.GRAVEL) {
                return RangerMapData.CAT_STONE;
            }
            return RangerMapData.CAT_UNEXPLORED;
        }

        // ── ЭНД: камень Энда и природные растения хоруса ──
        if (dimension == Level.END) {
            if (block == Blocks.CHORUS_PLANT || block == Blocks.CHORUS_FLOWER) {
                return RangerMapData.CAT_CHORUS;
            }
            if (block == Blocks.END_STONE) {
                return RangerMapData.CAT_END_TERRAIN;
            }
            return RangerMapData.CAT_UNEXPLORED;
        }

        // ── ОБЫЧНЫЙ МИР (и прочие наземные измерения) ──
        // БАГФИКС: Блоки Незера и Энда (включая незер-руды под тегом Tags.Blocks.ORES) могли отображаться
        // в Обычном мире (например, у порталов или построек игрока).
        // Исключаем все природные породы других миров ДО проверки тегов руд и стволов.
        if (isForeignDimensionNaturalBlock(block)) {
            return RangerMapData.CAT_UNEXPLORED;
        }

        // Лава (магма исключена выше как незерский/подводный портальный блок)
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return RangerMapData.CAT_LAVA;
        }

        // Естественная листва деревьев (посаженные игроком PERSISTENT-изгороди пропускаем)
        if (state.is(BlockTags.LEAVES)) {
            if (state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT)) {
                return RangerMapData.CAT_UNEXPLORED;
            }
            return classifyCanopyBlock(block);
        }

        // Естественные вертикальные неокоренные стволы (горизонтальные и обтёсанные пропускаем — это стены/крыши построек)
        if (state.is(BlockTags.LOGS)) {
            if (state.hasProperty(RotatedPillarBlock.AXIS) && state.getValue(RotatedPillarBlock.AXIS) != net.minecraft.core.Direction.Axis.Y) {
                return RangerMapData.CAT_UNEXPLORED;
            }
            ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if (id != null) {
                String path = id.getPath();
                if (path.startsWith("stripped_") || path.endsWith("_wood") || path.endsWith("_hyphae")
                        || path.contains("crimson") || path.contains("warped")) {
                    return RangerMapData.CAT_UNEXPLORED;
                }
                if (path.contains("cherry")) {
                    return RangerMapData.CAT_CHERRY_CANOPY;
                }
                if (path.contains("spruce") || path.contains("dark_oak") || path.contains("mangrove")) {
                    return RangerMapData.CAT_CONIFER_CANOPY;
                }
                if (path.contains("jungle") || path.contains("acacia")) {
                    return RangerMapData.CAT_JUNGLE_CANOPY;
                }
            }
            return RangerMapData.CAT_FOREST_CANOPY;
        }

        // Трава и мох (цвет зависит от типа биома)
        if (block == Blocks.GRASS_BLOCK || block == Blocks.MOSS_BLOCK) {
            return classifyGrassByBiome(biomeHolder);
        }

        // Снег и лёд
        if (block == Blocks.SNOW || block == Blocks.SNOW_BLOCK || block == Blocks.POWDER_SNOW
                || block == Blocks.ICE || block == Blocks.PACKED_ICE || block == Blocks.BLUE_ICE) {
            return RangerMapData.CAT_SNOW_ICE;
        }

        // Природная почва, подзол, грязь, глина (DIRT_PATH и FARMLAND намеренно НЕ включены — это постройки/деревни!)
        if (block == Blocks.DIRT || block == Blocks.COARSE_DIRT || block == Blocks.ROOTED_DIRT
                || block == Blocks.PODZOL || block == Blocks.MUD || block == Blocks.PACKED_MUD
                || block == Blocks.MUDDY_MANGROVE_ROOTS || block == Blocks.CLAY) {
            return RangerMapData.CAT_DIRT_PODZOL;
        }

        // Песок и необработанный песчаник (резной/гладкий песчаник храмов пропускается)
        if (block == Blocks.SAND || block == Blocks.SANDSTONE) {
            return RangerMapData.CAT_SAND;
        }
        if (block == Blocks.RED_SAND || block == Blocks.RED_SANDSTONE) {
            return RangerMapData.CAT_RED_SAND_TERRACOTTA;
        }

        // Терракота считается природной ТОЛЬКО в биомах бесплодных земель (Badlands)
        if (isNaturalTerracotta(block) && biomeHolder.is(BiomeTags.IS_BADLANDS)) {
            return RangerMapData.CAT_RED_SAND_TERRACOTTA;
        }

        // Мицелий и природные гигантские грибы
        if (block == Blocks.MYCELIUM || block == Blocks.RED_MUSHROOM_BLOCK
                || block == Blocks.BROWN_MUSHROOM_BLOCK || block == Blocks.MUSHROOM_STEM) {
            return RangerMapData.CAT_MYCELIUM;
        }

        // Тёмные природные породы Обычного мира
        if (block == Blocks.DEEPSLATE || block == Blocks.BEDROCK) {
            return RangerMapData.CAT_DEEPSLATE;
        }

        // Светлые и обычные природные породы + природные руды (булыжник, кирпичи, призмарин и обсидиан намеренно исключены)
        if (block == Blocks.STONE || block == Blocks.GRANITE || block == Blocks.DIORITE
                || block == Blocks.ANDESITE || block == Blocks.GRAVEL || block == Blocks.TUFF
                || block == Blocks.CALCITE || block == Blocks.DRIPSTONE_BLOCK
                || block == Blocks.POINTED_DRIPSTONE || block == Blocks.SUSPICIOUS_GRAVEL
                || block == Blocks.SUSPICIOUS_SAND || state.is(Tags.Blocks.ORES)) {
            return RangerMapData.CAT_STONE;
        }

        return RangerMapData.CAT_UNEXPLORED;
    }

    private static boolean isForeignDimensionNaturalBlock(Block block) {
        return block == Blocks.NETHERRACK
                || block == Blocks.CRIMSON_NYLIUM
                || block == Blocks.WARPED_NYLIUM
                || block == Blocks.SOUL_SAND
                || block == Blocks.SOUL_SOIL
                || block == Blocks.BASALT
                || block == Blocks.SMOOTH_BASALT
                || block == Blocks.BLACKSTONE
                || block == Blocks.GILDED_BLACKSTONE
                || block == Blocks.NETHER_QUARTZ_ORE
                || block == Blocks.NETHER_GOLD_ORE
                || block == Blocks.ANCIENT_DEBRIS
                || block == Blocks.NETHER_WART_BLOCK
                || block == Blocks.WARPED_WART_BLOCK
                || block == Blocks.CRIMSON_STEM
                || block == Blocks.WARPED_STEM
                || block == Blocks.MAGMA_BLOCK
                || block == Blocks.END_STONE;
    }

    private static byte classifyCanopyBlock(Block block) {
        if (block == Blocks.CHERRY_LEAVES) {
            return RangerMapData.CAT_CHERRY_CANOPY;
        }
        if (block == Blocks.SPRUCE_LEAVES || block == Blocks.DARK_OAK_LEAVES || block == Blocks.MANGROVE_LEAVES) {
            return RangerMapData.CAT_CONIFER_CANOPY;
        }
        if (block == Blocks.JUNGLE_LEAVES || block == Blocks.ACACIA_LEAVES) {
            return RangerMapData.CAT_JUNGLE_CANOPY;
        }
        return RangerMapData.CAT_FOREST_CANOPY;
    }

    private static byte classifyGrassByBiome(Holder<Biome> biomeHolder) {
        String path = getBiomePath(biomeHolder);
        if (path.contains("swamp") || path.contains("mangrove")) {
            return RangerMapData.CAT_GRASS_SWAMP;
        }
        if (path.contains("savanna") || path.contains("badlands")) {
            return RangerMapData.CAT_GRASS_DRY;
        }
        if (path.contains("taiga") || path.contains("snow") || path.contains("frozen")
                || path.contains("ice") || path.contains("peak") || path.contains("grove")
                || path.contains("windswept")) {
            return RangerMapData.CAT_GRASS_COLD;
        }
        if (path.contains("forest") || path.contains("jungle") || path.contains("lush")
                || path.contains("bamboo") || path.contains("flower") || path.contains("cherry")) {
            return RangerMapData.CAT_GRASS_LUSH;
        }
        return RangerMapData.CAT_GRASS_PLAINS;
    }

    private static boolean isNaturalTerracotta(Block block) {
        return block == Blocks.TERRACOTTA
                || block == Blocks.WHITE_TERRACOTTA
                || block == Blocks.ORANGE_TERRACOTTA
                || block == Blocks.YELLOW_TERRACOTTA
                || block == Blocks.LIGHT_GRAY_TERRACOTTA
                || block == Blocks.BROWN_TERRACOTTA
                || block == Blocks.RED_TERRACOTTA;
    }

    private static String getBiomePath(Holder<Biome> biomeHolder) {
        if (biomeHolder == null) {
            return "";
        }
        return biomeHolder.unwrapKey()
                .map(k -> k.location().getPath().toLowerCase(Locale.ROOT))
                .orElse("");
    }

    /**
     * Обнаруживает наземные структуры в чанке с дедупликацией.
     * Подземные комплексы (Древний город, Крепость, Дворец испытаний, Руины троп), останки в Незере,
     * шахты и клады не добавляются. Для деревень формируются отдельные иконки по категориям зданий.
     */
    public static List<DiscoveredStructure> scanStructuresInChunk(ServerLevel level, LevelChunk chunk, ServerPlayer player) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ResourceKey<Level> dimension = level.dimension();
        Map<String, DiscoveredStructure> found = new HashMap<>();

        for (Map.Entry<Structure, StructureStart> entry : chunk.getAllStarts().entrySet()) {
            StructureStart start = entry.getValue();
            if (start == null || !start.isValid()) {
                continue;
            }
            addStructureCandidate(registry, entry.getKey(), chunk.getPos(), start, dimension, found);
        }

        for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
            Structure structure = entry.getKey();
            for (long refChunkKey : entry.getValue()) {
                ChunkPos startPos = new ChunkPos(refChunkKey);
                StructureStart start = null;
                // Защита от синхронной подгрузки незагруженных чанков: используем только уже загруженные в памяти чанки
                LevelChunk loaded = level.getChunkSource().getChunkNow(startPos.x, startPos.z);
                if (loaded != null) {
                    start = loaded.getStartForStructure(structure);
                }
                addStructureCandidate(registry, structure, startPos, start, dimension, found);
            }
        }

        return new ArrayList<>(found.values());
    }

    private static void addStructureCandidate(
            Registry<Structure> registry,
            Structure structure,
            ChunkPos startChunkPos,
            StructureStart start,
            ResourceKey<Level> dimension,
            Map<String, DiscoveredStructure> out
    ) {
        ResourceLocation id = registry.getKey(structure);
        if (id == null) {
            return;
        }
        String iconType = classifyStructureIcon(id.getPath(), dimension);
        if (iconType == null) {
            return;
        }

        BoundingBox bb = (start != null && start.isValid()) ? start.getBoundingBox() : null;
        // БАГФИКС: Подземные структуры и модовые подземные данжи не должны появляться на наземной карте.
        if (dimension != Level.NETHER && "generic_structure".equals(iconType) && bb != null && bb.maxY() < 55) {
            return;
        }

        if ("village".equals(iconType) && start != null && start.isValid()) {
            List<DiscoveredStructure> villageBuildings = extractVillageBuildings(start);
            if (!villageBuildings.isEmpty()) {
                for (DiscoveredStructure building : villageBuildings) {
                    out.putIfAbsent(building.uniqueKey(), building);
                }
                return;
            }
        }

        int sx = (bb != null) ? bb.getCenter().getX() : ((startChunkPos.x << 4) + 8);
        int sz = (bb != null) ? bb.getCenter().getZ() : ((startChunkPos.z << 4) + 8);
        long startKey = startChunkPos.toLong();
        DiscoveredStructure ds = new DiscoveredStructure(iconType, sx, sz, startKey);
        out.putIfAbsent(ds.uniqueKey(), ds);
    }

    private static List<DiscoveredStructure> extractVillageBuildings(StructureStart start) {
        List<DiscoveredStructure> special = new ArrayList<>();
        List<DiscoveredStructure> houses = new ArrayList<>();

        for (StructurePiece rawPiece : start.getPieces()) {
            if (!(rawPiece instanceof PoolElementStructurePiece piece)) {
                continue;
            }
            String elemStr = piece.getElement().toString().toLowerCase(Locale.ROOT);
            String category = classifyVillageBuilding(elemStr);
            if (category == null) {
                continue;
            }
            BoundingBox pbb = piece.getBoundingBox();
            int bx = pbb.getCenter().getX();
            int bz = pbb.getCenter().getZ();
            long dedupKey = BlockPos.asLong(bx, 0, bz);
            DiscoveredStructure ds = new DiscoveredStructure(category, bx, bz, dedupKey);
            if ("village_house".equals(category)) {
                houses.add(ds);
            } else {
                special.add(ds);
            }
        }

        // Анти-скученность: специализированные здания всегда видны, а обычные жилые дома прореживаем в радиусе 10 блоков
        List<DiscoveredStructure> result = new ArrayList<>(special);
        for (DiscoveredStructure house : houses) {
            boolean tooClose = false;
            for (DiscoveredStructure existing : result) {
                double dx = existing.x() - house.x();
                double dz = existing.z() - house.z();
                if (dx * dx + dz * dz < 100.0) {
                    tooClose = true;
                    break;
                }
            }
            if (!tooClose) {
                result.add(house);
            }
        }
        return result;
    }

    private static String classifyVillageBuilding(String elemStr) {
        if (elemStr.contains("streets/") || elemStr.contains("terminators/")
                || elemStr.contains("decor/") || elemStr.contains("lamp")
                || elemStr.contains("hay") || elemStr.contains("pile")
                || elemStr.contains("tree") || elemStr.contains("villagers/")
                || elemStr.contains("cats/") || elemStr.contains("zombies/")) {
            return null;
        }
        if (elemStr.contains("town_centers") || elemStr.contains("meeting_point") || elemStr.contains("well")) {
            return "village_center";
        }
        if (elemStr.contains("weaponsmith") || elemStr.contains("armorer")
                || elemStr.contains("toolsmith") || elemStr.contains("smith")
                || elemStr.contains("mason")) {
            return "village_smithy";
        }
        if (elemStr.contains("temple") || elemStr.contains("church")) {
            return "village_church";
        }
        if (elemStr.contains("library") || elemStr.contains("cartographer")) {
            return "village_library";
        }
        if (elemStr.contains("farm") || elemStr.contains("animal_pen")
                || elemStr.contains("stable") || elemStr.contains("butcher")
                || elemStr.contains("shepherd") || elemStr.contains("tannery")
                || elemStr.contains("fisher") || elemStr.contains("fletcher")) {
            return "village_farm";
        }
        if (elemStr.contains("houses/") || elemStr.contains("small_house")
                || elemStr.contains("medium_house") || elemStr.contains("big_house")
                || elemStr.contains("large_house") || elemStr.contains("two_room")
                || elemStr.contains("cottage") || elemStr.contains("house")) {
            return "village_house";
        }
        return null;
    }

    /**
     * Сопоставляет ID структуры Minecraft (или мода) с каноничной иконкой Antique Atlas.
     * Возвращает {@code null} для подземных комплексов, шахт, кладов, останков и прочего шума Незера.
     */
    public static String classifyStructureIcon(String rawPath, ResourceKey<Level> dimension) {
        if (rawPath == null || rawPath.isEmpty()) {
            return null;
        }
        String path = rawPath.toLowerCase(Locale.ROOT);
        if (path.contains("mineshaft") || path.contains("buried_treasure")
                || path.contains("ancient_city") || path.contains("stronghold")
                || path.contains("trial_chambers") || path.contains("trail_ruins")
                || path.contains("fossil") || path.contains("nether_fossil")
                || path.contains("monster_room") || path.contains("dungeon")) {
            return null;
        }
        if (path.contains("village")) return "village";
        if (path.contains("pillager_outpost")) return "pillager_outpost";
        if (path.contains("desert_pyramid")) return "desert_pyramid";
        if (path.contains("jungle_pyramid")) return "jungle_pyramid";
        if (path.contains("swamp_hut")) return "swamp_hut";
        if (path.contains("igloo")) return "igloo";
        if (path.contains("ruined_portal")) return "ruined_portal";
        if (path.contains("shipwreck")) return "shipwreck";
        if (path.contains("monument")) return "monument";
        if (path.contains("mansion")) return "mansion";
        if (path.contains("ocean_ruin")) return "ocean_ruin";
        if (path.contains("fortress")) return "fortress";
        if (path.contains("bastion")) return "bastion";
        if (path.contains("end_city")) return "end_city";
        // БАГФИКС: В Незере останки и мелкие неопознанные структуры засыпали биомы иконкой generic_structure.
        if (dimension == Level.NETHER) {
            return null;
        }
        return "generic_structure";
    }
}
