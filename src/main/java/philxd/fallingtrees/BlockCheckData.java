package philxd.fallingtrees;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

public class BlockCheckData {

    public BlockCheckType type;
    public BlockPos pos;
    public LevelAccessor level;
    
    public int ticksToCheck;
    
    public BlockCheckData(BlockCheckType type, BlockPos pos, LevelAccessor level, int ticksToCheck) {
        this.type = type;
        this.pos = pos;
        this.level = level;
        this.ticksToCheck = ticksToCheck;
    }
    
    public enum BlockCheckType {
        TREE,
        MUSHROOM
    }
}
