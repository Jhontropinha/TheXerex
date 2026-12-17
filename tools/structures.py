"""Build matching, single-chunk NBT and MCSTRUCTURE rooms without third-party tooling."""
import gzip
import json
from pathlib import Path
import struct
import sys
import textwrap

root = Path(__file__).resolve().parents[1]
java = root / 'java/src/main/resources/data/thexerex'
bed = root / 'bedrock/behavior_pack'
sites = ('cabin', 'observer', 'facility', 'laboratory', 'origins')
tiles = ('prismarine', 'oxidized_copper', 'amethyst_block', 'crying_obsidian', 'gilded_blackstone')
plates = ('001 / 6', '007 / 3', '021 / 9', 'III  I  II', 'E → W → 0')


def save(file, data):
    if '--check' in sys.argv:
        previous = file.read_bytes()
        if file.suffix == '.nbt':
            assert gzip.decompress(previous) == gzip.decompress(data), file
        else:
            assert previous == data, file
    else:
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(data)


# Only the five NBT types used by the two structure formats.
def encode(root_tag, order):
    def number(fmt, n):
        return struct.pack(order + fmt, n)

    def string(text):
        b = text.encode()
        return number('H', len(b)) + b

    def tag(value):
        return {bool: 1, int: 3, str: 8, list: 9, dict: 10}[type(value)]

    def payload(value):
        if isinstance(value, dict):
            return b''.join(bytes([tag(v)]) + string(k) + payload(v) for k, v in value.items()) + b'\0'
        if isinstance(value, list):
            return bytes([tag(value[0]) if value else 0]) + number('i', len(value)) + b''.join(map(payload, value))
        if isinstance(value, str):
            return string(value)
        return number('b' if isinstance(value, bool) else 'i', value)

    return b'\x0a\0\0' + payload(root_tag)


def complex_layout():
    # One 15 x 10 x 15 vault. Coordinates are shared with the server-side station checks.
    grid = {}
    def put(x,y,z,name):
        assert max(abs(x),abs(z)) <= 7 and 0 <= y <= 9
        grid[x+7,y,z+7] = name

    def gate(x,z,kind):
        for y,half in enumerate(('lower','upper'),1):
            put(x,y,z,kind+'_'+half)

    for x in range(-7,8):
        for z in range(-7,8):
            boundary = max(abs(x),abs(z)) == 7
            aisle = abs(x) < 3 or z in (-5,0,5)
            floor = 'polished_blackstone' if aisle else 'deepslate_tiles'
            if abs(x)==2 or (z in (-3,3) and abs(x)>2):
                floor='oxidized_cut_copper'
            put(x,0,z,floor)
            put(x,9,z,'polished_blackstone_bricks')
            for y in range(1,9):
                if boundary:
                    put(x,y,z,'polished_basalt' if (x+z)%3 else 'deepslate_tiles')
                elif abs(x)==3 and z not in (-5,0,5) or z==3 or z==-3 and abs(x)>2:
                    glass = y in (2,3) and (abs(x)==3 or z==-3)
                    put(x,y,z,'tinted_glass' if glass else 'polished_blackstone_bricks')
                elif y==8 and (z%3==0 or abs(x)==2):
                    put(x,y,z,'cut_copper')
                elif y==6 and abs(x)>3:
                    put(x,y,z,'deepslate_tiles')
    gate(0,-7,'spruce_door')
    for x in (-5,0):
        gate(x,3,'iron_door')
    for y in (1,2):
        put(5,y,3,'air')
    # Behind the archive door there is no alternate opening from the core side.
    for y in range(1,9):
        put(-3,y,5,'tinted_glass' if y in (2,3) else 'polished_blackstone_bricks')
        put(3,y,5,'iron_bars')
    for x in (-5,5):
        for z in (-5,0,5):
            put(x,5,z,'sea_lantern')
            put(x,4,z,'iron_bars')
            put(x+(1 if x>0 else -1),1,z,'bookshelf')
        put(x,1,-5,'lectern')
        put(x,1,0,'cartography_table')
        put(x,1,-2,'lodestone')
        put(x,2,-2,'lightning_rod')
        put(x,1,1,'redstone_lamp')
        put(x,2,1,'iron_bars')
        put(x,1,-6,'soul_sand')
        for y in (2,3,4):
            put(x,y,-6,'orange_stained_glass' if x<0 else 'red_stained_glass')
        put(x,1,5,'lectern' if x<0 else 'smithing_table')
        put(x,1,6,'bookshelf')
    for z in (-5,0,5):
        put(0,7,z,'chain')
        put(0,6,z,'sea_lantern')
    for x in (-2,2):
        for z in (-6,-2,2,4,6):
            for y in range(1,8):
                put(x,y,z,'crying_obsidian' if (y+z+x)%4 else 'sea_lantern')
    for x in (-1,1):
        for y in range(2,6):
            put(x,y,6,'red_stained_glass')
        put(x,1,6,'black_concrete')
    put(0,0,0,'chiseled_polished_blackstone')
    put(1,0,0,tiles[4])
    put(0,1,-5,'lectern')
    put(1,1,-2,'oak_sign')
    put(0,1,-3,'amethyst_block')
    put(0,1,1,'cartography_table')
    put(0,1,5,'lodestone')
    put(0,2,5,'crying_obsidian')
    put(0,3,5,'end_rod')
    return [15,10,15],grid


def design(i):
    if i == 4:
        return complex_layout()
    r = (4, 6, 7, 7)[i]
    height = (7, 8, 6, 7)[i]
    underground = i >= 2
    grid = {}

    def put(x, y, z, block):
        assert -r <= x <= r and -r <= z <= r and 0 <= y <= height
        grid[x+r, y, z+r] = block

    def wall(x, z, material):
        for y in range(1, height if underground else 5):
            put(x, y, z, material)

    def door(x, z, kind):
        put(x, 1, z, kind + '_lower')
        put(x, 2, z, kind + '_upper')

    material = ('spruce_planks', 'dark_oak_planks', 'stone_bricks', 'deepslate_tiles')[i]
    strip = ('spruce_log', 'dark_oak_log', 'polished_andesite', 'polished_basalt')[i]
    for x in range(-r, r+1):
        for z in range(-r, r+1):
            edge = max(abs(x), abs(z)) == r
            joint = min(abs(x), abs(z)) in (r, 2)
            floor = ('spruce_planks', 'birch_planks', 'polished_andesite', 'polished_deepslate')[i]
            put(x, 0, z, 'mossy_cobblestone' if edge and not underground else floor)
            if edge:
                wall(x, z, strip if joint else material)
                if not underground and not joint and abs(x+z) % 3:
                    for y in (2, 3):
                        put(x, y, z, 'glass' if i else 'gray_stained_glass')
                if underground and (3*x+z) % 5 == 0:
                    put(x, 2, z, 'cracked_stone_bricks')
            if underground:
                put(x, height, z, 'smooth_stone' if i == 2 else 'polished_blackstone')
                if abs(x) == 3 or (z == -3 and abs(x) >= 3):
                    wall(x, z, strip if z % 3 == 0 else material)
                    if z in (-5, 0, 5):
                        put(x, 1, z, 'air')
                        put(x, 2, z, 'air')
                    elif z in (1, -1):
                        put(x, 2, z, 'tinted_glass')
                if abs(x) < 2 and z in (-5, 0, 5):
                    put(x, height-1, z, 'sea_lantern' if not x else 'iron_bars')
            else:
                # Stepped roof with a ridge, exposed beams and an offset chimney.
                top = min(height, 5 + (r-abs(x))//2)
                for y in range(4 if abs(z) == r else top-1, top+1):
                    put(x,y,z,strip if abs(z) == r else 'dark_oak_planks')
    if underground:
        for x in (-5,5):
            for z in (-5, 2, 5):
                put(x,1,z,'smooth_stone')
                put(x,2,z,'brewing_stand' if i == 3 else 'grindstone')
                put(x+(-1 if x<0 else 1),1,z,'bookshelf')
                put(x,3,z,'chain')
            put(x,1,-1,'cauldron')
            put(x,1,0,'redstone_lamp')
            put(x,2,0,'lightning_rod')
        for x in (-2,2):
            for z in (-6,6):
                put(x,1,z,'black_concrete')
                put(x,2,z,'redstone_lamp')
                put(x,3,z,'iron_bars')
        for x in (-1,1):
            put(x,2,-r,'iron_bars')
        if i == 3:
            for x in (-5,5):
                put(x,1,-4,'soul_sand')
                for y in range(2,5):
                    put(x,y,-4,'cyan_stained_glass')
                put(x,5,-4,'sea_lantern')
    else:
        for y in range(1,height+1):
            put(r-1,y,-r+1,'mossy_cobblestone')
        put(r-1,1,-r+1,'furnace')
        for x in (-r+1,r-1):
            put(x,1,1,'bookshelf')
            put(x,1,0,'spruce_planks')
            put(x,2,0,'soul_lantern' if not i else 'lantern')
            put(x,1,-2,'spruce_stairs')
            put(x,1,-1,'crafting_table')
        put(1,1,-r+1,'cobweb')
        if i == 1:
            put(4,1,-4,'cartography_table')
            put(4,2,-4,'lightning_rod')
            for z in range(-4,3):
                put(-4,0,z,'red_terracotta')
            put(-3,0,2,'red_terracotta')
            put(-2,0,2,'red_terracotta')
    door(0,-r,'spruce_door')
    if i in (1,3):
        for x in range(-r+1,r):
            wall(x,3,'bookshelf' if i == 1 else material)
        door(0,3,'iron_door')
        put(0,1,5,'lectern')
        put(-1,1,5,'lantern')
        put(1,1,5,'bookshelf')
        if i == 1:
            put(-2,1,2,'bookshelf')
    put(0,0,0,'chiseled_polished_blackstone')
    put(1,0,0,tiles[i])
    put(-2,1,0,'lectern')
    put(2,1,0,'cartography_table' if underground else 'bookshelf')
    put(1,1,-2,'oak_sign')
    return [2*r+1,height+1,2*r+1],grid


def palette_entry(name, is_bed):
    states = {}
    if name.endswith(('_lower','_upper')):
        name, half = name.rsplit('_', 1)
        states = (dict(upper_block_bit=half=='upper', open_bit=False, door_hinge_bit=False, **{'minecraft:cardinal_direction':'north'})
                  if is_bed else dict(half=half, facing='north'))
    if name == 'oak_sign':
        states = {'ground_sign_direction':8} if is_bed else {'rotation':'8'}
        if is_bed:
            name = 'standing_sign'
    if name == 'lectern':
        states = {'minecraft:cardinal_direction':'north'} if is_bed else {'facing':'north','has_book':'true'}
    if is_bed:
        return dict(name='minecraft:'+name,states=states,version=18168865)
    return dict(Name='minecraft:'+name,**({'Properties':states} if states else {}))


def build(i, name):
    size, grid = design(i)
    w,h,_ = size
    blocks = []
    palette = sorted(set(grid.values()) | {'air'})
    indices = []
    lecterns = {}
    lang = [json.loads((root / f'java/src/main/resources/assets/thexerex/lang/{locale}.json').read_text(encoding='utf8'))
            for locale in ['pt_br','en_us']]
    for x in range(w):
        for y in range(h):
            for z in range(w):
                tile = grid.get((x,y,z),'air')
                state = palette.index(tile)
                indices.append(state)
                entry = dict(pos=[x,y,z],state=state)
                if tile == 'lectern':
                    if i == 4:
                        page = {(7,2):11,(2,2):12,(12,2):13,(2,12):16}[x,z]
                    else:
                        page = (4,5,7,20)[i] if z == w//2 else (6 if i == 1 else 8)
                    pages = []
                    for strings in lang:
                        content = strings[f'thexerex.origins.text.{page}' if i==4 else f'thexerex.case.text.{page}']
                        pages.extend(textwrap.wrap(content,155,break_long_words=False))
                    # The screen selects the reader's locale. A book removed by mining
                    # the desk still retains both translations in the vanilla item.
                    title = f'028 / {page:02d}'
                    java_pages = [json.dumps({'text':t}) for t in pages]
                    book = dict(id='minecraft:written_book',Count=True,tag=dict(title=title,author='028',pages=java_pages))
                    entry['nbt'] = dict(id='minecraft:lectern',Book=book,Page=0)
                    bed_pages = [dict(text=t,photoname='') for t in pages]
                    book = dict(Name='minecraft:written_book',Count=True,tag=dict(title=title,author='028',pages=bed_pages))
                    lecterns[str(len(indices)-1)] = dict(block_entity_data=dict(id='Lectern',book=book,page=0,totalPages=len(pages),x=x,y=y,z=z))
                if tile == 'oak_sign':
                    messages = [json.dumps({'text':s}) for s in ('--- 028 ---',plates[i],'↓','')]
                    entry['nbt'] = dict(id='minecraft:sign',front_text=dict(messages=messages),is_waxed=True)
                blocks.append(entry)
    data = dict(DataVersion=3465,size=size,palette=[palette_entry(k,False) for k in palette],blocks=blocks,entities=[])
    raw = bytearray(gzip.compress(encode(data,'>'),compresslevel=9,mtime=0))
    raw[9] = 255
    save(java / f'structures/{name}.nbt',raw)
    default = dict(block_palette=[palette_entry(k,True) for k in palette],block_position_data=lecterns)
    structure = dict(block_indices=[indices,[-1]*len(indices)],entities=[],palette=dict(default=default))
    save(bed / f'structures/thexerex/{name}.mcstructure',
         encode(dict(format_version=1,size=size,structure=structure,structure_world_origin=[0,0,0]),'<'))
    print(name,size,len(palette),'blocks in palette')


for index, site in enumerate(sites):
    build(index,site)
