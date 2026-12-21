package com.altnoir.abysslib.reginth;

import com.altnoir.abysslib.reginth.providers.ProviderType;
import com.altnoir.abysslib.reginth.providers.ReginthProvider;
import com.altnoir.abysslib.reginth.util.nullness.NonNullConsumer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.apache.commons.lang3.tuple.Pair;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Entry callbacks replace defaults in registration order. Independent providers always append. */
final class DataGeneratorSchedule {
    record Task(Optional<Pair<String, ResourceKey<? extends Registry<?>>>> owner, NonNullConsumer<? extends ReginthProvider> action) {}

    private final Map<ProviderType<?>, Map<Object, Task>> schedules = new HashMap<>();

    void replace(ProviderType<?> type, Pair<String, ResourceKey<? extends Registry<?>>> owner, NonNullConsumer<? extends ReginthProvider> action) {
        var tasks = schedules.computeIfAbsent(type, ignored -> new LinkedHashMap<>());
        tasks.remove(owner);
        tasks.put(owner, new Task(Optional.of(owner), action));
    }

    void append(ProviderType<?> type, NonNullConsumer<? extends ReginthProvider> action) {
        schedules.computeIfAbsent(type, ignored -> new LinkedHashMap<>())
                .put(new Object(), new Task(Optional.empty(), action));
    }

    Collection<Task> tasks(ProviderType<?> type) {
        return schedules.getOrDefault(type, Map.of()).values();
    }
}
