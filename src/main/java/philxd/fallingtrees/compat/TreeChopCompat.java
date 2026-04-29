package philxd.fallingtrees.compat;

import ht.treechop.api.ChopEvent;
import net.neoforged.bus.api.SubscribeEvent;
import philxd.fallingtrees.BreakingBlockHandler;

public class TreeChopCompat {
    @SubscribeEvent
    public static void onBeforeFell(ChopEvent.BeforeFellEvent event) {
        BreakingBlockHandler.handleBlockBroken(event.getChoppedBlockPos(),event.getPlayer(), BreakingBlockHandler::TreeDetection);
        event.setCanceled(true);
    }
}
