import { BlockVolume, world } from '@minecraft/server';
import { sector } from './originRules.js';
import { center, move, radius, sites, floorY, candidate } from './caseRules.js';

const tiles=['prismarine','oxidized_copper','amethyst_block','crying_obsidian','gilded_blackstone'].map(n=>'minecraft:'+n);
const soil=['grass_block','dirt','podzol','coarse_dirt','gravel','stone','granite','diorite','andesite','deepslate','tuff'];
const rock=[...soil,'air','iron_ore','copper_ore','coal_ore','redstone_ore',
    'deepslate_iron_ore','deepslate_copper_ore','deepslate_coal_ore','deepslate_redstone_ore',
    'deepslate_diamond_ore','deepslate_gold_ore','deepslate_lapis_ore','deepslate_emerald_ore'];
const crowns=['air','short_grass','tall_grass','fern','large_fern','vine','snow_layer','dandelion','poppy',
    'brown_mushroom','red_mushroom','lily_of_the_valley','azure_bluet','oxeye_daisy','allium','cornflower',
    ...['oak','birch','spruce','dark_oak','cherry'].flatMap(n=>[n+'_leaves',n+'_log'])];
const only=names=>({excludeTypes:names.map(k=>'minecraft:'+k)});
const ground=only(soil), canopy=only(crowns), surface=only([...soil,...crowns]), below=only(rock);

/** @param {import('@minecraft/server').Dimension} dim */
export function identify(dim,o) {
    if (dim.id!=='minecraft:overworld' || o.y<dim.heightRange.min || o.y>=dim.heightRange.max ||
        !dim.isChunkLoaded(o) || dim.getBlock(o)?.typeId!=='minecraft:chiseled_polished_blackstone') return -1;
    return tiles.indexOf(dim.getBlock(move(o,1,0,0))?.typeId);
}

/** @param {import('@minecraft/server').Dimension} dim */
export function placeSite(dim,o,site) {
    const r=radius[site], h=[7,8,6,7,9][site];
    const zone=(a,b)=>new BlockVolume(move(o,-r,a,-r),move(o,r,b,r));
    if (!dim.isChunkLoaded(o) || o.y<dim.heightRange.min+2 || o.y+h>=dim.heightRange.max) return false;
    if (site<2) {
        if (dim.containsBlock(zone(-2,-2),ground) || dim.containsBlock(zone(-1,1),surface)
            || dim.containsBlock(zone(2,h),canopy)) return false;
    } else if (dim.containsBlock(zone(0,h),below)) return false;
    if (dim.getPlayers({location:move(o,0,3,0),maxDistance:12}).length) return false;
    if (site<2) dim.fillBlocks(zone(-1,-1),'minecraft:mossy_cobblestone',{blockFilter:{includeTypes:['minecraft:air']}});
    world.structureManager.place('thexerex:'+sites[site],dim,move(o,-r,0,-r));
    const sign=dim.getBlock(move(o,1,1,-2))?.getComponent('minecraft:sign');
    if (sign) {
        sign.setText('--- 028 ---\n'+['001 / 6','007 / 3','021 / 9','III  I  II','E → W → 0'][site]+'\n↓');
        sign.setWaxed(true);
    }
    return true;
}

// A native feature replaces exactly one stone in a newly generated chunk. Restoring
// it before evaluation prevents retries and double placement by nearby players.
/** @param {import('@minecraft/server').Dimension} dim */
export function survey(dim,at,rate) {
    if (dim.id!=='minecraft:overworld') return;
    const home=center(at,42);
    for (let dx=-3;dx<=3;dx++) for (let dz=-3;dz<=3;dz++) {
        const o=move(home,dx*16,0,dz*16);
        if (!dim.isChunkLoaded(o)) continue;
        const marker=dim.getBlock(o);
        if (marker?.typeId!=='thexerex:strata') continue;
        marker.setType('minecraft:stone');
        if (rate>0 && sector(o)) {
            placeSite(dim,move(o,0,floorY[4]-42,0),4);
            return;
        }
        const roll=Math.random()*6;
        if (roll>=.426*rate) continue;
        const top=dim.getTopmostBlock(o);
        if (!top) continue;
        const site=candidate(roll,rate,dim.getBiome(top.location).id.includes('forest'));
        if (site<0) continue;
        if (site>=2) o.y=floorY[site];
        else {
            o.y=top.y;
            for (let n=0;n<20 && o.y>61 && !soil.includes(dim.getBlock(o)?.typeId.slice(10));n++) o.y--;
            if (o.y<62 || o.y>280 || !soil.includes(dim.getBlock(o)?.typeId.slice(10))) continue;
        }
        // One whole footprint at most per survey.
        placeSite(dim,o,site);
        return;
    }
}

/** @param {import('@minecraft/server').Dimension} dim */
export function door(dim,at,kind) {
    const b=dim.getBlock(at);
    if (b?.typeId!=='minecraft:'+kind || b.permutation.getState('open_bit')) return;
    b.setPermutation(b.permutation.withState('open_bit',true));
}
