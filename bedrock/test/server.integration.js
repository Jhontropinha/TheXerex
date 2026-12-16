import assert from 'node:assert/strict';
import { registerHooks } from 'node:module';
import { test } from 'node:test';
const callbacks={};
const events=new Proxy({}, {get(_,k){return {subscribe(f){(callbacks[k]??=[]).push(f)}}}});
function fire(k,e){for(const f of callbacks[k])f(e)}
class DB {
    data={};
    setDynamicProperty(k,v){this.data[k]=v}
    getDynamicProperty(k){return this.data[k]}
}
let loop, ui, requested, results;
const system={currentTick:0,run:f=>f(),runInterval:f=>loop=f};
const world=Object.assign(new DB(),{beforeEvents:events,afterEvents:events,getAllPlayers:()=>players,getDay:()=>Math.floor(system.currentTick/24000),getTimeOfDay:()=>system.currentTick%24000,getDifficulty:()=>0});
const dim={getEntities:()=>[],isChunkLoaded:()=>false,
  id:'minecraft:overworld',heightRange:{min:-64,max:320},getSkyLightLevel:()=>0,getLightLevel:()=>3,getBiome:()=>({id:'minecraft:forest'}),getPlayers:()=>players};
class Player extends DB {
  constructor(id){super();this.id=id}
  playerPermissionLevel=1; isValid=true;isSleeping=false;isSneaking=true;
  location={x:0,y:10,z:0};dimension=dim;
  getGameMode(){return 'survival'}
  getComponent(){return {currentValue:20}}
  getHeadLocation(){return this.location}
  getRotation(){return {x:0,y:0}}
  onScreenDisplay={setActionBar:()=>{}};
  camera={fade:()=>{}};
  spawnParticle(){}
  commands=[]; plays=[];
  runCommand(cmd){this.commands.push(cmd)}
  playSound(k,o){this.plays.push({k,t:system.currentTick})}
}
const p=new Player('alpha'), q=new Player('beta');
let players=[p,q], modal=0;
class ActionFormData {
  buttons=[];title(){return this}button(b){this.buttons.push(b.translate);return this}
  async show(){ui=this.buttons;return {selection:requested}}
}
class ModalFormData extends ActionFormData {
  slider(){return this} toggle(){return this}
  async show(player){modal++; return results(player)}
}
Object.assign(globalThis,{scriptApi:{system,world,Player,WeatherType:{Thunder:1},PlayerPermissionLevel:{Operator:2},Difficulty:{Peaceful:0},GameMode:{Spectator:'spectator',Creative:'creative'},ActionFormData,ModalFormData}});
registerHooks({resolve(spec,ctx,next) {
  if (spec.startsWith('@minecraft/')) return {shortCircuit:true,url:'data:text/javascript,export const {system,world,Player,ItemStack,BlockVolume,WeatherType,PlayerPermissionLevel,Difficulty,GameMode,ActionFormData,ModalFormData}=globalThis.scriptApi'};
  return next(spec,ctx);
}});
const file=path=>new URL('../build/behavior_pack/scripts/'+path,import.meta.url);
const {defaults}=await import(file('rules.js'));
await import(file('main.js'));
async function show(p){
  const e={player:p,isFirstEvent:true,itemStack:{typeId:'minecraft:compass'}};
  fire('playerInteractWithBlock',e);
  assert.equal(e.cancel,true);
  await new Promise(r=>setImmediate(r));
}
test('operator revoked mid-form, two listeners, sleep, death, dimension, leave and offline progress',async()=>{
    requested=8;
    await show(p);
    assert.equal(ui.length,3);
    assert.ok(!ui.includes('thexerex.menu.party'));
    assert.equal(modal,0);
    requested=3;
    p.playerPermissionLevel=2;
    results=pl=>{pl.playerPermissionLevel=1;return {formValues:[2,0,1,20,.5,true,1,1,2,false]}};
    await show(p);
    assert.equal(ui.length,8);
    assert.ok(ui.includes('thexerex.menu.party'));
    assert.equal(world.getDynamicProperty('thexerex:world'),undefined);
    p.playerPermissionLevel=2;
    results=()=>({formValues:[2,0,1,20,.5,true,1,1,1,false]});
    await show(p);
    assert.equal(JSON.parse(world.getDynamicProperty('thexerex:world')).daySpeed,20);
    world.setDynamicProperty('thexerex:events',JSON.stringify(Object.fromEntries(Object.keys(defaults.events).map(k=>[k,false]))));
    function run(sec){for(let n=0;n<sec*10;n++){system.currentTick+=2;loop()}}
    q.isSleeping=true;run(120);
    assert.equal(p.plays.length,1);assert.equal(q.plays.length,0);
    assert.equal(p.plays[0].k,'thexerex.el_gato_cave');
    fire('playerDimensionChange',{player:p});
    assert.deepEqual(p.commands,['stopsound @s thexerex.el_gato_cave']);
    q.isSleeping=false;run(60);
    assert.equal(q.plays.length,1);assert.equal(p.plays.length,2);
    fire('entityDie',{deadEntity:q});assert.equal(q.commands.length,1);
    players=[];fire('playerLeave',{playerId:p.id});
    const data=p.data['thexerex:progress'];
    run(3600);
    assert.equal(data,p.data['thexerex:progress']);
    players=[p];run(1);
    assert.equal(JSON.parse(p.data['thexerex:progress']).lived,JSON.parse(data).lived+400);
});
