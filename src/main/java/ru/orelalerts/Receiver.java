package ru.orelalerts;

import java.util.function.BiConsumer;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

final class Receiver extends Block {
    static final IntegerProperty MODE = IntegerProperty.create("mode",0,2);
    static final IntegerProperty TEST = IntegerProperty.create("test",0,5);
    static final BooleanProperty POWER = BlockStateProperties.POWERED;
    static final BooleanProperty INVERT = BooleanProperty.create("inverted");
    static final BooleanProperty ONLINE = BooleanProperty.create("online");
    static BiConsumer<BlockPos,BlockState> open;

    Receiver() {
        super(Properties.of().strength(2).sound(SoundType.METAL).lightLevel(s -> active(s) ? 7 : 0));
        registerDefaultState(defaultBlockState().setValue(MODE,0).setValue(TEST,0)
            .setValue(POWER,false).setValue(INVERT,false).setValue(ONLINE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(MODE,TEST,POWER,INVERT,ONLINE);
    }
    static boolean active(BlockState s) { return s.getValue(TEST)>0 || s.getValue(POWER); }
    static BlockState refresh(BlockState s) {
        Signals signals = Monitor.current;
        int mode = s.getValue(MODE);
        boolean known = switch(mode) {
            case 1 -> signals.drone() >= 0;
            case 2 -> signals.missile() >= 0;
            default -> !signals.incomplete();
        };
        return s.setValue(ONLINE,Monitor.online && known)
            .setValue(POWER,signals.output(mode,s.getValue(INVERT),s.getValue(POWER)));
    }
    @Override protected boolean isSignalSource(BlockState s) { return true; }
    @Override protected int getSignal(BlockState s,BlockGetter world,BlockPos pos,Direction face) {
        return active(s) ? 15 : 0;
    }
    @Override protected int getDirectSignal(BlockState s,BlockGetter world,BlockPos pos,Direction face) {
        return getSignal(s,world,pos,face);
    }
    @Override protected void onPlace(BlockState s,Level level,BlockPos pos,BlockState old,boolean moving) {
        if(!level.isClientSide && !old.is(this)) level.scheduleTick(pos,this,1);
    }
    @Override protected void tick(BlockState s,ServerLevel world,BlockPos pos,RandomSource random) {
        var next = refresh(s);
        if(s.getValue(TEST)>0) next = next.setValue(TEST,s.getValue(TEST)-1);
        if(next != s) world.setBlockAndUpdate(pos,next);
        world.scheduleTick(pos,this,20);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(level.isClientSide && open != null) open.accept(pos,s);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
