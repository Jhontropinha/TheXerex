export function offset(o, v, n) {
    return {x:o.x+v.x*n, y:o.y+v.y*n, z:o.z+v.z*n};
}
export const distance = (a,b) => Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z);
/** @param {import('@minecraft/server').Player} p */
export function ahead(p, n) {
    const yaw = p.getRotation().y * Math.PI / 180;
    return offset(p.location, {x:-Math.sin(yaw), y:0, z:Math.cos(yaw)}, n);
}
/** @param {import('@minecraft/server').Entity} entity */
export function property(entity, key, value) {
    if (!entity?.isValid) return;
    const name = 'thexerex:' + key;
    if (entity.getProperty(name) !== value) entity.setProperty(name,value);
}

/** @param {import('@minecraft/server').Dimension} dim */
function block(dim, at) {
    if (at.y < dim.heightRange.min || at.y >= dim.heightRange.max) return;
    return dim.getBlock(at);
}

function floor(dim, at) {
    const p = {x:Math.floor(at.x)+.5,y:Math.floor(at.y),z:Math.floor(at.z)+.5};
    for (const dy of [0,1,-1,2,-2]) {
        p.y = Math.floor(at.y) + dy;
        const base = block(dim,{...p,y:p.y-1});
        if (base && !base.isAir && !base.isLiquid && block(dim,p)?.isAir && block(dim,{...p,y:p.y+1})?.isAir) return p;
    }
}

/** @param {import('@minecraft/server').Player} p */
export function fixture(p, window) {
    const o = p.location, at = {...o,y:Math.floor(o.y)+1};
    for (let r=1; r<=6; r++) {
        for (let i=-r; i<r; i++) {
            for (const [x,z] of [[i,-r],[r,i],[-i,r],[-r,-i]]) {
                at.x = Math.floor(o.x)+x; at.z = Math.floor(o.z)+z;
                const type = block(p.dimension,at)?.typeId;
                if (window ? type?.includes('glass') : type?.endsWith('_door')) {
                    if (!window) return at;
                    return floor(p.dimension, {x:at.x+Math.round(x/r), y:o.y, z:at.z+Math.round(z/r)});
                }
            }
        }
    }
}

/** @param {import('@minecraft/server').Player} p */
function spot(p, cue, day) {
    if (cue === 'window') return fixture(p,true);
    if (cue === 'sign') return floor(p.dimension,ahead(p,2));
    const yaw = p.getRotation().y * Math.PI / 180;
    for (let i=0; i<8; i++) {
        const angle = yaw + (i < 4 ? (day >= 4 || cue === 'mine' ? Math.PI : 0) : Math.PI) +
            (Math.random()-.5)*(i < 4 ? 1.4 : 5);
        const n = (cue === 'silhouette' ? 13 : 4) + Math.random()*5;
        const pos = floor(p.dimension,offset(p.location,{x:-Math.sin(angle),y:0,z:Math.cos(angle)},n));
        if (pos) return pos;
    }
}

/** @param {import('./types.js').Scene} s */
export function dismiss(s) {
    if (s.actor?.isValid) s.actor.remove();
    s.actor = undefined;
}

/** @param {import('./types.js').Scene} s */
export function speak(s) {
    if (s.voice || (s.day === 2 && !s.events.question)) return;
    const line = s.day === 1 ? Math.floor(Math.random()*3) : s.day === 2 ? 3 :
        s.day === 3 ? 4 + Math.floor(Math.random()*2) : 6;
    s.p.sendMessage({translate:'thexerex.cat.' + line});
}

/** @param {import('./types.js').Scene} s */
export function appear(s, cue, tick, quiet = false) {
    if (!s.events[cue] || (cue !== 'sign' && !s.cfg.appearanceFrequency)) return false;
    const pos = spot(s.p,cue,s.day);
    if (!pos) return false;
    if (cue === 'sign') {
        const board = s.p.dimension.spawnEntity('thexerex:message',pos);
        board.nameTag = '§8— §4Craude §8—';
        board.lookAt(s.p.getHeadLocation());
        s.p.onScreenDisplay.setActionBar({translate:'thexerex.sign'});
        return false;
    }
    dismiss(s);
    const cat = cue === 'cat' || cue === 'question' || (cue === 'window' && s.day < 3);
    const a = s.actor = s.p.dimension.spawnEntity(cat ? 'thexerex:el_gato' : 'thexerex:xerex',pos);
    property(a,'variant',cat ? Math.min(2,Math.max(0,s.day-3)) : Number(s.day >= 3));
    Object.assign(s,{cue, born:tick, expires:tick+(cue === 'silhouette' ? 120 : s.day < 3 ? 900 : 560),
        gaze:0, chase:0, attack:0, scared:false, side:Math.random() < .5 ? -1 : 1});
    a.lookAt(s.p.getHeadLocation());
    if (cat && !quiet && s.day <= 2) speak(s);
    return true;
}

// Probe a small fan of routes only when moving. Do not break doors, tunnel or cross cliffs.
/** @param {import('@minecraft/server').Entity} a */
function step(a, target, speed, side) {
    if (!a.isOnGround && !a.isInWater) return;
    const o = a.location, yaw = Math.atan2(target.z-o.z,target.x-o.x);
    for (const turn of [0,.85,-.85,1.6,-1.6]) {
        const v = {x:Math.cos(yaw+turn*side),y:0,z:Math.sin(yaw+turn*side)};
        const next = offset(o,v,.85);
        const feet = block(a.dimension,next);
        if (!feet || !block(a.dimension,{...next,y:o.y+1})?.isAir) continue;
        const jump = !feet.isAir && !feet.isLiquid;
        if (jump && !block(a.dimension,{...next,y:o.y+2})?.isAir) continue;
        if (!jump && !a.isInWater && block(a.dimension,{...next,y:o.y-1})?.isAir &&
                block(a.dimension,{...next,y:o.y-2})?.isAir) continue;
        a.applyImpulse({x:v.x*speed,y:jump ? .43 : 0,z:v.z*speed});
        return;
    }
}

/** @param {import('./types.js').Scene} s */
export function think(s, tick, scare) {
    const {actor:a, p, day} = s;
    if (!a?.isValid) { s.actor = undefined; return; }
    const o = p.getHeadLocation(), target = a.getHeadLocation(), dist = distance(o,target);
    if (tick >= s.expires || dist > 42 || !s.events[s.cue] || !s.cfg.appearanceFrequency) return dismiss(s);
    a.lookAt(o);
    if (s.voice || tick < s.quietUntil) {
        property(a,'motion',0);
        return;
    }
    const v = p.getViewDirection();
    const length = Math.max(.001,dist);
    const dir = {x:(target.x-o.x)/length,y:(target.y-o.y)/length,z:(target.z-o.z)/length};
    const facing = v.x*dir.x+v.y*dir.y+v.z*dir.z > .87;
    const clear = dist < .1 || ((facing || dist < 2.1) &&
        !p.dimension.getBlockFromRay(o,dir,{maxDistance:dist,includePassableBlocks:false}));
    const watched = facing && clear;
    s.gaze = watched ? s.gaze+4 : 0;
    if (s.cue === 'window' || s.cue === 'silhouette') {
        if (s.gaze >= 20 || dist < 3) dismiss(s);
        return;
    }
    const hostile = day >= 4 && s.canAttack();
    if (!hostile) s.chase = 0;
    if (a.typeId === 'thexerex:el_gato') property(a,'variant',Math.min(2,Math.max(0,day-3)));
    if (s.gaze > 32 && day >= 3 && !hostile) return dismiss(s);
    if (hostile && tick-s.born > 65 && tick >= s.chase && tick >= (s.check ?? 0)) {
        s.check = tick+40;
        const chance = .12 + Math.min(day-4,6)*.045 + s.state.dark*.002 + (p.isSprinting ? .18 : 0);
        if (s.cue === 'hunt' || Math.random() < chance*s.cfg.difficulty) s.chase = tick + 90 + Math.random()*90;
        else if (s.gaze > 40 && Math.random() < .5) return dismiss(s);
    }
    const chasing = tick < s.chase;
    const moving = chasing || (dist > 4 && (day <= 2 || !watched));
    const motion = chasing ? 3 : !moving ? 0 : dist > 10 ? 2 : 1;
    property(a,'motion',motion);
    if (moving && dist > 1.4) step(a,p.location,chasing ? .23*s.cfg.difficulty : motion === 2 ? .16 : .09,s.side);
    if (chasing && dist < 2.1 && clear && tick >= s.attack) {
        s.attack = tick+26;
        p.applyDamage(Math.max(1,Math.round(3*s.cfg.difficulty)));
        if (!s.scared && day >= 5 && Math.random() < s.cfg.scareChance) {
            s.scared = true;
            scare(s);
        }
    }
}
