import { ahead, appear, companion, distance, dismiss, observe, offset, property } from './visitors.js';
import { beginVoice, fragment, manifest, sound } from './effects.js';
import { familiar } from './rules.js';

export function nearby(s,sessions,radius) {
    const p=s.p, result=[];
    for (const q of p.dimension.getPlayers({location:p.location,maxDistance:radius,closest:16})) {
        const t=sessions.get(q.id);
        if (t?.local && t!==s && q.isValid && !q.isSleeping && q.dimension.id===p.dimension.id &&
            distance(p.location,q.location)<=radius && t.active()) result.push(t);
        if (result.length===15) break;
    }
    return result;
}

// A listener is eligible only in its own final scheduling window. Never replay on join.
export function chorus(s,tick,cave,sessions) {
    const at=beginVoice(s,tick,cave);
    if (!at || !s.cfg.chorus) return;
    for (const t of nearby(s,sessions,12)) {
        const {state,cfg}=t;
        if (t.day<2 || t.run || tick<t.sceneUntil || t.voice || !t.audio.memeEnabled || state.voiceWait==null || state.voiceWait>30 ||
            state.voiceAge<60*Math.min(cfg.memeMinMinutes,cfg.memeMaxMinutes)) continue;
        beginVoice(t,tick,cave,undefined,false,at);
        t.p.setDynamicProperty('thexerex:progress',JSON.stringify(t.state));
    }
}

function warn(s,key) {
    if (s.events.craude) s.p.sendMessage({translate:'thexerex.party.'+key});
}

// The renderer receives a silhouette of equipped slots, never actual equipment or its data.
export function bind(s,members,day,model=undefined) {
    s.group={members:members.map(t=>({id:t.p.id,token:t.token})),day,focus:s.p.id,next:0,copy:model?.id};
    if (!model) {
        if (s.actor.typeId==='thexerex:el_gato') property(s.actor,'variant',Math.min(2,Math.max(0,day-3)));
        return;
    }
    const equipment=model.getComponent('minecraft:equippable');
    let mask=0;
    for (const [i,key] of ['Head','Chest','Legs','Feet','Mainhand'].entries())
        if (equipment?.getEquipment(key)) mask|=1<<i;
    s.actor.nameTag=model.name.replace(/§.|[\r\n]/g,'').slice(0,32);
    property(s.actor,'gear',mask);
    property(s.actor,'variant',2);
}

function secret(s,tick,roll) {
    if (!s.local.phantoms) return;
    if (s.day>=3 && roll<.36 && s.events.shadow && s.local.distortions && s.local.atmosphere) {
        const point=ahead(s.p,4);
        point.y+=.84;
        const key=roll<.18 && s.cfg.companion ? 'echo' : 'shadow';
        if (s.p.dimension.isChunkLoaded(point)) s.p.spawnParticle('thexerex:'+key,point);
    } else if (roll<.58 && s.events.whisper) fragment(s,tick);
    else if (s.day>=4 && roll<.76 && s.local.groupJumps && s.events.scare && Math.random()<s.cfg.scareChance) {
        if (s.local.jumpscares) {
            s.p.spawnParticle('thexerex:craude_shock',ahead(s.p,2));
            sound(s,'craude_shock',ahead(s.p,-2),.65);
        }
    } else if (s.events.trail) manifest(s,'trail',tick);
}

/** @param {import('./types.js').Scene} s */
export function party(s,tick,sessions,storm) {
    const {p,cfg}=s;
    if (s.day<2 || s.voice || p.isSleeping || !cfg.groupIntensity || (!cfg.groupEvents && !cfg.privateEvents)) return;
    if (tick<s.checkParty) return;
    s.checkParty=tick+80+Math.floor(Math.random()*80);
    const peers=nearby(s,sessions,28).filter(t=>!t.run && !(tick<t.sceneUntil));
    const split=s.together && !peers.length;
    s.together=!!peers.length;
    if (split && cfg.privateEvents && s.local.phantoms && !(tick<s.split) && Math.random()<.44) {
        s.split=tick+2400;
        if (s.events.steps) manifest(s,'steps',tick);
        if (s.day>=3) warn(s,'split');
        return;
    }
    if (!peers.length || tick<s.nextParty || tick<s.reserved) return;
    if (!s.nextParty) { s.nextParty=tick+600+Math.random()*800; return; }
    const members=[s,...peers];
    const day=Math.min(...members.map(t=>t.day));
    if (day<2 || members.some(t=>t.voice || t.run || tick<t.sceneUntil || tick<t.reserved)) return;
    const until=tick+Math.max(900,(1800+Math.random()*2000)/cfg.groupIntensity);
    for (const t of members) {
        t.nextParty=until+Math.random()*220;
        t.reserved=tick+860;
        t.state.wait=Math.max(15,t.state.wait);
    }
    if (cfg.privateEvents && (!cfg.groupEvents || Math.random()<.26)) {
        secret(members[Math.floor(Math.random()*members.length)],tick,Math.random());
        return;
    }
    const other=peers[Math.floor(Math.random()*peers.length)].p;
    const o=p.getHeadLocation(), dest=other.getHeadLocation();
    const d=distance(o,dest);
    const separated=d>14 || d>1 && !!p.dimension.getBlockFromRay(o,
        {x:(dest.x-o.x)/d,y:(dest.y-o.y)/d,z:(dest.z-o.z)/d},{maxDistance:d});
    const middle={x:(o.x+dest.x)/2,y:(p.location.y+other.location.y)/2,z:(o.z+dest.z)/2};
    const indoor=p.dimension.getSkyLightLevel(p.location)<12;
    const familiarPlace=cfg.adaptiveAI && members.filter(t=>familiar(t.state,p.location,false)).length>=2;
    const visitFriend=(cue='craude')=>{
        if (!companion(s,tick,cue)) return false;
        if (day<4 && s.lost) { s.lost=false; property(s.friend,'variant',0); }
        return true;
    };
    const shock=day>=4 && Math.random()<cfg.scareChance;
    if (day>=5 && members.every(t=>!(tick<t.rareParty)) && s.events.triad && Math.random()<.016*cfg.rareRate) {
        if (appear(s,'cat',tick,true,middle)) bind(s,members,day);
        visitFriend('triad');
        observe(s,tick);
        for (const t of members) {
            t.rareParty=tick+72000;
            if (t.events.blackout) manifest(t,'blackout',tick);
        }
        return;
    }
    if (day>=3 && cfg.imitate && Math.random()<cfg.copyRate*(separated ? .54 : .28) && appear(s,'watcher',tick,true)) {
        bind(s,members,day,other);
        if (Math.random()<.5) visitFriend();
        if (cfg.privateEvents && s.local.phantoms) warn(s,'copy');
        return;
    }
    let beat=storm && day>=3?'storm':indoor && p.location.y<63 && day>=3?'cavern':indoor?'cross':'steps';
    const roll=Math.floor(Math.random()*6);
    if (roll===0 && day>=4 && s.events.vanish) {
        for (const t of members) dismiss(t);
        beat='vanish';
    } else if (roll===1 || tick<s.storyWait || familiarPlace) {
        if (visitFriend()) for (const t of members) {
            warn(t,'gather');
            if (shock && s.lost && t.local.groupJumps && t.events.scare && t.local.jumpscares) {
                t.p.spawnParticle('thexerex:craude_shock',offset(t.p.getHeadLocation(),t.p.getViewDirection(),1.5));
                sound(t,'craude_shock',s.friend.location);
            }
        }
        if (shock && s.lost) return;
    } else if (roll===2 && appear(s,'cat',tick,true,middle)) {
        bind(s,members,day);
        if (shock) {
            for (const t of members) if (t.local.groupJumps && t.events.scare && t.local.jumpscares) {
                t.p.spawnParticle('thexerex:cat_shock',offset(t.p.getHeadLocation(),t.p.getViewDirection(),1.5));
                sound(t,'cat_shock',s.actor.location);
            }
            return;
        }
    } else if (roll>=4 && day>=3) {
        const cue=day>=5 && cfg.groupChase && cfg.pursuit && separated?'hunt':'watcher';
        if (appear(s,cue,tick,true)) {
            bind(s,members,day);
            if (cue==='hunt') beat='hunt';
        }
    }
    for (const t of members) if (t.events[beat]) {
        if (beat==='hunt' || beat==='steps') sound(t,beat,cfg.chorus?middle:ahead(t.p,-2));
        else if (beat==='vanish') sound(t,'rift',middle,t.local.atmosphere);
        else manifest(t,beat,tick);
    }
}
