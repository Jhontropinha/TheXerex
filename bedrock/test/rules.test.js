import { test } from 'node:test';
import assert from 'node:assert/strict';
import { initial, advance, choose, defaults, stages, interval, due, cooldown, sanitize } from '../build/behavior_pack/scripts/rules.js';
const { world:cfg, events } = defaults;
const ctx = {dark:true, late:true, alone:true, covered:true, night:true, forest:true, mining:true};

test('five days, sleep, serialized progress and individual counters', () => {
    const s = initial();
    for (let n=1; n<=4800; n++) assert.equal(advance(s,20,1,true,true),1+Math.floor(n/1200));
    assert.equal(s.dark,120);
    assert.equal(s.roam,60);
    const copy = JSON.parse(JSON.stringify(s));
    assert.equal(advance(copy,12000,2,false,false),6);
    assert.equal(s.lived,96000);
    assert.equal(initial().lived,0);
    assert.ok(cooldown(5,s,cfg,.5) < cooldown(1,s,cfg,.5));
});

test('chapter cues, minimum stage, disabled events and immediate repeats', () => {
    const s = initial();
    const disabled = Object.fromEntries(Object.keys(events).map(k => [k,false]));
    for (let day=1; day<=5; day++) {
        assert.equal(choose(s,day,cfg,events,ctx,.4), ['cat','question','craude','cat','hunt'][day-1]);
        assert.equal(choose(s,day,cfg,disabled,ctx,.2),undefined);
        s.chapter=day;
        for (let i=0; i<200; i++) {
            const key = choose(s,day,cfg,events,ctx,i/200);
            assert.ok(stages[key] <= day);
            if (day > 1) assert.notEqual(key,s.previous);
            s.previous = key;
        }
    }
    assert.equal(choose(initial(),1,{...cfg,appearanceFrequency:0},events,ctx,.5),undefined);
});

test('individual 10–25 active minute bounds, inverted settings, tense window and rate', () => {
    for (let n=0; n<=1000; n++) {
        const time = interval(cfg,n/1000);
        assert.ok(time >= 600 && time <= 1500);
        assert.equal(time,interval({...cfg,memeMinMinutes:25,memeMaxMinutes:10},n/1000));
        assert.ok(time >= interval({...cfg,memeFrequency:3},n/1000));
    }
    const s = {...initial(),voiceWait:625};
    assert.equal(due(s,cfg,1,true,0),false);
    for (let i=0; i<599; i++) assert.equal(due(s,cfg,2,true,0),false);
    assert.equal(due(s,cfg,2,true,0),true);
    assert.equal(due({...s,voiceWait:3000,voiceAge:1499},cfg,2,false,1),true);
    assert.equal(due(s,{...cfg,memeEnabled:false},2,true,0),false);
});

test('only declared fields, bounded and quantized form responses, low stimulus defaults', () => {
    assert.deepEqual(sanitize('client',{flashes:'true',difficulty:2,volume:4}),{...defaults.client,volume:1});
    assert.equal(sanitize('world',{memeMinMinutes:-7}).memeMinMinutes,1);
    assert.equal(sanitize('world',{daySpeed:1.100002}).daySpeed,1.1);
    assert.equal(defaults.client.flashes || defaults.client.intenseLighting,false);
});

import { remember, familiar, rareDelay, rare } from '../build/behavior_pack/scripts/rules.js';

test('bounded route sampling, saved visits and separation of dimensions', () => {
    const s=initial(), origin={x:0,y:61,z:0};
    for (let i=0;i<12000;i++) remember(s,{...origin,x:i*8},'overworld',false,true,true);
    assert.equal(s.places.length,8);
    assert.equal(s.nights,20);
    for (let i=0;i<11;i++) remember(s,origin,'overworld',true,false,false);
    const saved=JSON.parse(JSON.stringify(s));
    assert.equal(familiar(saved,{...origin,z:10},false).x,0);
    assert.equal(familiar(saved,origin,false),undefined);
    assert.ok(JSON.stringify(s).length<2048);
    remember(s,origin,'nether',false,false,false);
    assert.equal(s.places.length,1);
});

test('rare encounters require eligible stage, context, switches and play time', () => {
    const s=initial(), config={...cfg,...defaults.mind}, outside={night:true,sky:true,covered:false,present:false};
    assert.equal(rareDelay(1,0),4500);
    assert.equal(rareDelay(1,1),13500);
    assert.equal(rareDelay(4,0),1200);
    s.rareWait=1;
    assert.equal(rare(s,5,config,events,outside,.5),undefined);
    s.rareWait=0;
    assert.equal(rare(s,2,config,events,outside,.5),undefined);
    assert.equal(rare(s,5,{...config,rareRate:0},events,outside,.5),undefined);
    assert.equal(rare(s,5,config,events,outside,0),'moon');
    s.lastRare='moon';
    assert.equal(rare(s,5,config,events,outside,0),'empty');
    assert.equal(rare(s,5,config,events,{...outside,present:true},0),'vanish');
    assert.equal(rare(s,5,config,events,outside,.99),'triad');
    assert.equal(rare(s,5,config,{...events,cat:false},outside,.99),'vigil');
});
