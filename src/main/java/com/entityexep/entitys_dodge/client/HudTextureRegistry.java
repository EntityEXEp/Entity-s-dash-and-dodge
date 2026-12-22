package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public final class HudTextureRegistry {
    private static final String GUI_PREFIX = "textures/gui/";
    private static final String SUFFIX_UP = "_up";
    private static final String SUFFIX_RIGHT = "_right";
    private static final String SUFFIX_BG = "_bg";
    private static final String SUFFIX_FILL = "_fill";

    private static final Map<String, TextureEntry> TEXTURES = new TreeMap<>();
    private static final Map<ResourceLocation, TextureEntry> EXTERNAL_CACHE = new TreeMap<>();
    private static final Set<String> WARNED_MISSING = new HashSet<>();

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
        EXTERNAL_CACHE.clear();
        WARNED_MISSING.clear();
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
            TextureEntry loaded = readTextureEntry(id, entry.getValue());
            if (loaded != null) {
                TEXTURES.put(key, loaded);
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
        String name = normalizeName(requestedName);
        if (!name.isEmpty() && !"auto".equals(name)) {
            ResolvedIcon specific = name.contains(":")
                    ? resolveNamespaced(name, vertical)
                    : resolveNamed(name, vertical);
            if (specific != null) {
                return specific;
            }
            if (WARNED_MISSING.add(name)) {
                EntitysDodge.LOGGER.warn(
                        "Custom HUD texture '{}' could not be found; falling back to auto/default bars.",
                        requestedName
                );
            }
        }

        if (TEXTURES.isEmpty()) {
            return null;
        }
        return resolveAuto(vertical);
    }

    private static ResolvedIcon resolveNamespaced(String rawName, boolean vertical) {
        ResourceLocation parsed = ResourceLocation.tryParse(rawName);
        if (parsed == null) {
            return null;
        }
        String basePath = parsed.getPath();
        if (parsed.getNamespace().equals(EntitysDodge.MODID)) {
            String guiKey = basePath.startsWith(GUI_PREFIX)
                    ? basePath.substring(GUI_PREFIX.length())
                    : basePath;
            ResolvedIcon indexed = resolveNamed(guiKey, vertical);
            if (indexed != null || !basePath.startsWith("textures/")) {
                return indexed;
            }
        }

        if (!basePath.startsWith("textures/")) {
            basePath = GUI_PREFIX + basePath;
        }

        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        String dirSuffix = vertical ? SUFFIX_UP : SUFFIX_RIGHT;

        ResolvedIcon directionalPair = tryExternalPair(manager, parsed.getNamespace(), basePath + dirSuffix);
        if (directionalPair != null) {
            return directionalPair;
        }
        ResolvedIcon genericPair = tryExternalPair(manager, parsed.getNamespace(), basePath);
        if (genericPair != null) {
            return genericPair;
        }

        TextureEntry directionalSingle = loadExternalTexture(manager, parsed.getNamespace(), basePath + dirSuffix + ".png");
        if (directionalSingle != null) {
            return new ResolvedIcon(null, directionalSingle);
        }
        TextureEntry genericSingle = loadExternalTexture(manager, parsed.getNamespace(), basePath + ".png");
        return genericSingle != null ? new ResolvedIcon(null, genericSingle) : null;
    }

    private static ResolvedIcon tryExternalPair(ResourceManager manager, String namespace, String basePath) {
        TextureEntry bg = loadExternalTexture(manager, namespace, basePath + SUFFIX_BG + ".png");
        TextureEntry fill = loadExternalTexture(manager, namespace, basePath + SUFFIX_FILL + ".png");
        if (bg != null && fill != null) {
            return new ResolvedIcon(bg, fill);
        }
        return null;
    }

    private static TextureEntry loadExternalTexture(ResourceManager manager, String namespace, String path) {
        ResourceLocation id = ResourceLocation.tryBuild(namespace, path);
        if (id == null) {
            return null;
        }
        if (EXTERNAL_CACHE.containsKey(id)) {
            return EXTERNAL_CACHE.get(id);
        }
        Optional<Resource> resource = manager.getResource(id);
        TextureEntry loaded = resource.map(res -> readTextureEntry(id, res)).orElse(null);
        EXTERNAL_CACHE.put(id, loaded);
        return loaded;
    }

    private static TextureEntry readTextureEntry(ResourceLocation id, Resource resource) {
        try (InputStream stream = resource.open();
             NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            if (width <= 0 || height <= 0) {
                EntitysDodge.LOGGER.warn("Ignoring HUD texture {} with invalid dimensions {}x{}", id, width, height);
                return null;
            }
            return new TextureEntry(id, width, height);
        } catch (IOException ex) {
            EntitysDodge.LOGGER.warn("Failed to read HUD texture dimensions for {}", id, ex);
            return null;
        }
    }

    private static ResolvedIcon resolveNamed(String name, boolean vertical) {
        String dirSuffix = vertical ? SUFFIX_UP : SUFFIX_RIGHT;

        ResolvedIcon layeredDirectional = tryPair(name + dirSuffix + SUFFIX_BG, name + dirSuffix + SUFFIX_FILL);
        if (layeredDirectional != null) {
            return layeredDirectional;
        }

        ResolvedIcon layeredGeneric = tryPair(name + SUFFIX_BG, name + SUFFIX_FILL);
        if (layeredGeneric != null) {
            return layeredGeneric;
        }

        TextureEntry singleDirectional = TEXTURES.get(name + dirSuffix);
        if (singleDirectional != null) {
            return new ResolvedIcon(null, singleDirectional);
        }

        TextureEntry singleGeneric = TEXTURES.get(name);
        return singleGeneric != null ? new ResolvedIcon(null, singleGeneric) : null;
    }

    private static ResolvedIcon resolveAuto(boolean vertical) {
        String dirSuffix = vertical ? SUFFIX_UP : SUFFIX_RIGHT;
        ResolvedIcon pair = findAutoPair(dirSuffix + SUFFIX_BG);
        if (pair != null) {
            return pair;
        }
        pair = findAutoPair(SUFFIX_BG);
        if (pair != null) {
            return pair;
        }
        ResolvedIcon single = findAutoSingle(dirSuffix);
        if (single != null) {
            return single;
        }
        return findAutoSingle(null);
    }

    private static ResolvedIcon findAutoPair(String bgSuffix) {
        for (String key : TEXTURES.keySet()) {
            if (key.endsWith(bgSuffix)) {
                String fillKey = key.substring(0, key.length() - SUFFIX_BG.length()) + SUFFIX_FILL;
                ResolvedIcon pair = tryPair(key, fillKey);
                if (pair != null) {
                    return pair;
                }
            }
        }
        return null;
    }

    private static ResolvedIcon findAutoSingle(String requiredSuffix) {
        for (Map.Entry<String, TextureEntry> entry : TEXTURES.entrySet()) {
            String key = entry.getKey();
            if (!isLayerFile(key) && (requiredSuffix == null || key.endsWith(requiredSuffix))) {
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
        return key.endsWith(SUFFIX_BG) || key.endsWith(SUFFIX_FILL);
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