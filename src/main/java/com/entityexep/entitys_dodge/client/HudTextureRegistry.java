package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public class HudTextureRegistry {
    private static final String GUI_PREFIX = "textures/gui/";
    private static final Map<String, TextureEntry> TEXTURES = new TreeMap<>();

    private static boolean vertCached = false;
    private static String cachedVertRaw = null;
    private static ResolvedIcon cachedVertIcon = null;

    private static boolean horizCached = false;
    private static String cachedHorizRaw = null;
    private static ResolvedIcon cachedHorizIcon = null;

    private HudTextureRegistry() {
    }

    public static synchronized void reload(ResourceManager resourceManager) {
        TEXTURES.clear();
        vertCached = false;
        cachedVertRaw = null;
        cachedVertIcon = null;
        horizCached = false;
        cachedHorizRaw = null;
        cachedHorizIcon = null;

        Map<ResourceLocation, Resource> found = resourceManager.listResources(
                "textures/gui",
                id -> id.getNamespace().equals(EntitysDodge.MODID) && id.getPath().endsWith(".png")
        );

        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            ResourceLocation id = entry.getKey();
            String path = id.getPath();
            if (!path.startsWith(GUI_PREFIX) || !path.endsWith(".png")) {
                continue;
            }
            String key = path.substring(GUI_PREFIX.length(), path.length() - 4).toLowerCase(Locale.ROOT);
            try (InputStream stream = entry.getValue().open();
                 NativeImage image = NativeImage.read(stream)) {
                TEXTURES.put(key, new TextureEntry(id, image.getWidth(), image.getHeight()));
            } catch (IOException ex) {
                EntitysDodge.LOGGER.warn("Failed to read HUD texture dimensions for {}", id, ex);
            }
        }
    }

    public static synchronized ResolvedIcon resolve(String requestedName, boolean vertical) {
        String rawKey = requestedName == null ? "" : requestedName;
        if (vertical) {
            if (vertCached && Objects.equals(rawKey, cachedVertRaw)) {
                return cachedVertIcon;
            }
            ResolvedIcon resolved = computeResolved(rawKey, true);
            cachedVertRaw = rawKey;
            cachedVertIcon = resolved;
            vertCached = true;
            return resolved;
        }

        if (horizCached && Objects.equals(rawKey, cachedHorizRaw)) {
            return cachedHorizIcon;
        }
        ResolvedIcon resolved = computeResolved(rawKey, false);
        cachedHorizRaw = rawKey;
        cachedHorizIcon = resolved;
        horizCached = true;
        return resolved;
    }

    private static ResolvedIcon computeResolved(String requestedName, boolean vertical) {
        if (TEXTURES.isEmpty()) {
            return null;
        }

        String name = normalizeName(requestedName);
        if (!name.isEmpty() && !"auto".equals(name)) {
            ResolvedIcon specific = resolveNamed(name, vertical);
            if (specific != null) {
                return specific;
            }
        }

        return resolveAuto(vertical);
    }

    private static ResolvedIcon resolveNamed(String name, boolean vertical) {
        String dirSuffix = vertical ? "_up" : "_right";

        ResolvedIcon layeredDirectional = tryPair(name + dirSuffix + "_bg", name + dirSuffix + "_fill");
        if (layeredDirectional != null) {
            return layeredDirectional;
        }

        ResolvedIcon layeredGeneric = tryPair(name + "_bg", name + "_fill");
        if (layeredGeneric != null) {
            return layeredGeneric;
        }

        TextureEntry singleDirectional = TEXTURES.get(name + dirSuffix);
        if (singleDirectional != null) {
            return new ResolvedIcon(null, singleDirectional);
        }

        TextureEntry singleGeneric = TEXTURES.get(name);
        if (singleGeneric != null) {
            return new ResolvedIcon(null, singleGeneric);
        }
        return null;
    }

    private static ResolvedIcon resolveAuto(boolean vertical) {
        String dirBgSuffix = vertical ? "_up_bg" : "_right_bg";
        for (String key : TEXTURES.keySet()) {
            if (key.endsWith(dirBgSuffix)) {
                String fillKey = key.substring(0, key.length() - 3) + "_fill";
                ResolvedIcon pair = tryPair(key, fillKey);
                if (pair != null) {
                    return pair;
                }
            }
        }

        for (String key : TEXTURES.keySet()) {
            if (key.endsWith("_bg")) {
                String fillKey = key.substring(0, key.length() - 3) + "_fill";
                ResolvedIcon pair = tryPair(key, fillKey);
                if (pair != null) {
                    return pair;
                }
            }
        }

        String dirSuffix = vertical ? "_up" : "_right";
        for (Map.Entry<String, TextureEntry> entry : TEXTURES.entrySet()) {
            String key = entry.getKey();
            if (key.endsWith(dirSuffix) && !isLayerFile(key)) {
                return new ResolvedIcon(null, entry.getValue());
            }
        }

        for (Map.Entry<String, TextureEntry> entry : TEXTURES.entrySet()) {
            if (!isLayerFile(entry.getKey())) {
                return new ResolvedIcon(null, entry.getValue());
            }
        }
        return null;
    }

    private static ResolvedIcon tryPair(String bgKey, String fillKey) {
        TextureEntry bg = TEXTURES.get(bgKey);
        TextureEntry fill = TEXTURES.get(fillKey);
        if (bg != null && fill != null) {
            return new ResolvedIcon(bg, fill);
        }
        return null;
    }

    private static boolean isLayerFile(String key) {
        return key.endsWith("_bg") || key.endsWith("_fill");
    }

    private static String normalizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.endsWith(".png")) {
            trimmed = trimmed.substring(0, trimmed.length() - 4);
        }
        return trimmed;
    }

    public record TextureEntry(ResourceLocation id, int width, int height) {
    }

    public record ResolvedIcon(TextureEntry background, TextureEntry foreground) {
        public boolean isLayered() {
            return background != null;
        }
    }
}