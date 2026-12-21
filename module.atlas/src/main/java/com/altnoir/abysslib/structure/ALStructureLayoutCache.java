package com.altnoir.abysslib.structure;

import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 按结构与世界生成上下文隔离布局，达到容量后逐项淘汰。 */
public final class ALStructureLayoutCache {

    private ALStructureLayoutCache() {
    }

    private static final int MAX_ENTRIES = 256;

    private static final Map<Key, Layout> CACHE = CacheBuilder.newBuilder()
            .maximumSize(MAX_ENTRIES).<Key, Layout>build().asMap();

    /**
     * 缓存键。{@code generator} 直接参与 equals（{@code ChunkGenerator} 未重写 equals，即按实例比较）
     * —— 每个维度一个实例，于是天然把维度区分开了，不需要额外的维度 key。
     * {@code profile} 是 record，按内容比较：同内容的 profile 共用缓存没有副作用。
     */
    public record Key(ALJigsawStructure structure, long seed, ChunkGenerator generator, ALGridProfile profile, long cell) {
    }

    /**
     * 一份布局：结构中心锚点 + 完整 piece 列表 + <b>按 chunk 预索引</b>的取用表。
     *
     * <p>为什么要索引：per-chunk 方案下足迹可达 (2r+1)² 个 chunk
     * （上限 {@code max_distance_from_center} = 256 ⇒ 半径 16 chunk ⇒ 1089 个 chunk），
     * 若每个 chunk 都去遍历全量 piece 做 bbox 相交测试，成本就是 <b>O(足迹面积 × piece 数)</b>，
     * 千万级比较起步，不可接受。索引在布局构建时算一次，之后每个 chunk 的取用是 O(1)。
     */
    public record Layout(BlockPos anchor, List<StructurePiece> pieces, Map<Long, List<StructurePiece>> piecesByChunk) {

        /** 本 chunk 需要落地的 piece（O(1) 查表）。 */
        public List<StructurePiece> forChunk(ChunkPos chunkPos) {
            return this.piecesByChunk.getOrDefault(ChunkPos.asLong(chunkPos.x, chunkPos.z), List.of());
        }

        /**
         * 建索引：把每个 piece 登记到"其包围盒 ∪ (chunk ±1 chunk 写入区)"相交的所有 chunk 上。
         *
         * <p>与 {@code ALStructureDatagen} 里 B′ 的过滤条件等价（±1 chunk = FEATURES 的
         * {@code blockStateWriteRadius(1)}）。边界用 {@code (min-16)>>4 .. (max+16)>>4}，
         * 相比精确条件最多<b>多覆盖一个 chunk</b>（宁可多带一片，也不会漏）—— 多带的那片在
         * {@code StructureStart#placeInChunk} 里仍会被真实写入区过滤掉，只是 NBT 多几条。
         */
        public static Map<Long, List<StructurePiece>> index(List<StructurePiece> pieces) {
            Map<Long, List<StructurePiece>> map = new HashMap<>();
            for (StructurePiece piece : pieces) {
                BoundingBox box = piece.getBoundingBox();
                int minChunkX = (box.minX() - 16) >> 4;
                int maxChunkX = (box.maxX() + 16) >> 4;
                int minChunkZ = (box.minZ() - 16) >> 4;
                int maxChunkZ = (box.maxZ() + 16) >> 4;
                for (int x = minChunkX; x <= maxChunkX; x++) {
                    for (int z = minChunkZ; z <= maxChunkZ; z++) {
                        map.computeIfAbsent(ChunkPos.asLong(x, z), k -> new ArrayList<>(2)).add(piece);
                    }
                }
            }
            return map;
        }
    }

    public static Layout get(Key key, Supplier<Layout> factory) {
        return CACHE.computeIfAbsent(key, k -> factory.get());
    }

    /** 数据包重载时调用（旧 profile 对象已失效，且新 profile 内容可能变化）。 */
    public static void clear() {
        CACHE.clear();
    }

    public static int size() {
        return CACHE.size();
    }
}
