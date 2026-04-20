package philxd.fallingtrees;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3d;

public class ImpulseData {
    ServerSubLevel subLevelToImpulse;
    Vector3d linearImpulse;
    Vector3d angularImpulse;
    int ticksToImpults = 1;
    
    ImpulseData(ServerSubLevel subLevelToImpulse, Vector3d linearImpulse, Vector3d angularImpulse) {
        this.subLevelToImpulse = subLevelToImpulse;
        this.linearImpulse = linearImpulse;
        this.angularImpulse = angularImpulse;
    }
}
