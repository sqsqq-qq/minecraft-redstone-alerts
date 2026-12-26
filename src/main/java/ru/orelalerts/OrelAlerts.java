package ru.orelalerts;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("orelalerts")
public class OrelAlerts {
    public OrelAlerts(IEventBus bus) {
        var blocks = DeferredRegister.createBlocks("orelalerts");
        var items = DeferredRegister.createItems("orelalerts");
        var receiver = blocks.register("receiver", Receiver::new);
        var item = items.registerSimpleBlockItem(receiver);
        var siren = blocks.register("siren", Siren::new);
        var sirenItem = items.registerSimpleBlockItem(siren);
        Siren.SOUNDS.register(bus);
        blocks.register(bus);
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if(event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) event.accept(item.get());
            if(event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) event.accept(sirenItem.get());
        });
        NeoForge.EVENT_BUS.addListener(Monitor::start);
        NeoForge.EVENT_BUS.addListener(Monitor::stop);
        NeoForge.EVENT_BUS.addListener(SirenChunks::tick);
        NeoForge.EVENT_BUS.addListener(SirenChunks::loaded);
        bus.addListener((RegisterPayloadHandlersEvent event) ->
            event.registrar("3").playBidirectional(Siren.Pulse.TYPE,
                StreamCodec.composite(BlockPos.STREAM_CODEC,Siren.Pulse::pos,ByteBufCodecs.VAR_INT,Siren.Pulse::step,
                    ByteBufCodecs.VAR_INT,Siren.Pulse::gain,Siren.Pulse::new),
                (msg,ctx) -> {
                    if(msg.step()<8 || msg.step()>64 || msg.gain()<0 || msg.gain()>20) return;
                    if(ctx.flow().isClientbound()) { Siren.play.accept(msg); return; }
                    var player=ctx.player();
                    var level=player.level();
                    var pos=msg.pos();
                    if(player.isSpectator() || !player.mayBuild() || !player.canInteractWithBlock(pos,0)
                        || !level.mayInteract(player,pos) || !level.hasChunkAt(pos)) return;
                    var state=level.getBlockState(pos);
                    if(state.getBlock() instanceof Siren) {
                        level.setBlockAndUpdate(pos,state.setValue(Siren.RANGE_STEP,msg.step()).setValue(Siren.GAIN,msg.gain()));
                        SirenChunks.track((net.minecraft.server.level.ServerLevel)level,pos,level.getBlockState(pos));
                    }
                })
            .playToServer(Change.TYPE,Change.CODEC,(msg,ctx) -> {
                var player = ctx.player();
                var level = player.level();
                var pos = msg.pos();
                if(player.isSpectator() || !player.mayBuild() || !player.canInteractWithBlock(pos,0)
                    || !level.mayInteract(player,pos) || !level.hasChunkAt(pos)) return;
                var state = level.getBlockState(pos);
                if(!(state.getBlock() instanceof Receiver) || msg.mode < 0 || msg.mode > 2) return;
                var updated = state.setValue(Receiver.MODE,msg.mode).setValue(Receiver.INVERT,msg.invert)
                    .setValue(Receiver.TEST,msg.test ? 5 : 0);
                if(msg.mode != state.getValue(Receiver.MODE)) updated = updated.setValue(Receiver.POWER,false);
                level.setBlockAndUpdate(pos,Receiver.refresh(updated));
            }));
    }
    record Change(BlockPos pos,int mode,boolean invert,boolean test) implements CustomPacketPayload {
        static final Type<Change> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("orelalerts","change"));
        static final StreamCodec<RegistryFriendlyByteBuf,Change> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,Change::pos,ByteBufCodecs.VAR_INT,Change::mode,
            ByteBufCodecs.BOOL,Change::invert,ByteBufCodecs.BOOL,Change::test,Change::new);
        public Type<Change> type() { return TYPE; }
    }
}
