import { ahead, appear, fixture, offset, property } from './visitors.js';
import { lines, mouth } from './timeline.js';

const revealTime = lines.find(l => l.key === 'virus').start;

/** @param {import('./types.js').Scene} s */
function sound(s, key, location, level = 1) {
    const volume = s.local.volume * level;
    if (volume > 0) s.p.playSound('thexerex.' + key, location ? {volume,location} : {volume});
}

/** @param {import('./types.js').Scene} s */
function fade(s, red, duration) {
    if (!s.local.lightingEffects) return;
    s.p.camera.fade({
        fadeColor:{red:s.local.intenseLighting ? red : red*.25,green:0,blue:0},
        fadeTime:{fadeInTime:s.local.flashes ? .1 : .65,holdTime:duration,fadeOutTime:.8}
    });
}

/** @param {import('./types.js').Scene} s */
export function scare(s) {
    if (!s.events.scare || !s.local.jumpscares || s.voice) return;
    s.p.spawnParticle('thexerex:face',offset(s.p.getHeadLocation(),s.p.getViewDirection(),.8));
    sound(s,'scare',s.p.location);
    if (s.local.flashes) fade(s,.65,.1);
}

/** @param {import('./types.js').Scene} s */
export function manifest(s, key, tick) {
    const {p, state, local} = s;
    const behind = ahead(p,-2);
    switch (key) {
        case 'knock': {
            const at = fixture(p,false);
            if (at) sound(s,'knock',at);
            else if (s.events.steps) sound(s,'steps',behind);
            break;
        }
        case 'craude':
            p.sendMessage({translate:'thexerex.craude.'+state.line});
            state.line = state.line === 3 ? 1+Math.floor(Math.random()*3) : state.line+1;
            sound(s,'craude',behind);
            break;
        case 'storage': p.onScreenDisplay.setActionBar({translate:'thexerex.storage'}); break;
        case 'disconnect':
            if (local.distortions) p.onScreenDisplay.setTitle({translate:'thexerex.lost'}, {
                subtitle:{translate:'thexerex.reason'},fadeInDuration:4,stayDuration:30,fadeOutDuration:15});
            break;
        case 'glimpse':
            if (local.distortions && local.jumpscares) p.spawnParticle('thexerex:face',ahead(p,4));
            break;
        case 'silence':
            // Withhold our next events instead of muting another add-on or the player's music.
            s.quietUntil = tick + 110;
            fade(s,0,.65);
            break;
        case 'flicker': fade(s,.1,.1); break;
        case 'distort':
            if (local.distortions) fade(s,.42,.3);
            sound(s,key,behind);
            break;
        case 'scream': sound(s,key,ahead(p,-10)); break;
        case 'steps': case 'drone': case 'breath': sound(s,key,behind); break;
        default: {
            const spawned = appear(s,key,tick);
            if (spawned && key === 'hunt') sound(s,key,s.actor.location);
            if (!spawned && key !== 'sign' && s.day > 1 && s.events.breath) sound(s,'breath',behind);
            return spawned;
        }
    }
    return false;
}

/** @param {import('./types.js').Scene} s */
export function beginVoice(s,tick,cave) {
    if (s.voice || !s.cfg.memeEnabled || !s.audio.memeEnabled) return;
    if (!s.actor?.isValid && s.audio.memeEntitySync && Math.random() < .5) appear(s,'cat',tick,true);
    const spatial = s.audio.memeSpatial;
    const key = !spatial ? 'el_gato' : cave ? 'el_gato_cave' : 'el_gato_3d';
    const origin = s.actor?.isValid ? s.actor.getHeadLocation() : ahead(s.p,-3);
    s.voice = {start:tick,key,reveal:s.day >= 3 && Math.random() < .5, line:undefined};
    s.state.voiceAge = 0;
    s.state.voiceWait = null;
    s.state.wait = Math.max(12,s.state.wait);
    if (s.actor?.isValid) s.expires = tick+1290;
    sound(s,key,spatial ? origin : undefined,s.audio.memeVolume);
}

/** @param {import('./types.js').Scene} s */
export function endVoice(s, stop) {
    if (!s.voice) return;
    const {key,line} = s.voice;
    s.voice = undefined;
    if (stop && s.p.isValid) {
        // Script API 2.4 has no individual SoundInstance. Only target this listener and our sound.
        try { s.p.runCommand('stopsound @s thexerex.' + key); } catch { /* command disabled by host */ }
    }
    if (line && s.p.isValid) s.p.onScreenDisplay.setActionBar('');
    property(s.actor,'mouth',0);
    property(s.actor,'accent',0);
}

/** @param {import('./types.js').Scene} s */
export function voiceTick(s,tick) {
    const v = s.voice;
    const ms = (tick-v.start)*50;
    if (!s.audio.memeEnabled || !s.cfg.memeEnabled) return endVoice(s,true);
    if (ms >= 62380) return endVoice(s,false);
    const line = lines.find(l => ms >= l.start && ms < l.end);
    const caption = s.audio.memeSubtitles ? line : undefined;
    if (v.line !== caption || (caption && tick-v.captionTick >= 30)) {
        s.p.onScreenDisplay.setActionBar(caption ? {translate:'thexerex.voice.' + caption.key} : '');
        v.line = caption;
        v.captionTick = tick;
    }
    const peak = line?.gato && Math.abs(ms-line.peak) < 130;
    if (v.reveal && ms >= revealTime) {
        v.reveal = false;
        if (s.audio.memeVisualEffects && s.local.distortions) fade(s,.25,.15);
        if (s.events.watcher && (!s.actor?.isValid || s.actor.typeId !== 'thexerex:el_gato')) appear(s,'watcher',tick,true);
    }
    if (s.actor?.isValid) {
        const speaking = s.audio.memeEntitySync && line?.gato;
        const level = speaking ? mouth[Math.floor(ms/100)] : 0;
        property(s.actor,'mouth',s.actor.typeId === 'thexerex:el_gato' ? level : 0);
        property(s.actor,'accent',speaking && peak ? 10 : Math.floor(level/3));
    }
}
