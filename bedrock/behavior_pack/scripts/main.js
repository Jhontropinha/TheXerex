import {post} from './originRules.js';
import { Difficulty, GameMode, Player, system, world, WeatherType } from '@minecraft/server';
import { advance, choose, cooldown, due, initial, remember, rare, rareDelay } from './rules.js';
import { settings } from './settings.js';
import { dismiss, distance, speak, think, company } from './visitors.js';
import { chorus, party, nearby } from './party.js';
import { endVoice, stopAmbience, manifest, scare, voiceTick, echoTick } from './effects.js';

import { install, visit, testimony } from './investigation.js';
import { originTick, originInteract, inTrial } from './origins.js';
import { survey } from './ruins.js';

const sessions = new Map();
install(sessions);
const storms = new Set();
world.afterEvents.weatherChange.subscribe(e => {
    const name=e.dimension.split(':').pop();
    if (e.newWeather===WeatherType.Thunder) storms.add(name);
    else storms.delete(name);
});
world.afterEvents.entityHurt.subscribe(e => {
    const attacker=e.damageSource.damagingEntity;
    if (!(attacker instanceof Player)) return;
    const s=sessions.get(attacker.id);
    if (s?.cfg?.adaptiveAI) s.state.combat=Math.min(20,s.state.combat+3);
});
const progress = 'thexerex:progress';
const dayClock = () => world.getDay()*24000 + world.getTimeOfDay();

function leave(id) {
    const s = sessions.get(id);
    if (!s) return;
    sessions.delete(id);
    if (s.p.isValid) {
        try { s.p.setDynamicProperty(progress,JSON.stringify(s.state)); }
        catch { /* A removed player retains the last one-second checkpoint. */ }
    }
    dismiss(s);
    stopAmbience(s);
    endVoice(s,true);
}

world.afterEvents.playerLeave.subscribe(e => leave(e.playerId));
world.afterEvents.playerDimensionChange.subscribe(e => leave(e.player.id));
world.afterEvents.entityDie.subscribe(e => {
    if (e.deadEntity instanceof Player) leave(e.deadEntity.id);
});
world.afterEvents.playerBreakBlock.subscribe(e => {
    const s = sessions.get(e.player.id);
    const type = e.brokenBlockPermutation.type.id;
    if (s && /stone|slate|_ore|netherrack|tuff|basalt|granite|diorite|andesite|obsidian/.test(type)) s.miningUntil = system.currentTick + 240;
});
world.afterEvents.playerInteractWithEntity.subscribe(e => {
    const s = sessions.get(e.player.id);
    if (!s?.local || !e.target.typeId.startsWith('thexerex:') || s.voice || system.currentTick<s.greet) return;
    if (originInteract(s,e.target,system.currentTick)) return;
    if (s.actor?.id!==e.target.id && s.friend?.id!==e.target.id) {
        for (const owner of nearby(s,sessions,42)) {
            if (!owner.group?.members.some(m=>m.id===s.p.id && m.token===s.token)) continue;
            const friend=owner.friend?.id===e.target.id;
            if (!friend && !(owner.actor?.id===e.target.id && e.target.typeId==='thexerex:el_gato')) continue;
            s.greet=system.currentTick+80;
            if (friend) owner.replyUntil=system.currentTick+40;
            if (!testimony(s,friend?18:17)) {
                if (friend) s.p.sendMessage({translate:'thexerex.party.gather'});
                else speak(s);
            }
            return;
        }
    }
    if (s?.friend?.id===e.target.id && system.currentTick>=s.greet && !s.voice) {
        s.replyUntil=system.currentTick+40;
        s.greet=system.currentTick+90;
        if (!testimony(s,18)) s.p.sendMessage({translate:'thexerex.note.'+Math.floor(Math.random()*3)});
    }
    if (s?.actor?.id === e.target.id && e.target.typeId === 'thexerex:el_gato' && system.currentTick >= s.greet) {
        if (!testimony(s,17)) speak(s);
        s.greet = system.currentTick + 80;
    }
});
world.afterEvents.entityLoad.subscribe(e => {
    const a = e.entity;
    if (!a.typeId.startsWith('thexerex:')) return;
    for (const s of sessions.values()) if ([s.actor,s.friend,s.watcher,s.board].some(v=>v?.id===a.id)) return;
    a.remove();
});

/** @param {import('./types.js').Scene} s */
function second(s, tick, cfg, events) {
    const {p,state} = s;
    const at = p.location, dim = p.dimension;
    const clock = dayClock();
    const y = p.getHeadLocation().y;
    if (y < dim.heightRange.min || y >= dim.heightRange.max) { s.clock = clock; return; }
    const dark = dim.getLightLevel(p.getHeadLocation()) < 6;
    s.day = advance(state,clock-s.clock,cfg.daySpeed,dark,distance(s.last,at)>3);
    s.last = at;
    s.clock = clock;
    s.cfg = cfg;
    s.events = events;
    s.local = settings(p,'client');
    s.audio = settings(p,'voice');
    s.story = settings(p,'caseLocal');
    const region=dim.id+' '+Math.floor(at.x/16)+' '+Math.floor(at.z/16);
    if (region!==s.surveyed || tick>=s.nextSurvey) {
        s.surveyed=region;
        s.nextSurvey=tick+140;
        survey(dim,at,cfg.structures);
    }
    if (originTick(s,tick,sessions) || s.voice || p.isSleeping) return;
    const hour = clock % 24000;
    const night = hour >= 13000 && hour < 23000;
    const mining = tick < s.miningUntil;
    s.night=night;
    if (!cfg.adaptiveAI) state.places=[];
    else if (tick%100<20) {
        remember(state,at,dim.id,dim.getSkyLightLevel(at)<12 && !dark,mining,night);
        state.company=dim.getPlayers({location:at,maxDistance:24}).length>1;
    }
    if (state.fragmentWait>0) state.fragmentWait--;
    if (cfg.rareRate>0) {
        state.rareWait ??= rareDelay(cfg.rareRate,Math.random());
        state.rareWait=Math.max(0,state.rareWait-1);
    }
    let tense = dark || night || mining || s.actor?.isValid || state.previous === 'silence';
    if (!tense && state.voiceWait > 0 && state.voiceWait <= 31) {
        tense = dim.getBiome(at).id.includes('forest') ||
            (dim.getSkyLightLevel(at) < 12 && dim.getPlayers({location:at,maxDistance:48}).length === 1);
    }
    if (s.audio.memeEnabled && due(state,cfg,s.day,tense,Math.random())) {
        const cave = at.y < 63 && dim.getSkyLightLevel(at) === 0;
        chorus(s,tick,cave,sessions);
        return;
    }
    visit(s,tick);
    if (s.day > state.chapter && s.day > 1) state.wait = Math.min(state.wait,12);
    if (--state.wait > 0) return;
    if (s.origins?.last && !post(s.origins.last,cfg.afterRate,Math.random())) { state.wait=50; return; }
    const ctx = {night, dark, mining, late:night && hour >= 17500,
        cave:at.y<63 && dim.getSkyLightLevel(at)===0, sky:dim.id==='minecraft:overworld',
        storm:storms.has(dim.id.split(':').pop()), present:s.actor?.isValid || s.friend?.isValid || s.watcher?.isValid,
        allowTension:Math.random()<cfg.tension*.65,sudden:Math.random()<cfg.scareChance*cfg.intensity,
        covered:dim.getSkyLightLevel(at) < 12, forest:dim.getBiome(at).id.includes('forest'),
        alone:dim.getPlayers({location:at,maxDistance:48}).length === 1};
    let cue=rare(state,s.day,cfg,events,ctx,Math.random());
    if (cue) {
        state.lastRare=cue;
        state.rareWait=rareDelay(cfg.rareRate,Math.random());
    } else cue=choose(state,s.day,cfg,events,ctx,Math.random());
    if (state.chapter<s.day && s.day>1 && cfg.tension && s.local.lightingEffects && s.local.atmosphere)
        p.spawnParticle('thexerex:ember',p.getHeadLocation());
    const appeared = cue && manifest(s,cue,tick);
    state.visits = Math.min(6,Math.max(0,state.visits + (appeared ? 1 : -1)));
    state.chapter = s.day;
    state.previous = cue ?? '';
    state.wait = Math.max(12,Math.floor(state.mood*cooldown(s.day,state,cfg,Math.random())));
    if (cue==='lull') state.wait+=120+Math.floor(Math.random()*180);
}

// Keep heavy queries off the animation path. Only a live scene needs a 10 Hz update.
let cycle = 0;
system.runInterval(() => {
    const tick = system.currentTick;
    cycle = (cycle+1)%10;
    if (!cycle) {
        const players = world.getAllPlayers();
        if (!players.length) {
            for (const id of sessions.keys()) leave(id);
            return;
        }
        const cfg = {...settings(null,'world'),...settings(null,'mind'),...settings(null,'caseWorld'),...settings(null,'party'),...settings(null,'origins')}, events = settings(null,'events');
        for (const p of players) {
            if (p.getGameMode() === GameMode.Spectator || p.getComponent('minecraft:health')?.currentValue <= 0) {
                leave(p.id);
                continue;
            }
            let s = sessions.get(p.id);
            if (!s) {
                const data = p.getDynamicProperty(progress);
                s = {p,token:{},checkParty:tick+Math.floor(Math.random()*70),
                    active:()=>p.getGameMode()!==GameMode.Spectator && p.getComponent('minecraft:health')?.currentValue>0,
                    canAttack:() => p.getGameMode() !== GameMode.Creative && world.getDifficulty() !== Difficulty.Peaceful,
                    state:{...initial(),...(data ? JSON.parse(String(data)) : {})}, last:p.location,
                    clock:dayClock()-20, greet:0, miningUntil:0};
                sessions.set(p.id,s);
            }
            try {
                second(s,tick,cfg,events);
                p.setDynamicProperty(progress,JSON.stringify(s.state));
            } catch (e) {
                // A player can cross into unloaded terrain during a dimension transfer.
                if (p.isValid) console.warn('The Xerex: ' + e);
            }
        }
    }
    for (const [id,s] of sessions) {
        if (!s.p.isValid) { leave(id); continue; }
        try {
            if (s.cfg && tick>=s.checkParty) {
                if (s.day>=2 && !inTrial(s,tick) && !s.voice && !s.p.isSleeping && s.active())
                    party(s,tick,sessions,storms.has(s.p.dimension.id.split(':').pop()));
                s.checkParty=Math.max(tick+80,s.checkParty);
            }
            if (s.voice) voiceTick(s,tick);
            if (s.echo) echoTick(s,tick);
            if (cycle%2===0) {
                if (s.actor) think(s,tick,scare,sessions);
                if (s.friend || s.watcher) company(s,tick,sessions);
            }
        } catch (e) {
            dismiss(s);
            endVoice(s,true);
            if (s.p.isValid) console.warn('The Xerex scene: ' + e);
        }
    }
},2);
