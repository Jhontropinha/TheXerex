import { entries, has, ready, move } from './caseRules.js';
import { nearby } from './party.js';
import { sound } from './effects.js';
import { distance } from './visitors.js';

const notesKey='thexerex:shared028';
const allowed=496|(15<<17);
export const bits=p=>Number(p.getDynamicProperty('thexerex:case028') ?? 0);
export const notes=p=>Number(p.getDynamicProperty(notesKey) ?? 0)&allowed;
export const proof=s=>bits(s.p)|(s.cfg.sharing?notes(s.p):0);
export const canOffer=(personal,page)=>Number.isInteger(page) && page>=0 && page<entries && has(personal&allowed,page);

export function offer(s,page,tick,sessions) {
    if (!s.cfg.sharing || !s.active() || !canOffer(bits(s.p),page) || tick<s.offer) return false;
    s.offer=tick+60;
    let sent=false;
    for (const t of nearby(s,sessions,12)) {
        if (!(t.listen>tick) || has(notes(t.p)|bits(t.p),page)) continue;
        t.p.setDynamicProperty(notesKey,notes(t.p)|(1<<page));
        if (t.story.storyNews) t.p.onScreenDisplay.setActionBar({rawtext:[
            {translate:'thexerex.case.received'},{translate:'thexerex.case.title.'+page}]});
        sent=true;
    }
    return sent;
}

function here(lamps,o) {
    return lamps && lamps.x===o.x && lamps.y===o.y && lamps.z===o.z;
}

export function arm(s,o,side,tick) {
    const west=side<0;
    if (!has(bits(s.p),10) || !has(proof(s),west?4:5)) return west?'westLock':'eastLock';
    if (!here(s.lamps,o)) s.lamps={...o};
    const key=west?'west':'east';
    if (s.lamps[key]>tick+1780) return;
    s.lamps[key]=tick+1800;
    if (!s.voice && s.events.knock) sound(s,'knock',move(o,5*side,1,0));
    return key;
}

export function linked(s,o,tick,sessions) {
    if (!s.cfg.relay || ![-5,5].every(x=>s.p.dimension.getBlock(move(o,x,1,0))?.typeId==='minecraft:redstone_lamp')) return [];
    const team=[];
    let sides=0, evidence=0;
    for (const t of [s,...nearby(s,sessions,16)]) {
        if (!here(t.lamps,o) || distance(t.p.location,move(o,.5,1.5,.5))>=9) continue;
        const b=proof(t);
        if (!has(b,10)) continue;
        const west=t.lamps.west>tick && has(b,4);
        const east=t.lamps.east>tick && has(b,5);
        if (!west && !east) continue;
        sides|=(west?1:0)|(east?2:0);
        evidence|=b;
        team.push(t);
    }
    return sides===3 && team.includes(s) && ready(evidence,3)?team:[];
}
