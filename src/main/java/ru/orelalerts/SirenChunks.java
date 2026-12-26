package ru.orelalerts;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Dimension-local index. Tickets expire automatically when listeners leave. */
final class SirenChunks extends SavedData {
    private static final TicketType<ChunkPos> ACTIVE = TicketType.create(
        "orelalerts_siren",Comparator.comparingLong(ChunkPos::toLong),60);
    private static final Factory<SirenChunks> FACTORY = new Factory<>(SirenChunks::new,(tag,provider)->{
        var index=new SirenChunks();
        long[] entries=tag.getLongArray("sirens");
        for(int i=0;i+1<entries.length;i+=2)
            index.radii.put(BlockPos.of(entries[i]),(int)entries[i+1]);
        return index;
    });
    private final Map<BlockPos,Integer> radii=new HashMap<>();
    private static SirenChunks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"orelalerts_sirens");
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        long[] entries=new long[radii.size()*2];
        int i=0;
        for(var e:radii.entrySet()) {
            entries[i++]=e.getKey().asLong();
            entries[i++]=e.getValue();
        }
        tag.putLongArray("sirens",entries);
        return tag;
    }
    static void track(ServerLevel level,BlockPos pos,BlockState state) {
        var index=get(level);
        if(state.getBlock() instanceof Siren && state.getValue(Siren.GAIN)>0) {
            int range=state.getValue(Siren.RANGE_STEP)*8;
            if(!Objects.equals(index.radii.put(pos.immutable(),range),range)) index.setDirty();
        } else if(index.radii.remove(pos)!=null) index.setDirty();
    }
    // Older worlds have no index. Only scan sections whose palette contains a siren.
    static void loaded(ChunkEvent.Load event) {
        if(!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var sections=chunk.getSections();
        for(int i=0;i<sections.length;i++) {
            var section=sections[i];
            if(section.hasOnlyAir() || !section.maybeHas(s->s.getBlock() instanceof Siren)) continue;
            int bottom=chunk.getSectionYFromSectionIndex(i)*16;
            for(int y=0;y<16;y++) for(int z=0;z<16;z++) for(int x=0;x<16;x++) {
                var s=section.getBlockState(x,y,z);
                if(s.getBlock() instanceof Siren)
                    track(level,chunk.getPos().getBlockAt(x,bottom+y,z),s);
            }
        }
    }
    static void tick(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level) || level.getGameTime()%20!=0 || level.players().isEmpty()) return;
        var active=new HashSet<ChunkPos>();
        var index=get(level);
        var it=index.radii.entrySet().iterator();
        while(it.hasNext()) {
            var entry=it.next();
            var pos=entry.getKey();
            var cp=new ChunkPos(pos);
            var chunk=level.getChunkSource().getChunkNow(cp.x,cp.z);
            if(chunk!=null && !(chunk.getBlockState(pos).getBlock() instanceof Siren)) {
                it.remove();
                index.setDirty();
                continue;
            }
            for(var player:level.players()) {
                double d=player.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5);
                if(SirenSettings.needsSimulation(entry.getValue(),d)) {
                    active.add(cp);
                    break;
                }
            }
        }
        // Level 31 at the source, 32 (block ticks) in adjacent chunks.
        for(var cp:active) level.getChunkSource().addRegionTicket(ACTIVE,cp,2,cp);
    }
}
