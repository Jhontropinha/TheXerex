"""Stage the two packs from native definitions and the shared Forge art and recording."""
from pathlib import Path
from uuid import UUID
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import json
import re
import shutil
import struct

src = Path('../java/src/main')
assets = src / 'resources/assets/thexerex'
out = Path('build')
bp, rp = out / 'behavior_pack', out / 'resource_pack'
version = [2, 0, 0]


def load(path):
    return json.loads(path.read_text(encoding='utf8'))


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(',', ':')), encoding='utf8')


def archive(path, entries):
    with ZipFile(path, 'w') as z:
        for name, file in sorted(entries):
            z.writestr(ZipInfo(name), file.read_bytes(), compress_type=ZIP_DEFLATED)
    with ZipFile(path) as z:
        assert z.testzip() is None
        assert len(set(z.namelist())) == len(entries)


assert load(Path('package.json'))['version'] == '.'.join(map(str,version))
ids = set()
for pack in (bp, rp):
    if pack.exists():
        shutil.rmtree(pack)
    shutil.copytree(pack.name, pack)
    shutil.copyfile(src / 'resources/icon.png', pack / 'pack_icon.png')
    manifest = load(pack / 'manifest.json')
    assert manifest['format_version'] == 2 and manifest['header']['min_engine_version'] == [1, 21, 130]
    for module in [manifest['header'], *manifest['modules']]:
        uid = UUID(module['uuid'])
        assert uid not in ids and module['version'] == version
        ids.add(uid)
        if module.get('type') == 'script':
            assert module['language'] == 'javascript' and (pack / module['entry']).is_file()

deps = load(bp / 'manifest.json')['dependencies']
assert deps[0] == {'uuid': load(rp / 'manifest.json')['header']['uuid'], 'version': version}
assert {m['module_name']: m['version'] for m in deps[1:]} == {
    '@minecraft/server': '2.4.0', '@minecraft/server-ui': '2.0.0'}
for m in deps[1:]:
    assert load(Path('node_modules') / m['module_name'] / 'package.json')['version'] == m['version']

track = (src / 'java/br/thexerex/VoiceTrack.java').read_text()
lines = []
for key, start, end, gato, peak in re.findall(
        r'new Line\("(\w+)",\s*(\d+),\s*(\d+), (true|false), (\d+)\)', track):
    lines.append(dict(key=key, start=int(start), end=int(end), gato=gato == 'true', peak=int(peak)))
assert len(lines) == 18 and lines[-1]['end'] < 62380
energy = (assets / 'voice_envelope.bin').read_bytes()
assert len(energy) == 6238
# One RMS envelope peak per two server ticks. No decoding on mobile devices.
mouth = [round(max(energy[i:i+10]) * 15 / 255) for i in range(0, len(energy), 10)]
(bp / 'scripts/timeline.js').write_text(
    f'export const lines = {json.dumps(lines)};\nexport const mouth = {mouth};\n')

items = ['fragment','detector','diary','lab_key','record_028','memory','origins_key','zero','core','last_note','seal']
icons = {}
for item in items:
    definition = load(bp / f'items/{item}.json')['minecraft:item']
    assert definition['description']['identifier'] == 'thexerex:'+item
    icon = definition['components']['minecraft:icon']
    assert icon == 'thexerex_'+item
    icons[icon] = {'textures': 'textures/items/'+item}
shutil.copytree(assets / 'textures/item',rp / 'textures/items')
write(rp / 'textures/item_texture.json',{'resource_pack_name':'thexerex','texture_name':'atlas.items','texture_data':icons})
for site in ('cabin','observer','facility','laboratory','origins'):
    assert (bp / f'structures/thexerex/{site}.mcstructure').read_bytes().startswith(b'\x0a\0\0')
write(rp / 'texts/languages.json', ['en_US', 'pt_BR'])
for locale, talk in [('en_US', 'Talk'), ('pt_BR', 'Conversar')]:
    lang = load(assets / f'lang/{locale.lower()}.json')
    assert all('thexerex.voice.' + l['key'] in lang for l in lines)
    assert all(lang.get('item.thexerex.'+key) for key in items)
    assert all(lang.get('thexerex.case.'+key+'.'+str(i)) for i in range(21) for key in ['title','text'])
    assert all(lang.get('thexerex.badge.'+str(i)) for i in range(17))
    assert all(lang.get('thexerex.origins.'+key+'.'+str(i)) for i in range(24) for key in ['title','text'])
    assert all(lang.get('thexerex.menu.'+k) for k in 'origins finalePower originRate trialPressure afterRate originVolume originJumps originFX originNews'.split())
    for key in ('party groupEvents privateEvents imitate copyRate groupIntensity groupChase '
                'visitorLimit sharing relay chorus phantoms groupJumps').split():
        assert lang['thexerex.menu.'+key]
    for key in 'listen listening offer sent noReader received westLock eastLock west east linked relayHint'.split():
        assert lang['thexerex.case.'+key]
    assert all(lang['thexerex.party.'+key] for key in ('split','copy','gather'))
    lang.update({'action.interact.thexerex': talk, 'entity.thexerex:message.name': 'Craude'})
    for name in ('xerex', 'el_gato'):
        lang[f'entity.thexerex:{name}.name'] = lang['entity.thexerex.' + name]
    (rp / f'texts/{locale}.lang').write_text(
        ''.join(f'{key}={text}\n' for key, text in lang.items()), encoding='utf8')

shutil.copytree(assets / 'sounds', rp / 'sounds/thexerex')
sounds = {}
for file in sorted((rp / 'sounds/thexerex').glob('*.ogg')):
    data = file.read_bytes()
    assert data.startswith(b'OggS') and b'\x01vorbis' in data[:60]
    voice = file.stem.startswith('el_gato')
    samples = struct.unpack_from('<Q', data, data.rfind(b'OggS') + 6)[0]
    if voice:
        assert samples == 2750976
    if file.stem.startswith('clip_'):
        line = next(l for l in lines if file.stem == 'clip_' + l['key'])
        assert data[39] == 1 and struct.unpack_from('<I', data, 40)[0] == 44100
        assert samples == (line['end'] - line['start']) * 441 // 10, file.name
    sound = {'name': f'sounds/thexerex/{file.stem}', 'stream': voice}
    sounds['thexerex.' + file.stem] = {'category': 'neutral', 'sounds': [sound]}
assert len([k for k in sounds if not k.startswith('thexerex.origin_')])==42
assert len(sounds)==52
assert all('thexerex.clip_' + line['key'] in sounds for line in lines)
assert set(sounds) == {'thexerex.'+name for name in load(assets / 'sounds.json')}
write(rp / 'sounds/sound_definitions.json', {'format_version': '1.14.0', 'sound_definitions': sounds})

shutil.copytree(assets / 'textures/entity', rp / 'textures/thexerex', dirs_exist_ok=True)
for path in (assets / 'textures/gui').glob('*.png'):
    shutil.copyfile(path, rp / 'textures/thexerex' / path.name)
shutil.copyfile(assets / 'textures/particle/ember.png', rp / 'textures/thexerex/ember.png')
for file in (rp / 'particles').glob('*.json'):
    tex = load(file)['particle_effect']['description']['basic_render_parameters']['texture']
    assert (rp / (tex+'.png')).is_file()
shutil.copytree(assets / 'geo', rp / 'models/entity', dirs_exist_ok=True)
animations = load(rp / 'animations/expression.animation.json')['animations']
for actor, name in [('el_gato', 'gato'), ('xerex', 'xerex'), ('craude', 'craude'), ('origins', 'origins')]:
    data = load(assets / f'animations/{name}.animation.json')
    data['animations'] = {f'animation.thexerex.{actor}.{k}': v for k, v in data['animations'].items()}
    animations.update(data['animations'])
    write(rp / f'animations/{actor}.animation.json', data)

geos = {g['description']['identifier']: {b['name'] for b in g['bones']}
        for path in (rp / 'models/entity').glob('*.json') for g in load(path)['minecraft:geometry']}
renders = {key for path in (rp / 'render_controllers').glob('*.json') for key in load(path)['render_controllers']}
controllers = load(rp / 'animation_controllers/motion.animation_controllers.json')['animation_controllers']
for entity in (bp / 'entities').glob('*.json'):
    desc = load(rp / f'entity/{entity.stem}.entity.json')['minecraft:client_entity']['description']
    server = load(entity)['minecraft:entity']['description']
    assert desc['identifier'] == server['identifier']
    if entity.stem == 'xerex':
        assert server['properties']['thexerex:gear']['range'] == [0, 31]
        assert server['properties']['thexerex:gear']['client_sync']
        assert server['properties']['thexerex:variant']['range'] == [0, 3]
        assert 'iris' in geos[desc['geometry']['origins']]
        assert set(controllers[desc['animations']['origins']]['states'])=={'watch','walk','run','chase'}
        double = load(rp / 'render_controllers/xerex.render_controllers.json')['render_controllers']['controller.render.thexerex.double']
        names = {next(iter(part)) for part in double['part_visibility']}
        assert len(names)==9 and names <= geos[desc['geometry']['double']]
        assert struct.unpack('>II',(rp / 'textures/thexerex/double.png').read_bytes()[16:24]) == (128,128)
    if entity.stem == 'message':
        assert desc['identifier'] == 'thexerex:message'
        assert server['properties']['thexerex:motion']['range'] == [0, 11]
        assert len(controllers[desc['animations']['motion']]['states']) == 12
        assert 'thexerex:board' in load(entity)['minecraft:entity']['events']
    assert {c if isinstance(c,str) else next(iter(c)) for c in desc['render_controllers']} <= renders
    for key in desc['animations'].values():
        if key in controllers:
            for state in controllers[key]['states'].values():
                assert set(state['animations']) <= desc['animations'].keys()
    for texture in desc['textures'].values():
        if texture != 'textures/blocks/planks_spruce':
            assert (rp / (texture + '.png')).is_file()
    for geometry in desc['geometry'].values():
        bones = geos[geometry]
        if geometry == 'geometry.message':
            continue
        for anim in desc.get('animations', {}).values():
            if anim.startswith('animation.thexerex.origins.') and geometry!='geometry.origins':
                continue
            if anim not in controllers:
                assert set(animations[anim]['bones']) <= bones, (anim, geometry)

packs = []
for pack in (bp, rp):
    entries = []
    for path in pack.rglob('*'):
        if path.is_file() and not path.name.endswith('.d.ts'):
            assert path.stat().st_size > 0, path
            if path.suffix == '.json':
                load(path)
            if path.suffix == '.png':
                assert path.read_bytes().startswith(b'\x89PNG\r\n\x1a\n')
            entries.append((path.relative_to(pack).as_posix(), path))
    file = out / f'TheXerex_{pack.name}.mcpack'
    archive(file, entries)
    packs.append((file.name, file))

archive(out / 'TheXerex-Bedrock-2.0.0.mcaddon', packs)
