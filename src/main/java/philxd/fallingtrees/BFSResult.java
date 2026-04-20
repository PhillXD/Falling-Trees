package philxd.fallingtrees;

import net.minecraft.core.BlockPos;

import java.util.List;

public class BFSResult {
    List<BlockPos> poses;
    BlockPos Min;
    BlockPos Max;
    
    BFSResult(List<BlockPos> poses, BlockPos min, BlockPos max) {
        this.poses = poses;
        this.Min = min;
        this.Max = max;
    }
}
