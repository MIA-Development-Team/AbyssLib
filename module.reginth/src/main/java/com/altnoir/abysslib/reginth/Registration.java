package com.altnoir.abysslib.reginth;

import com.altnoir.abysslib.reginth.util.entry.RegistryEntry;
import com.altnoir.abysslib.reginth.util.nullness.NonNullConsumer;
import com.altnoir.abysslib.reginth.util.nullness.NonNullFunction;
import com.altnoir.abysslib.reginth.util.nullness.NonNullSupplier;
import com.google.common.base.Preconditions;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

/** One pending registry entry. Its callbacks run after the value has been registered. */
final class Registration<R, T extends R> {
    private final ResourceLocation name;
    private final ResourceKey<? extends Registry<R>> type;
    private final NonNullSupplier<? extends T> creator;
    private final RegistryEntry<R, T> delegate;
    private final List<NonNullConsumer<? super T>> callbacks = new ArrayList<>();

    Registration(ResourceLocation name, ResourceKey<? extends Registry<R>> type, NonNullSupplier<? extends T> creator, NonNullFunction<DeferredHolder<R, T>, ? extends RegistryEntry<R, T>> entryFactory) {
        this.name = name;
        this.type = type;
        this.creator = creator.lazy();
        this.delegate = entryFactory.apply(DeferredHolder.create(type, name));
    }

    void register(RegisterEvent event) {
        T entry = creator.get();
        event.register(type, rh -> rh.register(name, entry));
        callbacks.forEach(c -> c.accept(entry));
        callbacks.clear();
    }

    void addRegisterCallback(NonNullConsumer<? super T> callback) {
        Preconditions.checkNotNull(callback, "Callback must not be null");
        callbacks.add(callback);
    }

    ResourceLocation getName() {
        return this.name;
    }

    RegistryEntry<R, T> getDelegate() {
        return delegate;
    }
}
