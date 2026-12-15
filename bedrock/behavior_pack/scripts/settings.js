import { PlayerPermissionLevel, system, world } from '@minecraft/server';
import { ActionFormData, ModalFormData } from '@minecraft/server-ui';
import { defaults, ranges, sanitize } from './rules.js';

/** @param {import('@minecraft/server').Player} p */
const admin = p => p.playerPermissionLevel === PlayerPermissionLevel.Operator;
const personal = page => page === 'client' || page === 'voice' || page === 'caseLocal';
const label = key => ({translate:'thexerex.menu.' + key});
const open = new Set();
world.afterEvents.playerLeave.subscribe(e => open.delete(e.playerId));

export function settings(p, page) {
    const owner = personal(page) ? p : world;
    const data = owner.getDynamicProperty('thexerex:' + page);
    return sanitize(page, data ? JSON.parse(data) : undefined);
}

/** @param {import('@minecraft/server').Player} p */
async function show(p) {
    const pages = Object.keys(defaults).filter(page => personal(page) || admin(p));
    const form = new ActionFormData().title(label('open'));
    for (const page of pages) form.button(label(page));
    const choice = await form.show(p);
    if (!p.isValid || choice.canceled) return;
    const page = pages[choice.selection];
    if (!page || (!personal(page) && !admin(p))) return;
    const values = settings(p,page);
    const edit = new ModalFormData().title(label(page));
    for (const [key, value] of Object.entries(values)) {
        const text = label(page === 'events' ? 'events.' + key : key);
        if (typeof value === 'boolean') edit.toggle(text,{defaultValue:value});
        else {
            const [low, high, valueStep] = ranges[key];
            edit.slider(text,low,high,{defaultValue:Number(value),valueStep});
        }
    }
    edit.toggle(label('reset'));
    const reply = await edit.show(p);
    if (!p.isValid || !reply.formValues || (!personal(page) && !admin(p))) return;
    const owner = personal(page) ? p : world;
    const reset = reply.formValues.pop();
    const next = Object.fromEntries(Object.keys(values).map((k,i) => [k,reply.formValues[i]]));
    owner.setDynamicProperty('thexerex:' + page, reset ? undefined : JSON.stringify(sanitize(page,next)));
}

world.beforeEvents.playerInteractWithBlock.subscribe(e => {
    const p = e.player;
    if (!p.isSneaking || e.itemStack?.typeId !== 'minecraft:compass') return;
    e.cancel = true;
    const id = p.id;
    if (!e.isFirstEvent || open.has(id)) return;
    open.add(id);
    system.run(() => show(p).catch(err => {
        if (p.isValid) console.warn('The Xerex UI: ' + err);
    }).finally(() => open.delete(id)));
});
