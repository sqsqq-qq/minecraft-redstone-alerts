package ru.orelalerts;

import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class SirenLoop extends AbstractTickableSoundInstance {
    private static final HashMap<BlockPos,SirenLoop> loops = new HashMap<>();
    private final BlockPos pos;
    private int pulseAge;
    private final java.lang.ref.WeakReference<ClientLevel> level;

    private int range,gain;
    private SirenLoop(ClientLevel world, BlockPos pos,int step,int gain) {
        super(Siren.TONE.get(),SoundSource.BLOCKS,RandomSource.create());
        this.level=new java.lang.ref.WeakReference<>(world);
        this.pos=pos;
        x=pos.getX()+0.5;
        y=pos.getY()+0.5;
        z=pos.getZ()+0.5;
        this.range=step*8;
        this.gain=gain;
        attenuation=net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE;
        volume=gain/20f;
        looping=true;
    }

    static void start(Siren.Pulse msg) {
        var pos=msg.pos();
        var client=Minecraft.getInstance();
        if(client.level==null) return;
        var manager=client.getSoundManager();
        loops.values().removeIf(sound -> sound.level.get()!=client.level || !manager.isActive(sound));
        var existing=loops.get(pos);
        if(existing!=null) {
            existing.pulseAge=0;
            existing.range=msg.step()*8;
            existing.gain=msg.gain();
            return;
        }
        var sound=new SirenLoop(client.level,pos,msg.step(),msg.gain());
        sound.tick();
        if(sound.isStopped()) return;
        loops.put(pos,sound);
        manager.play(sound);
    }

    @Override public void tick() {
        var client=Minecraft.getInstance();
        var world=level.get();
        if(world!=null && client.level==world && client.player!=null && ++pulseAge<=60) {
            if(world.hasChunkAt(pos)) {
                var state=world.getBlockState(pos);
                if(state.getBlock() instanceof Siren && state.getValue(BlockStateProperties.POWERED)) {
                    range=state.getValue(Siren.RANGE_STEP)*8;
                    gain=state.getValue(Siren.GAIN);
                } else gain=0;
            }
            double distance=Math.sqrt(client.player.distanceToSqr(x,y,z));
            volume=SirenSettings.volume(range,gain,distance);
            if(volume>0) return;
        }
        loops.remove(pos,this);
        stop();
    }
}
