package br.thexerex;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;
import static br.thexerex.OriginRules.*;

@GameTestHolder(TheXerex.ID)
@PrefixGameTestTemplate(false)
public class OriginTests {
    @GameTest(template="room")
    public static void tenShifts(GameTestHelper h) {
        var tag=new CompoundTag();
        for (int i=1;i<=10;i++) {
            tag.putDouble("lived",(i-1)*24000);
            tag.remove("clock");
            int day=Progress.advance(tag,i*120000L,1,false,false);
            h.assertTrue(day==i && tag.getDouble("lived")==20+(i-1)*24000,"offline clock");
            h.assertTrue(Integer.bitCount(chapters(day))==Math.max(0,i-5),"chapter "+i);
        }
        h.assertTrue(chapters(300)==31 && hint(10,0)==2,"catch-up");
        h.succeed();
    }

    @GameTest(template="room")
    public static void oldArchive(GameTestHelper h) {
        var a=h.makeMockSurvivalPlayer();
        var data=Progress.data(a);
        data.putInt("case028",0x1fffff);
        data.putInt("shared028",16);
        data.putDouble("lived",176000);
        h.assertTrue(Origins.pages(a)==0 && Investigation.bits(a)==0x1fffff,"legacy bank");
        data.putInt(Origins.PAGES,0xffffff);
        data.putInt(Origins.CHOICE,5);
        data.putInt(Origins.HISTORY,0x5695);
        data.putInt(Origins.LAST,4);
        var b=h.makeMockSurvivalPlayer();
        b.load(a.saveWithoutId(new CompoundTag()));
        h.assertTrue(Origins.pages(b)==0xffffff && Investigation.bits(b)==0x1fffff && Progress.data(b).getInt("shared028")==16,"45 discoveries");
        h.assertTrue(Progress.data(b).getInt(Origins.HISTORY)==0x5695 && Origins.choices(b)==5 && Party.day(b)==8,"record lost");
        h.assertTrue(badges(Investigation.bits(b),Origins.pages(b))==2047,"missing badge");
        h.assertTrue(!Investigation.has(badges(0,0xffffff),1),"borrowed pages counted");
        h.succeed();
    }

    @GameTest(template="room")
    public static void spiral(GameTestHelper h) {
        for (int x:new int[]{-99999,-8,0,641,20000}) {
            var seen=new java.util.HashSet<BlockPos>();
            for (int i=0;i<25;i++) {
                var p=sector(new BlockPos(x,20,-x),i);
                h.assertTrue(seen.add(p) && Ruins.sector(p) && p.getY()==Ruins.DEPTH[4],"invalid candidate "+p);
                h.assertTrue(Ruins.center(p.offset(7,0,-7),p.getY()).equals(p),"chunk boundary");
            }
        }
        h.succeed();
    }

    @GameTest(template="room")
    public static void deepRock(GameTestHelper h) {
        for (var ore:java.util.List.of(Blocks.DEEPSLATE_GOLD_ORE,Blocks.DEEPSLATE_DIAMOND_ORE,
                Blocks.DEEPSLATE_LAPIS_ORE,Blocks.DEEPSLATE_EMERALD_ORE))
            h.assertTrue(Ruins.natural(ore.defaultBlockState(),false) && !Ruins.natural(ore.defaultBlockState(),true),"deep ore");
        for (var keep:java.util.List.of(Blocks.CHEST,Blocks.BEDROCK,Blocks.WATER,Blocks.LAVA,
                Blocks.DIAMOND_BLOCK,Blocks.RAIL,Blocks.SPAWNER,Blocks.DEEPSLATE_TILES,Blocks.SCULK_SHRIEKER))
            h.assertTrue(!Ruins.natural(keep.defaultBlockState(),false),"protected "+keep);
        h.succeed();
    }

    @GameTest(template="room")
    public static void complex(GameTestHelper h) {
        var level=h.getLevel();
        var settings=new StructurePlaceSettings();
        var tpl=level.getStructureManager().get(TheXerex.id("origins")).orElseThrow();
        h.assertTrue(tpl.getSize().equals(new net.minecraft.core.Vec3i(15,10,15)),"footprint");
        for (var s:Origins.STATIONS)
            h.assertTrue(tpl.filterBlocks(BlockPos.ZERO,settings,s.block()).stream().anyMatch(b->
                    b.pos().equals(new BlockPos(7+s.x(),1,7+s.z()))),"missing station "+s);
        var lab=level.getStructureManager().get(TheXerex.id("laboratory")).orElseThrow();
        h.assertTrue(lab.filterBlocks(BlockPos.ZERO,settings,Blocks.CAULDRON)
                .stream().anyMatch(b->b.pos().equals(new BlockPos(2,1,6))),"lab compatibility");
        for (String key:ITEMS) h.assertTrue(ForgeRegistries.ITEMS.containsKey(TheXerex.id(key)),key);
        for (String key:SOUNDS) h.assertTrue(ForgeRegistries.SOUND_EVENTS.containsKey(TheXerex.id("origin_"+key)),key);
        for (String key:GOALS) h.assertTrue(level.getServer().getAdvancements().getAdvancement(TheXerex.id(key))!=null,key);
        h.succeed();
    }

    @GameTest(template="room")
    public static void decisions(GameTestHelper h) {
        int all=0xffffff,history=0;
        for (int i=0;i<16;i++) {
            h.assertTrue(!ready(9,all,i) && !allowed(all^512,i,2),"early or missing key");
            h.assertTrue(allowed(all,i,0)==(i==5) && allowed(all,i,3)==(i==5),"decision gate");
            h.assertTrue(!allowed(all^(1<<14),i,1) && !allowed(all,i,4),"no seal");
        }
        for (int i:new int[]{5,6,7,15,16}) h.assertTrue(!allowed(all^(1<<i),5,3),"missing negative "+i);
        int c=choose(choose(0,EAST,1),WEST,1);
        for (int i=0;i<4;i++) {
            h.assertTrue(allowed(all,c,i),"no path "+i);
            history=OriginRules.log(history,i,c);
        }
        h.assertTrue(OriginRules.log(history,1,10)==0x55a5 && choose(5,WEST,3)==5,"replay overwrote history");
        h.assertTrue(Origins.weight(3)>Origins.weight(2) && Origins.weight(1)<Origins.weight(2),"aftermath");
        h.succeed();
    }

    @GameTest(template="room")
    public static void returnCircuit(GameTestHelper h) {
        var run=new CompoundTag();
        run.putInt("power",4);
        h.assertTrue(!Trial.advance(run,1),"incorrect order");
        run.putInt("power",4);
        for (int i=0;i<3;i++) h.assertTrue(Trial.advance(run,i),"charge");
        h.assertTrue(run.getInt("power")==1 && !Trial.advance(run,2),"reused charge");
        h.assertTrue(Trial.divert(run,100) && !Trial.divert(run,102) && run.getLong("divert")==280,"spent twice");
        run.putLong("voteUntil",600);
        run.putInt("vote",3);
        h.assertTrue(Trial.agrees(run,599,3) && !Trial.agrees(run,600,3) && !Trial.agrees(run,599,0),"stale partner");
        h.succeed();
    }

    @GameTest(template="room")
    public static void promptBounds(GameTestHelper h) {
        for (int bytes=0;bytes<16;bytes++) {
            var buf=new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                buf.writeZero(bytes);
                var r=Origins.Reply.decode(buf);
                h.assertTrue(r.ticket()==0 && (bytes==6 || r.action()>999),"packet length");
            } finally { buf.release(); }
        }
        var p=h.makeMockSurvivalPlayer();
        Party.session(p).put("trial",new CompoundTag());
        Party.session(p).putInt("ticket",27);
        Progress.data(p).putInt(Origins.PAGES,7);
        Party.clear(p);
        h.assertTrue(Party.session(p).isEmpty() && Origins.pages(p)==7,"session survived");
        h.succeed();
    }
}
