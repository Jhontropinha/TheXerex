import { GameMode, ItemStack, system, world } from '@minecraft/server';
import { ActionFormData, ModalFormData } from '@minecraft/server-ui';
import { appear, companion, distance } from './visitors.js';
import { center, move, sites, items, entries, has, discover, badges, ready, solves, radius, floorY } from './caseRules.js';
import { identify, door } from './ruins.js';

import { bits, notes, proof, arm, linked, canOffer, offer } from './relay.js';
import { bind } from './party.js';
import { journal, revisit, enter, useOrigin, originBlock } from './origins.js';
import { manifest } from './effects.js';
const property='thexerex:case028';
const label=name=>({translate:'thexerex.case.'+name});
const badge=i=>({translate:'thexerex.badge.'+i});
const hint=(p,key)=>p.onScreenDisplay.setActionBar(label(key));
const soundNames=[...sites.slice(0,4),'paper','lock'];

/** @param {import('./types.js').Scene} s */
function play(s,index,location) {
    const volume=s.story.storyVolume*s.local.volume;
    if (!s.voice && volume>0) s.p.playSound('thexerex.case_'+soundNames[index],{volume,location});
}

/** @param {import('./types.js').Scene} s */
export function award(s,more) {
    const {p}=s;
    const result=discover(bits(p),more);
    if (!result.fresh) return false;
    p.setDynamicProperty(property,result.bits);
    for (let i=0;i<items.length;i++) if (has(result.fresh,i+9)) {
        const item=new ItemStack('thexerex:'+items[i]);
        item.setLore([label('text.'+(i+9))]);
        const bag=p.getComponent('minecraft:inventory')?.container;
        if (!bag || bag.addItem(item)) p.dimension.spawnItem(item,p.location);
    }
    if (s.story.storyNews) p.onScreenDisplay.setActionBar(result.earned ? badge(31-Math.clz32(result.earned)) :
        label('title.'+(31-Math.clz32(result.fresh))));
    return true;
}

export function testimony(s,page) {
    if (!(bits(s.p)&496) || !award(s,1<<page)) return false;
    s.p.sendMessage(label('text.'+page));
    return true;
}

/** @param {import('./types.js').Scene} s */
function scan(s) {
    const {p}=s;
    if (s.nextScan>system.currentTick) return;
    s.nextScan=system.currentTick+40;
    for (const site of [3,2]) {
        let best;
        const origin=center(p.location,floorY[site]);
        for (let x=-4;x<=4;x++) for (let z=-4;z<=4;z++) {
            const o=move(origin,x*16,0,z*16);
            if ((!best || distance(o,p.location)<distance(best,p.location)) && identify(p.dimension,o)===site) best=o;
        }
        if (best) {
            p.onScreenDisplay.setActionBar({rawtext:[label('title.'+site),{text:'  '+best.x+'  '+best.y+'  '+best.z}]});
            return;
        }
    }
    hint(p,'none');
}

/** @param {import('./types.js').Scene} s */
async function read(s,page=-1,sessions=undefined) {
    const {p}=s;
    const active=()=>p.isValid && (!sessions || sessions.get(p.id)===s && s.active());
    while (active() && p.getComponent('minecraft:health')?.currentValue>0) {
        const b=bits(p), shared=notes(p)&~b;
        const title=i=>has(shared,i)?{rawtext:[{text:'+ '},label('title.'+i)]}:label('title.'+i);
        if (page>=0) {
            if (!Number.isInteger(page) || !has(b|shared,page)) return;
            const form=new ActionFormData().title(title(page)).body(label('text.'+page)).button(label('back'));
            const send=s.cfg.sharing && canOffer(b,page);
            if (send) form.button(label('offer'));
            const response=await form.show(p);
            if (!active() || response.canceled) return;
            if (send && response.selection===1) {
                hint(p,offer(s,page,system.currentTick,sessions)?'sent':'noReader');
                return;
            }
            page=-1;
            continue;
        }
        const found=Array.from({length:entries},(_,i)=>i).filter(i=>has(b|shared,i));
        const copies=found.filter(i=>has(shared,i)).length;
        const choices=new ActionFormData().title({rawtext:[label('file'),{text:'   '+(found.length-copies)+'/'+entries+'   +'+copies}]});
        if (!found.length) choices.body(label('start'));
        for (const i of found) choices.button(title(i));
        choices.button(label('badges'));
        choices.button({translate:'thexerex.origins.title'});
        if (s.cfg.sharing) choices.button(label('listen'));
        if (has(b,10)) choices.button(label('scan'));
        const selection=await choices.show(p);
        if (!active() || selection.canceled) return;
        if (selection.selection===found.length) {
            const unlocked=badges(b);
            const list=Array.from({length:6},(_,i)=>[{text:has(unlocked,i)?'§a+ ':'§7– '},badge(i),{text:'§r\n'}]).flat();
            if ((await new ActionFormData().title(label('badges')).body({rawtext:list}).button(label('back')).show(p)).canceled) return;
        } else if (selection.selection===found.length+1) return journal(s,sessions);
        else if (s.cfg.sharing && selection.selection===found.length+2) {
            s.listen=system.currentTick+1200;
            hint(p,'listening');
            return;
        } else if (selection.selection>found.length) { if (has(bits(p),10)) scan(s); return; }
        else page=found[selection.selection];
    }
}

/** @param {import('./types.js').Scene} s */
function react(s,o,site,important) {
    if (s.voice || Math.random()>=s.cfg.storyFear*s.cfg.storyRate*(important ? .91 : .55)) return;
    const tick=system.currentTick;
    const at=move(o,0,1,site>=2?-5:-2);
    if (distance(s.p.location,at)<2.5) at.z=o.z+2;
    if (site<2 || s.day<3) {
        if (site!==1 && Math.random()<.75) {
            if (companion(s,tick,'home',at)) s.replyUntil=tick+45;
            return;
        }
    }
    const cue=site>=2 && s.day>=3 ? (site===3 && s.day>=5 && s.cfg.pursuit ? 'hunt':'watcher'):'cat';
    if (!s.actor?.isValid && !s.watcher?.isValid && appear(s,cue,tick,true,at)) s.siteActor=s.actor.id;
}

/** @param {import('./types.js').Scene} s */
export function visit(s,tick) {
    const {p}=s, at=p.location;
    const o=center(at,Math.floor(at.y)-1);
    const site=identify(p.dimension,o);
    if (site<0 || Math.max(Math.abs(Math.floor(at.x)-o.x),Math.abs(Math.floor(at.z)-o.z))>=radius[site]) return;
    if (site===4) { enter(s); return; }
    if (award(s,1<<site)) {
        s.storyWait=tick+180;
        play(s,site,o);
        return;
    }
    if (tick<s.storyWait || !s.cfg.storyFear || Math.random()>=s.cfg.storyRate*s.cfg.storyFear*.065) return;
    s.storyWait=tick+600+Math.floor(Math.random()*700);
    s.state.wait=Math.max(s.state.wait,12);
    if (s.events.steps && Math.random()<.5) {
        if (s.local.volume>0) p.playSound('thexerex.steps',{volume:s.local.volume,location:move(o,0,1,-2)});
        award(s,1<<19);
    } else door(p.dimension,move(o,0,1,-radius[site]),'spruce_door');
    if (site===3 || site===1 && s.night) hint(p,site===3?'hum':'late');
    if (s.story.storyVisual && s.local.lightingEffects && s.local.atmosphere)
        p.camera.fade({fadeColor:{red:.02,green:.01,blue:.02},fadeTime:{fadeInTime:.85,holdTime:.2,fadeOutTime:1.4}});
    play(s,site,o);
    react(s,o,site,false);
}

function station(dim,pos) {
    const o=center(pos,pos.y-1);
    const site=identify(dim,o);
    if (site<0 || site===4) return;
    const x=pos.x-o.x,z=pos.z-o.z, block=dim.getBlock(pos)?.typeId;
    if (site===3 && Math.abs(x)===5 && z===0 && block==='minecraft:redstone_lamp') return {site,o,side:Math.sign(x)};
    if (x===-2 && z===0 && block==='minecraft:lectern') return {site,o,page:[4,5,7,20][site]};
    if ((site===1 || site===3) && x===0 && z===5 && block==='minecraft:lectern')
        return {site,o,page:site===1?6:8,vault:true};
    if ((site===1 && x===-2 && z===2 && block==='minecraft:bookshelf') ||
        (site>=2 && x===2 && z===0 && block==='minecraft:cartography_table')) return {site,o,page:13+site,lock:true};
}

/** @param {import('./types.js').Scene} s */
export async function inspect(s,pos,active,sessions=undefined) {
    const {p}=s;
    const valid=()=>active() && p.isValid && p.getComponent("minecraft:health")?.currentValue>0 && p.dimension.id==='minecraft:overworld' &&
        p.getGameMode()!==GameMode.Spectator && distance(pos,p.location)<6 && p.dimension.isChunkLoaded(pos);
    if (!valid()) return;
    const point=station(p.dimension,pos);
    if (!point) return;
    const {site,o,page,lock,vault}=point;
    const b=bits(p);
    if (point.side) {
        if (!s.cfg.relay) return;
        const key=arm(s,o,point.side,system.currentTick);
        if (key) p.sendMessage(label(key));
        return;
    }
    if (vault && !has(b,13+site)) return hint(p,'closed');
    if (lock) {
        const team=()=>site===3?linked(s,o,system.currentTick,sessions):[];
        const relay=team().length>0;
        if (!relay && !has(b,page) && !ready(proof(s),site)) return hint(p,'lock'+site);
        if (site!==1 && (!has(b,page) || relay)) {
            const input=await new ModalFormData().title(label('panel'+site)).textField(label('code'),'000').show(p);
            if (input.canceled || !valid() || station(p.dimension,pos)?.page!==page) return;
            const code=input.formValues?.[0];
            if (code==='174' && site===3) {
                const group=team();
                if (!group.length) return hint(p,'retry');
                door(p.dimension,move(o,0,1,3),'iron_door');
                let fresh=false;
                for (const t of group) {
                    t.lamps=undefined;
                    if (award(t,1<<16)) fresh=true;
                    t.p.sendMessage(label('linked'));
                }
                if (fresh && s.cfg.groupEvents && s.cfg.storyFear && s.cfg.groupIntensity) {
                    const day=Math.min(...group.map(t=>t.day));
                    for (const t of group) if (!t.voice && t.events.cross) manifest(t,'cross',system.currentTick);
                    if (day>=3 && group.every(t=>!t.voice) && appear(s,'watcher',system.currentTick,true,move(o,0,1,-5)))
                        bind(s,group,day);
                }
                return read(s,page,sessions);
            }
            if (!solves(proof(s),site,code)) return hint(p,'retry');
        }
        if (site!==2) door(p.dimension,move(o,0,1,3),'iron_door');
    }
    const item=({4:9,5:10,6:11,8:13,15:12})[page];
    if (award(s,(1<<site)|(1<<page)|(item ? 1<<item : 0))) {
        play(s,lock?5:4,pos);
        react(s,o,site,lock || page===8);
    }
    if (page===[4,5,7,20][site]) revisit(s,site);
    if (page===20 && s.cfg.relay) p.sendMessage(label("relayHint"));
    await read(s,page,sessions);
}

export function install(sessions) {
    const busy=new Set();
    world.afterEvents.playerLeave.subscribe(e=>busy.delete(e.playerId));
    world.beforeEvents.playerInteractWithBlock.subscribe(e=>{
        const p=e.player;
        if (p.getGameMode()===GameMode.Spectator) return;
        const type=e.itemStack?.typeId;
        if (p.isSneaking && type==='minecraft:compass') return;
        const item=type?.startsWith('thexerex:') ? items.indexOf(type.split(':')[1]) : -1;
        const file=p.isSneaking && type==='minecraft:clock';
        const stationHere=['minecraft:lectern','minecraft:bookshelf','minecraft:cartography_table','minecraft:redstone_lamp'].includes(e.block.typeId)
            && station(p.dimension,e.block.location);
        const origin=!file && originBlock(p.dimension,e.block.location,e.block.typeId,type);
        if (!origin && !file && !stationHere && item<0) return;
        const id=p.id, s=sessions.get(id);
        if (!s?.story) return;
        e.cancel=true;
        if (!e.isFirstEvent || busy.has(id)) return;
        const pos=e.block.location;
        busy.add(id);
        system.run(async ()=>{
            try {
                if (!p.isValid || sessions.get(id)!==s) return;
                if (origin) return await useOrigin(s,pos,origin,sessions);
                if (item>=0) {
                    p.setDynamicProperty(property,bits(p)|(1<<(9+item)));
                    if (item===2 || item===4) award(s,1<<(item===2?6:8));
                }
                if (file) await read(s,-1,sessions);
                else if (stationHere) await inspect(s,pos,()=>sessions.get(id)===s,sessions);
                else if (item===1) scan(s);
                else await read(s,[9,10,6,12,8][item],sessions);
            } catch (err) {
                if (p.isValid) console.warn('The Xerex case: '+err);
            } finally { busy.delete(id); }
        });
    });
}
