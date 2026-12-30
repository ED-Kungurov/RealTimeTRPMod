package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.network.packet.SyncCustomSpellsPacket;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Загружает, валидирует, сохраняет и синхронизирует пользовательские JSON-заклинания.
 * Источники: глобальная папка config/dndmod/abilities/ (общая для всех миров) и датапаки data/<ns>/dndmod/abilities/.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class CustomSpellManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson GSON_COMPACT = new GsonBuilder().disableHtmlEscaping().create();

    private static final Map<String, String> DATAPACK_JSONS = new LinkedHashMap<>();
    private static final Map<String, String> CONFIG_JSONS = new LinkedHashMap<>();
    private static final Map<String, SpellDefinition> ACTIVE_DEFINITIONS = new LinkedHashMap<>();
    private static final Map<String, String> ACTIVE_JSONS = new LinkedHashMap<>();
    private static final List<DataDrivenSpell> PASSIVE_FEATURES = new ArrayList<>();

    private CustomSpellManager() {}

    public static Path getGlobalAbilitiesDir() {
        return FMLPaths.CONFIGDIR.get().resolve(DnDMod.MOD_ID).resolve("abilities");
    }

    public static synchronized void loadGlobalFromDisk() {
        CONFIG_JSONS.clear();
        Path dir = getGlobalAbilitiesDir();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                List<Path> jsonFiles = files
                        .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .toList();
                for (Path file : jsonFiles) {
                    try {
                        String raw = Files.readString(file, StandardCharsets.UTF_8);
                        SpellDefinition def = parseAndValidate(raw, file.toString());
                        if (def != null) {
                            CONFIG_JSONS.put(def.id, GSON.toJson(def));
                        }
                    } catch (Exception e) {
                        DnDMod.LOGGER.error("Failed to read custom spell file: {}", file, e);
                    }
                }
            }
        } catch (IOException e) {
            DnDMod.LOGGER.error("Failed to initialize global abilities directory: {}", dir, e);
        }
        rebuildAndApply();
    }

    public static synchronized void rebuildAndApply() {
        ACTIVE_DEFINITIONS.clear();
        ACTIVE_JSONS.clear();

        Map<String, String> merged = new LinkedHashMap<>();
        merged.putAll(DATAPACK_JSONS);
        merged.putAll(CONFIG_JSONS); // Глобальные файлы из config/ переопределяют датапаки при совпадении id

        List<DataDrivenSpell> compiledSpells = new ArrayList<>(merged.size());
        List<DataDrivenManeuver> compiledManeuvers = new ArrayList<>();
        PASSIVE_FEATURES.clear();
        for (Map.Entry<String, String> entry : merged.entrySet()) {
            SpellDefinition def = parseAndValidate(entry.getValue(), "merged:" + entry.getKey());
            if (def != null) {
                ACTIVE_DEFINITIONS.put(def.id, def);
                ACTIVE_JSONS.put(def.id, GSON.toJson(def));
                if (def.isManeuver()) {
                    compiledManeuvers.add(new DataDrivenManeuver(def));
                } else {
                    DataDrivenSpell dd = new DataDrivenSpell(def);
                    compiledSpells.add(dd);
                    if (def.isPassiveFeature()) {
                        PASSIVE_FEATURES.add(dd);
                    }
                    // Парные действия из дополнительных треков MECHANICS регистрируются вместе с родительским заклинанием
                    if (def.script != null && def.script.extraTracks != null && !def.script.extraTracks.isEmpty()) {
                        int pairIdx = 1;
                        for (com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack et : def.script.extraTracks) {
                            if (et == null || !"MECHANICS".equalsIgnoreCase(et.kind) || et.blocks == null || et.blocks.isEmpty()) {
                                continue;
                            }
                            SpellDefinition compDef = deepCopy(def);
                            String rawId = (et.actionId != null && !et.actionId.isBlank())
                                    ? et.actionId.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_")
                                    : (def.id + "_alt" + pairIdx);
                            if (rawId.equals(def.id)) {
                                rawId = def.id + "_alt" + pairIdx;
                            }
                            compDef.id = rawId;
                            compDef.pairedParentSpellId = def.id;
                            String label = (et.title != null && !et.title.isBlank()) ? et.title.trim() : rawId;
                            compDef.nameRu = label;
                            compDef.nameEn = label;
                            compDef.script = def.script.deepCopy();
                            compDef.script.mechanics = et.deepCopy().blocks;
                            compDef.script.extraTracks = new ArrayList<>();
                            for (com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack sv : def.script.extraTracks) {
                                if (sv != null && ("SOUND".equalsIgnoreCase(sv.kind) || "VFX".equalsIgnoreCase(sv.kind))) {
                                    compDef.script.extraTracks.add(sv.deepCopy());
                                }
                            }
                            compDef.normalizeDefaults();
                            DataDrivenSpell compSpell = new DataDrivenSpell(compDef);
                            compiledSpells.add(compSpell);
                            pairIdx++;
                        }
                    }
                }
            }
        }

        SpellRegistry.replaceCustomSpells(compiledSpells);
        ManeuverRegistry.replaceCustomManeuvers(compiledManeuvers);
        DnDMod.LOGGER.info("Loaded {} custom JSON spell(s) and {} custom JSON maneuver(s) ({} datapack, {} global config).",
                compiledSpells.size(), compiledManeuvers.size(), DATAPACK_JSONS.size(), CONFIG_JSONS.size());
    }

    public static synchronized List<String> saveCustomSpell(SpellDefinition def, MinecraftServer server) {
        if (def == null) {
            return List.of("SpellDefinition is null");
        }
        List<String> errors = def.validate();
        if (!errors.isEmpty()) {
            return errors;
        }
        Path dir = getGlobalAbilitiesDir();
        try {
            Files.createDirectories(dir);
            String json = GSON.toJson(def);
            Files.writeString(dir.resolve(def.id + ".json"), json, StandardCharsets.UTF_8);
            CONFIG_JSONS.put(def.id, json);
            rebuildAndApply();
            syncToAll(server);
        } catch (IOException e) {
            DnDMod.LOGGER.error("Failed to save custom spell '{}'", def.id, e);
            return List.of("I/O error: " + e.getMessage());
        }
        return List.of();
    }

    public static synchronized boolean deleteCustomSpell(String id, MinecraftServer server) {
        if (id == null || id.isEmpty()) return false;
        CONFIG_JSONS.remove(id);
        boolean deleted = false;
        try {
            deleted = Files.deleteIfExists(getGlobalAbilitiesDir().resolve(id + ".json"));
        } catch (IOException e) {
            DnDMod.LOGGER.error("Failed to delete custom spell file '{}'", id, e);
        }
        rebuildAndApply();
        syncToAll(server);
        return deleted;
    }

    public static synchronized int reloadAllAndSync(MinecraftServer server) {
        loadGlobalFromDisk();
        syncToAll(server);
        return ACTIVE_DEFINITIONS.size();
    }

    public static synchronized SyncCustomSpellsPacket createSyncPacket() {
        List<String> compact = new ArrayList<>(ACTIVE_DEFINITIONS.size());
        for (SpellDefinition def : ACTIVE_DEFINITIONS.values()) {
            compact.add(GSON_COMPACT.toJson(def));
        }
        return new SyncCustomSpellsPacket(compact);
    }

    public static synchronized void applySyncedFromServer(List<String> rawJsons) {
        ACTIVE_DEFINITIONS.clear();
        ACTIVE_JSONS.clear();
        List<DataDrivenSpell> compiledSpells = new ArrayList<>();
        List<DataDrivenManeuver> compiledManeuvers = new ArrayList<>();
        PASSIVE_FEATURES.clear();
        if (rawJsons != null) {
            for (String raw : rawJsons) {
                SpellDefinition def = parseAndValidate(raw, "server_sync");
                if (def != null) {
                    ACTIVE_DEFINITIONS.put(def.id, def);
                    ACTIVE_JSONS.put(def.id, raw);
                    if (def.isManeuver()) {
                        compiledManeuvers.add(new DataDrivenManeuver(def));
                    } else {
                        DataDrivenSpell dd = new DataDrivenSpell(def);
                        compiledSpells.add(dd);
                        if (def.isPassiveFeature()) {
                            PASSIVE_FEATURES.add(dd);
                        }
                    }
                }
            }
        }
        SpellRegistry.replaceCustomSpells(compiledSpells);
        ManeuverRegistry.replaceCustomManeuvers(compiledManeuvers);
        DnDMod.LOGGER.info("Applied {} synced custom spell(s) and {} custom maneuver(s) from server.",
                compiledSpells.size(), compiledManeuvers.size());
    }

    public static synchronized Collection<SpellDefinition> getActiveDefinitions() {
        return Collections.unmodifiableCollection(new ArrayList<>(ACTIVE_DEFINITIONS.values()));
    }

    public static synchronized List<DataDrivenSpell> getPassiveFeatures() {
        return Collections.unmodifiableList(new ArrayList<>(PASSIVE_FEATURES));
    }

    public static synchronized SpellDefinition getDefinition(String id) {
        return ACTIVE_DEFINITIONS.get(id);
    }

    public static String toJson(SpellDefinition def) {
        return def != null ? GSON.toJson(def) : "";
    }

    public static SpellDefinition fromJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        SpellDefinition def = GSON.fromJson(raw, SpellDefinition.class);
        if (def != null) {
            def.normalizeDefaults();
        }
        return def;
    }

    public static SpellDefinition deepCopy(SpellDefinition def) {
        if (def == null) {
            return null;
        }
        return fromJson(toJson(def));
    }

    private static void syncToAll(MinecraftServer server) {
        if (server != null) {
            PacketDistributor.sendToAllPlayers(createSyncPacket());
        }
    }

    private static SpellDefinition parseAndValidate(String raw, String source) {
        try {
            SpellDefinition def = GSON.fromJson(raw, SpellDefinition.class);
            if (def == null) {
                DnDMod.LOGGER.warn("Empty spell JSON from {}", source);
                return null;
            }
            List<String> errors = def.validate();
            if (!errors.isEmpty()) {
                DnDMod.LOGGER.warn("Skipping invalid spell JSON {} ({}): {}", def.id, source, String.join("; ", errors));
                return null;
            }
            return def;
        } catch (Exception e) {
            DnDMod.LOGGER.warn("Failed to parse spell JSON from {}: {}", source, e.getMessage());
            return null;
        }
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(GSON, "dndmod/abilities") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
                synchronized (CustomSpellManager.class) {
                    DATAPACK_JSONS.clear();
                    for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
                        String raw = GSON.toJson(entry.getValue());
                        SpellDefinition def = parseAndValidate(raw, "datapack:" + entry.getKey());
                        if (def != null) {
                            DATAPACK_JSONS.put(def.id, raw);
                        }
                    }
                    loadGlobalFromDisk();
                }
            }
        });
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        loadGlobalFromDisk();
    }
}
