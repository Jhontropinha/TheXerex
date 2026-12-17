import { ahead, appear, fixture, offset, property, companion, observe, dismiss, distance } from './visitors.js';
import { lines, mouth } from './timeline.js';

const revealTime = lines.find(l => l.key === 'virus').start;

/** @param {import('./types.js').Scene} s */
export function sound(s, key, location, level = 1) {
    const volume = s.local.volume * level;
    if (volume > 0) s.p.playSound('thexerex.' + key, location ? {volume,location} : {volume});
}

/** @param {import('./types.js').Scene} s */
function fade(s, red, duration) {
    if (!s.local.lightingEffects || !s.local.atmosphere) return;
    s.p.camera.fade({
        fadeColor:{red:s.local.atmosphere*(s.local.intenseLighting ? red : red*.25),green:0,blue:0},
        fadeTime:{fadeInTime:s.local.flashes ? .1 : .65,holdTime:duration,fadeOutTime:.8}
    });
}

/** @param {import('./types.js').Scene} s */
export function scare(s) {
    if (!s.events.scare || !s.local.jumpscares || s.voice) return;
    const source=s.friend?.isValid && s.lost ? s.friend : s.actor;
    const cat=source?.typeId==='thexerex:el_gato' || (!source && s.miningUntil<=0);
    const key=source?.typeId==='thexerex:message' ? 'craude_shock' : cat ? 'cat_shock' : 'scare';
    const far=!source?.isValid || distance(s.p.location,source.location)>9;
    const subtle=s.day<5 || s.state.flight>4 || far || s.cfg.intensity<.7;
    const look=s.p.getViewDirection();
    const point=offset(s.p.getHeadLocation(),look,subtle ? 1.35 : .8);
    if (subtle) { point.x+=look.z*.91; point.z-=look.x*.91; }
    if (!far || Math.random()<.65) s.p.spawnParticle('thexerex:'+(key==='scare'?'face':key),point);
    sound(s,key,far ? ahead(s.p,-2) : source.location,subtle ? .65 : 1);
    if (!subtle && s.local.flashes) fade(s,.65,.1);
}

/** @param {import('./types.js').Scene} s */
export function manifest(s, key, tick) {
    const {p, state, local} = s;
    const behind = ahead(p,-2);
    switch (key) {
        case 'whisper': case 'empty': fragment(s,tick,key==='empty'); break;
        case 'home': case 'vigil': return companion(s,tick,key);
        case 'lull': break;
        case 'shock': scare(s); break;
        case 'triad':
            dismiss(s);
            appear(s,'cat',tick,true);
            companion(s,tick,'triad');
            observe(s,tick);
            return true;
        case 'vanish': dismiss(s); sound(s,'rift',behind,local.atmosphere); break;
        case 'trail': case 'cross':
            s.echo=key;
            s.echoCount=key==='trail'?4:3;
            s.echoAt=tick;
            break;
        case 'moon':
            if (local.lightingEffects && local.atmosphere) {
                const moon=ahead(p,14);
                moon.y+=10;
                if (p.dimension.isChunkLoaded(moon)) p.spawnParticle('thexerex:moon',moon);
            }
            break;
        case 'shadow':
            if (local.distortions && local.atmosphere) {
                const at=ahead(p,4);
                at.y+=1.4;
                p.spawnParticle('thexerex:shadow',at);
            }
            break;
        case 'blackout': case 'storm': case 'cavern':
            sound(s,key,behind,local.atmosphere);
            if (key!=='cavern') fade(s,.12,.2);
            break;
        case 'knock': {
            const at = fixture(p,false);
            if (at) sound(s,'knock',at);
            else if (s.events.steps) sound(s,'steps',behind);
            break;
        }
        case 'craude':
            if (Math.random()<.5) companion(s,tick);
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
export function stopAmbience(s) {
    if (!s.originSound) return;
    if (s.p.isValid) {
        try { s.p.runCommand('stopsound @s thexerex.origin_'+s.originSound); } catch { /* host can disable in-game commands */ }
    }
    s.originSound=undefined;
}

/** @param {import('./types.js').Scene} s */
export function beginVoice(s,tick,cave,clip=undefined,empty=false,sharedOrigin=undefined) {
    if (s.voice || !s.cfg.memeEnabled || !s.audio.memeEnabled) return;
    stopAmbience(s);
    s.echo=undefined;
    if (!sharedOrigin && !clip && s.audio.memeEntitySync) {
        if (!s.actor?.isValid && Math.random()<.5) appear(s,'cat',tick,true);
        if (s.cfg.companion && Math.random()<.66) companion(s,tick);
    }
    const spatial = s.audio.memeSpatial;
    const key = clip ? 'clip_'+clip.key : !spatial ? 'el_gato' : cave ? 'el_gato_cave' : 'el_gato_3d';
    const speaker=clip && !clip.gato ? s.friend : s.actor?.typeId==='thexerex:el_gato' ? s.actor : undefined;
    const origin = sharedOrigin ?? (!empty && speaker?.isValid ? speaker.getHeadLocation() : ahead(s.p,-3));
    s.voice = {start:tick,key,follower:!!sharedOrigin,reveal:!sharedOrigin && !clip && s.day >= 3 && Math.random() < .5, line:undefined,
        length:clip ? clip.end-clip.start : 62380, offset:clip?.start ?? 0};
    if (!clip) {
        s.state.voiceAge = 0;
        s.state.voiceWait = null;
    }
    s.state.fragmentWait=120+Math.floor(Math.random()*180);
    s.state.wait = Math.max(12,s.state.wait);
    const keep=tick+Math.ceil(s.voice.length/50)+42;
    if (!sharedOrigin && s.actor?.isValid) s.expires=Math.max(s.expires||0,keep);
    if (!sharedOrigin && s.friend?.isValid) s.until=Math.max(s.until||0,keep);
    sound(s,key,spatial ? origin : undefined,s.audio.memeVolume);
    return origin;
}

/** @param {import('./types.js').Scene} s */
export function endVoice(s, stop) {
    if (!s.voice) return;
    const {key,caption} = s.voice;
    s.voice = undefined;
    if (stop && s.p.isValid) {
        // Script API 2.4 has no individual SoundInstance. Only target this listener and our sound.
        try { s.p.runCommand('stopsound @s thexerex.' + key); } catch { /* command disabled by host */ }
    }
    if (caption && s.p.isValid) s.p.onScreenDisplay.setActionBar('');
    property(s.actor,'mouth',0);
    property(s.actor,'accent',0);
    property(s.friend,'accent',0);
}

/** @param {import('./types.js').Scene} s */
export function voiceTick(s,tick) {
    const v = s.voice;
    const elapsed = (tick-v.start)*50;
    const ms = elapsed+v.offset;
    if (v.key.startsWith('clip_') && (!s.cfg.clips || !s.audio.listenClips)) return endVoice(s,true);
    if (!s.audio.memeEnabled || !s.cfg.memeEnabled) return endVoice(s,true);
    if (elapsed >= v.length) return endVoice(s,false);
    const line = lines.find(l => ms >= l.start && ms < l.end);
    v.line=!v.follower && s.audio.memeEntitySync ? line : undefined;
    const caption = s.audio.memeSubtitles ? line : undefined;
    if (v.caption !== caption || (caption && tick-v.captionTick >= 30)) {
        s.p.onScreenDisplay.setActionBar(caption ? {translate:'thexerex.voice.' + caption.key} : '');
        v.caption = caption;
        v.captionTick = tick;
    }
    if (v.follower) return;
    const peak = line?.gato && Math.abs(ms-line.peak) < 130;
    if (v.reveal && ms >= revealTime) {
        v.reveal = false;
        if (s.audio.memeVisualEffects && s.local.distortions) fade(s,.25,.15);
        observe(s,tick);
    }
    if (s.friend?.isValid) {
        const power=mouth[Math.floor(ms/100)] || 0;
        property(s.friend,'accent',v.line ? (s.lost ? 10-Math.floor(power/2) : peak?10:Math.floor(power/2)) : 0);
    }
    if (s.actor?.isValid) {
        const speaking = s.audio.memeEntitySync && line?.gato;
        const level = speaking ? mouth[Math.floor(ms/100)] : 0;
        property(s.actor,'mouth',s.actor.typeId === 'thexerex:el_gato' ? level : 0);
        property(s.actor,'accent',speaking && peak ? 10 : Math.floor(level/3));
    }
}

/** @param {import('./types.js').Scene} s */
export function echoTick(s,tick) {
    if (s.voice || !s.events[s.echo]) { s.echo=undefined; return; }
    if (tick<s.echoAt) return;
    const trail=s.echo==='trail', look=s.p.getViewDirection();
    const at=trail ? ahead(s.p,-2) : offset(s.p.getHeadLocation(),{x:look.z,y:0,z:-look.x},s.echoCount%2 ? -4:4);
    sound(s,trail?'steps':'knock',at,s.local.atmosphere);
    s.echoAt=tick+(trail?23:28);
    if (--s.echoCount<=0) s.echo=undefined;
}

/** @param {import('./types.js').Scene} s */
export function fragment(s,tick,empty=false) {
    if (s.voice || !s.cfg.clips || !s.audio.listenClips || !s.cfg.memeEnabled || !s.audio.memeEnabled ||
        s.state.fragmentWait>0 || s.state.voiceWait!==null && s.state.voiceWait<=36) return;
    if (empty && (s.actor?.isValid || s.friend?.isValid || s.watcher?.isValid)) return;
    const cat=s.actor?.typeId==='thexerex:el_gato', friend=s.friend?.isValid;
    const pool=lines.filter(l=>l.key!==s.state.lastClip && (s.day>=4 || l.start<30000) &&
        ((!cat && !friend) || (l.gato ? cat : friend)));
    const clip=pool[Math.floor(Math.random()*pool.length)];
    if (!clip) return;
    s.state.lastClip=clip.key;
    beginVoice(s,tick,false,clip,empty);
}
