// Durable state is deliberately separate from session clocks and live entities.
export const stages = {
    cat:1, question:2, steps:2, knock:2, breath:2, silhouette:2, window:2, drone:2,
    craude:3, sign:3, watcher:3, mine:3, glimpse:3, silence:3, scream:3, storage:3,
    disconnect:4, distort:4, flicker:4, hunt:5, scare:5
};
const encounters = new Set(['cat','question','silhouette','window','watcher','mine','hunt']);
export const defaults = {
    client: {volume:.75, jumpscares:true, distortions:true, lightingEffects:true, flashes:false, intenseLighting:false},
    voice: {memeEnabled:true, memeVolume:1, memeSpatial:true, memeEntitySync:true, memeSubtitles:true, memeVisualEffects:true},
    world: {intensity:1, appearanceFrequency:1, difficulty:1, daySpeed:1, scareChance:.32,
        memeEnabled:true, memeFrequency:1, memeMinMinutes:10, memeMaxMinutes:25},
    events: Object.fromEntries(Object.keys(stages).map(k => [k,true]))
};
export const ranges = {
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
        voiceAge:0, voiceWait:null, wait:25 + Math.floor(Math.random()*45)};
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
    const weight = key => events[key] && day >= stages[key] ? (encounters.has(key) ? cfg.appearanceFrequency : 1) : 0;
    const first = ['', 'cat','question','craude','cat','hunt'][day];
    if (s.chapter < day && first && weight(first)) return first;
    const pool = ['cat','watcher','sign','craude','storage','distort','disconnect','flicker','hunt'];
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
