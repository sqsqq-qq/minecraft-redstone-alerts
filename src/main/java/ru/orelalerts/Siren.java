package ru.orelalerts;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Siren extends Block {
    static final int RANGE = 512;
    static final net.minecraft.world.level.block.state.properties.IntegerProperty RANGE_STEP =
        net.minecraft.world.level.block.state.properties.IntegerProperty.create("range_step",8,64);
    static final net.minecraft.world.level.block.state.properties.IntegerProperty GAIN =
        net.minecraft.world.level.block.state.properties.IntegerProperty.create("gain",0,20);
    static java.util.function.Consumer<Pulse> play;
    static java.util.function.BiConsumer<BlockPos,BlockState> open;
    record Pulse(BlockPos pos,int step,int gain) implements CustomPacketPayload {
        static final Type<Pulse> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("orelalerts","pulse"));
        public Type<Pulse> type() { return TYPE; }
    }
    static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(Registries.SOUND_EVENT,"orelalerts");
    static final java.util.function.Supplier<SoundEvent> TONE =
        SOUNDS.register("siren", id -> SoundEvent.createFixedRangeEvent(id,RANGE));

    Siren() {
        super(Properties.of().noOcclusion().strength(3).sound(SoundType.METAL)
            .lightLevel(s -> s.getValue(BlockStateProperties.POWERED) ? 10 : 0));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.POWERED,false)
            .setValue(RANGE_STEP,32).setValue(GAIN,11));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(BlockStateProperties.POWERED,RANGE_STEP,GAIN);
    }
    @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,
            net.minecraft.world.entity.player.Player player,net.minecraft.world.phys.BlockHitResult hit) {
        if(level.isClientSide && open!=null) open.accept(pos,s);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected void onPlace(BlockState s, Level world, BlockPos pos, BlockState old, boolean moving) {
        if(!old.is(this) && world instanceof ServerLevel server) {
            SirenChunks.track(server,pos,s);
            world.scheduleTick(pos,this,1);
        }
    }
    @Override protected void onRemove(BlockState s, Level world, BlockPos pos, BlockState next, boolean moving) {
        if(!next.is(this) && world instanceof ServerLevel server) SirenChunks.track(server,pos,next);
        super.onRemove(s,world,pos,next,moving);
    }
    @Override protected void neighborChanged(BlockState s, Level world, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if(world instanceof ServerLevel server) update(s,server,pos,false);
    }
    @Override protected void tick(BlockState s, ServerLevel world, BlockPos pos, RandomSource random) {
        update(s,world,pos,true);
    }
    private void update(BlockState s,ServerLevel world,BlockPos pos,boolean pulse) {
        boolean powered=world.hasNeighborSignal(pos);
        if(powered!=s.getValue(BlockStateProperties.POWERED))
            world.setBlockAndUpdate(pos,s.setValue(BlockStateProperties.POWERED,powered));
        if(!powered) return;
        if(!pulse && s.getValue(BlockStateProperties.POWERED)) return;
        int step=s.getValue(RANGE_STEP), gain=s.getValue(GAIN);
        if(gain>0) PacketDistributor.sendToPlayersNear(world,null,pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5,
            step*8,new Pulse(pos,step,gain));
        world.scheduleTick(pos,this,20);
    }
}
