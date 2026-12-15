import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { initial, sanitize } from '../build/behavior_pack/scripts/rules.js';
import { center, radius, sites, items, badges, discover, candidate, ready, solves, has } from '../build/behavior_pack/scripts/caseRules.js';

test('case survives serialization and old five-day saves, no duplicate loot or shared doors granting evidence',()=>{
    const a=initial(), b=initial();
    a.lived=96010;
    let saved=0, total=0;
    for (const i of [0,4,9,1,5,10,14,6,11,2,7,15,12,3,20,16,8,13]) {
        const next=discover(saved,1<<i);
        assert.equal(next.fresh,1<<i);
        assert.equal(total&next.earned,0);
        total|=next.earned;
        saved=JSON.parse(JSON.stringify(next.bits));
        assert.deepEqual(discover(saved,1<<i),{bits:saved,fresh:0,earned:0});
    }
    assert.equal(total,63);
    assert.equal(badges(saved),63);
    assert.equal(a.lived,96010);
    assert.equal(b.lived,0);
    assert.equal(badges(0),0);
    assert.equal(has(0,16),false);
});

test('shelf, safe and sealed room validate evidence and admit exactly one combination each',()=>{
    const all=(1<<21)-1;
    assert.equal(ready(0,1),false);
    assert.equal(ready(1<<9,1),true);
    for (let i=0;i<1000;i++) {
        const code=String(i).padStart(3,'0');
        assert.equal(solves(all,2,code),i===639);
        assert.equal(solves(all,3,code),i===741);
    }
    for (const bit of [4,5,7]) assert.equal(solves(all^(1<<bit),2,'639'),false);
    for (const bit of [6,12,20]) assert.equal(solves(all^(1<<bit),3,'741'),false);
    for (const code of [' 741','7410','741\n',741,undefined]) assert.equal(solves(all,3,code),false);
});

test('new chunk rates, rare lab and negative-coordinate footprints',()=>{
    const counts=[0,0,0,0];
    for(let i=0;i<10000;i++){
        const kind=candidate(i/10000,1,true);
        if(kind>=0) counts[kind]++;
        assert.equal(candidate(i/10000,0,false),-1);
        assert.notEqual(candidate(i/10000,1,false),0);
    }
    assert.ok(counts[3]>=95 && counts[3]<=97 && counts[0]>counts[2] && counts[2]>counts[3]*8);
    for(let x=-49;x<=49;x++) for (const r of radius) {
        const o=center({x,z:x},24);
        assert.equal(Math.floor((o.x-r)/16),Math.floor(x/16));
        assert.equal(Math.floor((o.z+r)/16),Math.floor(x/16));
    }
    assert.deepEqual(sanitize('caseWorld',{structures:4,storyRate:-10}),{structures:2,storyRate:0,storyFear:1});
    assert.equal(sanitize('caseLocal',{storyVolume:-1,storyNews:false}).storyVolume,0);
});

test('published pack has four little-endian structures, item atlas and both complete case files',()=>{
    const bp='build/behavior_pack/', rp='build/resource_pack/';
    const json=f=>JSON.parse(readFileSync(f,'utf8'));
    const atlas=json(rp+'textures/item_texture.json').texture_data;
    for(const item of items){
        const definition=json(bp+'items/'+item+'.json')['minecraft:item'];
        const tex=atlas[definition.components['minecraft:icon']].textures;
        assert.ok(readFileSync(rp+tex+'.png').length>80);
        assert.equal(definition.components['minecraft:max_stack_size'],1);
    }
    for(const site of sites) {
        const data=readFileSync(bp+'structures/thexerex/'+site+'.mcstructure');
        assert.equal(data.readUInt8(0),10);
        assert.equal(data.readUInt16LE(4),14);
        for (const id of ['minecraft:lectern','minecraft:chiseled_polished_blackstone','minecraft:standing_sign'])
            assert.ok(data.includes(id));
    }
    for (const lang of ['pt_BR','en_US']) {
        const data=readFileSync(rp+'texts/'+lang+'.lang','utf8');
        for(let i=0;i<21;i++) assert.ok(data.includes('thexerex.case.text.'+i+'='));
        for (const key of ['structures','storyNews','storyRate','storyVisual','storyVolume','storyJumps','storyFear'])
            assert.ok(data.includes('thexerex.menu.'+key+'='));
    }
});

test('native form flow with simulated players checks range, gates rewards per player and survives relog',async()=>{
    const {registerHooks}=await import('node:module');
    let code='', moved=false;
    class Form {
        title(){return this}
        body(){return this}
        button(){return this}
        textField(){return this}
        async show(p){if(moved) p.location.x+=20; return {canceled:false,formValues:[code]}}
    }
    class Reader extends Form {
        async show(){return {canceled:true}}
    }
    class ItemStack {
        constructor(name){this.typeId=name}
        setLore(lines){this.lines=lines}
    }
    globalThis.caseMock={ItemStack,GameMode:{Spectator:'spectator'},system:{currentTick:200},ActionFormData:Reader,ModalFormData:Form};
    const hook=registerHooks({resolve(name,ctx,next){
        if(name.startsWith('@minecraft/'))return {shortCircuit:true,
            url:'data:text/javascript,export const {ItemStack,BlockVolume,GameMode,system,world,ActionFormData,ModalFormData}=globalThis.caseMock'};
        return next(name,ctx);
    }});
    const {inspect,visit}=await import('../build/behavior_pack/scripts/investigation.js');
    hook.deregister();
    delete globalThis.caseMock;
    let tile, station, gate=false;
    const dimension={id:'minecraft:overworld',isChunkLoaded:()=>true,heightRange:{min:-64,max:320},
        getBlock:({x,y,z})=>{
            if(y===24) return {typeId:'minecraft:'+(x===8?'chiseled_polished_blackstone':tile)};
            if(z===11)return {typeId:'minecraft:iron_door',permutation:{getState:()=>gate,withState:()=>true},
                setPermutation:()=>gate=true};
            return {typeId:'minecraft:'+station};
        }};
    function session(save={}) {
        const bag=[], p={isValid:true,save,bag,location:{x:8,y:25,z:8},dimension,getGameMode:()=>0,
            getDynamicProperty:k=>save[k],setDynamicProperty:(k,v)=>save[k]=v,playSound(){},
            getComponent:()=>({currentValue:20,container:{addItem:item=>{bag.push(item.typeId)}}}),
            onScreenDisplay:{setActionBar(){}}};
        return {p,local:{volume:0},story:{storyNews:false,storyVolume:0},cfg:{storyRate:0,storyFear:0}};
    }
    const a=session(), b=session();
    const use=async(s,site,dx=-2,dz=0,kind='lectern')=>{
        tile=['prismarine','oxidized_copper','amethyst_block','crying_obsidian'][site];
        station=kind;
        visit(s,200);
        await inspect(s,{x:8+dx,y:25,z:8+dz},()=>true);
    };
    await use(a,0);
    await use(a,0);
    await use(a,1);
    await use(a,1,-2,2,'bookshelf');
    assert.ok(gate);
    await use(b,1,0,5);
    assert.equal(b.p.bag.length,0);
    await use(a,1,0,5);
    await use(a,2);
    code='639';moved=true;
    await use(a,2,2,0,'cartography_table');
    assert.equal(a.p.bag.length,3);
    moved=false;
    const c=session(JSON.parse(JSON.stringify(a.p.save)));
    await use(c,2,2,0,'cartography_table');
    gate=false;
    await use(c,3);
    await use(c,3,2,0,'cartography_table');
    assert.equal(gate,false);
    code='741';
    await use(c,3,2,0,'cartography_table');
    assert.ok(gate);
    await use(c,3,0,5);
    await use(c,3,0,5);
    assert.deepEqual([...a.p.bag,...c.p.bag],items.map(i=>'thexerex:'+i));
    assert.equal(badges(c.p.save['thexerex:case028']),63);
});
