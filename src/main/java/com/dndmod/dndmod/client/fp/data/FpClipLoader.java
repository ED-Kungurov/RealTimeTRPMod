package com.dndmod.dndmod.client.fp.data;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.fp.clip.FpRigClip;
import com.dndmod.dndmod.client.fp.math.FpEasing;
import com.dndmod.dndmod.client.fp.math.FpPose;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Загрузчик 5-канальных data-driven клипов Punchy! v2 из assets/<ns>/fp_animations/*.json.
 * Поддерживает горячую перезагрузку по F3+T и слоистость ресурс-паков, а также встроенные
 * fallback-клипы на случай отсутствия или ошибки в JSON.
 */
public final class FpClipLoader extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    public static final FpClipLoader INSTANCE = new FpClipLoader();

    private final Map<String, FpRigClip> fallbacks = buildFallbacks();
    private final Map<String, FpRigClip> loadedClips = new HashMap<>();

    private FpClipLoader() {
        super(GSON, "fp_animations");
    }

    public FpRigClip getClip(String id) {
        FpRigClip clip = loadedClips.get(id);
        return clip != null ? clip : fallbacks.get(id);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager rm, ProfilerFiller profiler) {
        loadedClips.clear();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            ResourceLocation loc = entry.getKey();
            String id = loc.getPath();
            try {
                if (!entry.getValue().isJsonObject()) {
                    DnDMod.LOGGER.warn("FP animation {} is not a JSON object", loc);
                    continue;
                }
                FpRigClip parsed = parseClip(id, entry.getValue().getAsJsonObject());
                loadedClips.put(id, parsed);
            } catch (Exception ex) {
                DnDMod.LOGGER.warn("Failed to parse FP animation {}: {}", loc, ex.getMessage());
            }
        }
    }

    private static FpRigClip parseClip(String id, JsonObject obj) {
        float duration = getFloat(obj, "duration", 0.4F);
        boolean loop = getBool(obj, "loop", false);
        boolean dualHanded = getBool(obj, "dual_handed", false);
        boolean startFromCurrent = getBool(obj, "start_from_current", true);
        boolean disablePendulum = getBool(obj, "disable_pendulum", false);
        float blendInSeconds = getFloat(obj, "blend_in_seconds", 0.06F);
        float apexTimeNorm = getFloat(obj, "apex_time", 0.4F);
        float hitstopSeconds = getFloat(obj, "hitstop_seconds", 0.0F);
        String lerpMode = getString(obj, "lerp_mode", "slerp");

        float kickP = 0.0F;
        float kickY = 0.0F;
        float kickR = 0.0F;
        if (obj.has("camera_kick") && obj.get("camera_kick").isJsonObject()) {
            JsonObject kick = obj.getAsJsonObject("camera_kick");
            kickP = getFloat(kick, "pitch_deg", 0.0F);
            kickY = getFloat(kick, "yaw_deg", 0.0F);
            kickR = getFloat(kick, "roll_deg", 0.0F);
        }

        List<FpRigClip.SoundTrigger> soundEffects = new ArrayList<>();
        if (obj.has("sound_effects") && obj.get("sound_effects").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("sound_effects");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject se = el.getAsJsonObject();
                String soundStr = getString(se, "effect", "");
                if (soundStr.isEmpty()) continue;
                ResourceLocation soundLoc = ResourceLocation.tryParse(soundStr);
                if (soundLoc == null) continue;
                float tSec = getFloat(se, "t", 0.0F);
                float vol = getFloat(se, "volume", 0.7F);
                float pitch = getFloat(se, "pitch", 1.0F);
                soundEffects.add(new FpRigClip.SoundTrigger(tSec, soundLoc, vol, pitch));
            }
        }

        List<FpRigClip.Keyframe> frames = new ArrayList<>();
        if (obj.has("keyframes") && obj.get("keyframes").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("keyframes");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject kf = el.getAsJsonObject();
                float t = getFloat(kf, "t", 0.0F);
                FpEasing easing = FpEasing.fromName(getString(kf, "easing", "LINEAR"));
                FpPose armPose = parsePose(kf, "arm_pose");
                FpPose itemGripPose = parsePose(kf, "itemgrip_pose");
                FpPose offArmPose = parsePose(kf, "offhand_arm_pose");
                FpPose offItemGripPose = parsePose(kf, "offhand_itemgrip_pose");
                FpPose cameraPose = parsePose(kf, "camera_pose");
                frames.add(new FpRigClip.Keyframe(t, easing, armPose, itemGripPose, offArmPose, offItemGripPose, cameraPose));
            }
        }

        return new FpRigClip(
                id, duration, loop, dualHanded, startFromCurrent, disablePendulum,
                blendInSeconds, apexTimeNorm, hitstopSeconds,
                kickP, kickY, kickR, lerpMode, frames, soundEffects
        );
    }

    private static FpPose parsePose(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonObject()) {
            return new FpPose();
        }
        JsonObject p = parent.getAsJsonObject(key);
        return new FpPose(
                getFloat(p, "tx", 0.0F),
                getFloat(p, "ty", 0.0F),
                getFloat(p, "tz", 0.0F),
                getFloat(p, "rx", 0.0F),
                getFloat(p, "ry", 0.0F),
                getFloat(p, "rz", 0.0F)
        );
    }

    private static float getFloat(JsonObject o, String k, float def) {
        return (o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsFloat() : def;
    }

    private static boolean getBool(JsonObject o, String k, boolean def) {
        return (o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsBoolean() : def;
    }

    private static String getString(JsonObject o, String k, String def) {
        return (o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsString() : def;
    }

    private static FpRigClip.Keyframe kf(
            float t, FpEasing e,
            FpPose arm, FpPose grip, FpPose offArm, float camRx, float camRy, float camRz) {
        return new FpRigClip.Keyframe(t, e, arm, grip, offArm, new FpPose(), new FpPose(0.0F, 0.0F, 0.0F, camRx, camRy, camRz));
    }

    private static Map<String, FpRigClip> buildFallbacks() {
        Map<String, FpRigClip> map = new HashMap<>();

        map.put("lute_play_start", new FpRigClip(
                "lute_play_start", 0.24F, false, true, true, false, 0.06F, 0.65F, 0.0F,
                0.4F, -0.2F, -0.3F, "slerp",
                List.of(
                        kf(0.00F, FpEasing.LINEAR,
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.14F, -0.24F, 0.14F, 18.0F, -22.0F, -24.0F), 0.0F, 0.0F, 0.0F),
                        kf(0.18F, FpEasing.EASE_IN_BACK,
                                new FpPose(0.04F, -0.03F, 0.03F, 6.0F, -6.0F, -5.0F),
                                new FpPose(0.01F, -0.01F, 0.01F, 5.0F, -4.0F, -4.0F),
                                new FpPose(0.04F, -0.10F, 0.10F, 8.0F, -6.0F, -18.0F), -0.2F, 0.1F, 0.1F),
                        kf(0.65F, FpEasing.EASE_OUT_EXPO,
                                new FpPose(-0.26F, 0.13F, -0.05F, -8.0F, 14.0F, 12.0F),
                                new FpPose(-0.05F, -0.02F, -0.04F, -16.0F, 28.0F, 47.0F),
                                new FpPose(-0.22F, 0.15F, 0.05F, -10.0F, 20.0F, -14.0F), 0.5F, -0.2F, -0.4F),
                        kf(0.78F, FpEasing.EASE_OUT_BACK,
                                new FpPose(-0.27F, 0.14F, -0.05F, -9.0F, 15.0F, 13.0F),
                                new FpPose(-0.05F, -0.02F, -0.04F, -17.0F, 29.0F, 48.0F),
                                new FpPose(-0.23F, 0.16F, 0.05F, -10.0F, 21.0F, -15.0F), 0.4F, -0.1F, -0.3F),
                        kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC,
                                new FpPose(-0.24F, 0.11F, -0.04F, -6.0F, 12.0F, 10.0F),
                                new FpPose(-0.04F, -0.01F, -0.04F, -14.0F, 26.0F, 44.0F),
                                new FpPose(-0.20F, 0.13F, 0.06F, -8.0F, 18.0F, -16.0F), 0.2F, 0.0F, -0.2F)
                ),
                List.of()
        ));

        map.put("lute_play_loop", new FpRigClip(
                "lute_play_loop", 0.60F, true, true, true, false, 0.06F, 0.22F, 0.0F,
                0.35F, -0.15F, -0.25F, "slerp",
                List.of(
                        kf(0.00F, FpEasing.LINEAR,
                                new FpPose(-0.24F, 0.11F, -0.04F, -6.0F, 12.0F, 10.0F),
                                new FpPose(-0.04F, -0.01F, -0.04F, -14.0F, 26.0F, 44.0F),
                                new FpPose(-0.20F, 0.13F, 0.06F, -8.0F, 18.0F, -16.0F), 0.2F, 0.0F, -0.2F),
                        kf(0.10F, FpEasing.EASE_IN_BACK,
                                new FpPose(-0.23F, 0.15F, -0.03F, 1.0F, 10.0F, 4.0F),
                                new FpPose(-0.04F, -0.03F, -0.04F, -19.0F, 28.0F, 49.0F),
                                new FpPose(-0.21F, 0.14F, 0.06F, -9.0F, 19.0F, -15.0F), -0.2F, 0.1F, 0.2F),
                        kf(0.22F, FpEasing.EASE_OUT_EXPO,
                                new FpPose(-0.25F, 0.06F, -0.05F, -17.0F, 16.0F, 22.0F),
                                new FpPose(-0.03F, 0.04F, -0.03F, -2.0F, 23.0F, 33.0F),
                                new FpPose(-0.22F, 0.15F, 0.05F, -10.0F, 20.0F, -14.0F), 0.4F, -0.2F, -0.35F),
                        kf(0.32F, FpEasing.HOLD_APEX,
                                new FpPose(-0.26F, 0.05F, -0.05F, -18.0F, 17.0F, 23.0F),
                                new FpPose(-0.03F, 0.05F, -0.03F, -1.0F, 22.0F, 31.0F),
                                new FpPose(-0.22F, 0.14F, 0.05F, -9.0F, 19.0F, -14.0F), 0.3F, -0.1F, -0.25F),
                        kf(0.52F, FpEasing.EASE_IN_OUT_CUBIC,
                                new FpPose(-0.24F, 0.09F, -0.04F, -9.0F, 13.0F, 12.0F),
                                new FpPose(-0.04F, 0.01F, -0.04F, -10.0F, 25.0F, 41.0F),
                                new FpPose(-0.18F, 0.11F, 0.06F, -7.0F, 17.0F, -17.0F), 0.0F, 0.0F, 0.0F),
                        kf(0.66F, FpEasing.EASE_OUT_QUAD,
                                new FpPose(-0.23F, 0.14F, -0.03F, -1.0F, 10.0F, 5.0F),
                                new FpPose(-0.04F, -0.02F, -0.04F, -18.0F, 28.0F, 48.0F),
                                new FpPose(-0.17F, 0.12F, 0.06F, -7.0F, 17.0F, -18.0F), -0.3F, 0.15F, 0.3F),
                        kf(0.78F, FpEasing.EASE_OUT_BACK,
                                new FpPose(-0.24F, 0.12F, -0.04F, -5.0F, 12.0F, 9.0F),
                                new FpPose(-0.04F, -0.01F, -0.04F, -15.0F, 27.0F, 45.0F),
                                new FpPose(-0.19F, 0.13F, 0.06F, -8.0F, 18.0F, -17.0F), -0.1F, 0.05F, 0.1F),
                        kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC,
                                new FpPose(-0.24F, 0.11F, -0.04F, -6.0F, 12.0F, 10.0F),
                                new FpPose(-0.04F, -0.01F, -0.04F, -14.0F, 26.0F, 44.0F),
                                new FpPose(-0.20F, 0.13F, 0.06F, -8.0F, 18.0F, -16.0F), 0.2F, 0.0F, -0.2F)
                ),
                List.of()
        ));

        map.put("lute_play_end", new FpRigClip(
                "lute_play_end", 0.26F, false, true, true, false, 0.06F, 0.55F, 0.0F,
                -0.25F, 0.15F, 0.2F, "slerp",
                List.of(
                        kf(0.00F, FpEasing.LINEAR,
                                new FpPose(-0.24F, 0.11F, -0.04F, -6.0F, 12.0F, 10.0F),
                                new FpPose(-0.04F, -0.01F, -0.04F, -14.0F, 26.0F, 44.0F),
                                new FpPose(-0.20F, 0.13F, 0.06F, -8.0F, 18.0F, -16.0F), 0.2F, 0.0F, -0.2F),
                        kf(0.18F, FpEasing.EASE_IN_BACK,
                                new FpPose(-0.26F, 0.14F, -0.05F, -9.0F, 14.0F, 13.0F),
                                new FpPose(-0.05F, -0.02F, -0.05F, -17.0F, 28.0F, 47.0F),
                                new FpPose(-0.18F, 0.10F, 0.07F, -6.0F, 14.0F, -17.0F), 0.4F, -0.1F, -0.3F),
                        kf(0.76F, FpEasing.EASE_OUT_BACK,
                                new FpPose(0.02F, -0.02F, 0.01F, 2.0F, -2.0F, -2.0F),
                                new FpPose(0.01F, 0.00F, 0.00F, 2.0F, -2.0F, -3.0F),
                                new FpPose(0.12F, -0.22F, 0.13F, 16.0F, -20.0F, -24.0F), -0.2F, 0.1F, 0.2F),
                        kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC,
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.18F, -0.32F, 0.18F, 22.0F, -26.0F, -28.0F), 0.0F, 0.0F, 0.0F)
                ),
                List.of()
        ));

        map.put("lute_swing", new FpRigClip(
                "lute_swing", 0.42F, false, true, true, false, 0.05F, 0.36F, 0.0F,
                1.2F, -0.8F, 0.9F, "slerp",
                List.of(
                        kf(0.00F, FpEasing.LINEAR,
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.06F, -0.14F, 0.08F, 12.0F, -12.0F, -10.0F), 0.0F, 0.0F, 0.0F),
                        kf(0.18F, FpEasing.EASE_IN_BACK,
                                new FpPose(0.08F, 0.12F, 0.06F, 18.0F, -16.0F, -14.0F),
                                new FpPose(0.01F, 0.01F, 0.01F, 12.0F, -8.0F, -10.0F),
                                new FpPose(-0.02F, -0.06F, 0.02F, 4.0F, 6.0F, 6.0F), -0.4F, 0.3F, -0.3F),
                        kf(0.36F, FpEasing.EASE_OUT_EXPO,
                                new FpPose(-0.28F, 0.20F, -0.16F, -32.0F, 32.0F, 30.0F),
                                new FpPose(-0.02F, 0.02F, -0.04F, -22.0F, 18.0F, 24.0F),
                                new FpPose(0.10F, -0.16F, 0.12F, 14.0F, -16.0F, -14.0F), 0.7F, -0.4F, 0.5F),
                        kf(0.48F, FpEasing.HOLD_APEX,
                                new FpPose(-0.30F, 0.21F, -0.18F, -36.0F, 34.0F, 32.0F),
                                new FpPose(-0.02F, 0.02F, -0.04F, -26.0F, 20.0F, 28.0F),
                                new FpPose(0.11F, -0.17F, 0.13F, 15.0F, -18.0F, -15.0F), 0.5F, -0.3F, 0.4F),
                        kf(0.82F, FpEasing.EASE_OUT_BACK,
                                new FpPose(0.02F, -0.02F, 0.02F, 3.0F, -3.0F, -3.0F),
                                new FpPose(0.00F, 0.00F, 0.00F, 3.0F, -2.0F, -3.0F),
                                new FpPose(0.06F, -0.14F, 0.08F, 12.0F, -12.0F, -10.0F), -0.1F, 0.1F, -0.1F),
                        kf(1.00F, FpEasing.EASE_IN_OUT_CUBIC,
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.00F, 0.00F, 0.00F, 0.0F, 0.0F, 0.0F),
                                new FpPose(0.06F, -0.14F, 0.08F, 12.0F, -12.0F, -10.0F), 0.0F, 0.0F, 0.0F)
                ),
                List.of(new FpRigClip.SoundTrigger(0.22F, ResourceLocation.withDefaultNamespace("entity.player.attack.sweep"), 0.55F, 1.15F))
        ));

        return map;
    }
}
