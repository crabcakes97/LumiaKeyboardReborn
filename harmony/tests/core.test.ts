import { test } from 'node:test';
import assert from 'node:assert/strict';
import { KeyboardState } from '../overlay/entry/src/main/ets/core/KeyboardState.ts';
import { SessionQueue } from '../overlay/entry/src/main/ets/core/SessionQueue.ts';
import type { EditorSink } from '../overlay/entry/src/main/ets/core/SessionQueue.ts';

test('flat keyboard shift, literal symbols, and reset', () => {
  const state = new KeyboardState();
  assert.equal(state.key('a').text,'a');
  state.key('SHIFT'); assert.equal(state.key('a').text,'A');
  assert.equal(state.key('b').text,'b');
  state.key('SYMBOLS'); assert.ok(state.symbols); assert.equal(state.key('1').text,'1');
  state.reset(); assert.equal(state.symbols,false); assert.equal(state.shift,false);
  assert.equal(state.key('BACK').kind,'backspace');
  assert.equal(state.key('ENTER').kind,'enter');
  assert.equal(state.key('LEFT').kind,'left');
  assert.equal(state.key('RIGHT').kind,'right');
  assert.equal(state.key('SPACE').text,' ');
  assert.equal(state.key('INVALID').kind,'none');
});
function sink(log: string[], name: string): EditorSink {
  return {
    insert: async (s: string) => { log.push(name+s); return true; },
    backspace: async () => { log.push(name+'<'); return true; },
    enter: async () => true,
    left: async () => true, right: async () => true
  };
}
test('direct user edits are serialized in the active editor', async () => {
  const queue = new SessionQueue(), events: string[]=[];
  queue.bind(sink(events,'1:')); queue.setVisible(true);
  queue.enqueue(s => s.insert('a')); queue.enqueue(s => s.insert('b')); queue.enqueue(s => s.backspace());
  await queue.drain(); assert.deepEqual(events,['1:a','1:b','1:<']);
});
test('pending edits discarded on editor switch and hide', async () => {
  const queue = new SessionQueue(), events: string[]=[];
  queue.bind(sink(events,'old:')); queue.setVisible(true);
  queue.enqueue(s=>s.insert('stale'));
  queue.bind(sink(events,'new:')); queue.enqueue(s=>s.insert('fresh'));
  await queue.drain(); assert.deepEqual(events,['new:fresh']);
  queue.enqueue(s=>s.insert('hidden'));
  queue.setVisible(false); assert.equal(queue.enqueue(s=>s.insert('no')),false);
  await Promise.resolve(); assert.deepEqual(events,['new:fresh']);
  queue.setVisible(true); queue.enqueue(s=>s.insert('shown'));
  await queue.drain(); assert.deepEqual(events,['new:fresh','new:shown']);
});
test('queue is bounded and clears on unbind', async () => {
  const queue = new SessionQueue(), events: string[]=[];
  queue.bind(sink(events,'x:')); queue.setVisible(true);
  for(let n=0;n<64;n++) assert.equal(queue.enqueue(s=>s.insert('x')),true);
  assert.equal(queue.enqueue(s=>s.insert('overflow')),false);
  queue.unbind(); await queue.drain(); assert.equal(events.length,0);
});
test('asynchronous failure never retries or blocks next key', async () => {
  const queue = new SessionQueue(), events: string[]=[];
  queue.bind(sink(events,'x:')); queue.setVisible(true);
  queue.enqueue(async()=>{ throw new Error('RPC failed'); });
  queue.enqueue(s=>s.insert('ok')); await queue.drain();
  assert.deepEqual(events,['x:ok']);
});

import { alphabet, languages, keyWeight, panelHeight } from '../overlay/entry/src/main/ets/core/KeyboardState.ts';
import { categories, emojiPage } from '../overlay/entry/src/main/ets/core/EmojiCatalog.ts';
test('real .43 German and Russian layout and language rotation', () => {
  assert.equal(alphabet(1)[0].join(''),'qwertzuiopü');
  assert.equal(alphabet(2)[0].join(''),'йцукенгшщзхъ');
  assert.ok(alphabet(1)[1].includes('ä'));
  assert.ok(alphabet(2)[2].includes('BACK'));
  const k = new KeyboardState();
  for (let i=0;i<languages.length;i++) k.key('LANG');
  assert.equal(k.language,0);
});
test('caps lock is deliberate double shift, releases correctly', () => {
  const k = new KeyboardState();
  k.key('SHIFT',1000); k.key('SHIFT',1200);
  assert.equal(k.key('a').text,'A'); assert.equal(k.key('b').text,'B');
  k.key('SHIFT',1600); assert.equal(k.key('c').text,'c');
});
test('landscape height capped independently of width and original key ratios', () => {
  assert.equal(panelHeight(1440,3200,3),930);
  assert.equal(panelHeight(3200,1440,3),690);
  assert.equal(panelHeight(0,1,1),0);
  assert.equal(keyWeight('SPACE'),4.5);
  assert.equal(keyWeight('ENTER'),1.5);
});
test('original 3972 RGI catalog preserved and pages bounded', () => {
  assert.equal(categories.filter(c=>c.label!=='ascii').reduce((n,c)=>n+c.glyphs.length,0),3972);
  const all = categories.flatMap(c=>c.glyphs);
  for (const e of ['🐔','🗿','🐧','❤️','👨‍👩‍👧‍👦']) assert.ok(all.includes(e));
  assert.equal(emojiPage(0,0).length,48);
  assert.deepEqual(emojiPage(-1,0),[]); assert.deepEqual(emojiPage(0,999),[]);
});
test('emoji mode is picker-only and literal multi-character insertion explicit', () => {
  const k = new KeyboardState();
  k.key('EMOJI'); assert.equal(k.emoji,true);
  assert.equal(k.key('INVALID').kind,'none');
  k.reset(); assert.equal(k.emoji,false);
  assert.equal(k.key('.com').text,'.com');
});
