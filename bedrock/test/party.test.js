import {test} from 'node:test';
import assert from 'node:assert/strict';
import {defaults,initial,sanitize} from '../build/behavior_pack/scripts/rules.js';
import {member,think,appear} from '../build/behavior_pack/scripts/visitors.js';
import {bind,chorus,nearby,party} from '../build/behavior_pack/scripts/party.js';
import {arm,linked,offer,proof,notes,bits,canOffer} from '../build/behavior_pack/scripts/relay.js';
import {voiceTick} from '../build/behavior_pack/scripts/effects.js';

function fixture(count=2) {
    const sessions=new Map();
    const dim={id:'minecraft:overworld',isChunkLoaded:()=>true,
        getBlock:()=>({typeId:'minecraft:redstone_lamp'}), getBlockFromRay:()=>undefined,
        getSkyLightLevel:()=>10, getPlayers:({closest})=>Array.from(sessions.values(),t=>t.p).slice(0,closest)};
    for (let n=0;n<count;n++) {
        const data={}, id=String(n);
        const p={id,isValid:true,name:'Echo'+id,dimension:dim,location:{x:n%6,y:1,z:0},plays:[],messages:[],
            getHeadLocation:()=>p.location,getViewDirection:()=>({x:0,y:0,z:1}),getRotation:()=>({y:0}),
            getDynamicProperty:k=>data[k],setDynamicProperty:(k,v)=>data[k]=v,playSound:(k,o)=>p.plays.push({k,...o}),
            sendMessage:m=>p.messages.push(m),getComponent:()=>({getEquipment:k=>['Head','Chest'].includes(k)}),
            onScreenDisplay:{setActionBar(){}},spawnParticle(){},applyDamage(){}};
        const props={},actor={isValid:true,typeId:'thexerex:xerex',location:{x:0,y:1,z:5},getHeadLocation:()=>actor.location,
            lookAt(){},getProperty:k=>props[k],setProperty:(k,v)=>props[k]=v,remove:()=>actor.isValid=false};
        sessions.set(id,{p,actor,props,token:{},state:initial(),active:()=>true,canAttack:()=>true,day:5,cue:'watcher',
            story:defaults.caseLocal,events:defaults.events,local:{...defaults.client},audio:{...defaults.voice},
            cfg:{...defaults.party,...defaults.world,...defaults.mind,companion:false},born:0,gaze:0,expires:500});
    }
    return [sessions,...sessions.values()];
}
const save=(s,b)=>s.p.setDynamicProperty('thexerex:case028',b);

test('mutual consent, distance, same dimension, cooldown and non-forwardable notes',()=>{
    const [m,a,b,c]=fixture(3);
    save(a,(1<<4)|(1<<5)|(1<<12));
    assert.equal(offer(a,4,1,m),false);
    b.listen=1300;
    c.listen=1300;
    c.p.dimension={...c.p.dimension,id:'other'};
    assert.equal(offer(a,4,61,m),true);
    assert.equal(notes(c.p),0);
    assert.equal(offer(a,5,62,m),false);
    assert.equal(offer(a,4,140,m),false);
    assert.equal(bits(b.p),0);
    assert.equal(proof(b),16);
    assert.equal(offer(b,4,180,m),false);
    b.p.location.x=13;
    assert.equal(offer(a,5,200,m),false);
    assert.equal(offer(a,12,300,m),false);
    b.cfg.sharing=false;
    assert.equal(proof(b),0);
    assert.equal(notes(b.p),16);
    for (const k of [-1,3,9,10,12,13,16,21,36,4.2,NaN,'4']) assert.equal(canOffer(-1,k),false);
});

test('two rooms, independent evidence, 90 second timeout and solo solution',()=>{
    const [m,a,b]=fixture(), o={x:0,y:0,z:0};
    save(a,(1<<4)|(1<<6)|(1<<10));
    save(b,(1<<5)|(1<<10)|(1<<12)|(1<<20));
    assert.equal(arm(a,o,1,100),'eastLock');
    assert.equal(arm(a,o,-1,100),'west');
    assert.equal(arm(b,o,1,200),'east');
    assert.equal(linked(a,o,1899,m).length,2);
    assert.equal(linked(a,{...o,x:16},300,m).length,0);
    assert.equal(linked(a,o,1900,m).length,0);
    m.delete(b.p.id);
    assert.equal(linked(a,o,250,m).length,0);
    save(a,bits(a.p)|bits(b.p));
    arm(a,o,1,220);
    assert.equal(linked(a,o,280,m).length,1);
    a.cfg.relay=false;
    assert.equal(linked(a,o,280,m).length,0);
});

test('shared start, one voice per eligible listener, per-player gain and no replay to late joiners',()=>{
    const [m,a,b,c]=fixture(3);
    b.state.voiceAge=650; b.state.voiceWait=16;
    c.state.voiceAge=580; c.state.voiceWait=30;
    b.audio.memeVolume=.25;
    chorus(a,7000,true,m);
    chorus(a,7002,true,m);
    assert.equal(a.voice.start,b.voice.start);
    assert.equal(b.voice.reveal,false);
    assert.equal(a.p.plays.length,1);
    assert.equal(b.p.plays.length,1);
    assert.equal(c.p.plays.length,0);
    assert.deepEqual(b.p.plays[0].location,a.p.plays[0].location);
    assert.equal(b.p.plays[0].volume,a.p.plays[0].volume*.25);
    voiceTick(b,8248);
    assert.equal(b.voice,undefined);
    assert.equal(c.voice,undefined);
});

test('Xerex borrows only a local name and a slot mask, reveals and rejects stale sessions',t=>{
    t.mock.method(Math,'random',()=>.9);
    const [m,a,b]=fixture();
    bind(a,[a,b],4,b.p);
    assert.equal(a.actor.nameTag,'Echo1');
    assert.equal(a.props['thexerex:gear'],3);
    assert.equal(a.props['thexerex:variant'],2);
    for(let i=4;i<=40;i+=4) think(a,i,()=>{},m);
    assert.equal(a.actor.nameTag,'');
    assert.equal(a.props['thexerex:gear'],0);
    assert.equal(a.props['thexerex:variant'],1);
    bind(a,[a,b],4,b.p);
    b.token={};
    assert.equal(member(a,b.p.id,m),undefined);
    think(a,48,()=>{},m);
    assert.equal(a.actor.isValid,false);
});

test('a second reveal can vanish without leaving a helmet, tag or hostile actor',t=>{
    t.mock.method(Math,'random',()=>.1);
    const [m,a,b]=fixture();
    bind(a,[a,b],4,b.p);
    a.gaze=38;
    think(a,8,()=>{},m);
    assert.equal(a.actor.isValid,false);
    assert.equal(a.actor.nameTag,'');
    assert.equal(a.props['thexerex:gear'],0);
    think(a,12,()=>{},m);
    assert.equal(a.actor,undefined);
    assert.equal(a.group,undefined);
});

test('mixed stages, private delivery, group cooldown, retarget and entity cap',t=>{
    const [m,a,b]=fixture();
    t.mock.method(Math,'random',()=>.92);
    a.nextParty=10;
    b.day=1;
    party(a,60,m,false);
    assert.equal(a.reserved,undefined);
    a.cfg.groupEvents=false;
    b.day=4;
    party(a,300,m,false);
    assert.equal(b.echo,'trail');
    assert.equal(a.echo,undefined);
    assert.ok(a.reserved>300 && b.reserved===a.reserved);
    const next=b.nextParty;
    party(b,520,m,false);
    assert.equal(b.nextParty,next);
    a.cfg.groupEvents=true;
    a.canAttack=()=>false;
    bind(a,[a,b],4);
    think(a,4,()=>{},m);
    assert.equal(a.group.focus,b.p.id);
    a.p.dimension.getEntities=()=>Array(6).fill(a.actor);
    assert.equal(appear(a,'watcher',8),false);
});

test('2, 8 and 32 simulated sessions keep queries local and form values bounded',()=>{
    for (const size of [2,8,32]) {
        const [m,a]=fixture(size);
        for (let i=0;i<250;i++) assert.equal(nearby(a,m,28).length,Math.min(15,size-1));
        assert.equal(m.size,size);
    }
    const opt=sanitize('party',{visitorLimit:999,groupIntensity:-2,copyRate:8,imitate:0,auth:true});
    assert.deepEqual([opt.visitorLimit,opt.groupIntensity,opt.copyRate,opt.imitate,opt.auth],[24,0,4,true,undefined]);
});
