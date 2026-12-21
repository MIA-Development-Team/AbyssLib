package com.altnoir.abysslib.creative;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.event.EventHooks;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenCustomHashMap;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 分区式创造栏（CreativeModeTab 子类）。
 * 通过 {@link #configure} 把若干 {@link CreativeTabSection} 挂到标签页上：
 * 构建时按分区顺序输出条目，同一物品去重。
 * 横幅 N 格 = 分区标题行行首 N 格被横幅占据，物品从横幅右侧同行接续排布
 * （N=9 时横幅独占一整行、物品从下一行开始，即原版式布局）。
 */
public final class SectionedCreativeModeTab extends CreativeModeTab {
    private static final int COLUMNS = 9;
    private static final int VISIBLE_ROWS = 5;

    private final List<CreativeTabSection> sections;
    private final Consumer<ItemDisplayParameters> populator;
    private final BannerStyle bannerStyle;
    private int hiddenRows;
    private List<ItemStack> layoutItems = List.of();
    private Collection<ItemStack> displayItems = List.of();
    private Set<ItemStack> searchItems = ItemStackLinkedSet.createTypeAndComponentsSet();
    private List<SectionLayout> sectionLayouts = List.of();
    @Nullable
    private ItemDisplayParameters cachedParameters;

    private SectionedCreativeModeTab(Builder builder, List<CreativeTabSection> sections, BannerStyle bannerStyle, Consumer<ItemDisplayParameters> populator) {
        super(builder);
        this.sections = List.copyOf(sections);
        this.bannerStyle = bannerStyle;
        this.populator = populator;
    }

    /**
     * 使用 AbyssLib 默认横幅样式（{@link BannerStyle#DEFAULT}）构建。
     */
    public static Builder configure(Builder builder, CreativeTabSection... sections) {
        return configure(builder, BannerStyle.DEFAULT, null, sections);
    }

    public static Builder configure(Builder builder, Consumer<ItemDisplayParameters> populator, CreativeTabSection... sections) {
        return configure(builder, BannerStyle.DEFAULT, populator, sections);
    }

    /**
     * 指定横幅样式构建：每个标签页可独立使用自己的纯色或贴图横幅
     * （见 {@link BannerStyle}），不指定则用默认样式。
     */
    public static Builder configure(Builder builder, BannerStyle bannerStyle, Consumer<ItemDisplayParameters> populator, CreativeTabSection... sections) {
        List<CreativeTabSection> sectionList = List.of(sections);
        return builder.withTabFactory(tabBuilder -> new SectionedCreativeModeTab(tabBuilder, sectionList, bannerStyle, populator));
    }

    /**
     * 本标签页使用的横幅样式（渲染器按此绘制分区标题行）。
     */
    public BannerStyle bannerStyle() {
        return bannerStyle;
    }

    @Override
    public void buildContents(ItemDisplayParameters parameters) {
        this.cachedParameters = parameters;
        if (populator != null) {
            sections.forEach(CreativeTabSection::clear);
            populator.accept(parameters);
        }

        var owners = new Object2ObjectLinkedOpenCustomHashMap<ItemStack, CreativeTabSection>(ItemStackLinkedSet.TYPE_AND_TAG);
        for (CreativeTabSection section : sections) {
            section.forEachStack(stack -> {
                if (!stack.isEmpty() && stack.getItem().isEnabled(parameters.enabledFeatures())) {
                    owners.putIfAbsent(stack.getCount() == 1 ? stack : stack.copyWithCount(1), section);
                }
            });
        }

        // 先让 NeoForge 和脚本调整真实条目，再按事件输出顺序排版。
        Set<ItemStack> display = ItemStackLinkedSet.createTypeAndComponentsSet();
        Set<ItemStack> search = ItemStackLinkedSet.createTypeAndComponentsSet();
        EventHooks.onCreativeModeTabBuildContents(this,
                (params, output) -> output.acceptAll(owners.keySet()), parameters, (stack, visibility) -> {
                    if (stack.isEmpty() || !stack.getItem().isEnabled(parameters.enabledFeatures())) return;
                    if (visibility != TabVisibility.SEARCH_TAB_ONLY) display.add(stack);
                    if (visibility != TabVisibility.PARENT_TAB_ONLY) search.add(stack);
                });

        displayItems = List.copyOf(display);
        searchItems = search;
        buildLayout(owners);
    }

    private void buildLayout(Map<ItemStack, CreativeTabSection> owners) {
        List<ItemStack> grid = new ArrayList<>(displayItems.size());
        List<SectionLayout> headings = new ArrayList<>(sections.size());
        CreativeTabSection current = null;
        for (ItemStack stack : displayItems) {
            // 脚本新增物品跟随前一个分区，开头的新增物品保留在首个标题之前。
            CreativeTabSection section = owners.get(stack);
            if (section != null && section != current) {
                current = section;
                padToCompleteRow(grid);
                int columns = section.hasBannerTexture() ? section.bannerUnits() : bannerStyle.units();
                headings.add(new SectionLayout(section.title(), grid.size() / COLUMNS,
                        section.bannerTexture().orElse(null), section.bannerSprite().orElse(null), columns, section.titlePlate()));
                for (int i = 0; i < columns; i++) {
                    grid.add(ItemStack.EMPTY);
                }
            }
            grid.add(stack);
        }
        padToCompleteRow(grid);
        layoutItems = List.copyOf(grid);
        hiddenRows = Math.max(0, grid.size() / COLUMNS - VISIBLE_ROWS);
        sectionLayouts = List.copyOf(headings);
    }

    public List<ItemStack> layoutItems() {
        return layoutItems;
    }

    public void rebuild() {
        if (cachedParameters != null) {
            buildContents(cachedParameters);
        }
    }

    @Override
    public Collection<ItemStack> getDisplayItems() {
        return displayItems;
    }

    @Override
    public Collection<ItemStack> getSearchTabDisplayItems() {
        return searchItems;
    }

    @Override
    public boolean contains(ItemStack stack) {
        return searchItems.contains(stack);
    }

    @Override
    public boolean hasAnyItems() {
        return !searchItems.isEmpty();
    }

    public List<SectionLayout> sectionLayouts() {
        return sectionLayouts;
    }

    public int visibleStartRow(float scrollOffset) {
        return Math.clamp(Math.round(scrollOffset * hiddenRows), 0, hiddenRows);
    }

    private static void padToCompleteRow(List<ItemStack> items) {
        int remainder = items.size() % COLUMNS;
        if (remainder == 0) {
            return;
        }
        for (int column = remainder; column < COLUMNS; column++) {
            items.add(ItemStack.EMPTY);
        }
    }

    /**
     * 一个分区在标签页里的版面信息。
     *
     * @param title         分区标题（渲染器画在横幅最左侧；过长会被截断）
     * @param headingRow    该分区横幅所在的行号（0 起，按 9 列折算）
     * @param bannerTexture 分区自带的横幅贴图；为 {@code null} 时退回标签页级 {@link BannerStyle}
     * @param bannerUnits   横幅占该行行首几格（1~9，左对齐）
     * @param titlePlate    标题底板；{@link TitlePlate#DISABLED} 表示不画
     */
    public record SectionLayout(Component title, int headingRow, @Nullable Identifier bannerTexture,
                                @Nullable Identifier bannerSprite, int bannerUnits, TitlePlate titlePlate) {
        /**
         * 该分区是否由贴图提供横幅（有贴图则渲染器画贴图而不是标签页级样式）。
         */
        public boolean hasBannerTexture() {
            return bannerTexture != null;
        }

        /**
         * 横幅的像素宽度 = {@code bannerUnits × 18}。
         */
        public int bannerPixelWidth() {
            return bannerUnits * BannerStyle.UNITS_PIXEL;
        }
    }
}
