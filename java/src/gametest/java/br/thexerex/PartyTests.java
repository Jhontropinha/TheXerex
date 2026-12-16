package br.thexerex;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.gametest.*;

@GameTestHolder(TheXerex.ID)
@PrefixGameTestTemplate(false)
public class PartyTests {
    @GameTest(template="room")
    public static void notes(GameTestHelper h) {
        var a=h.makeMockSurvivalPlayer();
        var d=Progress.data(a);
        Investigation.discover(d,1<<5);
        d.putInt("shared028",1<<7);
        for (int i=-128;i<128;i++)
            h.assertTrue(Relay.note(Investigation.bits(a),i)==(i==5?32:0),"forged or forwarded page "+i);
        h.assertTrue((Relay.NOTES & (255<<9))==0,"item or door marked transferable");
        var b=h.makeMockSurvivalPlayer();
        b.load(a.saveWithoutId(new CompoundTag()));
        h.assertTrue(Progress.data(b).getInt("shared028")==128 && Investigation.bits(b)==32,"separate persistence");
        h.assertTrue(Investigation.badges(Investigation.bits(b))==2,"shared advancement");
        h.succeed();
    }

    @GameTest(template="room")
    public static void circuit(GameTestHelper h) {
        var west=new CompoundTag();
        var east=new CompoundTag();
        west.putLong("lab",28); east.putLong("lab",28);
        west.putLong("west",1801); east.putLong("east",1800);
        int a=(1<<10)|(1<<4)|(1<<6),b=(1<<10)|(1<<5)|(1<<12)|(1<<20);
        h.assertTrue((Relay.active(west,28,1,a)|Relay.active(east,28,1,b))==3,"split signal");
        h.assertTrue(!Investigation.ready(a,3) && !Investigation.ready(b,3) && Investigation.ready(a|b,3),"pooled proof");
        h.assertTrue(Relay.active(east,28,1800,b)==0 && Relay.active(west,30,1,a)==0,"expired or remote");
        h.assertTrue(Relay.active(west,28,1,1<<4)==0,"missing detector");
        west.putLong("east",1801);
        h.assertTrue(Relay.active(west,28,1700,a|b)==3,"solo route");
        h.succeed();
    }

    @GameTest(template="room")
    public static void requests(GameTestHelper h) {
        var b=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            for (var request:List.of(new Investigation.Request(3,new BlockPos(-42,-28,17),"174"),
                    new Investigation.Request(-4,BlockPos.ZERO,"20"),new Investigation.Request(-5,BlockPos.ZERO,""))) {
                b.clear();
                request.encode(b);
                h.assertTrue(request.equals(Investigation.Request.decode(b)),"wire roundtrip");
            }
            for (var request:List.of(new Investigation.Request(1,BlockPos.ZERO,"741"),
                    new Investigation.Request(3,BlockPos.ZERO,"1a4"),new Investigation.Request(-5,BlockPos.ZERO,"0"),
                    new Investigation.Request(-4,new BlockPos(1,2,3),"10"))) {
                b.clear();
                request.encode(b);
                h.assertTrue(Investigation.Request.decode(b).action()==0,"invalid request");
            }
            for (int length=0;length<40;length++) {
                b.clear();
                b.writeZero(length);
                h.assertTrue(Investigation.Request.decode(b).action()==0,"bad frame");
            }
        } finally { b.release(); }
        h.succeed();
    }

    private static ServerPlayer connect(GameTestHelper h,int x,String name) {
        var level=h.getLevel();
        var player=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),name));
        player.connection=new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),player);
        var at=h.absolutePos(new BlockPos(x,1,1));
        player.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        level.addNewPlayer(player);
        return player;
    }

    @GameTest(template="room")
    public static void listeners(GameTestHelper h) {
        var a=connect(h,1,"North028");
        var b=connect(h,3,"South028");
        try {
            var data=Progress.data(a);
            data.putDouble("lived",96000);
            Investigation.discover(data,(1<<4)|(1<<12));
            h.assertTrue(Party.near(a,12).contains(b) && Party.day(a)==5 && Party.day(b)==1,"native IDs or stages");
            long now=h.getLevel().getGameTime();
            Relay.share(a,4,now);
            h.assertTrue(Relay.notes(b)==0,"unsolicited notes");
            Investigation.request(b,new Investigation.Request(Investigation.LISTEN,BlockPos.ZERO,""));
            Relay.share(a,12,now+60);
            Relay.share(a,4,now+60);
            h.assertTrue(Relay.notes(b)==16 && Investigation.bits(b)==0 && b.getInventory().isEmpty(),"grant by sharing");
            b.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            var point=new BlockPos(3,1,4);
            h.setBlock(point.below(),net.minecraft.world.level.block.Blocks.STONE);
            var v=Visitor.group(List.of(a,b),3,Cue.WATCHER,h.absolutePos(point),b);
            h.assertTrue(v!=null,"imitation missing");
            try {
                h.assertTrue(v.xerex() && v.copyId()==b.getId() && v.getItemBySlot(EquipmentSlot.CHEST).isEmpty(),"physical copy");
            } finally { v.discard(); }
            b.getPersistentData().put(Recording.ACTIVE,new CompoundTag());
            Party.clear(b);
            h.assertTrue(!b.getPersistentData().contains(Recording.ACTIVE) && !Party.session(b).contains("listen")
                    && Relay.notes(b)==16 && Party.day(b)==1,"reconnect cleanup");
            b.setHealth(0);
            h.assertTrue(!Party.available(b) && !Party.near(a,12).contains(b),"dead listener");
        } finally {
            h.getLevel().removePlayerImmediately(a,Entity.RemovalReason.DISCARDED);
            h.getLevel().removePlayerImmediately(b,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }
}
