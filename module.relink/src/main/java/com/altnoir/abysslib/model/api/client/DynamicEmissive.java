package com.altnoir.abysslib.model.api.client;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side registration for position-dependent fullbright texture overlays. */
public final class DynamicEmissive {
    public static final String TEXTURE_SUFFIX = "_active_e";

    @FunctionalInterface
    public interface Provider {
        /** Called while building a chunk; implementations must be safe to call from worker threads. */
        boolean isActive(BlockAndTintGetter level, BlockPos pos, BlockState state);
    }

    private static final Map<Identifier, Provider> PROVIDERS = new ConcurrentHashMap<>();

    private DynamicEmissive() {}

    /** Register before model baking; request a chunk rebuild when the result changes. */
    public static void register(Identifier blockId, Provider provider) {
        if (PROVIDERS.putIfAbsent(blockId, provider) != null) {
            throw new IllegalArgumentException("Dynamic emissive provider already registered for " + blockId);
        }
    }

    @Nullable
    public static Provider provider(Identifier blockId) {
        return PROVIDERS.get(blockId);
    }
    public static void refresh(BlockPos position) {
        refreshAll(List.of(position));
    }

    /** Call after publishing the new provider state. Only boundary changes affect adjacent sections. */
    public static void refreshAll(Iterable<? extends BlockPos> changed) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null) return;
        var sections = new HashSet<SectionPos>();
        for (BlockPos pos : changed) {
            for (int x = (pos.getX() - 1) >> 4; x <= (pos.getX() + 1) >> 4; x++) {
                for (int y = (pos.getY() - 1) >> 4; y <= (pos.getY() + 1) >> 4; y++) {
                    for (int z = (pos.getZ() - 1) >> 4; z <= (pos.getZ() + 1) >> 4; z++) {
                        sections.add(SectionPos.of(x, y, z));
                    }
                }
            }
        }
        if (sections.isEmpty()) return;
        client.execute(() -> {
            if (client.level != level) return;
            for (var section : sections) {
                client.levelRenderer.setSectionDirty(section.x(), section.y(), section.z());
            }
        });
    }
}
