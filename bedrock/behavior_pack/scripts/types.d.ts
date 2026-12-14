import type { Player, Entity, Vector3 } from '@minecraft/server';
import type { defaults, initial } from './rules.js';
import type { lines } from './timeline.js';

export interface Scene {
    p: Player;
    canAttack(): boolean;
    state: ReturnType<typeof initial>;
    day: number;
    cfg: typeof defaults.world;
    local: typeof defaults.client;
    audio: typeof defaults.voice;
    events: typeof defaults.events;
    actor?: Entity;
    cue?: string;
    born?: number;
    expires?: number;
    chase?: number;
    quietUntil?: number;
    check?: number;
    side?: number;
    gaze?: number;
    attack?: number;
    scared?: boolean;
    voice?: {
        start: number;
        key: string;
        reveal: boolean;
        line?: typeof lines[number];
        captionTick?: number;
    };
    last: Vector3;
    clock: number;
    miningUntil: number;
    greet: number;
}
