import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {chapters,hint,restore,sector,locate,choose,allowed,ready,finish,badges,post,advance,vote,divert,relics,imprint} from '../build/behavior_pack/scripts/originRules.js';
import {initial,advance as day} from '../build/behavior_pack/scripts/rules.js';
import {center} from '../build/behavior_pack/scripts/caseRules.js';

test('ten shifts keep accumulated time and grant missed chapters once',()=>{
    const state=initial();
    let found=0;
    for (let i=1;i<=10;i++) {
        state.lived=24000*(i-1);
        const current=day(state,20,1,false,false);
        assert.equal(current,i);
        assert.equal(chapters(i)&~found,i<=5?0:1<<(i-6));
        found|=chapters(i);
    }
    assert.equal(found,chapters(200));
    assert.equal(hint(10,0),2);
});
test('V1 records and copies never occupy the separate 24-bit Origins bank',()=>{
    const legacy=0x1fffff;
    for(const raw of [undefined,'','{}','garbage','null','{"last":20,"pages":-1,"history":-1,"choice":1.5}'])
        assert.deepEqual(restore(raw),{pages:0,choice:0,last:0,history:0});
    const saved={pages:0xffffff,last:3,history:0x5a65,choice:10};
    assert.deepEqual(restore(JSON.stringify(saved)),saved);
    assert.equal(badges(legacy,saved.pages),2047);
    assert.equal(badges(legacy-1,saved.pages)&2,0);
    assert.equal(badges(legacy,0),0);
});
test('locator finds distinct candidate centers on both sides of the origin without querying chunks',()=>{
    for (let x=-100000;x<100000;x+=337) {
        const seen=new Set();
        for (let n=0;n<25;n++) {
            const o=locate({x,z:-x},n);
            assert.ok(sector(o));
            assert.deepEqual(center({x:o.x-7,z:o.z+7},-48),o);
            seen.add(JSON.stringify(o));
        }
        assert.equal(seen.size,25);
    }
});
test('four deterministic outcomes, complete evidence, individual decisions and post-game replay',()=>{
    const all=0xffffff;
    for (let c=0;c<16;c++) {
        assert.equal(ready(9,all,c),false);
        assert.equal(allowed(all,c,0),c===5);
        assert.equal(allowed(all,c,3),c===5);
        assert.equal(allowed(all^(1<<14),c,1),false);
        for (const i of [5,6,7,15,16]) assert.equal(allowed(all^(1<<i),c,3),false);
        for (const i of [9,10,11,12,13,17]) assert.equal(allowed(all^(1<<i),c,2),false);
    }
    const d=restore(null);
    d.pages=0xfffff;
    d.choice=choose(choose(0,'east',1),'west',1);
    assert.equal(choose(d.choice,'east',7),5);
    for(const i of [0,1,2,3]) assert.ok(finish(d,i));
    d.choice=10;
    assert.equal(finish(d,0),false);
    assert.ok(finish(d,1));
    assert.equal(d.history,0x55a5);
    assert.equal(d.pages,all);
    assert.equal(d.last,2);
    assert.equal(post(3,0,0),false);
    assert.equal(post(4,1,.4),false);
    assert.equal(post(2,1,.4),true);
});
test('circuit charges, mistakes, opt-in, mismatched and stale votes',()=>{
    const a={}, b={};
    const r={step:0,power:4,deadline:3000,members:[{token:a},{token:b}]};
    assert.equal(advance({...r},2),false);
    assert.ok(divert(r,10));
    assert.equal(r.divert,190);
    assert.ok(!divert(r,100));
    assert.ok(!vote(r,a,2,110));
    for (const id of [0,1,2]) assert.ok(advance(r,id));
    assert.equal(r.power,0);
    assert.ok(!advance(r,0));
    assert.ok(!vote(r,a,2,150));
    assert.ok(!vote(r,{},2,160));
    assert.ok(!vote(r,b,1,200));
    assert.ok(!vote(r,b,2,750));
    assert.ok(vote(r,a,2,800));
    assert.ok(!vote(r,b,2,3000));
});
test('Origins assets, six functional imprints, paired language catalogs, form and mobile geometry',()=>{
    const rp='build/resource_pack/',bp='build/behavior_pack/';
    const read=f=>readFileSync(f,'utf8');
    const json=f=>JSON.parse(read(f));
    assert.equal(new Set(imprint).size,6);
    for(const name of relics) {
        const item=json(bp+'items/'+name+'.json')['minecraft:item'];
        assert.equal(item.description.identifier,'thexerex:'+name);
        assert.equal(item.components['minecraft:max_stack_size'],1);
        assert.ok(readFileSync(rp+'textures/items/'+name+'.png').length>72);
    }
    for(const locale of ['en_US','pt_BR']){
        const lines=new Set(read(rp+'texts/'+locale+'.lang').split('\n').map(l=>l.split('=')[0]));
        for(let i=0;i<24;i++) for(const kind of ['title','text']) assert.ok(lines.has('thexerex.origins.'+kind+'.'+i));
        for(let i=0;i<17;i++) assert.ok(lines.has('thexerex.badge.'+i));
    }
    const model=json(rp+'models/entity/origins.geo.json')['minecraft:geometry'][0];
    assert.ok(model.bones.length<24 && model.bones.find(b=>b.name==='iris').cubes.length===21);
    const entity=json(rp+'entity/xerex.entity.json')['minecraft:client_entity'].description;
    assert.equal(entity.geometry.origins,model.description.identifier);
    assert.equal(entity.scripts.animate[1].origins,"q.property('thexerex:variant') == 3");
    assert.equal(Object.keys(json(rp+'animations/origins.animation.json').animations).length,4);
});
