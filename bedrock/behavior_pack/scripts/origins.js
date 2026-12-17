import {ItemStack,system} from '@minecraft/server';
import {ActionFormData,ModalFormData} from '@minecraft/server-ui';
import {center,move,has} from './caseRules.js';
import {bits} from './relay.js';
import {identify,door} from './ruins.js';
import {distance,appear,companion,dismiss,property,observe} from './visitors.js';
import {bind,nearby} from './party.js';
import {sound,stopAmbience} from './effects.js';
import {relics,imprint,verbs,restore,chapters,hint,post,badges,ready,allowed,choose,locate,advance,divert,vote,finish} from './originRules.js';

const key='thexerex:origins';
const text=k=>({translate:'thexerex.origins.'+k});
const line=(s,k)=>s.p.sendMessage(text(k));
const story=s=>s.origins??=restore(s.p.getDynamicProperty(key));
const save=s=>s.p.setDynamicProperty(key,JSON.stringify(s.origins));
const active=(s,sessions)=>s.p.isValid && sessions.get(s.p.id)===s && s.active();
export const inTrial=(s,tick)=>!!s.run || tick<s.sceneUntil;

const lengths={vault:128,pulse:62,shutter:58,memory:74,dial:13,trial:116,release:168,contain:144,collapse:154,return:188};
function echo(s,name,at=s.p.location) {
    if (s.voice || system.currentTick<s.originNext) return;
    s.originNext=system.currentTick+lengths[name]+1;
    if (s.story.originVolume && s.local.volume) s.originSound=name;
    sound(s,'origin_'+name,at,s.story.originVolume);
    if (s.story.originFX && s.local.lightingEffects && s.local.atmosphere && ['shutter','collapse'].includes(name))
        s.p.spawnParticle('thexerex:ember',s.p.getHeadLocation());
}

export function record(s,id) {
    const data=story(s);
    if (has(data.pages,id)) return false;
    data.pages|=1<<id;
    save(s);
    const i=imprint.indexOf(id);
    if (i>=0) {
        const item=new ItemStack('thexerex:'+relics[i]);
        item.setLore([text('title.'+id)]);
        const bag=s.p.getComponent('minecraft:inventory')?.container;
        if (!bag || bag.addItem(item)) s.p.dimension.spawnItem(item,s.p.location);
    }
    if (s.story.originNews) s.p.onScreenDisplay.setActionBar(text('title.'+id));
    return true;
}

export function revisit(s,site) {
    if (!(s.day>=[6,6,7,8][site]) || site===3 && !has(bits(s.p),8)) return;
    if (record(s,5+site)) {
        line(s,'text.'+(5+site));
        echo(s,'memory');
        if (!s.voice && s.cfg.finalePower && !inTrial(s,system.currentTick)) memory(s,site%2===0);
    }
}
export function enter(s) {
    if (record(s,10)) echo(s,'vault');
}

const names=c=>[text(!(c&3)?'unread':c&1?'trust':'cut'),{text:' / '},text(!(c&12)?'unread':c&4?'aid':'leave')];
async function form(p,title,body,options) {
    const f=new ActionFormData().title(text(title));
    if (body) f.body(body);
    for (const k of options) f.button(text(k));
    const result=await f.show(p);
    return result.canceled?undefined:options[result.selection];
}

async function map(s,sessions) {
    const anchor=s.p.location;
    let n=0;
    while (active(s,sessions)) {
        const at=locate(anchor,n);
        if (await form(s.p,'sector',{rawtext:[{text:at.x+' / '+at.y+' / '+at.z+'\n\n'},text('hint3')]},['next'])!=='next') return;
        n=(n+1)%25;
    }
}

export async function journal(s,sessions) {
    const d=story(s);
    while (active(s,sessions)) {
        const options=['history'];
        if (has(d.pages,9)) options.push('sector');
        for (let i=0;i<24;i++) if (has(d.pages,i)) options.push('title.'+i);
        const count=(bits(s.p).toString(2)+d.pages.toString(2)).split('1').length-1;
        const item=await form(s.p,'title',{rawtext:[{text:Math.min(10,s.day)+'/10  ·  '+count+'/45\n'},text('hint'+hint(s.day,d.pages))]},options);
        if (!active(s,sessions) || !item) return;
        if (item==='sector') return map(s,sessions);
        if (item==='history') {
            const goals=badges(bits(s.p),d.pages);
            const rawtext=[...names(d.choice),{text:'\n'}];
            for (let i=0;i<11;i++) if (has(goals,i)) {
                rawtext.push({text:'\n'+(d.last===i-5 && i>=6?'★ ':'• ')},{translate:'thexerex.badge.'+(6+i)});
                if (i>=6 && i<=9) rawtext.push({text:'\n'},...names(d.history>>((i-6)*4)&15));
            }
            if (!await form(s.p,item,{rawtext},['no'])) return;
        } else if (!await form(s.p,item,text('text.'+item.slice(6)),['no'])) return;
    }
}

const stations=[
    [0,-5,'lectern',11],[-5,-5,'lectern',12],[5,-5,'lectern',13],[-5,5,'lectern',16],
    [5,5,'smithing_table',14],[-5,1,'redstone_lamp','secret'],[-5,0,'cartography_table','west'],
    [5,0,'cartography_table','east'],[0,1,'cartography_table','desk'],[0,5,'lodestone','core'],
    [5,-2,'lodestone',0],[-5,-2,'lodestone',1],[0,-3,'amethyst_block',2]
];
export function originBlock(dim,pos,type,item=undefined) {
    const o=center(pos,pos.y-1);
    const x=pos.x-o.x,z=pos.z-o.z;
    if (x===-5 && z===-1 && type==='minecraft:cauldron' && identify(dim,o)===3) return {mode:'lab',o};
    const entry=stations.find(e=>x===e[0] && z===e[1] && type==='minecraft:'+e[2]);
    if (entry && identify(dim,o)===4) return {mode:entry[3],o};
    const index=item?.startsWith('thexerex:')?relics.indexOf(item.slice(9)):-1;
    if (index>=0) return {mode:'item',id:imprint[index],o};
}

export async function useOrigin(s,pos,{mode,o,id=undefined},sessions) {
    const {p}=s,d=story(s);
    if (!active(s,sessions) || distance(p.location,pos)>6.5 || system.currentTick<s.originAt) return;
    s.originAt=system.currentTick+5;
    if (mode==='item') {
        if (!has(d.pages,id)) return line(s,'locked');
        if (id===9) return map(s,sessions);
        await form(p,'title.'+id,text('text.'+id),['no']);
        return;
    }
    const deadline=system.currentTick+2000;
    const valid=()=>active(s,sessions) && system.currentTick<=deadline && distance(p.location,pos)<=6.5 &&
        originBlock(p.dimension,pos,p.dimension.getBlock(pos)?.typeId)?.mode===mode;
    if (!valid()) return;
    if (mode!=='lab') enter(s);
    const b=d.pages;
    if (mode==='lab'?!has(b,8):mode!==11 && !has(b,9)) return line(s,'locked');
    if (typeof mode==='number') {
        if (mode<3) return touch(s,o,mode,sessions);
        if (mode===16 && !has(b,15)) return line(s,'locked');
        if (record(s,mode)) {
            echo(s,'memory',pos);
            if ((mode===12 || mode===13) && !inTrial(s,system.currentTick)) memory(s,mode===13);
        }
        await form(p,'title.'+mode,text('text.'+mode),['no']);
        return;
    }
    if (mode==='core') {
        const run=s.run;
        const atCore=()=>valid() && s.run===run && run?.step===3 && team(s,o,sessions).length;
        if (!atCore()) return line(s,'locked');
        const options=verbs.filter((_,i)=>allowed(b,d.choice,i));
        const action=await form(p,'core',undefined,[...options,'abort']);
        if (!action || !atCore()) return;
        if (action==='abort') return stop(s,sessions);
        const end=verbs.indexOf(action);
        const yes=await form(p,'confirm',{rawtext:[text(action),{text:'\n\n'},text('warning')]},['yes','no']);
        if (yes==='yes' && atCore()) confirm(s,o,end,sessions);
        return;
    }
    if (mode==='desk' && s.run) {
        const group=team(s,o,sessions);
        if (group.length && divert(s.run,system.currentTick)) for (const t of group) {
            echo(t,'pulse',o);
            line(t,'divert');
        }
        return;
    }
    const idle=()=>valid() && !inTrial(s,system.currentTick);
    if (!idle()) return line(s,'busy');
    if (mode==='desk') {
        if (!ready(s.day,b,d.choice)) return line(s,'locked');
        const option=await form(p,mode,{rawtext:names(d.choice)},['solo','pair']);
        if (option && idle()) start(s,o,option==='pair',sessions);
        return;
    }
    if (mode==='west' || mode==='east') {
        if (!has(b,mode==='west'?12:13)) return line(s,'locked');
        const options=mode==='west'?['trust','cut']:['aid','leave'];
        const option=await form(p,mode,{rawtext:names(d.choice)},options);
        if (!idle() || !option) return;
        d.choice=choose(d.choice,mode,options.indexOf(option)+1);
        save(s);
        line(s,mode==='west'?'warn':'cat');
        memory(s,mode==='east');
    } else {
        if (mode==='secret' && (b&224)!==224) return line(s,'locked');
        const input=await new ModalFormData().title(text(mode)).textField(text(mode),'000').show(p);
        if (input.canceled || !idle()) return;
        const code=input.formValues?.[0];
        if (mode==='lab' && code==='317') {
            record(s,9);
            echo(s,'dial',pos);
            return map(s,sessions);
        }
        if (mode!=='secret' || code!=='582') return line(s,'retry');
        record(s,15);
        door(p.dimension,move(o,-5,1,3),'iron_door');
        line(s,'text.15');
    }
    echo(s,'dial',pos);
}

const same=(a,b)=>a && a.x===b.x && a.y===b.y && a.z===b.z;
function present(s,o,sessions) {
    if (!active(s,sessions) || s.voice || system.currentTick<s.sceneUntil) return false;
    const pos=s.p.location;
    return pos.y>=o.y+1 && pos.y<o.y+9 && Math.abs(Math.floor(pos.x)-o.x)<7 && Math.abs(Math.floor(pos.z)-o.z)<7 &&
        identify(s.p.dimension,o)===4 && ready(s.day,story(s).pages,s.origins.choice);
}

function members(run,sessions) {
    return run.members.map(m=>sessions.get(m.id)).filter((t,i)=>t?.run===run && t.token===run.members[i].token);
}
function team(s,o,sessions) {
    const run=s.run;
    if (!run || !same(run.o,o) || system.currentTick>=run.deadline) return [];
    const group=members(run,sessions);
    return group.length===run.members.length && group.every(t=>present(t,o,sessions))?group:[];
}

function stop(s,sessions) {
    for (const t of members(s.run,sessions)) {
        t.run=undefined;
        dismiss(t);
        if (t.p.isValid) line(t,'fail');
    }
}

export function start(s,o,pair,sessions) {
    const tick=system.currentTick;
    if (!present(s,o,sessions) || s.run) return line(s,'busy');
    const group=[s];
    if (pair) {
        const peer=nearby(s,sessions,12).find(t=>!t.run && tick<t.invite && same(t.room,o) && present(t,o,sessions));
        if (!peer) {
            s.invite=tick+1200;
            s.room=o;
            return line(s,'waiting');
        }
        group.push(peer);
    }
    const run={o,deadline:tick+Math.round(3000/Math.max(.5,s.cfg.trialPressure)),step:0,power:4,
        members:group.map(t=>({id:t.p.id,token:t.token}))};
    for (const t of group) {
        t.run=run;
        t.invite=0;
        dismiss(t);
        record(t,17);
        record(t,19);
        line(t,'ready');
        echo(t,'trial',o);
    }
    if (s.cfg.trialPressure) scene(group,o,-1);
}

export function touch(s,o,index,sessions) {
    const group=team(s,o,sessions);
    if (!group.length) return line(s,'locked');
    if (s.run.step<3) {
        if (!advance(s.run,index)) return stop(s,sessions);
        for (const t of group) {
            echo(t,'dial',s.p.location);
            if (index<2) line(t,index===0?'cat':'warn');
        }
    }
    if (s.run.step===3) door(s.p.dimension,move(o,0,1,3),'iron_door');
}

export function confirm(s,o,end,sessions) {
    const tick=system.currentTick;
    const group=team(s,o,sessions);
    const valid=t=>allowed(t.origins.pages,t.origins.choice,end) && distance(t.p.location,move(o,0,1,5))<=6.5;
    if (!group.length || !valid(s)) return;
    if (!vote(s.run,s.token,end,tick) || !group.every(valid)) return line(s,'vote');
    for (const t of group) {
        finish(t.origins,end);
        save(t);
        t.run=undefined;
        t.sceneUntil=tick+260;
        t.endingScene=0;
        t.state.wait=240;
    }
    for (const t of group) {
        dismiss(t);
        stopAmbience(t);
        t.originNext=0;
        echo(t,['release','contain','collapse','return'][end]);
        line(t,'out'+end+'a');
    }
    scene(group,o,end+1);
}

function memory(s,cat) {
    if (!s.cfg.finalePower || s.voice || s.group) return;
    const tick=system.currentTick;
    if (cat && !s.actor?.isValid && appear(s,'cat',tick,true)) s.originActor=s.actor.id;
    if (!cat) companion(s,tick);
    s.flashback=tick+260;
}

// Reuse the existing three visitor slots, including the extra observer slot for El Gato.
function scene(group,o,ending) {
    const s=group[0],tick=system.currentTick;
    if (!s.cfg.finalePower) return;
    const until=ending<0?s.run.deadline:tick+240;
    if (ending!==1 && appear(s,'watcher',tick,true,o && move(o,0,1,-4))) {
        const x=s.actor;
        s.originActor=x.id;
        property(x,'variant',3);
        s.expires=until;
        if (group.length>1 && s.cfg.groupEvents && s.cfg.groupIntensity) bind(s,group,10);
        for (const t of group) record(t,18);
        if (ending===4) s.expires=tick+80;
        observe(s,tick,o && move(o,4,1,0),true);
        s.gazeUntil=until;
    } else if (appear(s,'cat',tick,true,o && move(o,4,1,0))) {
        s.originActor=s.actor.id;
        s.expires=until;
    }
    if (companion(s,tick,'craude',o && move(o,-4,1,0))) s.until=until;
    s.flashback=until;
}

export function originInteract(s,target,tick) {
    if (!(tick<s.flashback) || (s.friend?.id!==target.id && s.watcher?.id!==target.id &&
        !(target.id===s.originActor && target.typeId==='thexerex:el_gato'))) return false;
    s.greet=tick+70;
    line(s,tick<s.sceneUntil?'out'+(s.origins.last-1)+'b':s.friend?.id===target.id?'warn':'cat');
    return true;
}

export function originTick(s,tick,sessions) {
    if (tick>=s.originNext) s.originSound=undefined;
    if (s.run) {
        const r=s.run;
        if (!team(s,r.o,sessions).length) stop(s,sessions);
        else s.p.onScreenDisplay.setActionBar({rawtext:[text('contact'+r.step),{text:'   '},text('charge'),
            {text:' '+r.power+'   '},text('time'),{text:' '+Math.ceil((r.deadline-tick)/20)+' s'}]});
        return true;
    }
    if (s.sceneUntil) {
        const end=s.origins.last-1,left=s.sceneUntil-tick;
        if (left<=0) { s.sceneUntil=0; line(s,'replay'); return false; }
        if (left<=90 && s.endingScene===1) {
            s.endingScene=2;
            line(s,'title.'+(20+end));
            line(s,'text.'+(20+end));
        } else if (left<=180 && !s.endingScene) {
            s.endingScene=1;
            line(s,'out'+end+'b');
            echo(s,['memory','dial','shutter','vault'][end]);
        }
        return true;
    }
    if (s.day<6 || s.p.isSleeping) return false;
    const d=story(s);
    const fresh=chapters(s.day)&~d.pages;
    if (fresh) {
        const id=31-Math.clz32(fresh&-fresh);
        record(s,id);
        echo(s,'memory');
        if (id<2) memory(s,false);
    }
    if (s.voice || s.group || tick<s.originWait) return false;
    s.originWait=tick+600+Math.random()*800;
    if (!post(d.last,s.cfg.afterRate,Math.random()) || Math.random()>=s.cfg.finalePower*s.cfg.originRate*.36) return false;
    const triad=s.day>=9 && s.events.triad && Math.random()<.048*s.cfg.rareRate;
    if (triad) {
        scene([s],undefined,0);
        line(s,'glitch');
    } else if (s.day>=8 && Math.random()<.5 && appear(s,'watcher',tick,true)) {
        property(s.actor,'variant',3);
        s.originActor=s.actor.id;
        record(s,18);
    } else {
        memory(s,false);
        if (Math.random()<.5) memory(s,true);
    }
    echo(s,s.actor?.id===s.originActor && s.actor?'shutter':'memory');
    return true;
}
