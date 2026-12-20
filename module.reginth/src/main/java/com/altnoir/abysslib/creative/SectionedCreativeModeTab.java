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
import java.util.Set;

/**
 * 分区式创造栏（照 MIA-26.1 SectionedCreativeModeTab 移植）。
 *
 * <p>内容按分区划分为带标题、可滚动的区块；每个分区为其标题保留一整行物品格。
 * 客户端渲染器绘制该行，物品网格/滚动/搜索仍交给原版。</p>
 */
public final class SectionedCreativeModeTab extends CreativeModeTab {
    private static final int COLUMNS = 9;
    private static final int VISIBLE_ROWS = 5;

    private final List<CreativeTabSection> sections;
    private int hiddenRows;
    private List<ItemStack> layoutItems = List.of();
    private Collection<ItemStack> displayItems = List.of();
    private Set<ItemStack> searchItems = ItemStackLinkedSet.createTypeAndComponentsSet();
    private List<SectionLayout> sectionLayouts = List.of();

    private SectionedCreativeModeTab(Builder builder, List<CreativeTabSection> sections) {
        super(builder);
        this.sections = List.copyOf(sections);
    }

    public static Builder configure(Builder builder, CreativeTabSection... sections) {
        List<CreativeTabSection> sectionList = List.of(sections);
        return builder.withTabFactory(tabBuilder -> new SectionedCreativeModeTab(tabBuilder, sectionList));
    }

    @Override
    public void buildContents(ItemDisplayParameters parameters) {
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

        List<ItemStack> grid = new ArrayList<>(display.size());
        List<SectionLayout> headings = new ArrayList<>(sections.size());
        CreativeTabSection current = null;
        for (ItemStack stack : display) {
            // 脚本新增物品跟随前一个分区，开头的新增物品保留在首个标题之前。
            CreativeTabSection section = owners.get(stack);
            if (section != null && section != current) {
                current = section;
                padToCompleteRow(grid);
                int columns = COLUMNS;
                headings.add(new SectionLayout(section.title(), section.bannerSprite().orElse(null), grid.size() / COLUMNS));
                for (int i = 0; i < columns; i++) {
                    grid.add(ItemStack.EMPTY);
                }
            }
            grid.add(stack);
        }
        padToCompleteRow(grid);
        displayItems = List.copyOf(display);
        searchItems = search;
        layoutItems = List.copyOf(grid);
        hiddenRows = Math.max(0, grid.size() / COLUMNS - VISIBLE_ROWS);
        sectionLayouts = List.copyOf(headings);
    }

    public List<ItemStack> layoutItems() {
        return layoutItems;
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

    public record SectionLayout(Component title, @Nullable Identifier bannerSprite, int headingRow) {
    }
}
