package philxd.fallingtrees;

import com.google.gson.JsonArray;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.beans.JavaBean;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Neo's config APIs
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue BREAK_FORCE_MULTIPLIER = BUILDER.comment("Multiplier for the force applied when a player or mob breaks a tree").defineInRange("breakForceMultiplier", 1.0, 0.01, 100);
    public static final ModConfigSpec.DoubleValue EXPLOSION_FORCE_MULTIPLIER = BUILDER.comment("Multiplier for the force applied when an explosion breaks a tree").defineInRange("explosionForceMultiplier", 1.0, 0.01, 100);
    public static final ModConfigSpec.IntValue MAX_BLOCKS_FOR_TREE = BUILDER.comment("Maximum number of blocks that can be broken in a single tree fall").defineInRange("maxBlocksForTree", 650, 1, 10000);
    public static final ModConfigSpec.BooleanValue DESTROY_LEAVES = BUILDER.comment("Whether leaves should be destroyed when a tree falls").define("destroyLeaves", false);

    //I don't know how to add this right now
    //public static final ModConfigSpec.BooleanValue DESTROY_HANGING = BUILDER.comment("Whether to break hanging connected stuff at the hanging parts, directly connected hanging parts won't be affected, doesn't matter if break leaves is active").define("breakHanging",true);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> DESTROY_ATTACH_ = BUILDER.comment("A list of all attachment blocks that should be broken when a tree falls, in case some just don't make sense or behave weird").defineList("attachmentsToBreak", java.util.List.of("minecraft:vine"), Config::validateItemName);

    public static final ModConfigSpec.BooleanValue TREE_FALL_IN_CREATIVE = BUILDER.comment("Whether trees should fall in creative mode (only for breaking them yourself)").define("treeFallInCreative", true);

    public static final ModConfigSpec.BooleanValue TREE_FALL_ONE_BLOCK_BREAK = BUILDER.comment("Whether trees should fall when a block is broken, even if it still has ground support").define("treeFallOneBlockBreak", false);

    public static final ModConfigSpec.BooleanValue DO_CORNER_DETECTION = BUILDER.comment("Whether to include corners when checking trees. Sable won't attach those blocks, but some mods have trees that do that").define("doCornerDetection", false);
    public static final ModConfigSpec.BooleanValue DO_DIAGONAL_LEAF_DETECTION = BUILDER.comment("Whether to include diagonal blocks when checking for leaves, on default trees this is not needed").define("doDiagonalLeafDetection", false);
    public static final ModConfigSpec.BooleanValue DO_CORNER_LEAF_DETECTION = BUILDER.comment("Whether to include corner blocks when checking for leaves, on default trees this is not needed").define("doCornerLeafDetection", false);

    public static final ModConfigSpec.BooleanValue DO_DIAGONAL_STEM_DETECTION = BUILDER.comment("Whether to include diagonal blocks when checking for stems, on default mushrooms this is not needed").define("doDiagonalStemDetection", false);
    public static final ModConfigSpec.BooleanValue DO_CORNER_STEM_DETECTION = BUILDER.comment("Whether to include corner blocks when checking for stems, on default mushrooms this is not needed").define("doCornerStemDetection", false);
    public static final ModConfigSpec.BooleanValue DO_DIAGONAL_CAP_DETECTION = BUILDER.comment("Whether to include diagonal blocks when checking for caps").define("doDiagonalCapDetection", true);
    public static final ModConfigSpec.BooleanValue DO_CORNER_CAP_DETECTION = BUILDER.comment("Whether to include corner blocks when checking for caps, on default mushrooms this is not needed").define("doCornerCapDetection", false);

    public static final ModConfigSpec.BooleanValue DO_MUSHROOM_FALL = BUILDER.comment("Whether mushrooms should fall when broken").define("doMushroomFall", true);
    public static final ModConfigSpec.BooleanValue DO_BLOCK_UPDATE_FALL_CHECK = BUILDER.comment("Whether to check if a tree should fall on block updates. This would allow pistons,fire, and other things to fell trees, but it has a larger performance impact").define("doBlockUpdateFallCheck", false);

    public static final ModConfigSpec.BooleanValue ALWAYS_MANUAL_LEAF_DISTANCE_CHECK = BUILDER.comment("Whether to always check leaf distance manually, this is a lot more expensive to do than the default, but some mods have some weird trees that don't work with the default detection").define("alwaysManualLeafDistanceCheck", false);

    public static final ModConfigSpec.IntValue MAX_BLOCKS_FOR_MUSHROOM = BUILDER.comment("Maximum number of blocks that can be broken in a single mushroom fall").defineInRange("maxBlocksForMushroom", 200, 1, 10000);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> STEMS_ = BUILDER.comment("List of stem blocks to be considered as mushroom stems").defineList("stems", java.util.List.of("minecraft:mushroom_stem"), Config::validateItemName);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> CAPS_ = BUILDER.comment("List of cap blocks to be considered as mushroom caps").defineList("caps", java.util.List.of("minecraft:brown_mushroom_block", "minecraft:red_mushroom_block"), Config::validateItemName);

    private static boolean validateItemName(Object o) {
        return true; //I don't know how I would check if it's a valid item/tag, so I'll just allow everything for now
    }

    private static final ModConfigSpec.ConfigValue<List<? extends String>> LOGS_ = BUILDER.comment("List of logs to be considered as tree logs").defineList("logs",java.util.List.of("#minecraft:logs"), Config::validateItemName);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> LEAVES_ = BUILDER.comment("List of leaves to be considered as tree leaves").defineList("leaves", java.util.List.of("#minecraft:leaves"), Config::validateItemName);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> SIDE_ATTACH_ = BUILDER.comment("List of blocks that can be attached to tree logs on the side e.g. Cocoa").defineList("sideAttach",
            java.util.List.of("minecraft:cocoa","nomansland:shelf_mushroom","nomansland:shelf_mushroom_block", "nomansland:icicles", "nomansland:beard_moss", "environmental:pinecone", "minecraft:resin_clump", "minecraft:creaking_heart", "minecraft:pale_hanging_moss"),
            Config::validateItemName);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> TOP_ATTACH_ = BUILDER.comment("List of blocks that can be attached to a tree on the top e.g. Snow").defineList("topAttach", java.util.List.of("minecraft:moss_carpet", "minecraft:snow", "#minecraft:wool_carpets", "minecraft:leaf_litter"), Config::validateItemName);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> SIDE_HANG_ = BUILDER.comment("List of blocks that can hang from a tree on the side e.g. Vine (Vanilla is always included)").defineList("sideHang", java.util.List.of("minecraft:vine","nomansland:cut_vine"), Config::validateItemName);

    public static final Set<Block> LOGS = new ObjectOpenHashSet<>();
    public static final Set<Block> LEAVES = new ObjectOpenHashSet<>();
    public static final Set<Block> SIDE_ATTACH = new ObjectOpenHashSet<>();
    public static final Set<Block> TOP_ATTACH = new ObjectOpenHashSet<>();
    public static final Set<Block> SIDE_HANG = new ObjectOpenHashSet<>();
    public static final Set<Block> STEMS = new ObjectOpenHashSet<>();
    public static final Set<Block> CAPS = new ObjectOpenHashSet<>();
    public static final Set<Block> DESTROY_ATTACH = new ObjectOpenHashSet<>();

    static final ModConfigSpec SPEC = BUILDER.build();

    public static void rebuildCaches() {
        LOGS.clear();
        LEAVES.clear();
        SIDE_ATTACH.clear();
        TOP_ATTACH.clear();
        SIDE_HANG.clear();
        STEMS.clear();
        CAPS.clear();
        DESTROY_ATTACH.clear();

        resolveBlocks(LOGS_.get(), LOGS);
        resolveBlocks(LEAVES_.get(), LEAVES);
        resolveBlocks(SIDE_ATTACH_.get(), SIDE_ATTACH);
        resolveBlocks(TOP_ATTACH_.get(), TOP_ATTACH);
        resolveBlocks(SIDE_HANG_.get(), SIDE_HANG);
        resolveBlocks(STEMS_.get(), STEMS);
        resolveBlocks(CAPS_.get(), CAPS);
        resolveBlocks(DESTROY_ATTACH_.get(), DESTROY_ATTACH);
    }

    private static void resolveBlocks(
            List<? extends String> entries,
            Set<Block> output
    ) {
        Registry<Block> registry = BuiltInRegistries.BLOCK;

        for (String entry : entries) {
            if (entry.startsWith("#")) {
                ResourceLocation rl = ResourceLocation.tryParse(entry.substring(1));
                if (rl != null) {
                    TagKey<Block> tag = TagKey.create(Registries.BLOCK, rl);

                    registry.getTag(tag).ifPresent(holderSet -> {
                        for (Holder<Block> holder : holderSet) {
                            output.add(holder.value());
                        }
                    });
                }
            } else {
                ResourceLocation rl = ResourceLocation.tryParse(entry);
                if (rl != null) {
                    registry.getOptional(rl).ifPresent(output::add);
                }
            }
        }
    }
}
