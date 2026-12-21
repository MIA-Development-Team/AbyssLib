package com.altnoir.abysslib.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.lang.reflect.Method;

public final class ALStructureEnhancementCheck {

    private ALStructureEnhancementCheck() {
    }

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> report("mod 加载完成"));
    }

    public static void onServerStarted(ServerStartedEvent event) {
        report("世界数据包加载完成");
    }

    private static void report(String phase) {
        Boolean verified = verifyStructureBlockNbt();
        if (Boolean.FALSE.equals(verified)) {
            AbyssLibAtlas.LOGGER.warn("Structure block size extension unavailable during {}", phase);
        }
    }

    private static Boolean verifyStructureBlockNbt() {
        try {
            StructureBlockEntity blockEntity = new StructureBlockEntity(
                    BlockPos.ZERO, Blocks.STRUCTURE_BLOCK.defaultBlockState());
            CompoundTag tag = new CompoundTag();
            tag.putInt("posX", -ALStructureLimits.STRUCTURE_BLOCK_MAX_SIZE);
            tag.putInt("sizeX", ALStructureLimits.STRUCTURE_BLOCK_MAX_SIZE);

            Method load = StructureBlockEntity.class.getDeclaredMethod(
                    "loadAdditional", CompoundTag.class, HolderLookup.Provider.class);
            load.setAccessible(true);
            load.invoke(blockEntity, tag, RegistryAccess.EMPTY);

            return blockEntity.getStructureSize().getX() == ALStructureLimits.STRUCTURE_BLOCK_MAX_SIZE
                    && blockEntity.getStructurePos().getX() == -ALStructureLimits.STRUCTURE_BLOCK_MAX_SIZE;
        } catch (Throwable t) {
            AbyssLibAtlas.LOGGER.warn("[AbyssLib/Atlas] 结构方块 NBT 上限自检失败（不影响游戏）：{}", t.toString());
            return null;
        }
    }
}
