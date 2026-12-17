package br.thexerex;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

final class Ruins extends Feature<NoneFeatureConfiguration> {
    static final String[] NAMES = {"cabin","observer","facility","laboratory","origins"};
    static final int[] RADII = {4,6,7,7,7};
    static final Block[] TILES = {Blocks.PRISMARINE,Blocks.OXIDIZED_COPPER,Blocks.AMETHYST_BLOCK,Blocks.CRYING_OBSIDIAN,Blocks.GILDED_BLACKSTONE};
    static final int[] DEPTH = {0,0,24,-28,-48};

    Ruins() { super(NoneFeatureConfiguration.CODEC); }

    static BlockPos center(BlockPos pos, int y) {
        return new BlockPos((pos.getX() & ~15)+8,y,(pos.getZ() & ~15)+8);
    }

    static int identify(Level level, BlockPos o) {
        if (level.dimension()!=Level.OVERWORLD || !level.hasChunkAt(o) ||
                !level.getBlockState(o).is(Blocks.CHISELED_POLISHED_BLACKSTONE)) return -1;
        var tile=level.getBlockState(o.east());
        for (int i=0;i<TILES.length;i++) if (tile.is(TILES[i])) return i;
        return -1;
    }

    static boolean sector(BlockPos pos) {
        return Math.floorMod(pos.getX(),640)==328 && Math.floorMod(pos.getZ(),640)==328;
    }

    static int candidate(double roll, double rate, boolean forest) {
        if (rate<=0) return -1;
        double n=roll/rate;
        if (n<.0016) return 3;
        if (n<.016) return 2;
        return n<(forest ? .071 : .038) ? (forest?0:1) : -1;
    }

    static boolean natural(BlockState state, boolean surface) {
        if (state.hasBlockEntity() || !state.getFluidState().isEmpty()) return false;
        if (state.isAir() || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.PODZOL) || state.is(Blocks.TUFF)) return true;
        if (!surface) return state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES) || state.is(BlockTags.REDSTONE_ORES)
                || state.is(Blocks.DEEPSLATE_DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)
                || state.is(Blocks.DEEPSLATE_LAPIS_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE);
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.FLOWERS)
                || state.is(Blocks.GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN) || state.is(Blocks.SNOW) || state.is(Blocks.VINE);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level=ctx.level();
        if (level.getLevel().dimension()!=Level.OVERWORLD) return false;
        var pos=center(ctx.origin(),42);
        double roll=ctx.random().nextDouble(), rate=Settings.STRUCTURES.get();
        boolean complex=sector(pos);
        if (rate<=0 || !complex && roll>=.071*rate) return false;
        // Query the region's existing references, never load neighbors on a worldgen thread.
        if (!level.getChunk(pos).getAllReferences().isEmpty()) return false;
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ())-1;
        boolean forest=level.getBiome(pos.atY(y)).is(BiomeTags.IS_FOREST);
        int site=complex?4:candidate(roll,rate,forest);
        if (site<0) return false;
        boolean surface=site<2;
        if (!surface) y=DEPTH[site];
        else {
            while (y>61 && level.getBlockState(pos.atY(y)).is(BlockTags.LOGS)) y--;
            if (y<62 || y>280 || !level.getBlockState(pos.atY(y)).is(BlockTags.DIRT)) return false;
        }
        var tpl=level.getLevel().getStructureManager().getOrCreate(TheXerex.id(NAMES[site]));
        int r=RADII[site], height=tpl.getSize().getY();
        if (tpl.getSize().getX()!=r*2+1 || tpl.getSize().getZ()!=r*2+1 || height<6 || height>10) return false;
        BlockPos origin=pos.atY(y).offset(-r,0,-r);
        for (int x=0;x<=r*2;x++) for (int z=0;z<=r*2;z++) {
            for (int dy=surface?-2:0;dy<height;dy++) {
                BlockState s=level.getBlockState(origin.offset(x,dy,z));
                if (!natural(s,surface) || surface && (dy==-2 && !s.isSolid()
                        || dy>=2 && s.isSolid() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES))) return false;
            }
        }
        if (surface) for (int x=0;x<=r*2;x++) for (int z=0;z<=r*2;z++) {
            BlockPos base=origin.offset(x,-1,z);
            if (!level.getBlockState(base).isSolid()) level.setBlock(base,Blocks.MOSSY_COBBLESTONE.defaultBlockState(),2);
        }
        return tpl.placeInWorld(level,origin,origin,new StructurePlaceSettings().setKnownShape(true)
                .setIgnoreEntities(true),ctx.random(),2);
    }
}
