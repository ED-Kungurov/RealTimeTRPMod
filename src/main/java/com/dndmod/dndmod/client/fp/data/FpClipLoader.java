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
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven загрузчик 5-канальных клипов из assets/<ns>/fp_animations/*.json
 * с поддержкой горячей перезагрузки через F3+T (Punchy! Standard v2).
 */
public final class FpClipLoader extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().create();
    public static final FpClipLoader INSTANCE = new FpClipLoader();

    private final Map<ResourceLocation, FpRigClip> fallbacks = new HashMap<>();
    private final Map<ResourceLocation, FpRigClip> loaded = new HashMap<>();

    private FpClipLoader() {
        super(GSON, "fp_animations");
    }

    public void registerFallback(FpRigClip clip) {
        if (clip != null && clip.id != null && !clip.id.isEmpty()) {
            ResourceLocation key = ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, clip.id);
            fallbacks.put(key, clip);
        }
    }

    public FpRigClip get(String id) {
        return get(ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, id));
    }

    public FpRigClip get(ResourceLocation id) {
        FpRigClip clip = loaded.get(id);
        return (clip != null) ? clip : fallbacks.get(id);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager rm, ProfilerFiller profiler) {
        loaded.clear();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            ResourceLocation id = entry.getKey();
            try {
                if (!entry.getValue().isJsonObject()) {
                    continue;
                }
                FpRigClip clip = parseClip(id.getPath(), entry.getValue().getAsJsonObject());
                if (clip != null) {
                    loaded.put(id, clip);
                }
            } catch (Exception ex) {
                LOGGER.warn("[dndmod] Failed to parse fp_animations/{}.json: {}", id, ex.getMessage());
            }
        }
    }

    private static FpRigClip parseClip(String fallbackId, JsonObject root) {
        String name = root.has("name") ? root.get("name").getAsString() : fallbackId;
        float duration = root.has("duration") ? root.get("duration").getAsFloat() : 0.5F;
        boolean loop = root.has("loop") && root.get("loop").getAsBoolean();
        boolean dualHanded = root.has("dual_handed") && root.get("dual_handed").getAsBoolean();
        boolean startFromCurrent = !root.has("start_from_current") || root.get("start_from_current").getAsBoolean();
        boolean disablePendulum = root.has("disable_pendulum") && root.get("disable_pendulum").getAsBoolean();
        float blendIn = root.has("blend_in_seconds") ? root.get("blend_in_seconds").getAsFloat() : 0.06F;
        String lerpMode = root.has("lerp_mode") ? root.get("lerp_mode").getAsString() : "slerp";
        FpPose basePose = root.has("base_pose") ? parsePose(root.getAsJsonObject("base_pose")) : new FpPose();

        List<FpRigClip.Keyframe> frames = new ArrayList<>();
        if (root.has("keyframes") && root.get("keyframes").isJsonArray()) {
            JsonArray arr = root.getAsJsonArray("keyframes");
            for (JsonElement elem : arr) {
                if (!elem.isJsonObject()) {
                    continue;
                }
                JsonObject kf = elem.getAsJsonObject();
                float t = kf.has("t") ? kf.get("t").getAsFloat() : 0.0F;
                FpEasing easing = kf.has("easing") ? FpEasing.fromName(kf.get("easing").getAsString()) : FpEasing.LINEAR;
                FpPose arm = kf.has("arm_pose")
                        ? parsePose(kf.getAsJsonObject("arm_pose"))
                        : (kf.has("pose") ? parsePose(kf.getAsJsonObject("pose")) : new FpPose());
                FpPose grip = kf.has("itemgrip_pose") ? parsePose(kf.getAsJsonObject("itemgrip_pose")) : new FpPose();
                FpPose off = kf.has("offhand_arm_pose") ? parsePose(kf.getAsJsonObject("offhand_arm_pose")) : new FpPose();
                FpPose cam = kf.has("camera_pose") ? parsePose(kf.getAsJsonObject("camera_pose")) : new FpPose();
                frames.add(new FpRigClip.Keyframe(t, easing, arm, grip, off, cam));
            }
            frames.sort(Comparator.comparingDouble(FpRigClip.Keyframe::t));
        }

        return new FpRigClip(name, duration, loop, dualHanded, startFromCurrent, disablePendulum, blendIn, lerpMode, basePose, frames);
    }

    private static FpPose parsePose(JsonObject obj) {
        return new FpPose(
                getFloat(obj, "tx", 0.0F),
                getFloat(obj, "ty", 0.0F),
                getFloat(obj, "tz", 0.0F),
                getFloat(obj, "rx", 0.0F),
                getFloat(obj, "ry", 0.0F),
                getFloat(obj, "rz", 0.0F)
        );
    }

    private static float getFloat(JsonObject obj, String key, float def) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsFloat() : def;
    }
}
