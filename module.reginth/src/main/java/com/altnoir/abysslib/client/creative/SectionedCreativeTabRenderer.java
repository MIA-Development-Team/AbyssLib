package com.altnoir.abysslib.client.creative;

import com.altnoir.abysslib.creative.SectionedCreativeModeTab;
import com.altnoir.abysslib.creative.BannerStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * 分区栏标题渲染（照 MIA-26.1 SectionedCreativeTabRenderer 移植）。
 *
 * <p>由 {@code CreativeModeInventoryScreenMixin} 在
 * {@code CreativeModeInventoryScreen.extractBackground} 末尾调用 {@link #extract}：
 * 在标题占位行上画 sprite（有则 {@code blitSprite}）或默认绿色横幅，再写标题文字；
 * 同时维护可见横幅槽位掩码，供 {@code CustomCreativeSlot.isHighlightable} 屏蔽标题槽高亮。</p>
 */
public final class SectionedCreativeTabRenderer {
    private static final int VISIBLE_ROWS = 5;
    private static final int GRID_LEFT = 8;
    private static final int GRID_TOP = 17;
    private static final int ROW_HEIGHT = 18;

    private static final int TEXT_HIGHLIGHT = 0xFFB7D986;

    private static long visibleHeadingSlots;

    public static void extract(
            CreativeModeInventoryScreen screen,
            GuiGraphicsExtractor graphics,
            SectionedCreativeModeTab tab,
            float scrollOffset
    ) {
        int firstVisibleRow = tab.visibleStartRow(scrollOffset);
        int left = screen.getLeftPos() + GRID_LEFT;
        int top = screen.getTopPos() + GRID_TOP;
        long headingSlots = 0;

        graphics.nextStratum();
        var headings = tab.sectionLayouts();
        int low = 0;
        int high = headings.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (headings.get(mid).headingRow() < firstVisibleRow) low = mid + 1;
            else high = mid;
        }
        for (int i = low; i < headings.size(); i++) {
            var section = headings.get(i);
            int visibleRow = section.headingRow() - firstVisibleRow;
            if (visibleRow >= VISIBLE_ROWS) {
                break;
            }
            headingSlots |= ((1L << section.bannerUnits()) - 1) << (visibleRow * 9);

            int y = top + visibleRow * ROW_HEIGHT;
            int width = section.bannerPixelWidth();
            var style = tab.bannerStyle();
            int color = TEXT_HIGHLIGHT;
            boolean shadow = true;
            if (section.bannerSprite() != null) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, section.bannerSprite(), left, y, width, ROW_HEIGHT);
            } else if (section.hasBannerTexture() || style instanceof BannerStyle.Texture) {
                var texture = section.hasBannerTexture() ? section.bannerTexture() : ((BannerStyle.Texture) style).texture();
                if (!texture.getPath().endsWith(".png")) texture = texture.withSuffix(".png");
                graphics.blit(RenderPipelines.GUI_TEXTURED, texture, left, y, 0, 0, width, ROW_HEIGHT, width, ROW_HEIGHT);
                color = 0xFFFFFFFF;
            } else if (style instanceof BannerStyle.Colors colors) {
                extractDefaultBanner(graphics, left, y, width, colors);
                color = colors.text();
                shadow = false;
            }
            var font = Minecraft.getInstance().font;
            var title = section.title();
            int available = width - 14;
            int length = font.width(title);
            if (length > available) {
                int limit = available - font.width("…");
                if (limit <= 0) continue;
                title = Component.literal(font.substrByWidth(title, limit).getString() + "…");
                length = font.width(title);
            }
            var plate = section.titlePlate();
            if (plate.enabled()) {
                graphics.fill(left + 7 - plate.padX(), y + 5 - plate.padY(), left + 7 + length + plate.padX(),
                        y + 5 + font.lineHeight + plate.padY(), plate.argbColor());
            }
            graphics.text(font, title, left + 7, y + 5, color, shadow);
        }
        visibleHeadingSlots = headingSlots;
    }

    public static boolean isHeadingSlot(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= VISIBLE_ROWS * 9) {
            return false;
        }
        return (visibleHeadingSlots & 1L << slotIndex) != 0;
    }

    public static void clearHeadingSlots() {
        visibleHeadingSlots = 0;
    }

    private static void extractDefaultBanner(GuiGraphicsExtractor graphics, int left, int top, int width, BannerStyle.Colors colors) {
        graphics.fill(left, top, left + width, top + ROW_HEIGHT, colors.background());
        graphics.fill(left, top, left + 1, top + ROW_HEIGHT, colors.borderMuted());
        graphics.fill(left + width - 1, top, left + width, top + ROW_HEIGHT, colors.borderMuted());
        graphics.fill(left + 1, top, left + width, top + 1, colors.borderPrimary());
        graphics.fill(
                left + 1,
                top + ROW_HEIGHT - 1,
                left + width,
                top + ROW_HEIGHT,
                colors.borderMuted()
        );
    }

    private SectionedCreativeTabRenderer() {
    }
}