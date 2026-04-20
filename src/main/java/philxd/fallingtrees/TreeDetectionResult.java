package philxd.fallingtrees;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;

import java.util.List;

public class TreeDetectionResult {
    ServerSubLevel subLevel;
    List<BlockPos> logs;
    
    TreeDetectionResult(ServerSubLevel subLevel, List<BlockPos> logs) {
        this.subLevel = subLevel;
        this.logs = logs;
    }
}
