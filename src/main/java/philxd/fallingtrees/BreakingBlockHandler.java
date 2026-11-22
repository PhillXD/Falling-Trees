package philxd.fallingtrees;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.io.Console;
import java.lang.reflect.Array;
import java.util.*;
import java.util.logging.Logger;
import java.util.stream.Stream;

public class BreakingBlockHandler {

    public static void handleBreakingMushroomBlock(BlockEvent.BreakEvent event) {
        handleBlockBroken(event.getPos(), event.getPlayer(), BreakingBlockHandler::MushroomDetection);
    }

    public static void handleBreakingTreeBlock(BlockEvent.BreakEvent event) {
        handleBlockBroken(event.getPos(), event.getPlayer(), BreakingBlockHandler::TreeDetection);
    }

    public static void handleLivingBreakingMushroomBlock(LivingDestroyBlockEvent event) {
        handleBlockBroken(event.getPos(), event.getEntity(), BreakingBlockHandler::MushroomDetection);
    }

    public static int[][] blockOffsets = {
            {1, 0},
            {-1, 0},
            {0, 1},
            {0, -1}
    };

    public static int[][] blockOffsetsDiagonal = {
            {1, 1},
            {1, -1},
            {-1, 1},
            {-1, -1}
    };

    public static void handleUpdateBrokeMushroom(LevelAccessor level, BlockPos EventPos) {

        int[][] offsets = {{0,0}};
        if(Config.DO_DIAGONAL_STEM_DETECTION.get()) offsets = Stream.concat(Arrays.stream(offsets),Arrays.stream(blockOffsets)).toArray(int[][]::new);
        if(Config.DO_CORNER_STEM_DETECTION.get()) offsets = Stream.concat(Arrays.stream(offsets), Arrays.stream(blockOffsetsDiagonal)).toArray(int[][]::new);

        for(int[] offset : offsets) {
            BlockPos pos = EventPos.offset(offset[0], -1, offset[1]);
            BlockState state = level.getBlockState(pos);
            if(!state.getCollisionShape(level, pos).isEmpty()) return; //Skip because the block is on solid ground
        }

        List<BlockPos> blocksToIgnore = new ArrayList<>();

        MushroomDetection(EventPos, level, blocksToIgnore);
    }

    public static void handleUpdateBrokeTree(LevelAccessor level, BlockPos EventPos) {
        int[][] offsets = {{0,0}};
        offsets = Stream.concat(Arrays.stream(offsets),Arrays.stream(blockOffsets)).toArray(int[][]::new);
        if(Config.DO_CORNER_DETECTION.get()) offsets = Stream.concat(Arrays.stream(offsets), Arrays.stream(blockOffsetsDiagonal)).toArray(int[][]::new);

        for(int[] offset : offsets) {
            BlockPos pos = EventPos.offset(offset[0], -1, offset[1]);
            BlockState state = level.getBlockState(pos);
            if(!state.getCollisionShape(level, pos).isEmpty()) return; //Skip because the block is on solid ground
        }

        List<BlockPos> blocksToIgnore = new ArrayList<>();

        TreeDetection(EventPos, level, blocksToIgnore);
    }

    @FunctionalInterface
    public interface DetectionFunction {
        TreeDetectionResult detect(
                BlockPos pos,
                LevelAccessor levelAc,
                List<BlockPos> blocksToIgnore
        );
    }

    public static void handleLivingBreakingTreeBlock(LivingDestroyBlockEvent event) {
        handleBlockBroken(event.getPos(), event.getEntity(), BreakingBlockHandler::TreeDetection);
    }

    public static class TreeDirectionData {
        Vector3d treeDir;
        Vector3d angular;

        TreeDirectionData(Vector3d treeDir, Vector3d angular) {
            this.treeDir = treeDir;
            this.angular = angular;
        }
    }

    public static void handleBlockBroken(BlockPos blockPos, LivingEntity entity, DetectionFunction detection) {
        BlockPos pos = blockPos.above();
        LevelAccessor level = entity.level();
        if (level.isClientSide()) return;

        List<BlockPos> blocksToIgnore = new ArrayList<>();
        blocksToIgnore.add(blockPos);

        TreeDetectionResult result = detection.detect(pos, level, blocksToIgnore);

        if(result == null) return;
        ServerSubLevel subLevel = result.subLevel;

        if(subLevel == null) return;

        double PlayerX = entity.getX();
        double PlayerZ = entity.getZ();
        TreeDirectionData directionData = GetDirectionData(pos, new Vector3d(PlayerX, 0, PlayerZ));

        Fallingtrees.pendingImpulses.add(
                new ImpulseData(
                        subLevel,
                        directionData.treeDir.mul(2).mul(Config.BREAK_FORCE_MULTIPLIER.get()),
                        directionData.angular.mul(2).mul(Config.BREAK_FORCE_MULTIPLIER.get())
                )
        );
    }

    private static TreeDirectionData GetDirectionData(BlockPos treeLocation, Vector3d TriggerLocation)
    {
        Vector3d vec = new Vector3d(treeLocation.getX() + 0.5, 0, treeLocation.getZ() + 0.5);
        Vector3d treeDir = vec.sub(new Vector3d(TriggerLocation.x, 0, TriggerLocation.z)).normalize();
        Vector3d angular = new Vector3d(treeDir.z, 0, -treeDir.x);
        return new TreeDirectionData(treeDir, angular);
    }

    public static TreeDetectionResult TreeDetection(BlockPos pos, LevelAccessor levelAc, List<BlockPos> blocksToIgnore) {
        if (levelAc instanceof Level level) {
            if(Sable.HELPER.getContaining(level, new Vec3i(pos.getX(), pos.getY(), pos.getZ())) != null) return null;

            BFSResult result = TreeBfs(level, pos, Config.MAX_BLOCKS_FOR_TREE.get(), blocksToIgnore);
            if (result == null) return null;

            List<BlockPos> blocks = result.poses;

            if(blocks.isEmpty()) return null; //Don't give an empty list to sable for assembling a sublevel or otherwise it just crashes

            final BoundingBox boundingBox = BoundingBox.fromCorners(pos, pos);
            final BoundingBox3i bounds = new BoundingBox3i(boundingBox);
            bounds.set(
                    result.Min.getX() - 1,
                    result.Min.getY() - 1,
                    result.Min.getZ() - 1,
                    result.Max.getX() + 1,
                    result.Max.getY() + 1,
                    result.Max.getZ() + 1
            );



            final ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks((ServerLevel) level, pos, blocks, bounds);
            return new TreeDetectionResult(subLevel, blocks);
        }
        return null;
    }

    private static TreeDetectionResult MushroomDetection(BlockPos pos, LevelAccessor levelAc, List<BlockPos> blocksToIgnore){
        if (levelAc instanceof Level level) {
            if(Sable.HELPER.getContaining(level, new Vec3i(pos.getX(), pos.getY(), pos.getZ())) != null) return null;

            BFSResult result = MushroomBfs(level, pos, Config.MAX_BLOCKS_FOR_MUSHROOM.get(), blocksToIgnore);
            if (result == null) return null;

            List<BlockPos> blocks = result.poses;

            final BoundingBox boundingBox = BoundingBox.fromCorners(pos, pos);
            final BoundingBox3i bounds = new BoundingBox3i(boundingBox);
            bounds.set(
                    result.Min.getX() - 1,
                    result.Min.getY() - 1,
                    result.Min.getZ() - 1,
                    result.Max.getX() + 1,
                    result.Max.getY() + 1,
                    result.Max.getZ() + 1
            );

            final ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks((ServerLevel) level, pos, blocks, bounds);
            return new TreeDetectionResult(subLevel, blocks);
        }
        return null;
    }

    private static final int[][] directions = {
            {1,0,0}, {-1,0,0}, {0,1,0}, {0,-1,0}, {0,0,1}, {0,0,-1}
    };

    private static final int[][] corners = {
            {1,1,1}, {-1,1,1}, {1,-1,1}, {-1,-1,1},
            {1,1,-1}, {-1,1,-1}, {1,-1,-1}, {-1,-1,-1}
    };

    private static final int[][] diagonals = {
            {1,1,0}, {-1,1,0}, {1,-1,0}, {-1,-1,0},
            {1,0,1}, {-1,0,1}, {1,0,-1}, {-1,0,-1},
            {0,1,1}, {0,-1,1}, {0,1,-1}, {0,-1,-1}
    };

    private static final int[][] none = new int[0][0];

    static @Nullable BFSResult MushroomBfs(LevelAccessor level, @NotNull BlockPos start, int MaxBlockCount, @NotNull List<BlockPos> blocksToIgnore) {
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();

        int minX = start.getX();
        int minY = start.getY();
        int minZ = start.getZ();
        int maxX = start.getX();
        int maxY = start.getY();
        int maxZ = start.getZ();


        int[][] stemDirections =
                Stream.concat(Stream.concat(
                                        Arrays.stream(directions),
                                        Arrays.stream(Config.DO_DIAGONAL_STEM_DETECTION.get()?diagonals : none)
                                ),
                                Arrays.stream(Config.DO_CORNER_STEM_DETECTION.get()? corners : none))
                        .toArray(int[][]::new);

        int[][] capDirections =
                Stream.concat(Stream.concat(
                                        Arrays.stream(directions),
                                        Arrays.stream(Config.DO_DIAGONAL_CAP_DETECTION.get()?diagonals : none)
                                ),
                                Arrays.stream(Config.DO_CORNER_CAP_DETECTION.get()? corners : none))
                        .toArray(int[][]::new);

        int count = 1;
        boolean hasCap = false;

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && count < MaxBlockCount) {
            BlockPos current = queue.poll();
            BlockState lastBlockState = level.getBlockState(current);

            if(!blocksToIgnore.contains(current)) {
                result.add(current);
                if(count++ > Config.MAX_BLOCKS_FOR_MUSHROOM.get()) return null;
            }

            int[][] nextDirection =
                    Config.STEMS.contains(lastBlockState.getBlock())
                            ? stemDirections
                            : capDirections;

            for (int[] dir : nextDirection) {
                BlockPos next = current.offset(dir[0], dir[1], dir[2]);

                BlockState blockState = level.getBlockState(next);

                if(Config.TREE_FALL_ONE_BLOCK_BREAK.get() && dir[1] == -1 && Config.STEMS.contains(lastBlockState.getBlock())) {
                    continue; //Skip searching down, so only parts above where you broke actually fall
                }

                if(Config.STEMS.contains(lastBlockState.getBlock()) && Arrays.equals(dir, new int[]{0, -1, 0})) {
                    boolean isSolidSupport = !blockState.getCollisionShape(level, next).isEmpty();


                    if( isSolidSupport
                            && !visited.contains(next)
                            && !Config.CAPS.contains(blockState.getBlock())
                            && !blockState.is(BlockTags.AIR)
                            && !Config.STEMS.contains(blockState.getBlock())) return null;
                }

                if (!visited.contains(next) && Config.SIDE_HANG.contains(blockState.getBlock())) {
                    BlockPos vinePos = next;
                    while(!visited.contains(vinePos) && Config.SIDE_HANG.contains(level.getBlockState(vinePos).getBlock())) {
                        visited.add(vinePos);
                        result.add(vinePos);
                        vinePos = vinePos.below();
                    }
                    continue;
                }

                if(Arrays.equals(dir, new int[]{0, 1, 0})) {
                    if(Config.TOP_ATTACH.contains(blockState.getBlock())) {
                        visited.add(next);
                        result.add(next);
                        continue;
                    }
                }
                if(!visited.contains(next) && Config.SIDE_ATTACH.contains(blockState.getBlock()) && Config.LOGS.contains(lastBlockState.getBlock())) {
                    if(dir[1] != 0) continue; //Only allow cocoa blocks at the same level of the checked block
                    visited.add(next);
                    result.add(next);
                    continue;
                }

                if (!visited.contains(next) && !blocksToIgnore.contains(next)) {
                    if(Config.CAPS.contains(blockState.getBlock())) {
                        hasCap = true;
                        visited.add(next);
                        queue.add(next);
                    } else
                    if (Config.STEMS.contains(blockState.getBlock())) {
                        visited.add(next);
                        queue.add(next);
                    }
                }
            }
        }

        if(!hasCap) return null;

        return new BFSResult(result, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
    }

    static @Nullable BFSResult TreeBfs(LevelAccessor level, @NotNull BlockPos start, int MaxBlockCount, @NotNull List<BlockPos> blocksToIgnore) {

        int[][] logDirections =
                Config.DO_CORNER_DETECTION.get()?
                        Stream.concat(Stream.concat(Arrays.stream(directions),Arrays.stream(diagonals)), Arrays.stream(corners)).toArray(int[][]::new):
                        Stream.concat(Arrays.stream(directions), Arrays.stream(diagonals)).toArray(int[][]::new);
        int[][] leafDirections =
                Stream.concat(Stream.concat(
                                        Arrays.stream(directions),
                                        Arrays.stream(Config.DO_DIAGONAL_LEAF_DETECTION.get()?diagonals : none)
                                ),
                                Arrays.stream(Config.DO_CORNER_LEAF_DETECTION.get()? corners : none))
                        .toArray(int[][]::new);


        List<BlockPos> result = new ArrayList<>();
        List<BlockPos> PendingRemoval = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();
        Map<BlockPos, Integer> leafDistance = new HashMap<>();

        List<BlockPos> mightRemove = Config.DESTROY_LEAVES.get() ? PendingRemoval : result;

        int minX = start.getX();
        int minY = start.getY();
        int minZ = start.getZ();
        int maxX = start.getX();
        int maxY = start.getY();
        int maxZ = start.getZ();

        int count = 1;

        boolean hasLeaves = false;


        for (BlockPos blockPos : blocksToIgnore) {
            visited.add(blockPos);
        }

        queue.add(start);

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            BlockState lastBlockState = level.getBlockState(current);

            if(Config.LEAVES.contains(lastBlockState.getBlock())) {
                mightRemove.add(current);
            }else {
                result.add(current);
            }

            int[][] nextDirections;
            if(Config.LOGS.contains(lastBlockState.getBlock())) {
                nextDirections = logDirections;
            }else {
                nextDirections = leafDirections;
            }

            for (int[] dir : nextDirections) {


                BlockPos next = new BlockPos(
                        current.getX() + dir[0],
                        current.getY() + dir[1],
                        current.getZ() + dir[2]
                );

                BlockState blockState = level.getBlockState(next);

                if(Config.TREE_FALL_ONE_BLOCK_BREAK.get() && dir[1] == -1 && Config.LOGS.contains(lastBlockState.getBlock())) {
                    continue; //Skip searching down, so only parts above where you broke actually fall
                }

                if (!visited.contains(next) && Config.SIDE_HANG.contains(blockState.getBlock())) {
                    BlockPos vinePos = next;
                    while(!visited.contains(vinePos) && Config.SIDE_HANG.contains(level.getBlockState(vinePos).getBlock())) {
                        visited.add(vinePos);
                        if(Config.DESTROY_ATTACH.contains(blockState.getBlock())) {
                            PendingRemoval.add(vinePos);
                        }else {
                            mightRemove.add(vinePos);
                        }
                        vinePos = vinePos.below();
                    }
                    continue;
                }

                if(Config.DESTROY_ATTACH.contains(blockState.getBlock())) {
                    visited.add(next);
                    PendingRemoval.add(next);
                    continue;
                }

                if(Arrays.equals(dir, new int[]{0, 1, 0})) {
                    if(Config.TOP_ATTACH.contains(blockState.getBlock())) {
                        visited.add(next);
                        mightRemove.add(next);
                        continue;
                    }
                }

                if (blockState.hasProperty(LeavesBlock.PERSISTENT)) {
                    boolean persistent = blockState.getValue(LeavesBlock.PERSISTENT);
                    if (persistent) continue;
                }

                if(Config.LOGS.contains(lastBlockState.getBlock()) && Arrays.equals(dir, new int[]{0, -1, 0})) {
                    boolean isSolidSupport = !blockState.getCollisionShape(level, next).isEmpty();

                    if( isSolidSupport
                            && !visited.contains(next)
                            && !Config.LEAVES.contains(blockState.getBlock())
                            && !blockState.is(BlockTags.AIR)
                            && !Config.LOGS.contains(blockState.getBlock())) return null;
                }

                if(!visited.contains(next) && Config.SIDE_ATTACH.contains(blockState.getBlock()) && Config.LOGS.contains(lastBlockState.getBlock())) {
                    if(dir[1] != 0) continue; //Only allow cocoa blocks at the same level of the checked block
                    visited.add(next);
                    result.add(next);
                    continue;
                }

                if (!visited.contains(next) && (Config.LOGS.contains(blockState.getBlock()) || Config.LEAVES.contains(blockState.getBlock())) ) {

                    if(!Config.ALWAYS_MANUAL_LEAF_DISTANCE_CHECK.get() && blockState.hasProperty(LeavesBlock.DISTANCE)) {
                        int distance = blockState.getValue(LeavesBlock.DISTANCE);
                        if(distance > 6) continue;
                        if(lastBlockState.hasProperty(LeavesBlock.DISTANCE)) {
                            int lastDistance = lastBlockState.getValue(LeavesBlock.DISTANCE);
                            if(lastDistance >= distance) continue;
                        }
                        hasLeaves = true;
                    }else if(Config.LEAVES.contains(blockState.getBlock())){
                        if(leafDistance.containsKey(current)){
                            int distance = leafDistance.get(current) + 1;
                            int myDistance = leafDistance.getOrDefault(next, 6);
                            if(distance >= myDistance) continue;
                            leafDistance.put(next, distance);
                        }else {
                            leafDistance.put(next, 1);
                        }
                        hasLeaves = true;
                    }
                    if(Config.LOGS.contains(blockState.getBlock()) && Config.LEAVES.contains(lastBlockState.getBlock())) {
                        if(blockState.hasProperty(LeavesBlock.DISTANCE)) {
                            int distance = lastBlockState.getValue(LeavesBlock.DISTANCE);
                            if (distance > 1) continue;
                        }else {
                            if(leafDistance.containsKey(current)){
                                int distance = leafDistance.get(current);
                                if(distance > 1) {
                                    handleOtherTreeLeafSpread(next, leafDistance, level, result, queue, leafDirections);
                                    continue;
                                }
                            }
                        }
                    }

                    visited.add(next);
                    queue.add(next);

                    // Update bounds
                    minX = Math.min(minX, next.getX());
                    minY = Math.min(minY, next.getY());
                    minZ = Math.min(minZ, next.getZ());
                    maxX = Math.max(maxX, next.getX());
                    maxY = Math.max(maxY, next.getY());
                    maxZ = Math.max(maxZ, next.getZ());

                    count++;
                    if (count >= MaxBlockCount) {
                        return null;
                    }
                }
            }
        }
        if (!hasLeaves) return null;

        int removalCount = 0;

        //Only spawn particles for ~ 20 blocks

        int removalParticleReduction = Math.max(PendingRemoval.size() / 20, 8);

        for (BlockPos pos: PendingRemoval) {
            BlockState state = level.getBlockState(pos);

            LootParams.Builder lootParams = new LootParams.Builder((ServerLevel) level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, null);

            List<ItemStack> drops = state.getDrops(lootParams);

            for (var drop : drops) {
                Block.popResource((Level)level, pos, drop);
            }

            if(removalCount % removalParticleReduction == 0) {
                level.destroyBlock(pos, false);
            }else {
                level.removeBlock(pos, false);
            }

            removalCount++;
        }

        return new BFSResult(result, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
    }

    private static void handleOtherTreeLeafSpread(BlockPos startPos, Map<BlockPos, Integer> leafDistance, LevelAccessor level, List<BlockPos> result, Queue<BlockPos> queue, int[][] leafDirections) {
        Set<BlockPos> Visited = new HashSet<>();
        Queue<BlockPos> NextBatch = new LinkedList<>();
        Queue<BlockPos> Remaining = new LinkedList<>();

        Remaining.add(startPos);

        Visited.add(startPos);
        int logDistance = 1;
        while(logDistance < 6) {
            while (!Remaining.isEmpty()) {
                BlockPos next = Remaining.poll();
                for (int[] direction : leafDirections) {
                    BlockPos newPos = next.offset(direction[0], direction[1], direction[2]);
                    if (Visited.contains(newPos)) continue;
                    if (Config.LEAVES.contains(level.getBlockState(newPos).getBlock())) {
                        int oldDist = leafDistance.getOrDefault(newPos, 10);
                        if (logDistance < oldDist) {
                            leafDistance.put(newPos, logDistance);
                            result.remove(newPos);
                            queue.remove(newPos);
                            NextBatch.add(newPos);
                        }
                    }
                    Visited.add(newPos);
                }
            }
            Remaining = NextBatch;
            NextBatch = new LinkedList<>();
            logDistance++;
        }
    }

    public static void handleTreeExplosion(Level level, List<BlockPos> validBlocks, Vec3 center) {
        Set<BlockPos> checkedPositions = new HashSet<>(validBlocks);

        List<BlockPos> blocksToIgnore = new ArrayList<>(validBlocks);

        //Filter out blocks to only keep the top most
        validBlocks.removeIf(pos ->
                checkedPositions.contains(pos.above())
        );
        validBlocks = validBlocks.stream().map(BlockPos::above).toList();
        checkedPositions.clear();

        for (BlockPos pos : validBlocks) {
            if (checkedPositions.contains(pos)) continue;

            TreeDetectionResult result = TreeDetection(pos, level, blocksToIgnore);
            if(result == null) continue;
            checkedPositions.addAll(result.logs);
            TreeDirectionData directionData = GetDirectionData(pos, new Vector3d(center.x, 0, center.z));

            Fallingtrees.pendingImpulses.add(
                    new ImpulseData(
                            result.subLevel,
                            directionData.treeDir.add(0, 0.33333, 0).mul(6).mul(Config.EXPLOSION_FORCE_MULTIPLIER.get()),
                            directionData.angular.mul(6).mul(Config.EXPLOSION_FORCE_MULTIPLIER.get())
                    )
            );
        }
    }

    public static void handleMushroomExplosion(Level level, List<BlockPos> validBlocks, Vec3 center) {
        Set<BlockPos> checkedPositions = new HashSet<>(validBlocks);

        List<BlockPos> blocksToIgnore = new ArrayList<>(validBlocks);

        //Filter out blocks to only keep the top most
        validBlocks.removeIf(pos ->
                checkedPositions.contains(pos.above())
        );
        validBlocks = validBlocks.stream().map(BlockPos::above).toList();
        checkedPositions.clear();

        for (BlockPos pos : validBlocks) {
            if (checkedPositions.contains(pos)) continue;

            TreeDetectionResult result = MushroomDetection(pos, level, blocksToIgnore);
            if(result == null) continue;
            checkedPositions.addAll(result.logs);
            TreeDirectionData directionData = GetDirectionData(pos, new Vector3d(center.x, 0, center.z));

            Fallingtrees.pendingImpulses.add(
                    new ImpulseData(
                            result.subLevel,
                            directionData.treeDir.add(0, 0.33333, 0).mul(6).mul(Config.EXPLOSION_FORCE_MULTIPLIER.get()),
                            directionData.angular.mul(6).mul(Config.EXPLOSION_FORCE_MULTIPLIER.get())
                    )
            );
        }
    }
}
