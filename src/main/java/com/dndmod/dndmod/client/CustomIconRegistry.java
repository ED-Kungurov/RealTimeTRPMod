package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.custom.CustomSpellManager;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Клиентский менеджер пользовательских PNG-иконок:
 * - выбор файла через системный Проводник (LWJGL TinyFileDialogs),
 * - ресайз до 64x64 и упаковка в Base64 для JSON,
 * - кеширование {@link DynamicTexture} для отрисовки в предметах, книге и Blueprint-редакторе.
 */
public final class CustomIconRegistry {

    private static final int MAX_ICON_SIZE = 64;
    private static final int MAX_BASE64_LEN = 32768;

    private record CachedIcon(int contentHash, ResourceLocation textureId) {}

    private static final Map<String, CachedIcon> CACHE = new ConcurrentHashMap<>();
    private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

    private CustomIconRegistry() {}

    public static void openPngFileDialogAsync(String title, Consumer<Path> onPicked, Runnable onCancelled) {
        if (!DIALOG_OPEN.compareAndSet(false, true)) {
            return;
        }
        Thread pickerThread = new Thread(() -> {
            String selected = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                selected = TinyFileDialogs.tinyfd_openFileDialog(
                        title != null ? title : "Select PNG Icon",
                        "",
                        filters,
                        "PNG Images (*.png)",
                        false
                );
            } catch (Throwable t) {
                DnDMod.LOGGER.error("Failed to open OS file picker dialog", t);
            } finally {
                DIALOG_OPEN.set(false);
            }

            final String result = selected;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.execute(() -> {
                    if (result != null && !result.isBlank()) {
                        onPicked.accept(Path.of(result));
                    } else if (onCancelled != null) {
                        onCancelled.run();
                    }
                });
            }
        }, "dndmod-icon-picker");
        pickerThread.setDaemon(true);
        pickerThread.start();
    }

    public static String importPngAsBase64(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             NativeImage src = NativeImage.read(in)) {
            NativeImage target = src;
            NativeImage resized = null;
            try {
                if (src.getWidth() > MAX_ICON_SIZE || src.getHeight() > MAX_ICON_SIZE) {
                    resized = new NativeImage(MAX_ICON_SIZE, MAX_ICON_SIZE, false);
                    src.resizeSubRectTo(0, 0, src.getWidth(), src.getHeight(), resized);
                    target = resized;
                }
                byte[] pngBytes = target.asByteArray();
                String b64 = Base64.getEncoder().encodeToString(pngBytes);
                if (b64.length() > MAX_BASE64_LEN) {
                    throw new IOException("PNG icon exceeds max encoded size (" + b64.length() + " > " + MAX_BASE64_LEN + ")");
                }
                return b64;
            } finally {
                if (resized != null) {
                    resized.close();
                }
            }
        }
    }

    public static boolean isCustomizableAbilityItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.is(ModItems.SPELL_SCROLL.get())
                || stack.is(ModItems.BATTLE_MANEUVER.get())
                || stack.is(ModItems.CLASS_ABILITY.get())
                || stack.is(ModItems.FIREBALL_SCROLL.get())
                || stack.is(ModItems.MAGIC_MISSILE_SCROLL.get())
                || stack.is(ModItems.MISTY_STEP_SCROLL.get())
                || stack.is(ModItems.FIREBOLT_SCROLL.get())
                || stack.is(ModItems.SCORCHING_RAY_SCROLL.get());
    }

    public static ResourceLocation getIconForStack(ItemStack stack) {
        String id = SpellScrollHelper.extractAbilityId(stack);
        if (id == null || id.isEmpty()) return null;
        return getIconTexture(id);
    }

    public static ResourceLocation getIconTexture(String abilityId) {
        if (abilityId == null || abilityId.isEmpty()) return null;
        SpellDefinition def = CustomSpellManager.getDefinition(abilityId);
        if (def == null || def.customIconBase64 == null || def.customIconBase64.isEmpty()) {
            return null;
        }
        return getOrLoadTexture("ability_" + abilityId, def.customIconBase64);
    }

    public static ResourceLocation getPreviewTexture(String base64) {
        if (base64 == null || base64.isEmpty()) return null;
        return getOrLoadTexture("editor_preview", base64);
    }

    private static ResourceLocation getOrLoadTexture(String cacheKey, String base64) {
        int hash = base64.hashCode();
        CachedIcon existing = CACHE.get(cacheKey);
        if (existing != null && existing.contentHash() == hash) {
            return existing.textureId();
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return null;

        if (existing != null) {
            mc.getTextureManager().release(existing.textureId());
            CACHE.remove(cacheKey);
        }

        try {
            byte[] bytes = Base64.getDecoder().decode(base64);
            NativeImage img = NativeImage.read(bytes);
            DynamicTexture tex = new DynamicTexture(img);
            String safePath = cacheKey.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "dynamic/custom_icon_" + safePath);
            mc.getTextureManager().register(rl, tex);
            CACHE.put(cacheKey, new CachedIcon(hash, rl));
            return rl;
        } catch (Exception e) {
            DnDMod.LOGGER.warn("Failed to decode custom Base64 icon '{}': {}", cacheKey, e.getMessage());
            return null;
        }
    }

    public static synchronized void reset() {
        Minecraft mc = Minecraft.getInstance();
        for (CachedIcon icon : CACHE.values()) {
            if (mc != null) {
                mc.getTextureManager().release(icon.textureId());
            }
        }
        CACHE.clear();
    }
}
