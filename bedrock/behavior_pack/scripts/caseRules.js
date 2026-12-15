export const sites=['cabin','observer','facility','laboratory'];
export const radius=[4,6,7,7];
export const items=['fragment','detector','diary','lab_key','record_028'];
export const entries=21;
export const has=(bits,i)=>!!(bits & 1<<i);
export function badges(b) {
    return Number(!!(b&15)) | (has(b,5)?2:0) | (has(b,8)?4:0) | (has(b,7)?8:0) |
        (has(b,6)?16:0) | ((b&496)===496?32:0);
}
export function discover(bits,more) {
    const next=bits|more;
    return {bits:next, fresh:more&~bits, earned:badges(next)&~badges(bits)};
}
export function ready(b,site) {
    if (site===1) return has(b,9);
    if (site===2) return has(b,4) && has(b,5) && has(b,7);
    return site===3 && has(b,6) && has(b,12) && has(b,20);
}
export function solves(b,site,code) {
    return ready(b,site) && ((site===2 && code==='639') || (site===3 && code==='741'));
}
export const center=(p,y)=>({x:Math.floor(p.x/16)*16+8,y,z:Math.floor(p.z/16)*16+8});
export const move=(p,x,y,z)=>({x:p.x+x,y:p.y+y,z:p.z+z});
export const floorY=[0,0,24,-28];
// One in six new chunks can carry a marker. Match the per-chunk rates in Ruins.java.
export function candidate(roll,rate,forest) {
    if (!(rate>0)) return -1;
    const n=roll/(6*rate);
    if (n<.0016) return 3;
    if (n<.016) return 2;
    return n<(forest ? .071 : .038) ? (forest?0:1) : -1;
}
