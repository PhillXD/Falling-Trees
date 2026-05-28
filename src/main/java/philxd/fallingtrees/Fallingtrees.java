package philxd.fallingtrees;


import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import philxd.fallingtrees.compat.TreeChopCompat;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;


@Mod(Fallingtrees.MODID)
public class Fallingtrees {
    public static final String MODID = "fallingtrees";

    private static final boolean TreeChopPresent = ModList.get().isLoaded("treechop");;
    private static Block treeChopBlock;
    
    public static List<ImpulseData> pendingImpulses = new ArrayList<>();
    public static List<BlockCheckData> pendingBlockChecks = new ArrayList<>(); 
    
    public Fallingtrees(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        
        if(TreeChopPresent) {
            NeoForge.EVENT_BUS.register(TreeChopCompat.class);
        }
    }
    
    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.GAME)
    public static class BlockEventHandler {

        private static int[][] blockOffsets = {
                {0, 0},
                {1, 0},
                {-1, 0},
                {0, 1},
                {0, -1}
        };
        
        private static int[][] blockOffsetsDiagonal = {
                {0, 0},
                {1, 0},
                {-1, 0},
                {0, 1},
                {0, -1},
                {1, 1},
                {1, -1},
                {-1, 1},
                {-1, -1}
        };
        
        @SubscribeEvent
        public static void onBlockBreak(BlockEvent.BreakEvent event) {
            
            int[][] localBlockOffsets = Config.DO_CORNER_DETECTION.get()||Config.DO_CORNER_STEM_DETECTION.get()?blockOffsetsDiagonal:blockOffsets;

            
            for(var offset : localBlockOffsets) {
                BlockState state = event.getLevel().getBlockState(event.getPos().offset(offset[0], 1, offset[1]));
                if (event.getPlayer().isCreative()) {
                    if (!Config.TREE_FALL_IN_CREATIVE.get()) return;
                    if (Config.LOGS.contains(state.getBlock())) {
                        BreakingBlockHandler.handleBreakingTreeBlock(event);
                        return;
                    } else if (Config.DO_MUSHROOM_FALL.get() && Config.STEMS.contains(state.getBlock())) {
                        BreakingBlockHandler.handleBreakingMushroomBlock(event);
                        return;
                    }
                } else {
                    if (!TreeChopPresent && Config.LOGS.contains(state.getBlock())) {
                        BreakingBlockHandler.handleBreakingTreeBlock(event);
                        return;
                    } else if (Config.DO_MUSHROOM_FALL.get() && Config.STEMS.contains(state.getBlock())) {
                        BreakingBlockHandler.handleBreakingMushroomBlock(event);
                        return;
                    }
                }
            }
        }

        @SubscribeEvent
        public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
            List<BlockPos> validTreeBlocks = new ArrayList<>(event.getAffectedBlocks());
            validTreeBlocks.removeIf(blockPos -> {
                BlockState state = event.getLevel().getBlockState(blockPos.above());
                BlockState ownState = event.getLevel().getBlockState(blockPos);
                return !(Config.LOGS.contains(state.getBlock()) || Config.LOGS.contains(ownState.getBlock()));
            });
            
            BreakingBlockHandler.handleTreeExplosion(event.getLevel(), validTreeBlocks, event.getExplosion().center());
            if(Config.DO_MUSHROOM_FALL.get()) {
                List<BlockPos> validMushroomBlocks = new ArrayList<>(event.getAffectedBlocks());
                validMushroomBlocks.removeIf(blockPos -> {
                    BlockState state = event.getLevel().getBlockState(blockPos.above());
                    BlockState ownState = event.getLevel().getBlockState(blockPos);
                    return !(Config.STEMS.contains(state.getBlock()) || Config.CAPS.contains(ownState.getBlock()));
                });
                BreakingBlockHandler.handleMushroomExplosion(event.getLevel(), validMushroomBlocks, event.getExplosion().center());
            }
        }
        
        @SubscribeEvent
        public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
            int[][] localBlockOffsets = Config.DO_CORNER_DETECTION.get()?blockOffsetsDiagonal:blockOffsets;
            
            for(var offset : localBlockOffsets) {
                BlockState state = event.getEntity().level().getBlockState(event.getPos().offset(offset[0], 1, offset[1]));
                if (Config.LOGS.contains(state.getBlock())) {
                    BreakingBlockHandler.handleLivingBreakingTreeBlock(event);
                } else if (Config.DO_MUSHROOM_FALL.get() && Config.STEMS.contains(state.getBlock())) {
                    BreakingBlockHandler.handleLivingBreakingMushroomBlock(event);
                }
            }
        }
        
        @SubscribeEvent
        public static void BlockUpdateEvent(BlockEvent.NeighborNotifyEvent event){
            
            if(!Config.DO_BLOCK_UPDATE_FALL_CHECK.get()) return;
            if(event.getLevel().isClientSide()) return;

            int[][] TreeOffsets = {{0,0}};
            
            BlockPos pos = event.getPos();
            TreeOffsets = Stream.concat(Arrays.stream(TreeOffsets),Arrays.stream(BreakingBlockHandler.blockOffsets)).toArray(int[][]::new);
            if(Config.DO_CORNER_DETECTION.get()) TreeOffsets = Stream.concat(Arrays.stream(TreeOffsets), Arrays.stream(BreakingBlockHandler.blockOffsetsDiagonal)).toArray(int[][]::new);
            
            
            for (int[] offset : TreeOffsets) {
                var newPos = pos.offset(offset[0], 1, offset[1]);
                BlockState state = event.getLevel().getBlockState(newPos);
                if (Config.LOGS.contains(state.getBlock())) {
                    pendingBlockChecks.add(new BlockCheckData(BlockCheckData.BlockCheckType.TREE, newPos, event.getLevel(), 1));
                }
            }

            if(Config.DO_MUSHROOM_FALL.get()) {
                int[][] MushroomOffsets = {{0,0}};
                if(Config.DO_DIAGONAL_STEM_DETECTION.get()) MushroomOffsets = Stream.concat(Arrays.stream(MushroomOffsets),Arrays.stream(BreakingBlockHandler.blockOffsets)).toArray(int[][]::new);
                if(Config.DO_CORNER_STEM_DETECTION.get()) MushroomOffsets = Stream.concat(Arrays.stream(MushroomOffsets), Arrays.stream(BreakingBlockHandler.blockOffsetsDiagonal)).toArray(int[][]::new);
                
                for (int[] offset : MushroomOffsets) {
                    BlockState state = event.getLevel().getBlockState(pos.offset(offset[0], 1, offset[1]));
                    if (Config.STEMS.contains(state.getBlock())) {
                        pendingBlockChecks.add(new BlockCheckData(BlockCheckData.BlockCheckType.MUSHROOM, pos.offset(offset[0], 1, offset[1]), event.getLevel(), 1));
                    }
                }
            }
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            for (ImpulseData sub : pendingImpulses) {
                double mass = Math.sqrt(sub.subLevelToImpulse.getMassTracker().getMass());
                RigidBodyHandle.of(sub.subLevelToImpulse)
                        .applyLinearAndAngularImpulse(
                                sub.linearImpulse.mul(mass),
                                sub.angularImpulse.mul(mass),
                                true
                        );
            }
            int pendingAmount = pendingBlockChecks.size();
            for (int i = 0; i <  pendingAmount; i++) {
                BlockCheckData checkData = pendingBlockChecks.get(i);
                if(checkData.type == BlockCheckData.BlockCheckType.TREE) {
                    BreakingBlockHandler.handleUpdateBrokeTree(checkData.level, checkData.pos);
                }else if(checkData.type == BlockCheckData.BlockCheckType.MUSHROOM) {
                    BreakingBlockHandler.handleUpdateBrokeMushroom(checkData.level, checkData.pos);
                }
            }
            
            pendingImpulses.removeIf(sub -> sub.ticksToImpulse-- <= 0);
            pendingBlockChecks.removeIf(checkData -> checkData.ticksToCheck-- <= 0);
        }

        @SubscribeEvent
        public static void onConfigReload(ModConfigEvent event) {
            if (event.getConfig().getSpec() == Config.SPEC) {
                Config.rebuildCaches();
            }
        }

        @SubscribeEvent
        public static void onTagsUpdated(TagsUpdatedEvent event) {
            Config.rebuildCaches();
        }
    }
}
