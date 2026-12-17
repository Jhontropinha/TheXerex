import {test} from 'node:test';
import assert from 'node:assert/strict';
import {registerHooks} from 'node:module';

const system={currentTick:500};
let respond;
class Form {
    title(){return this}
    body(){return this}
    button(){return this}
    textField(){return this}
    async show(p){return respond(p)}
}
class ItemStack {
    constructor(name){this.typeId=name}
    setLore(lines){this.lines=lines}
}
let placed;
class BlockVolume {
    constructor(from,to) { this.from=from; this.to=to; }
}
const world={structureManager:{place:(name,dim,at)=>{placed={name,at}}}};
globalThis.originMock={system,ItemStack,BlockVolume,world,ActionFormData:Form,ModalFormData:Form};
const hook=registerHooks({resolve(name,ctx,next){
    if (name.startsWith('@minecraft/')) return {shortCircuit:true,
        url:'data:text/javascript,export const {ItemStack,BlockVolume,GameMode,system,world,ActionFormData,ModalFormData}=globalThis.originMock'};
    return next(name,ctx);
}});
const {record,originTick,originBlock,useOrigin,confirm,touch,start,revisit}=await import('../build/behavior_pack/scripts/origins.js');
const {placeSite}=await import('../build/behavior_pack/scripts/ruins.js');
hook.deregister();
delete globalThis.originMock;
function fixture() {
    const sessions=new Map();
    let open=false;
    const dim={id:'minecraft:overworld',heightRange:{min:-64,max:320},isChunkLoaded:()=>true,
        getPlayers:()=>Array.from(sessions.values(),s=>s.p),
        getBlock:({x,y,z})=>{
            if (y===-48) return {typeId:'minecraft:'+(x===8?'chiseled_polished_blackstone':'gilded_blackstone')};
            if (z===11) return {typeId:'minecraft:iron_door',permutation:{getState:()=>open,withState:()=>true},setPermutation:()=>open=true};
            return {typeId:'minecraft:cartography_table'};
        }};
    function join(id,save={'thexerex:case028':0x1fffff}) {
        const bag=[],p={isValid:true,id,bag,save,dimension:dim,location:{x:8,y:-47,z:9},sendMessage(){},
            getDynamicProperty:k=>save[k],setDynamicProperty:(k,v)=>save[k]=v,
            getComponent:()=>({container:{addItem:item=>{bag.push(item.typeId)}}}),
            onScreenDisplay:{setActionBar(){}}};
        const s={p,day:10,token:{},active:()=>true,local:{volume:0},state:{},cfg:{trialPressure:0,finalePower:0,originRate:0,afterRate:1},story:{originVolume:0}};
        sessions.set(id,s);
        for (let i=0;i<5;i++) originTick(s,system.currentTick,sessions);
        for (let i=0;i<4;i++) revisit(s,i);
        for (const id of [9,10,11,12,13,14,15,16]) record(s,id);
        return s;
    }
    const o={x:8,y:-48,z:8};
    return {join,o,sessions,opened:()=>open};
}
test('instrumented solo run, lost relics, failure, replay and reloaded player archive',async()=>{
    const {join,o,sessions,opened}=fixture();
    const a=join('a');
    assert.equal(a.origins.pages,0x1ffff);
    assert.equal(a.p.bag.length,5);
    a.p.bag.length=0;
    a.origins.choice=5;
    start(a,o,false,sessions);
    touch(a,o,2,sessions);
    assert.equal(a.run,undefined);
    for(const n of [0,1,2,3]) {
        start(a,o,false,sessions);
        assert.ok(a.run);
        for (const i of [0,1,2]) touch(a,o,i,sessions);
        assert.ok(opened());
        confirm(a,o,n,sessions);
        system.currentTick+=300;
        originTick(a,system.currentTick,sessions);
        assert.equal(a.origins.last,n+1);
    }
    assert.equal(a.p.bag.length,1);
    const b=join('a',a.p.save);
    assert.equal(b.origins.history,0x5555);
    assert.equal(b.p.bag.length,0);
    assert.equal(b.p.save['thexerex:case028'],0x1fffff);
    assert.equal(b.origins.last,4);
});
test('connected partners split the circuit, cannot force a vote, restart on relog and commit together',()=>{
    const {join,o,sessions}=fixture();
    const a=join('a'), b=join('b');
    a.origins.choice=b.origins.choice=5;
    const pair=()=>{
        start(a,o,true,sessions);
        assert.ok(!a.run);
        start(b,o,true,sessions);
        assert.equal(a.run,b.run);
        touch(a,o,0,sessions);
        touch(b,o,1,sessions);
        touch(a,o,2,sessions);
    };
    pair();
    confirm(a,o,0,sessions);
    confirm(b,o,1,sessions);
    assert.equal(a.origins.last,0);
    sessions.delete('a');
    const c=join('a',a.p.save);
    confirm(b,o,0,sessions);
    originTick(b,system.currentTick,sessions);
    assert.ok(!b.run && !c.run);
    assert.equal(b.origins.last,0);
    start(c,o,true,sessions);
    start(b,o,true,sessions);
    for (const i of [0,1,2]) touch(b,o,i,sessions);
    confirm(c,o,3,sessions);
    confirm(b,o,3,sessions);
    assert.equal(c.origins.last,4);
    assert.equal(b.origins.last,4);
    assert.equal(a.origins.last,0);
});
test('revalidate range, session, deadline and permission after a native prompt',async()=>{
    const {join,sessions}=fixture();
    const a=join('a');
    const pos={x:3,y:-47,z:8};
    const input=originBlock(a.p.dimension,pos,'minecraft:cartography_table');
    assert.equal(input.mode,'west');
    for(const issue of ['range','time','dead','departed','invalid','valid']) {
        a.active=()=>true;
        a.p.location.x=4;
        sessions.set('a',a);
        system.currentTick+=10;
        respond=p=>{
            if (issue==='range') p.location.x+=30;
            if (issue==='time') system.currentTick+=2100;
            if (issue==='dead') a.active=()=>false;
            if (issue==='departed') sessions.delete('a');
            return {selection:issue==='invalid'?100:0};
        };
        await useOrigin(a,pos,input,sessions);
        assert.equal(a.origins.choice,issue==='valid'?1:0);
    }
});

test('leaving the room, an expired timer, or a dimension transfer invalidates the circuit',()=>{
    const {join,o,sessions}=fixture();
    const a=join('a');
    a.origins.choice=5;
    start(a,o,false,sessions);
    a.p.location.x+=8;
    originTick(a,system.currentTick,sessions);
    assert.ok(!a.run);
    a.p.location.x-=8;
    start(a,o,false,sessions);
    system.currentTick=a.run.deadline;
    originTick(a,system.currentTick,sessions);
    assert.ok(!a.run);
    start(a,o,false,sessions);
    a.p.dimension.id='minecraft:nether';
    originTick(a,system.currentTick,sessions);
    assert.ok(!a.run && !a.origins.last);
});

test('deep site preflight accepts natural deepslate ore veins but leaves builds, liquids and occupants alone',()=>{
    let type='minecraft:deepslate',occupied=false;
    const dim={isChunkLoaded:()=>true,heightRange:{min:-64,max:320},getBlock:()=>undefined,
        getPlayers:()=>occupied?[{}]:[],
        containsBlock:(box,filter)=>{
            assert.deepEqual(box.from,{x:321,y:-48,z:321});
            assert.deepEqual(box.to,{x:335,y:-39,z:335});
            return !filter.excludeTypes.includes(type);
        }};
    const o={x:328,y:-48,z:328};
    for(const block of ['diamond_block','water','lava','chest','deepslate_tiles','rail','mob_spawner','bedrock']){
        type='minecraft:'+block;
        assert.ok(!placeSite(dim,o,4));
    }
    occupied=true;
    type='minecraft:deepslate';
    assert.ok(!placeSite(dim,o,4));
    assert.equal(placed,undefined);
    occupied=false;
    for(const ore of ['diamond','gold','lapis','emerald']){
        type='minecraft:deepslate_'+ore+'_ore';
        assert.ok(placeSite(dim,o,4));
        assert.deepEqual(placed,{name:'thexerex:origins',at:{x:321,y:-48,z:321}});
    }
});
