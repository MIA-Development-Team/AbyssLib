package com.altnoir.abysslib.reginth;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.SetMultimap;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.HashSet;
import java.util.Set;

/** Owns late callbacks for one Reginth instance, in declaration order. */
final class RegistrationLifecycle {
    private final SetMultimap<ResourceKey<? extends Registry<?>>, Runnable> pending = LinkedHashMultimap.create();
    private final Set<ResourceKey<? extends Registry<?>>> completed = new HashSet<>();

    void after(ResourceKey<? extends Registry<?>> registry, Runnable callback) {
        if (completed(registry)) callback.run();
        else pending.put(registry, callback);
    }

    void complete(ResourceKey<? extends Registry<?>> registry) {
        if (completed.add(registry)) pending.removeAll(registry).forEach(Runnable::run);
    }

    boolean completed(ResourceKey<? extends Registry<?>> registry) {
        return completed.contains(registry);
    }
}
