import { test } from 'node:test';
import assert from 'node:assert/strict';
import { initial, defaults } from '../build/behavior_pack/scripts/rules.js';
import { beginVoice, endVoice, voiceTick, scare } from '../build/behavior_pack/scripts/effects.js';
import { think } from '../build/behavior_pack/scripts/visitors.js';
import { lines, mouth } from '../build/behavior_pack/scripts/timeline.js';

function scene() {
    const sounds=[], captions=[], props={}, commands=[];
    const pos={x:0,y:2,z:2};
    const p={ isValid:true, location:{x:0,y:2,z:1}, dimension:{getBlockFromRay:()=>undefined},
        getHeadLocation:()=>p.location, getViewDirection:()=>({x:0,y:0,z:1}),
        playSound:(name,opt)=>sounds.push({name,...opt}),runCommand:k=>commands.push(k),
        onScreenDisplay:{setActionBar:m=>captions.push(m.translate)},camera:{fade:()=>{}},
        applyDamage:n=>p.damage+=n, damage:0 };
    const actor={isValid:true,typeId:'thexerex:el_gato',getHeadLocation:()=>pos,lookAt:()=>{},
        setProperty:(k,v)=>props[k]=v, getProperty:k=>props[k]};
    return {actor,p,props,sounds,captions,commands,state:initial(),cfg:defaults.world,audio:{...defaults.voice},
        events:defaults.events,local:{...defaults.client},day:5,canAttack:()=>true,cue:'hunt',born:0,attack:0,chase:400,expires:700};
}

test('one full timeline, 18 captions, quiet gap, jaw and emphatic syllables', () => {
    const s=scene();
    beginVoice(s,100,true);
    beginVoice(s,101,false);
    assert.equal(s.sounds.length,1);
    assert.equal(s.sounds[0].name,'thexerex.el_gato_cave');
    assert.deepEqual(s.sounds[0].location,s.actor.getHeadLocation());
    const accents=new Set();
    for (let dt=0; dt<1248; dt+=2) {
        voiceTick(s,100+dt);
        const line=lines.find(l=>l.start<=dt*50 && dt*50<l.end);
        assert.equal(s.props['thexerex:mouth'],line?.gato ? mouth[dt/2] : 0);
        if (s.props['thexerex:accent']===10) accents.add(line.key);
        if (dt===600) assert.equal(s.voice.line,undefined);
    }
    assert.equal(new Set(s.captions.filter(Boolean)).size,18);
    assert.equal(accents.size,lines.filter(l=>l.gato).length);
    voiceTick(s,1348);
    assert.equal(s.voice,undefined);
});

test('personal volume and subtitles, nonspatial mode, cancellation and isolation', () => {
    const s=scene(), other=scene();
    Object.assign(s.audio,{memeSpatial:false,memeVolume:.5,memeSubtitles:false,memeEntitySync:false});
    beginVoice(s,0,false);
    beginVoice(other,0,false);
    voiceTick(s,112);
    assert.equal(s.sounds[0].volume,.375);
    assert.equal(s.sounds[0].location,undefined);
    assert.equal(s.props['thexerex:mouth'],0);
    assert.equal(s.captions.length,0);
    endVoice(s,true);
    endVoice(s,true);
    assert.deepEqual(s.commands,['stopsound @s thexerex.el_gato']);
    assert.equal(other.voice.start,0);
});

test('obstruction, pursuit, cooldown, creative and peaceful protection, scare switch', () => {
    const s=scene();
    s.local.jumpscares=false;
    s.p.dimension.getBlockFromRay=()=>({});
    think(s,100,scare);
    assert.equal(s.p.damage,0);
    s.p.dimension.getBlockFromRay=()=>undefined;
    think(s,104,scare);
    think(s,108,scare);
    assert.equal(s.p.damage,3);
    s.canAttack=()=>false;
    think(s,144,scare);
    assert.equal(s.p.damage,3);
    assert.equal(s.sounds.length,0);
});
