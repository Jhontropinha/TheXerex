import { GameMode, ItemStack, system, world } from '@minecraft/server';
import { ActionFormData, ModalFormData } from '@minecraft/server-ui';
import { appear, companion, distance } from './visitors.js';
import { center, move, sites, items, entries, has, discover, badges, ready, solves, radius, floorY } from './caseRules.js';
import { identify, door } from './ruins.js';

const property='thexerex:case028';
const bits=p=>Number(p.getDynamicProperty(property) ?? 0);
const label=name=>({translate:'thexerex.case.'+name});
const badge=i=>({translate:'thexerex.badge.'+i});
const hint=(p,key)=>p.onScreenDisplay.setActionBar(label(key));
const soundNames=[...sites,'paper','lock'];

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
async function read(s,page=-1) {
    const {p}=s;
    while (p.isValid && p.getComponent('minecraft:health')?.currentValue>0) {
        const b=bits(p);
        if (page>=0) {
            const response=await new ActionFormData().title(label('title.'+page)).body(label('text.'+page))
                .button(label('back')).show(p);
            if (response.canceled) return;
            page=-1;
            continue;
        }
        const found=Array.from({length:entries},(_,i)=>i).filter(i=>has(b,i));
        const choices=new ActionFormData().title({rawtext:[label('file'),{text:'   '+found.length+'/'+entries}]});
        if (!found.length) choices.body(label('start'));
        for (const i of found) choices.button(label('title.'+i));
        choices.button(label('badges'));
        if (has(b,10)) choices.button(label('scan'));
        const selection=await choices.show(p);
        if (!p.isValid || selection.canceled) return;
        if (selection.selection===found.length) {
            const unlocked=badges(b);
            const list=Array.from({length:6},(_,i)=>[{text:has(unlocked,i)?'§a+ ':'§7– '},badge(i),{text:'§r\n'}]).flat();
            if ((await new ActionFormData().title(label('badges')).body({rawtext:list}).button(label('back')).show(p)).canceled) return;
        } else if (selection.selection>found.length) { scan(s); return; }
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
    if (site<0) return;
    const x=pos.x-o.x,z=pos.z-o.z, block=dim.getBlock(pos)?.typeId;
    if (x===-2 && z===0 && block==='minecraft:lectern') return {site,o,page:[4,5,7,20][site]};
    if ((site===1 || site===3) && x===0 && z===5 && block==='minecraft:lectern')
        return {site,o,page:site===1?6:8,vault:true};
    if ((site===1 && x===-2 && z===2 && block==='minecraft:bookshelf') ||
        (site>=2 && x===2 && z===0 && block==='minecraft:cartography_table')) return {site,o,page:13+site,lock:true};
}

/** @param {import('./types.js').Scene} s */
export async function inspect(s,pos,active) {
    const {p}=s;
    const valid=()=>active() && p.isValid && p.dimension.id==='minecraft:overworld' &&
        p.getGameMode()!==GameMode.Spectator && distance(pos,p.location)<6 && p.dimension.isChunkLoaded(pos);
    if (!valid()) return;
    const point=station(p.dimension,pos);
    if (!point) return;
    const {site,o,page,lock,vault}=point;
    const b=bits(p);
    if (vault && !has(b,13+site)) return hint(p,'closed');
    if (lock) {
        if (!ready(b,site)) return hint(p,'lock'+site);
        if (site!==1 && !has(b,page)) {
            const input=await new ModalFormData().title(label('panel'+site)).textField(label('code'),'000').show(p);
            if (input.canceled || !valid() || station(p.dimension,pos)?.page!==page) return;
            if (!solves(bits(p),site,input.formValues[0])) return hint(p,'retry');
        }
        if (site!==2) door(p.dimension,move(o,0,1,3),'iron_door');
    }
    const item=({4:9,5:10,6:11,8:13,15:12})[page];
    if (award(s,(1<<site)|(1<<page)|(item ? 1<<item : 0))) {
        play(s,lock?5:4,pos);
        react(s,o,site,lock || page===8);
    }
    await read(s,page);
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
        const stationHere=['minecraft:lectern','minecraft:bookshelf','minecraft:cartography_table'].includes(e.block.typeId)
            && station(p.dimension,e.block.location);
        if (!file && !stationHere && item<0) return;
        const id=p.id, s=sessions.get(id);
        if (!s?.story) return;
        e.cancel=true;
        if (!e.isFirstEvent || busy.has(id)) return;
        const pos=e.block.location;
        busy.add(id);
        system.run(async ()=>{
            try {
                if (!p.isValid || sessions.get(id)!==s) return;
                if (item>=0) {
                    p.setDynamicProperty(property,bits(p)|(1<<(9+item)));
                    if (item===2 || item===4) award(s,1<<(item===2?6:8));
                }
                if (file) await read(s);
                else if (stationHere) await inspect(s,pos,()=>sessions.get(id)===s);
                else if (item===1) scan(s);
                else await read(s,[9,10,6,12,8][item]);
            } catch (err) {
                if (p.isValid) console.warn('The Xerex case: '+err);
            } finally { busy.delete(id); }
        });
    });
}
