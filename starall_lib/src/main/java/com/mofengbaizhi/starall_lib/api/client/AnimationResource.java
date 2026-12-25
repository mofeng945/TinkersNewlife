package com.mofengbaizhi.starall_lib.api.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import java.util.Locale;
import java.util.Comparator;
import java.util.Objects;
import java.util.function.Function;

/** Client-thread lookup with negative caching. Reset on resource reload. */
public final class AnimationResource<T> {
    private final ResourceLocation[] candidates;
    private final String directory;
    private final String keyword;
    private final Function<ResourceLocation, T> loader;
    private boolean tried;
    private T value;

    public AnimationResource(ResourceLocation[] candidates, String directory, String keyword, Function<ResourceLocation, T> loader) {
        if (candidates.length == 0) throw new IllegalArgumentException("Missing animation candidates");
        this.candidates = candidates;
        this.directory = directory;
        this.keyword = keyword.toLowerCase(Locale.ROOT);
        this.loader = loader;
    }

    public T get() {
        if (tried) return value;
        tried = true;
        for (ResourceLocation id : candidates) {
            value = loader.apply(id);
            if (value != null) return value;
        }
        String namespace = candidates[0].getNamespace();
        try {
            value = Minecraft.getInstance().getResourceManager().listResources(directory,
                    id -> namespace.equals(id.getNamespace()) && id.getPath().endsWith(".json")
                            && id.getPath().toLowerCase(Locale.ROOT).contains(keyword)).keySet().stream()
                    .sorted(Comparator.comparing((ResourceLocation id) -> !id.getPath().endsWith(".animation.json"))
                            .thenComparing(ResourceLocation::getPath))
                    .map(loader).filter(Objects::nonNull).findFirst().orElse(null);
        } catch (RuntimeException | LinkageError ignored) {
            value = null;
        }
        return value;
    }

    public void reset() {
        tried = false;
        value = null;
    }
}
