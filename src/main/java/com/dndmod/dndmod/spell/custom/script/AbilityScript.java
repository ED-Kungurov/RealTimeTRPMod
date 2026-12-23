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

    public int version = 1;
    public List<ScriptBlock> mechanics = new ArrayList<>();
    public List<ScriptBlock> sound = new ArrayList<>();
    public List<ScriptBlock> vfx = new ArrayList<>();
    public Map<String, int[]> trackPositions = new LinkedHashMap<>();

    public AbilityScript() {
        ensureDefaultTrackPositions();
    }

    public boolean isEmpty() {
        return (mechanics == null || mechanics.isEmpty())
                && (sound == null || sound.isEmpty())
                && (vfx == null || vfx.isEmpty());
    }

    public void normalizeDefaults() {
        if (mechanics == null) mechanics = new ArrayList<>();
        if (sound == null) sound = new ArrayList<>();
        if (vfx == null) vfx = new ArrayList<>();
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
