import { familiar } from './rules.js';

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
    return dim.isChunkLoaded(at) ? dim.getBlock(at) : undefined;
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
    if (cue === 'door') {
        const at=fixture(p,false);
        if (!at) return;
        const dx=at.x+.5-p.location.x, dz=at.z+.5-p.location.z;
        const mag=Math.max(.1,Math.hypot(dx,dz));
        return floor(p.dimension,{x:at.x+.5+dx/mag,y:p.location.y,z:at.z+.5+dz/mag});
    }
    if (cue === 'sign') return floor(p.dimension,ahead(p,2));
    const yaw = p.getRotation().y * Math.PI / 180;
    for (let i=0; i<8; i++) {
        const angle = yaw + (i < 4 ? (day >= 4 || cue === 'mine' ? Math.PI : 0) : Math.PI) +
            (Math.random()-.5)*(i < 4 ? 1.4 : 5);
        const n = (cue === 'silhouette' ? 13 : 4) + Math.random()*5;
        const candidate=offset(p.location,{x:-Math.sin(angle),y:0,z:Math.cos(angle)},n);
        if (cue==='roof') {
            for (let y=3;y<=12;y++) {
                const above={...candidate,y:Math.floor(candidate.y)+y};
                const id=block(p.dimension,above)?.typeId;
                if (id && /planks|stairs|slab|bricks|cobblestone/.test(id)) {
                    const top=floor(p.dimension,{...above,y:above.y+1});
                    if (top && top.y>above.y) return top;
                }
            }
            continue;
        }
        const pos=floor(p.dimension,candidate);
        if (pos && cue==='home' && p.dimension.getSkyLightLevel(pos)>10) continue;
        if (pos && cue==='grove' && !p.dimension.getBiome(pos).id.includes('forest')) continue;
        if (pos) return pos;
    }
}

/** @param {import('./types.js').Scene} s */
export function dismiss(s) {
    for (const a of [s.actor,s.friend,s.watcher,s.board]) if (a?.isValid) a.remove();
    s.actor=s.friend=s.watcher=s.board=undefined;
    s.originActor=undefined;
    s.flashback=0;
    s.group=undefined;
    s.echo=undefined;
}

/** @param {import('./types.js').Scene} s */
export function speak(s) {
    if (s.voice || (s.day === 2 && !s.events.question)) return;
    const line = s.day === 1 ? Math.floor(Math.random()*3) : s.day === 2 ? 3 :
        s.day === 3 ? 4 + Math.floor(Math.random()*2) : 6;
    s.p.sendMessage({translate:'thexerex.cat.' + line});
}

function full(s) {
    const limit=s.cfg.visitorLimit;
    return limit && s.p.dimension.getEntities({location:s.p.location,maxDistance:52,families:['thexerex'],
        closest:limit}).length>=limit;
}

/** @param {import('./types.js').Scene} s */
export function appear(s, cue, tick, quiet = false, fixed = undefined) {
    if (full(s) || !s.events[cue] || (cue !== 'sign' && !s.cfg.appearanceFrequency)) return false;
    const remembered = s.cfg.adaptiveAI && s.p.dimension.id===s.state.region && ['watcher','mine','hunt'].includes(cue)
        ? familiar(s.state,s.p.location,cue==='mine') : undefined;
    const pos=(fixed && floor(s.p.dimension,fixed)) || (remembered && floor(s.p.dimension,remembered)) || spot(s.p,cue,s.day);
    if (!pos) return false;
    if (cue === 'sign') {
        if (s.board?.isValid) s.board.remove();
        const board = s.board = s.p.dimension.spawnEntity('thexerex:message',pos);
        board.triggerEvent('thexerex:board');
        board.nameTag = '§8— §4Craude §8—';
        board.lookAt(s.p.getHeadLocation());
        s.p.onScreenDisplay.setActionBar({translate:'thexerex.sign'});
        return false;
    }
    if (s.actor?.isValid) s.actor.remove();
    if (s.watcher?.isValid) s.watcher.remove();
    s.watcher=undefined;
    const cat = ['cat','question','grove','search'].includes(cue) || (cue === 'window' && s.day < 3);
    s.group=undefined;
    const a = s.actor = s.p.dimension.spawnEntity(cat ? 'thexerex:el_gato' : 'thexerex:xerex',pos);
    property(a,'variant',cat ? Math.min(2,Math.max(0,s.day-3)) : Number(s.day >= 3));
    Object.assign(s,{cue, born:tick, expires:tick+(cue === 'silhouette' ? 120 : s.day < 3 ? 900 : 560),
        gaze:0, chase:0, chaseAgain:0, hideUntil:0, check:0, attack:0, scared:false, side:Math.random() < .5 ? -1 : 1});
    a.lookAt(s.p.getHeadLocation());
    if (cue==='search' || cue==='question' && Math.random()<.5) companion(s,tick);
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

// A group remembers connection tokens, never old Players or the sessions map itself.
export function member(s,id,sessions) {
    const t=sessions?.get(id);
    if (t?.p?.isValid && t.active() && !t.p.isSleeping && t.p.dimension.id===s.p.dimension.id &&
        s.group.members.some(m=>m.id===id && m.token===t.token) && distance(t.p.location,s.actor.location)<42) return t;
}

function targetFor(s,tick,sessions) {
    const g=s.group;
    if (!g) return s;
    const current=member(s,g.focus,sessions);
    if (current && tick<g.next) return current;
    g.next=tick+40;
    let best=-Infinity, selected=s;
    for (const m of g.members) {
        const t=member(s,m.id,sessions);
        if (!t || t.voice || m.id===g.copy) continue;
        const p=t.p;
        let score=(t.canAttack()?0:-30)-.15*distance(s.actor.location,p.location)+Math.random()*3;
        if (s.cfg.adaptiveAI) {
            score+=(p.isSprinting?3:0)+(t.state.company?0:5)+.06*(t.state.flight-t.state.combat);
            if (tick<s.chase && g.focus===m.id) score-=2;
        }
        if (score>best) { selected=t; best=score; }
    }
    if (g.focus!==selected.p.id) s.gaze=0;
    g.focus=selected.p.id;
    return selected;
}

function imitate(s,tick,p,dist,sessions) {
    const a=s.actor;
    const model=member(s,s.group.copy,sessions)?.p;
    if (!model || !s.cfg.imitate || !s.cfg.copyRate) { a.remove(); return; }
    const age=tick-s.born;
    if (age>340 || s.gaze>=40 || age>40 && dist<2.5) {
        a.nameTag='';
        const reveal=s.group.day>=9 && s.cfg.finalePower && s.cfg.originRate && Math.random()<.33;
        property(a,'variant',reveal?3:1);
        if (reveal) s.originActor=a.id;
        property(a,'gear',0);
        s.group.copy=undefined;
        s.gaze=0;
        s.chaseAgain=tick+24;
        const vanish=Math.random()<.31;
        if (s.group.day>=4 && Math.random()<s.cfg.scareChance) for (const m of s.group.members) {
            const t=member(s,m.id,sessions);
            if (!t || t.voice || reveal && !t.story?.originJumps || !t.local.groupJumps || !t.local.jumpscares || !t.events.scare) continue;
            const at=offset(t.p.getHeadLocation(),t.p.getViewDirection(),vanish?1.8:1);
            if (t.p.dimension.isChunkLoaded(at)) t.p.spawnParticle('thexerex:face',at);
            if (t.local.volume) t.p.playSound('thexerex.scare',{location:a.location,volume:t.local.volume});
        }
        if (vanish) a.remove();
        else if (s.group.day>=4 && s.cfg.groupChase && s.cfg.pursuit) s.chase=tick+130;
        return;
    }
    const run=model.isSprinting && dist>8;
    const pause=age%80<16 || s.gaze || dist<3.8;
    if (age%80<16) a.lookAt(model.getHeadLocation());
    property(a,'motion',pause?0:run?2:1);
    if (!pause) step(a,age%140>=45 && age%140<85 ? offset(a.location,model.getViewDirection(),-4):p.location,run ? .16 : .09,s.side);
}

/** @param {import('./types.js').Scene} s */
export function think(s, tick, scare, sessions=undefined) {
    const a=s.actor;
    if (!a?.isValid) { s.actor=undefined; s.group=undefined; return; }
    if (s.group && (!s.cfg.groupEvents || !s.cfg.groupIntensity || distance(a.location,s.p.location)>48)) { a.remove(); s.group=undefined; return; }
    const listener=targetFor(s,tick,sessions), p=listener.p;
    const day=s.group?.day ?? s.day;
    const o = p.getHeadLocation(), target = a.getHeadLocation(), dist = distance(o,target);
    if (tick >= s.expires || dist > 42 || !s.events[s.cue] || !s.cfg.appearanceFrequency) {
        a.remove();
        s.actor=undefined;
        return;
    }
    const origin=!!s.originActor && s.originActor===a.id;
    if (origin && (tick<s.sceneUntil || a.typeId==='thexerex:el_gato' || s.run && (tick<s.run.divert || (tick-s.born)%160<35))) {
        if (a.typeId==='thexerex:el_gato') property(a,'variant',catVariant(s,tick));
        const approach=tick<s.sceneUntil && s.origins.last===3 && dist>2;
        if (approach) step(a,p.location,.1,s.side);
        a.lookAt(s.friend?.isValid && tick%100<60?s.friend.getHeadLocation():o);
        property(a,'motion',approach?1:0);
        return;
    }
    const seeking = s.friend?.isValid && (s.voice || s.cue==='search' && tick-s.born<100);
    a.lookAt(seeking ? s.friend.getHeadLocation() : o);
    if (seeking && !s.voice && distance(a.location,s.friend.location)>2) {
        step(a,s.friend.location,.12,s.side);
        property(a,'motion',1);
        return;
    }
    if (s.voice || listener.voice || tick < s.quietUntil) {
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
    if (s.group?.copy) return imitate(s,tick,p,dist,sessions);
    if (['window','silhouette','roof','grove','door'].includes(s.cue)) {
        if (s.gaze >= 20 || dist < 3) { a.remove(); s.actor=undefined; }
        return;
    }
    const hostile = day >= 4 && listener.day>=4 && listener.canAttack() && (!s.group || s.cfg.groupChase) && (s.cfg.pursuit ?? 1)>0;
    if (!origin && a.typeId==='thexerex:xerex' && watched && dist>2.6 && (s.gaze<40 || s.cue!=='hunt')) {
        property(a,'motion',0);
        if (s.gaze>80) a.remove();
        return;
    }
    if (tick<s.chaseAgain) { property(a,'motion',0); return; }
    if (!watched && dist>5 && dist<14 && a.typeId==='thexerex:xerex' && tick>=s.chase && tick%80<4 && Math.random()<.28) {
        const side={x:-dir.z*s.side,y:0,z:dir.x*s.side};
        const cover=offset(a.location,side,3);
        const delta={x:cover.x-o.x,y:cover.y+1-o.y,z:cover.z-o.z};
        const reach=Math.hypot(delta.x,delta.y,delta.z);
        if (p.dimension.getBlockFromRay(o,{x:delta.x/reach,y:delta.y/reach,z:delta.z/reach},{maxDistance:reach})) {
            s.cover=cover;
            s.hideUntil=tick+48;
        }
    }
    if (s.cover && tick<s.hideUntil) {
        property(a,'motion',1);
        step(a,s.cover,.17,s.side);
        return;
    }
    if (!hostile) s.chase = 0;
    if (a.typeId === 'thexerex:el_gato') property(a,'variant',Math.min(2,Math.max(0,day-3)));
    if (s.gaze > 32 && day >= 3 && !hostile) { a.remove(); s.actor=undefined; return; }
    if (hostile && tick-s.born > 65 && tick >= s.chase && tick >= (s.check ?? 0)) {
        s.check = tick+40;
        let chance = .12 + Math.min(day-4,6)*.045 + s.state.dark*.002 + (p.isSprinting ? .18 : 0);
        if (s.cfg.adaptiveAI) {
            const state=listener.state;
            chance+=.011*(state.flight-state.combat)+(state.company ? -.12 : 0)+.006*state.nights*(s.night?1:-1);
            if (tick<s.miningUntil) chance+=.09;
        }
        if (origin) chance*=s.cfg.finalePower*(s.run?s.cfg.trialPressure*2:1.25);
        if (Math.random() < (s.cue==='hunt' ? 1 : chance*s.cfg.difficulty)*(s.cfg.pursuit ?? 1)) s.chase = tick + 90 + Math.random()*90;
        else if (s.gaze > 40 && Math.random() < .5) return dismiss(s);
    }
    const chasing = tick < s.chase;
    if (chasing && s.cfg.adaptiveAI && p.isSprinting && tick%20<4) listener.state.flight=Math.min(20,listener.state.flight+2);
    if (chasing && dist>4 && Math.random()<.022) {
        s.chaseAgain=tick+60+Math.random()*80;
        s.chase=s.chaseAgain+120;
        property(a,'motion',0);
        return;
    }
    const moving = chasing || (dist > 4 && (day <= 2 || !watched));
    const motion = chasing ? 3 : !moving ? 0 : dist > 10 ? 2 : 1;
    property(a,'motion',motion);
    if (moving && dist > 1.4) step(a,p.location,chasing ? .23*s.cfg.difficulty : motion === 2 ? .16 : .09,s.side);
    if (chasing && dist < 2.1 && clear && tick >= s.attack) {
        s.attack = tick+26;
        p.applyDamage(Math.max(1,Math.round(3*s.cfg.difficulty)));
        if (!s.scared && day >= 5 && Math.random() < s.cfg.scareChance) {
            s.scared = true;
            if (origin && !listener.story?.originJumps) return;
            if (s.group) {
                if (listener.local.groupJumps) scare({...listener,actor:a,friend:undefined});
            } else if (a.id!==s.siteActor || s.story?.storyJumps) scare(s);
        }
    }
}

/** @param {import('./types.js').Scene} s */
export function companion(s,tick,cue='craude',fixed=undefined) {
    if (!s.cfg.companion || !s.cfg.appearanceFrequency || !s.events[cue]) return false;
    if (s.friend?.isValid) {
        if (cue==='vigil') { s.vigil=true; s.until=tick+1500; }
        return true;
    }
    if (full(s)) return false;
    const pos=(fixed && floor(s.p.dimension,fixed)) || spot(s.p,cue,s.day);
    if (!pos) return false;
    const a=s.friend=s.p.dimension.spawnEntity('thexerex:message',pos);
    s.lost=s.cfg.corruption && s.day>=4 && Math.random()<(s.day===4 ? .27 : .56);
    s.vigil=cue==='vigil';
    s.until=tick+(s.vigil?1500:840);
    s.finish=s.scaredUntil=s.replyUntil=0;
    property(a,'variant',Number(s.lost));
    a.lookAt(s.p.getHeadLocation());
    return true;
}

/** @param {import('./types.js').Scene} s */
export function observe(s,tick,fixed=undefined,cat=false) {
    if (!s.events[cat?'cat':'watcher'] || !s.cfg.appearanceFrequency || s.watcher?.isValid || !cat && s.actor?.typeId==='thexerex:xerex') return;
    if (full(s)) return;
    const pos=(fixed && floor(s.p.dimension,fixed)) || spot(s.p,cat?'cat':'watcher',s.day);
    if (!pos) return;
    s.watcher=s.p.dimension.spawnEntity(cat?'thexerex:el_gato':'thexerex:xerex',pos);
    property(s.watcher,'variant',1);
    s.gazeUntil=tick+320;
}

function catVariant(s,tick) {
    const end=tick<s.sceneUntil?s.origins.last:0;
    return end===1 || end===4 || !end && (s.origins.choice&4) && tick%120<65?0:end===2?1:2;
}

/** @param {import('./types.js').Scene} s */
export function company(s,tick,sessions=undefined) {
    const f=s.friend, p=s.p;
    const cat=s.actor?.isValid && s.actor.typeId==='thexerex:el_gato' ? s.actor : undefined;
    const x=s.watcher?.isValid ? s.watcher : cat ? undefined : s.actor;
    if (s.watcher && !s.watcher.isValid) s.watcher=undefined;
    if (s.watcher?.isValid) {
        const guide=s.watcher.typeId==='thexerex:el_gato';
        if (tick>s.gazeUntil || !s.events[guide?'cat':'watcher'] || !s.cfg.appearanceFrequency) s.watcher.remove();
        else if (guide) {
            property(s.watcher,'variant',catVariant(s,tick));
            s.watcher.lookAt((f?.isValid && tick%120<60?f:p).getHeadLocation());
        }
        else {
            const target=f?.isValid ? f : cat ?? p;
            s.watcher.lookAt(target.getHeadLocation());
            const close=distance(target.location,s.watcher.location);
            const stalk=close>2 && tick>s.gazeUntil-220;
            property(s.watcher,'motion',stalk ? 1 : 0);
            if (stalk) step(s.watcher,target.location,.12,1);
        }
    }
    if (!f?.isValid) { s.friend=undefined; return; }
    const d=distance(f.location,p.location);
    if (d>42 || !s.cfg.companion || !s.cfg.appearanceFrequency || tick>=s.until || (s.finish && tick>=s.finish)) {
        f.remove(); s.friend=undefined; return;
    }
    if (tick<s.flashback && !s.voice) {
        const end=tick<s.sceneUntil?s.origins.last:0;
        s.lost=s.cfg.corruption && (end===3 || !end && !(s.origins.choice&1) && ((s.origins.choice&2)!==0 || tick%120>90));
        property(f,'variant',Number(s.lost));
        property(f,'motion',s.lost?11:end===1?6:end===4?3:end===2?4:s.run?8:5);
        f.lookAt((s.watcher?.isValid && tick%120<60?s.watcher:p).getHeadLocation());
        return;
    }
    if (!s.cfg.corruption && s.lost) { property(f,'variant',0); s.lost=false; }
    if (s.lost && s.local.lightingEffects && s.local.atmosphere && tick%20<4) p.spawnParticle('thexerex:ember',f.getHeadLocation());
    const fear=x?.isValid && distance(x.location,f.location)<15;
    f.lookAt((fear ? x : cat ?? p).getHeadLocation());
    if (fear && !s.scaredUntil) {
        if (!s.lost && s.group?.copy && s.events.craude) {
            for (const m of s.group.members) member(s,m.id,sessions)?.p.sendMessage({translate:'thexerex.party.copy'});
        } else if (!s.lost) p.sendMessage({translate:'thexerex.note.3'});
        s.scaredUntil=tick+44;
    }
    if (tick>s.until-16 || fear && tick>s.scaredUntil && distance(x.location,f.location)<4.5) s.finish ||= tick+15;
    const line=s.voice?.line;
    let motion=0;
    if (s.finish) motion=10;
    else if (fear) motion=s.lost?11:8;
    else if (line) motion=s.lost?11:line.gato?7:9;
    else if (s.vigil || s.voice) motion=4;
    else if (tick<s.replyUntil) motion=6;
    else if (s.lost && tick%90<40) {
        motion=11;
        if (tick%90<4) step(f,ahead(p,-3),.25,-1);
    } else if (d>3 && tick%160<125) {
        motion=d>8?2:1;
        step(f,p.location,d>8 ? .2 : .11,1);
    } else if (tick%140<16) {
        motion=3;
        if (tick%140<4 && f.isOnGround) f.applyImpulse({x:0,y:.27,z:0});
    } else if (cat) motion=7;
    else if (tick%100<45) motion=5;
    property(f,'motion',motion);
}
