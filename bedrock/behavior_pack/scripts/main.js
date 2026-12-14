import { Difficulty, GameMode, Player, system, world } from '@minecraft/server';
import { advance, choose, cooldown, due, initial } from './rules.js';
import { settings } from './settings.js';
import { dismiss, distance, speak, think } from './visitors.js';
import { beginVoice, endVoice, manifest, scare, voiceTick } from './effects.js';

const sessions = new Map();
const progress = 'thexerex:progress';
const dayClock = () => world.getDay()*24000 + world.getTimeOfDay();

function leave(id) {
    const s = sessions.get(id);
    if (!s) return;
    sessions.delete(id);
    dismiss(s);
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
    if (s?.actor?.id === e.target.id && e.target.typeId === 'thexerex:el_gato' && system.currentTick >= s.greet) {
        speak(s);
        s.greet = system.currentTick + 80;
    }
});
world.afterEvents.entityLoad.subscribe(e => {
    const a = e.entity;
    if (!a.typeId.startsWith('thexerex:')) return;
    for (const s of sessions.values()) if (s.actor?.id === a.id) return;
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
    if (s.voice || p.isSleeping) return;
    const hour = clock % 24000;
    const night = hour >= 13000 && hour < 23000;
    const mining = tick < s.miningUntil;
    let tense = dark || night || mining || s.actor?.isValid || state.previous === 'silence';
    if (!tense && state.voiceWait > 0 && state.voiceWait <= 31) {
        tense = dim.getBiome(at).id.includes('forest') ||
            (dim.getSkyLightLevel(at) < 12 && dim.getPlayers({location:at,maxDistance:48}).length === 1);
    }
    if (s.audio.memeEnabled && due(state,cfg,s.day,tense,Math.random())) {
        const cave = at.y < 63 && dim.getSkyLightLevel(at) === 0;
        beginVoice(s,tick,cave);
        return;
    }
    if (s.day > state.chapter && s.day > 1) state.wait = Math.min(state.wait,12);
    if (--state.wait > 0) return;
    const ctx = {night, dark, mining, late:night && hour >= 17500,
        covered:dim.getSkyLightLevel(at) < 12, forest:dim.getBiome(at).id.includes('forest'),
        alone:dim.getPlayers({location:at,maxDistance:48}).length === 1};
    const cue = choose(state,s.day,cfg,events,ctx,Math.random());
    const appeared = cue && manifest(s,cue,tick);
    state.visits = Math.min(6,Math.max(0,state.visits + (appeared ? 1 : -1)));
    state.chapter = s.day;
    state.previous = cue ?? '';
    state.wait = cooldown(s.day,state,cfg,Math.random());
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
        const cfg = settings(null,'world'), events = settings(null,'events');
        for (const p of players) {
            if (p.getGameMode() === GameMode.Spectator || p.getComponent('minecraft:health')?.currentValue <= 0) {
                leave(p.id);
                continue;
            }
            let s = sessions.get(p.id);
            if (!s) {
                const data = p.getDynamicProperty(progress);
                s = {p, canAttack:() => p.getGameMode() !== GameMode.Creative && world.getDifficulty() !== Difficulty.Peaceful,
                    state:data ? JSON.parse(String(data)) : initial(), last:p.location,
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
            if (s.voice) voiceTick(s,tick);
            if (s.actor && cycle%2 === 0) think(s,tick,scare);
        } catch (e) {
            dismiss(s);
            endVoice(s,true);
            if (s.p.isValid) console.warn('The Xerex scene: ' + e);
        }
    }
},2);
