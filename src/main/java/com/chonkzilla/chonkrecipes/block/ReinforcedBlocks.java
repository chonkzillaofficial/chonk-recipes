package com.chonkzilla.chonkrecipes.block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TintedGlassBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Reinforced stone and reinforced glass variants for IC2 Refactored's reinforced stone / reinforced glass.
 * Stats copy IC2R: stone hardness 80 / blast resistance 180 (correct tool required),
 * glass hardness 5 / blast resistance 180 (drops only with Silk Touch).
 */
public final class ReinforcedBlocks {
    public static final float STONE_HARDNESS = 80.0F;
    public static final float BLAST_RESISTANCE = 180.0F;
    public static final float GLASS_HARDNESS = 5.0F;

    /** Every block this class registers, in creative-tab order. */
    public static final Map<String, DeferredBlock<Block>> ALL = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> ITEMS = new LinkedHashMap<>();
    public static final List<String> ORDER = new ArrayList<>();

    private static final String[] STONE_FAMILIES = {
        "reinforced_stone", "smooth_reinforced_stone", "polished_reinforced_stone",
        "reinforced_stone_bricks", "mossy_reinforced_stone_bricks", "reinforced_stone_tiles"
    };

    private ReinforcedBlocks() {
    }

    private static UnaryOperator<BlockBehaviour.Properties> stoneProps() {
        return p -> p.mapColor(MapColor.STONE).strength(STONE_HARDNESS, BLAST_RESISTANCE).requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    private static UnaryOperator<BlockBehaviour.Properties> glassProps(MapColor color) {
        return p -> p.mapColor(color).strength(GLASS_HARDNESS, BLAST_RESISTANCE).sound(SoundType.GLASS).noOcclusion()
            .isValidSpawn((s, l, pos, t) -> false)
            .isRedstoneConductor((s, l, pos) -> false)
            .isSuffocating((s, l, pos) -> false)
            .isViewBlocking((s, l, pos, a) -> false);
    }

    private static DeferredBlock<Block> reg(DeferredRegister.Blocks blocks, DeferredRegister.Items items, String id,
                                            java.util.function.Function<BlockBehaviour.Properties, ? extends Block> factory,
                                            UnaryOperator<BlockBehaviour.Properties> props) {
        DeferredBlock<Block> b = blocks.registerBlock(id, factory::apply, props);
        ALL.put(id, b);
        ITEMS.put(id, items.registerSimpleBlockItem(b));
        ORDER.add(id);
        return b;
    }

    public static void init(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
        for (String fam : STONE_FAMILIES) {
            if (!fam.equals("reinforced_stone")) {
                reg(blocks, items, fam, Block::new, stoneProps());
            }
            reg(blocks, items, fam + "_stairs", p -> new ReinforcedStairBlock(Blocks.STONE.defaultBlockState(), p), stoneProps());
            reg(blocks, items, fam + "_slab", SlabBlock::new, stoneProps());
            reg(blocks, items, fam + "_wall", WallBlock::new, stoneProps());
        }
        reg(blocks, items, "cracked_reinforced_stone_bricks", Block::new, stoneProps());
        reg(blocks, items, "chiseled_reinforced_stone_bricks", Block::new, stoneProps());

        reg(blocks, items, "reinforced_glass_pane", IronBarsBlock::new, glassProps(MapColor.NONE));
        reg(blocks, items, "tinted_reinforced_glass", TintedGlassBlock::new, glassProps(MapColor.COLOR_PURPLE));
        for (DyeColor c : DyeColor.values()) {
            reg(blocks, items, c.getName() + "_reinforced_glass", p -> new StainedGlassBlock(c, p), glassProps(c.getMapColor()));
        }
        for (DyeColor c : DyeColor.values()) {
            reg(blocks, items, c.getName() + "_reinforced_glass_pane", p -> new StainedGlassPaneBlock(c, p), glassProps(c.getMapColor()));
        }
    }
}
