// Durable state is deliberately separate from session clocks and live entities.
export const stages = {
    cat:1, question:2, steps:2, knock:2, breath:2, silhouette:2, window:2, drone:2,
    craude:3, sign:3, watcher:3, mine:3, glimpse:3, silence:3, scream:3, storage:3,
    disconnect:4, distort:4, flicker:4, hunt:5, scare:5,
    roof:3, home:1, grove:2, trail:2, cross:2, cavern:2, shadow:3, door:3, storm:3,
    blackout:4, lull:2, moon:4, triad:5, vigil:3, empty:3, vanish:4, whisper:2, search:2, shock:4
};
const encounters = new Set(['cat','question','silhouette','window','watcher','mine','hunt','roof','home','grove','door','search','triad','vigil']);
export const defaults = {
    origins: {finalePower:1,originRate:1,trialPressure:1,afterRate:1},
    party: {groupEvents:true, privateEvents:true, imitate:true, copyRate:1, groupIntensity:1,
        groupChase:true, visitorLimit:6, sharing:true, relay:true, chorus:true},
    client: {groupJumps:true, phantoms:true, volume:.75, jumpscares:true, distortions:true, lightingEffects:true, flashes:false, intenseLighting:false, atmosphere:.75},
    voice: {memeEnabled:true, memeVolume:1, memeSpatial:true, memeEntitySync:true, memeSubtitles:true, memeVisualEffects:true, listenClips:true},
    world: {intensity:1, appearanceFrequency:1, difficulty:1, daySpeed:1, scareChance:.32,
        memeEnabled:true, memeFrequency:1, memeMinMinutes:10, memeMaxMinutes:25},
    mind: {adaptiveAI:true, companion:true, corruption:true, clips:true, rareRate:1, tension:1, pursuit:1},
    caseLocal: {originVolume:.8,originJumps:true,originFX:true,originNews:true,storyNews:true, storyVolume:.8, storyJumps:true, storyVisual:true},
    caseWorld: {structures:1, storyRate:1, storyFear:1},
    events: Object.fromEntries(Object.keys(stages).map(k => [k,true]))
};
export const ranges = {
    finalePower:[0,3,.1],originRate:[0,3,.1],trialPressure:[0,2,.1],afterRate:[0,2,.1],originVolume:[0,1,.05],
    copyRate:[0,4,.1], groupIntensity:[0,3,.1], visitorLimit:[1,24,1],
    structures:[0,2,.1], storyRate:[0,2,.1], storyFear:[0,2,.1], storyVolume:[0,1,.05],
    atmosphere:[0,1,.05], rareRate:[0,4,.1], tension:[0,3,.1], pursuit:[0,3,.1],
    volume:[0,1,.05], memeVolume:[0,1,.05], intensity:[.1,3,.1], appearanceFrequency:[0,4,.1],
    difficulty:[.25,2,.05], daySpeed:[.1,20,.1], scareChance:[0,1,.01],
    memeFrequency:[.1,5,.1], memeMinMinutes:[1,240,1], memeMaxMinutes:[1,240,1]
};

export function sanitize(page, values) {
    const result = {...defaults[page]};
    for (const key of Object.keys(result)) {
        const val = values?.[key];
        if (typeof val !== typeof result[key]) continue;
        if (typeof val === 'boolean') result[key] = val;
        else if (Number.isFinite(val)) {
            const [min,max,step] = ranges[key];
            result[key] = Math.max(min, Math.min(max, Math.round(Math.round(val / step) * step * 100) / 100));
        }
    }
    return result;
}

export function initial() {
    return {lived:0, chapter:0, dark:0, roam:0, visits:0, previous:'', line:0,
        voiceAge:0, voiceWait:null, places:[], combat:0, flight:0, nights:0, samples:0, fragmentWait:0,
        rareWait:null, lastRare:'', lastClip:'', region:'', company:false, mood:.93+Math.random()*.14, wait:25 + Math.floor(Math.random()*45)};
}

export function advance(state, elapsed, speed, dark, moving) {
    state.lived += speed * Math.max(20, Math.min(elapsed,24000));
    state.dark = Math.max(0,Math.min(120,state.dark + (dark ? 1 : -3)));
    state.roam = Math.max(0,Math.min(60,state.roam + (moving ? 2 : -1)));
    return 1 + Math.floor(state.lived/24000);
}

export function interval(cfg, roll) {
    const a = cfg.memeMinMinutes, b = cfg.memeMaxMinutes;
    return Math.min(a,b)*60 + Math.round(Math.abs(a-b)*60 * roll**cfg.memeFrequency);
}

// Called once per active second, never during playback, sleep or offline time.
export function due(state, cfg, day, tense, roll) {
    if (day < 2 || !cfg.memeEnabled) return false;
    state.voiceWait ??= interval(cfg, Math.random());
    state.voiceWait--;
    state.voiceAge++;
    const a = cfg.memeMinMinutes, b = cfg.memeMaxMinutes;
    if (state.voiceAge < Math.min(a,b)*60) return false;
    return state.voiceAge >= Math.max(a,b)*60 || state.voiceWait <= 0 ||
        (state.voiceWait <= 30 && tense && roll < .1);
}

export function cooldown(day, state, cfg, roll) {
    const seconds = 182/Math.min(5,Math.sqrt(day)) - Math.min(40,day*3) - state.dark*.13 + state.visits*5;
    return Math.max(12,Math.floor(seconds * (.6 + roll*.9) / cfg.intensity /
        (day === 1 ? Math.max(1,cfg.appearanceFrequency) : 1)));
}

export function choose(s, day, cfg, events, ctx, roll) {
    const weight = key => events[key] && day >= stages[key] && (key !== 'hunt' || cfg.pursuit !== 0) ? (encounters.has(key) ? cfg.appearanceFrequency : 1) : 0;
    const first = ['', 'cat','question','craude','cat','hunt'][day];
    if (s.chapter < day && first && weight(first)) return first;
    const pool = ['cat','watcher','sign','craude','storage','distort','disconnect','flicker','hunt'];
    if (ctx.allowTension) {
        if (ctx.covered) pool.push('door','cross');
        else pool.push('roof','grove');
        if (ctx.storm) pool.push('storm','storm','storm');
        if (ctx.mining || ctx.cave) pool.push('cavern','cavern');
        if (s.roam > 8) pool.push('trail','trail');
        if (cfg.clips && cfg.memeEnabled && s.fragmentWait <= 0) pool.push('whisper','whisper');
        if (cfg.companion) {
            pool.push('search');
            if (ctx.covered) pool.push('home');
        }
        pool.push('shadow','blackout','lull');
        if (ctx.sudden && events.scare) pool.push('shock');
        if (s.previous === 'lull') pool.push('watcher','shadow');
    }
    if (day === 2) pool.push('question');
    if (ctx.night) pool.push('steps','drone','silhouette','scream');
    if (ctx.late) pool.push('knock','knock');
    if (ctx.dark || ctx.alone) pool.push('breath','glimpse','silence','watcher');
    if (ctx.covered) pool.push('window','cat');
    if (ctx.forest || s.roam > 25) pool.push('silhouette','silhouette','steps','hunt');
    if (ctx.mining) pool.push('mine','mine','mine','mine','mine','mine');
    if (s.visits >= 2) pool.push('drone','breath','craude');
    const allowed = pool.filter(k => day === 1 || k !== s.previous);
    let n = roll * allowed.reduce((total,k) => total + weight(k),0);
    return allowed.find(k => (n -= weight(k)) < 0);
}

export const rareDelay = (rate, roll) => rate > 0 ? Math.max(1200,Math.floor((4500+roll*9000)/rate)) : Infinity;

export function rare(s,day,cfg,events,ctx,roll) {
    if (!cfg.rareRate || day<3 || s.rareWait>0) return;
    const choices = [];
    if (ctx.night && !ctx.covered && ctx.sky) choices.push('moon');
    if (ctx.present) choices.push('vanish');
    else if (cfg.clips && cfg.memeEnabled && !s.fragmentWait && (!s.voiceWait || s.voiceWait>36)) choices.push('empty');
    if (cfg.companion && cfg.appearanceFrequency) {
        choices.push('vigil');
        if (events.cat && events.watcher) choices.push('triad');
    }
    const pool = choices.filter(k => day>=stages[k] && events[k] && k!==s.lastRare);
    return pool[Math.floor(roll*pool.length)];
}

// Sample one cell every five seconds. Coordinates are local to one dimension.
export function remember(s, pos, region, shelter, mining, night) {
    if (s.region !== region) { s.region=region; s.places=[]; }
    let cell = s.places.find(c=>Math.hypot(pos.x-c.x,pos.y-c.y,pos.z-c.z)<6);
    if (!cell) {
        if (s.places.length>=8) s.places.splice(s.places.indexOf(s.places.reduce((a,b)=>a.hits<b.hits?a:b)),1);
        cell={x:Math.floor(pos.x),y:Math.floor(pos.y),z:Math.floor(pos.z),hits:0};
        s.places.push(cell);
    }
    cell.hits=Math.min(30,cell.hits+1);
    cell.mine ||= mining;
    cell.house=shelter && !mining;
    s.samples=(s.samples+1)%30;
    if (!s.samples) for (const place of s.places) place.hits=Math.floor(place.hits/2);
    s.nights=Math.max(-20,Math.min(20,s.nights+(night?1:-1)));
    s.combat=Math.max(0,s.combat-1);
    s.flight=Math.max(0,s.flight-1);
}

export function familiar(s,pos,mining) {
    let best, top=2;
    for (const c of s.places) {
        const d=Math.hypot(pos.x-c.x,pos.y-c.y,pos.z-c.z);
        const score=c.hits + ((mining ? c.mine : c.house) ? 1 : 0);
        if (d>=4 && d<21 && score>top) { top=score; best=c; }
    }
    return best;
}
