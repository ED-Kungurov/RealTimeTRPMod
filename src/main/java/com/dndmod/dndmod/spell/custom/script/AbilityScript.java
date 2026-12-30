package com.dndmod.dndmod.spell.custom.script;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3-трековый контейнер скрипта способности:
 * - {@link #mechanics}: компоненты, поток выполнения, проверки и геймплейные эффекты;
 * - {@link #sound}: звуковая дорожка (прямой старт или по мидпоинт-сигналу {@code FLOW_ON_SIGNAL});
 * - {@link #vfx}: визуальная дорожка (частицы, эмиттеры, задержки, сигналы).
 */
public class AbilityScript {

    public static class ExtraTrack {
        public String key = "";
        public String kind = "MECHANICS"; // MECHANICS, SOUND, VFX
        public String actionId = "";
        public String title = "";
        public String iconPreset = "";
        public List<ScriptBlock> blocks = new ArrayList<>();

        public ExtraTrack() {}

        public ExtraTrack(String key, String kind, String actionId, String title) {
            this.key = key != null ? key : "";
            this.kind = kind != null ? kind.toUpperCase(java.util.Locale.ROOT) : "MECHANICS";
            this.actionId = actionId != null ? actionId : "";
            this.title = title != null ? title : "";
            this.blocks = new ArrayList<>();
        }

        public void normalizeDefaults() {
            if (key == null) key = "";
            if (kind == null || kind.isBlank()) kind = "MECHANICS";
            kind = kind.toUpperCase(java.util.Locale.ROOT);
            if (actionId == null) actionId = "";
            if (title == null) title = "";
            if (iconPreset == null) iconPreset = "";
            if (blocks == null) blocks = new ArrayList<>();
            for (ScriptBlock b : blocks) {
                if (b != null) b.normalizeDefaults();
            }
        }

        public ExtraTrack deepCopy() {
            ExtraTrack copy = new ExtraTrack(key, kind, actionId, title);
            copy.iconPreset = iconPreset;
            copy.blocks = copyList(blocks);
            return copy;
        }
    }

    public int version = 1;
    public List<ScriptBlock> mechanics = new ArrayList<>();
    public List<ScriptBlock> sound = new ArrayList<>();
    public List<ScriptBlock> vfx = new ArrayList<>();
    public List<ExtraTrack> extraTracks = new ArrayList<>();
    public Map<String, int[]> trackPositions = new LinkedHashMap<>();

    public AbilityScript() {
        ensureDefaultTrackPositions();
    }

    public boolean isEmpty() {
        if ((mechanics != null && !mechanics.isEmpty())
                || (sound != null && !sound.isEmpty())
                || (vfx != null && !vfx.isEmpty())) {
            return false;
        }
        if (extraTracks != null) {
            for (ExtraTrack et : extraTracks) {
                if (et != null && et.blocks != null && !et.blocks.isEmpty()) return false;
            }
        }
        return true;
    }

    public void normalizeDefaults() {
        if (mechanics == null) mechanics = new ArrayList<>();
        if (sound == null) sound = new ArrayList<>();
        if (vfx == null) vfx = new ArrayList<>();
        if (extraTracks == null) extraTracks = new ArrayList<>();
        if (trackPositions == null) trackPositions = new LinkedHashMap<>();
        ensureDefaultTrackPositions();
        for (ScriptBlock b : mechanics) {
            if (b != null) b.normalizeDefaults();
        }
        for (ScriptBlock b : sound) {
            if (b != null) b.normalizeDefaults();
        }
        for (ScriptBlock b : vfx) {
            if (b != null) b.normalizeDefaults();
        }
        for (ExtraTrack et : extraTracks) {
            if (et != null) et.normalizeDefaults();
        }
    }

    public ExtraTrack addExtraTrack(String kind, String title, String actionId, int x, int y) {
        if (extraTracks == null) extraTracks = new ArrayList<>();
        String normKind = (kind != null ? kind : "MECHANICS").toUpperCase(java.util.Locale.ROOT);
        int n = 1;
        String key;
        do {
            key = normKind.toLowerCase(java.util.Locale.ROOT) + "_" + (n++);
        } while (getExtraTrack(key) != null);
        ExtraTrack et = new ExtraTrack(key, normKind, actionId != null ? actionId : "", title != null ? title : key);
        extraTracks.add(et);
        if (trackPositions == null) trackPositions = new LinkedHashMap<>();
        trackPositions.put(key, new int[]{x, y});
        return et;
    }

    public boolean removeExtraTrack(String key) {
        if (extraTracks == null || key == null) return false;
        boolean removed = extraTracks.removeIf(et -> et != null && key.equals(et.key));
        if (removed && trackPositions != null) {
            trackPositions.remove(key);
        }
        return removed;
    }

    public ExtraTrack getExtraTrack(String key) {
        if (extraTracks == null || key == null) return null;
        for (ExtraTrack et : extraTracks) {
            if (et != null && key.equals(et.key)) return et;
        }
        return null;
    }

    public List<ScriptBlock> getTrackBlocks(String key) {
        if ("mechanics".equals(key)) return mechanics;
        if ("sound".equals(key)) return sound;
        if ("vfx".equals(key)) return vfx;
        ExtraTrack et = getExtraTrack(key);
        return et != null ? et.blocks : mechanics;
    }

    private void ensureDefaultTrackPositions() {
        trackPositions.putIfAbsent("mechanics", new int[]{40, 40});
        trackPositions.putIfAbsent("sound", new int[]{660, 40});
        trackPositions.putIfAbsent("vfx", new int[]{660, 340});
    }

    public AbilityScript deepCopy() {
        AbilityScript copy = new AbilityScript();
        copy.version = this.version;
        copy.mechanics = copyList(this.mechanics);
        copy.sound = copyList(this.sound);
        copy.vfx = copyList(this.vfx);
        copy.extraTracks = new ArrayList<>();
        if (this.extraTracks != null) {
            for (ExtraTrack et : this.extraTracks) {
                if (et != null) copy.extraTracks.add(et.deepCopy());
            }
        }
        copy.trackPositions = new LinkedHashMap<>();
        if (this.trackPositions != null) {
            for (Map.Entry<String, int[]> e : this.trackPositions.entrySet()) {
                if (e.getValue() != null) {
                    copy.trackPositions.put(e.getKey(), e.getValue().clone());
                }
            }
        }
        copy.ensureDefaultTrackPositions();
        return copy;
    }

    private static List<ScriptBlock> copyList(List<ScriptBlock> src) {
        List<ScriptBlock> dst = new ArrayList<>();
        if (src != null) {
            for (ScriptBlock b : src) {
                if (b != null) dst.add(b.deepCopy());
            }
        }
        return dst;
    }
}
