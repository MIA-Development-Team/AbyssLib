package com.altnoir.abysslib.mixin.structure;

import com.altnoir.abysslib.structure.ALStructureLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * 结构方块单轴上限 48 → {@link ALStructureLimits#STRUCTURE_BLOCK_MAX_SIZE}（128），
 * 并顺带优化 Detect（探测尺寸）的角块搜索。
 *
 * <p>原版位置（1.21.1）：
 * <ul>
 *   <li>{@code StructureBlockEntity#loadAdditional}：6 处内联字面量 48 / -48（posX/Y/Z 与 sizeX/Y/Z）</li>
 *   <li>{@code StructureBlockEntity#detectSize}：5 处内联字面量 80（扫描盒 ±80）</li>
 * </ul>
 *
 * <p><b>为什么 {@code loadAdditional} 必须改</b>：客户端是通过
 * {@code ClientboundBlockEntityDataPacket} → {@code loadAdditional} 同步结构方块数据的，
 * 不改这里，客户端会把收到的尺寸重新夹回 48，表现为"服务端存了 128，一打开界面又变回 48"。
 */
@Mixin(value = StructureBlockEntity.class)
public abstract class StructureBlockEntityMixin {

    @ModifyConstant(method = "loadAdditional", constant = @Constant(intValue = 48), require = 0)
    private int abysslib$widenSizeUpper(int original) {
        return ALStructureLimits.STRUCTURE_BLOCK_MAX_SIZE;
    }

    @ModifyConstant(method = "loadAdditional", constant = @Constant(intValue = -48), require = 0)
    private int abysslib$widenOffsetLower(int original) {
        return -ALStructureLimits.STRUCTURE_BLOCK_MAX_SIZE;
    }

    @ModifyConstant(method = "detectSize", constant = @Constant(intValue = 80), require = 0)
    private int abysslib$widenDetectRange(int original) {
        return ALStructureLimits.STRUCTURE_BLOCK_DETECT_RANGE;
    }

    @Inject(method = "getRelatedCorners", at = @At("HEAD"), cancellable = true, require = 0)
    private void abysslib$fastCornerSearch(BlockPos minPos, BlockPos maxPos, CallbackInfoReturnable<Stream<BlockPos>> cir) {
        StructureBlockEntity self = (StructureBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (!(level instanceof ServerLevel server)) return;

        List<BlockPos> found = new ArrayList<>();
        boolean incomplete = false;
        for (int x = minPos.getX() >> 4; x <= maxPos.getX() >> 4; x++) {
            for (int z = minPos.getZ() >> 4; z <= maxPos.getZ() >> 4; z++) {
                var chunk = server.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    incomplete = true;
                    continue;
                }
                for (var entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof StructureBlockEntity corner) || corner.isRemoved()
                            || corner.getMode() != StructureMode.CORNER
                            || !Objects.equals(self.getStructureName(), corner.getStructureName())) continue;
                    BlockPos pos = corner.getBlockPos();
                    if (pos.getX() >= minPos.getX() && pos.getX() <= maxPos.getX()
                            && pos.getZ() >= minPos.getZ() && pos.getZ() <= maxPos.getZ()
                            && pos.getY() >= minPos.getY() && pos.getY() <= maxPos.getY()) {
                        found.add(pos);
                    }
                }
            }
        }
        if (incomplete) {
            server.players().stream().filter(player -> player.canUseGameMasterBlocks()
                    && self.getBlockPos().closerToCenterThan(player.position(), 8))
                    .forEach(player -> player.sendSystemMessage(Component.translatableWithFallback(
                            "abysslib.atlas.partial_search", "Structure detection skipped unloaded chunks.")));
        }
        cir.setReturnValue(found.stream());
    }
}
