import {has} from './caseRules.js';

// V1 records and shared copies retain their original banks and permissions.
/** @typedef {{pages:number,choice:number,history:number,last:number}} Story */
/** @typedef {{o:import('@minecraft/server').Vector3,deadline:number,divert?:number,power:number,step:number,
 * members:{id:string,token:object,vote?:number,until?:number}[]}} Trial */
export const relics=['memory','origins_key','zero','core','last_note','seal'];
export const imprint=[0,9,16,17,12,14];
export const verbs=['break','seal','feed','truth'];
export const chapters=day=>(1<<Math.max(0,Math.min(5,day-5)))-1;
export const ready=(day,b,c)=>day>=10 && (b&0x3e00)===0x3e00 && [5,6,9,10].includes(c);
export const post=(last,rate,roll)=>!last || roll<rate*[1,.25,.55,1.35,.16][last];
export const hint=(day,b)=>day<6?0:day<8?1:!has(b,9)?2:!has(b,10)?3:!has(b,12)||!has(b,13)?4:5;
export function restore(raw) {
    let data;
    try { data=JSON.parse(raw); } catch { data=null; }
    const get=(key,max)=>Number.isInteger(data?.[key]) && data[key]>=0 && data[key]<=max?data[key]:0;
    return {pages:get('pages',0xffffff),choice:get('choice',15),history:get('history',65535),last:get('last',4)};
}
export function choose(c,room,n) {
    if (n!==1 && n!==2) return c;
    return room==='west'?(c&12)|n:room==='east'?(c&3)|(n<<2):c;
}
export function allowed(b,c,end) {
    if (!ready(10,b,c) || !has(b,17)) return false;
    return end===0?c===5:end===1?has(b,14):end===2 || end===3 && c===5 && (b&0x180e0)===0x180e0;
}
export function finish(story,end) {
    if (!allowed(story.pages,story.choice,end)) return false;
    const shift=end*4;
    story.history=(story.history&~(15<<shift)) | (story.choice<<shift);
    story.last=end+1;
    story.pages|=1<<(20+end);
    return true;
}
export function badges(old,b) {
    const flags=[10,-1,16,12,18,19,20,21,22,23];
    let result=0;
    flags.forEach((id,i)=>{ if(id>=0 && has(b,id)) result|=1<<i; });
    if ((old&0x1fffff)===0x1fffff && (b&0xfffff)===0xfffff) result|=2;
    return result|((b&0xf00000)===0xf00000?1024:0);
}
export function divert(run,tick) {
    if (run.power<=3-run.step) return false;
    run.power--;
    run.divert=tick+180;
    return true;
}
export function advance(run,contact) {
    if (run.step>=3 || ![0,1,2].includes(contact)) return false;
    run.power-=contact===run.step?1:2;
    if (contact===run.step) run.step++;
    return run.power>=3-run.step;
}
export function vote(run,token,end,tick) {
    const me=run.members.find(t=>t.token===token);
    if (!me || run.step!==3 || tick>=run.deadline || ![0,1,2,3].includes(end)) return false;
    me.vote=end;
    me.until=tick+600;
    return run.members.every(m=>m.vote===end && tick<m.until);
}

export const sector=o=>(o.x-328)%640===0 && (o.z-328)%640===0;
export function locate(o,n) {
    let x=0,z=0,dx=1,dz=0;
    for (let i=0;i<n;i++) {
        x+=dx; z+=dz;
        if (x===z || x>0 && x===1-z || x<0 && x===-z) [dx,dz]=[-dz,dx];
    }
    return {x:(Math.floor((o.x-8)/640)+x)*640+328,y:-48,z:(Math.floor((o.z-8)/640)+z)*640+328};
}
