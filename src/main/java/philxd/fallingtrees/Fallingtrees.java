package philxd.fallingtrees;


import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;


import java.util.ArrayList;
import java.util.List;


@Mod(Fallingtrees.MODID)
public class Fallingtrees {
    public static final String MODID = "fallingtrees";

    
    public static List<ImpulseData> pendingImpulses = new ArrayList<>();
    
    public Fallingtrees(IEventBus modEventBus, ModContainer modContainer) {
        //NeoForge.EVENT_BUS.register(this);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    /*
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
    }
    */
    
    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.GAME)
    public static class BlockEventHandler {

        @SubscribeEvent
        public static void onBlockBreak(BlockEvent.BreakEvent event) {
            BlockState state = event.getLevel().getBlockState(event.getPos().above());
            if (state.is(BlockTags.LOGS)) {
                BreakingBlockHandler.handleBreakingBlock(event);
            }
        }

        @SubscribeEvent
        public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
            List<BlockPos> validBlocks = new ArrayList<>(event.getAffectedBlocks());
            validBlocks.removeIf(blockPos -> {
                BlockState state = event.getLevel().getBlockState(blockPos.above());
                BlockState ownState = event.getLevel().getBlockState(blockPos);
                return !(state.is(BlockTags.LOGS) || ownState.is(BlockTags.LOGS));
            });
            
            BreakingBlockHandler.handleExplosion(event.getLevel(), validBlocks, event.getExplosion().center());
        }
        
        @SubscribeEvent
        public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
            BlockState state = event.getEntity().level().getBlockState(event.getPos().above());
            if (state.is(BlockTags.LOGS)) {
                BreakingBlockHandler.handleLivingBreakingBlock(event);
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
            pendingImpulses.removeIf(sub -> sub.ticksToImpults-- <= 0);
        }
    }
}
