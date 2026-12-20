package com.altnoir.abysslib.mixin.creative;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.ItemStack;
import java.util.Collection;
import com.altnoir.abysslib.client.creative.SectionedCreativeTabRenderer;
import com.altnoir.abysslib.creative.SectionedCreativeModeTab;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public class CreativeModeInventoryScreenMixin {
    @Shadow
    private static CreativeModeTab selectedTab;

    @Shadow
    private float scrollOffs;

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void abysslib$extractSectionHeadings(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo ci
    ) {
        if (selectedTab instanceof SectionedCreativeModeTab sectionedTab) {
            SectionedCreativeTabRenderer.extract(
                    (CreativeModeInventoryScreen) (Object) this,
                    graphics,
                    sectionedTab,
                    scrollOffs
            );
        } else {
            SectionedCreativeTabRenderer.clearHeadingSlots();
        }
    }

    // 仅替换菜单填充的数据源，搜索索引仍读取真实物品。
    @ModifyExpressionValue(method = {"selectTab", "refreshSearchResults", "tryRefreshInvalidatedTabs"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayItems()Ljava/util/Collection;"))
    private Collection<ItemStack> abysslib$layoutItems(Collection<ItemStack> items) {
        if (selectedTab instanceof SectionedCreativeModeTab tab && items == tab.getDisplayItems()) {
            return tab.layoutItems();
        }
        return items;
    }
}
