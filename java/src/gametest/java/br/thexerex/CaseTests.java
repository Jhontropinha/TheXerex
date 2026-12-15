package br.thexerex;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.gametest.*;

@GameTestHolder(TheXerex.ID)
@PrefixGameTestTemplate(false)
public class CaseTests {
    @GameTest(template="room")
    public static void archive(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        var data=Progress.data(p);
        data.putDouble("lived",48129);
        int evidence=496 | (1<<12) | (1<<20) | 15;
        h.assertTrue(Investigation.discover(data,evidence)==evidence,"new pages");
        h.assertTrue(Investigation.discover(data,evidence)==0,"duplicate reward");
        var other=h.makeMockSurvivalPlayer();
        h.assertTrue(Investigation.bits(other)==0,"shared a personal clue");
        other.load(p.saveWithoutId(new CompoundTag()));
        int b=Investigation.bits(other);
        h.assertTrue(Progress.data(other).getDouble("lived")==48129 && b==evidence,"save migration");
        h.assertTrue(Investigation.badges(b)==63,"six advancements");
        for (String id:new String[]{"contact","someone","file","who","secret","close"})
            h.assertTrue(h.getLevel().getServer().getAdvancements().getAdvancement(TheXerex.id(id))!=null,id);
        h.succeed();
    }

    @GameTest(template="room")
    public static void locks(GameTestHelper h) {
        int all=(1<<Investigation.ENTRIES)-1;
        for (var item:Investigation.OBJECTS) h.assertTrue(item.isPresent() && item.get().getMaxStackSize()==1,item.getId().toString());
        for (int i=0;i<1000;i++) {
            String code=Integer.toString(i);
            h.assertTrue(Investigation.solves(all,2,code)==(i==639),"facility code");
            h.assertTrue(Investigation.solves(all,3,code)==(i==741),"lab code");
        }
        h.assertTrue(!Investigation.solves(0,2,"639") && !Investigation.solves(all^(1<<12),3,"741"),"missing evidence");
        h.assertTrue(Investigation.ready(1<<9,1) && !Investigation.ready(0,1),"shelf imprint");
        h.succeed();
    }

    @GameTest(template="room")
    public static void terrain(GameTestHelper h) {
        int[] count=new int[4];
        for (int i=0;i<10000;i++) {
            int kind=Ruins.candidate(i*.0001,1,true);
            if (kind>=0) count[kind]++;
            h.assertTrue(Ruins.candidate(i*.0001,0,true)==-1,"frequency zero");
        }
        h.assertTrue(count[0]>count[2] && count[2]>count[3] && count[3]==16,"laboratory rarity");
        for (var block:new Block[]{Blocks.CHEST,Blocks.BRICKS,Blocks.WATER,Blocks.RAIL,Blocks.BEDROCK,Blocks.OAK_PLANKS})
            h.assertTrue(!Ruins.natural(block.defaultBlockState(),true),"protected "+block);
        h.assertTrue(Ruins.center(new BlockPos(-1,5,-16),24).equals(new BlockPos(-8,24,-8)),"negative coordinates");
        h.succeed();
    }

    @GameTest(template="room")
    public static void templates(GameTestHelper h) {
        var level=h.getLevel();
        for (int i=0;i<4;i++) {
            var id=TheXerex.id(Ruins.NAMES[i]);
            var tpl=level.getStructureManager().get(id).orElseThrow();
            int radius=Ruins.RADII[i];
            h.assertTrue(tpl.getSize().getX()==2*radius+1 && tpl.getSize().getZ()==2*radius+1,"bounds "+id);
            var settings=new StructurePlaceSettings();
            var stations=tpl.filterBlocks(BlockPos.ZERO,settings,Blocks.LECTERN);
            h.assertTrue(stations.size()==(i==1 || i==3 ? 2:1),"readers "+id);
            h.assertTrue(tpl.filterBlocks(BlockPos.ZERO,settings,Ruins.TILES[i]).stream()
                    .anyMatch(b -> b.pos().equals(new BlockPos(radius+1,0,radius))),"signature "+id);
            h.assertTrue(tpl.filterBlocks(BlockPos.ZERO,settings,Blocks.OAK_SIGN).get(0).nbt()!=null,"plate "+id);
        }
        var at=h.absolutePos(new BlockPos(3,1,3));
        var lower=Blocks.IRON_DOOR.defaultBlockState();
        level.setBlock(at,lower,2);
        level.setBlock(at.above(),lower.setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),2);
        Investigation.door(level,at,Blocks.IRON_DOOR);
        h.assertTrue(level.getBlockState(at).getValue(DoorBlock.OPEN),"closed gate");
        h.succeed();
    }
}
