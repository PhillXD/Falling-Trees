package philxd.fallingtrees;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Neo's config APIs
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue BREAK_FORCE_MULTIPLIER = BUILDER.comment("Multiplier for the force applied when a player or mob breaks a tree").defineInRange("breakForceMultiplier", 1.0, 0.01, 100);
    public static final ModConfigSpec.DoubleValue EXPLOSION_FORCE_MULTIPLIER = BUILDER.comment("Multiplier for the force applied when an explosion breaks a tree").defineInRange("explosionForceMultiplier", 1.0, 0.01, 100);
    public static final ModConfigSpec.IntValue MAX_BLOCKS_FOR_TREE = BUILDER.comment("Maximum number of blocks that can be broken in a single tree fall").defineInRange("maxBlocksForTree", 650, 1, 10000);
    
    static final ModConfigSpec SPEC = BUILDER.build();

    private static boolean validateItemName(final Object obj) {
        return obj instanceof String itemName && BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(itemName));
    }
}
