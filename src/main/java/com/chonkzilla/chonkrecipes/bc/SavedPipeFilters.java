package com.chonkzilla.chonkrecipes.bc;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Immutable DataComponent payload stored on {@link FilterCopierItem} when the player
 * copies filters from a compatible BuildCraft or Chonk Recipes filtered pipe.
 */
public final class SavedPipeFilters {
    public enum PipeFilterType {
        DIAMOND_ITEM("diamond_item", "filter_copier.chonk_recipes.type.diamond_item"),
        DIAMOND_FLUID("diamond_fluid", "filter_copier.chonk_recipes.type.diamond_fluid"),
        WOOD_DIAMOND_ITEM("wood_diamond_item", "filter_copier.chonk_recipes.type.wood_diamond_item"),
        WOOD_DIAMOND_FLUID("wood_diamond_fluid", "filter_copier.chonk_recipes.type.wood_diamond_fluid"),
        EMZULI("emzuli", "filter_copier.chonk_recipes.type.emzuli"),
        ENGINEERED_DIAMOND_ITEM("engineered_diamond_item", "filter_copier.chonk_recipes.type.engineered_diamond_item"),
        ENGINEERED_DIAMOND_FLUID("engineered_diamond_fluid", "filter_copier.chonk_recipes.type.engineered_diamond_fluid"),
        OBSIDIAN_DIAMOND("obsidian_diamond", "filter_copier.chonk_recipes.type.obsidian_diamond");

        public final String id;
        public final String translationKey;

        PipeFilterType(String id, String translationKey) {
            this.id = id;
            this.translationKey = translationKey;
        }

        public static PipeFilterType byId(String id) {
            for (PipeFilterType t : values()) {
                if (t.id.equals(id)) {
                    return t;
                }
            }
            return null;
        }
    }

    public static final Codec<SavedPipeFilters> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.fieldOf("pipe_type").forGetter(SavedPipeFilters::pipeTypeId),
        Codec.INT.fieldOf("slots_per_side").forGetter(SavedPipeFilters::slotsPerSide),
        Codec.INT.optionalFieldOf("filter_mode", -1).forGetter(SavedPipeFilters::filterMode),
        ItemStack.OPTIONAL_CODEC.listOf().fieldOf("filters").forGetter(SavedPipeFilters::filters),
        Codec.INT.listOf().optionalFieldOf("emzuli_colours", List.of()).forGetter(SavedPipeFilters::emzuliColours)
    ).apply(instance, SavedPipeFilters::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SavedPipeFilters> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, SavedPipeFilters::pipeTypeId,
        ByteBufCodecs.VAR_INT, SavedPipeFilters::slotsPerSide,
        ByteBufCodecs.VAR_INT, SavedPipeFilters::filterMode,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), SavedPipeFilters::filters,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), SavedPipeFilters::emzuliColours,
        SavedPipeFilters::new
    );

    private final String pipeTypeId;
    private final int slotsPerSide;
    private final int filterMode;
    private final List<ItemStack> filters;
    private final List<Integer> emzuliColours;

    public SavedPipeFilters(String pipeTypeId, int slotsPerSide, int filterMode, List<ItemStack> filters, List<Integer> emzuliColours) {
        this.pipeTypeId = pipeTypeId;
        this.slotsPerSide = slotsPerSide;
        this.filterMode = filterMode;
        List<ItemStack> copies = new ArrayList<>(filters.size());
        for (ItemStack s : filters) {
            copies.add(s == null || s.isEmpty() ? ItemStack.EMPTY : s.copy());
        }
        this.filters = List.copyOf(copies);
        this.emzuliColours = List.copyOf(emzuliColours);
    }

    public String pipeTypeId() {
        return this.pipeTypeId;
    }

    public PipeFilterType pipeType() {
        return PipeFilterType.byId(this.pipeTypeId);
    }

    public int slotsPerSide() {
        return this.slotsPerSide;
    }

    public int filterMode() {
        return this.filterMode;
    }

    public List<ItemStack> filters() {
        return this.filters;
    }

    public List<Integer> emzuliColours() {
        return this.emzuliColours;
    }

    public int nonEmptyCount() {
        int count = 0;
        for (ItemStack s : this.filters) {
            if (!s.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SavedPipeFilters other)) return false;
        if (this.slotsPerSide != other.slotsPerSide || this.filterMode != other.filterMode) return false;
        if (!Objects.equals(this.pipeTypeId, other.pipeTypeId)) return false;
        if (!Objects.equals(this.emzuliColours, other.emzuliColours)) return false;
        if (this.filters.size() != other.filters.size()) return false;
        for (int i = 0; i < this.filters.size(); i++) {
            if (!ItemStack.matches(this.filters.get(i), other.filters.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int h = Objects.hash(this.pipeTypeId, this.slotsPerSide, this.filterMode, this.emzuliColours);
        for (ItemStack s : this.filters) {
            h = 31 * h + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s) * 31 + s.getCount());
        }
        return h;
    }
}
