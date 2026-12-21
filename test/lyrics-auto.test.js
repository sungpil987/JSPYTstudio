const assert=require('node:assert/strict'),A=require('../assets/lyrics-auto.js');
const ref=[
 {start:1,end:3,en:'I thought that headache had gone away'},
 {start:3,end:4,en:'Yeah'},
 {start:5,end:8,en:'Going fishing in the morning'},
 {start:9,end:11,en:'We walk back home'}
];
let rows=[
 {en:'I thought that headache had gone away',ko:'두통이 사라진 줄 알았어'},
 {en:'Going fishing in the morning',ko:'아침에 낚시하러 가'},
 {en:'We walk back home',ko:'집으로 걸어가'}
];
let r=A.match(rows,ref,12);
assert.ok(r);assert.equal(r.coverage,1);
assert.deepEqual(r.cues.map(c=>[c.start,c.end]),[[1,3],[5,8],[9,11]]);
assert.equal(r.cues[1].ko,'아침에 낚시하러 가');
// One source line can become two pasted lines.
r=A.match([{en:'Going fishing',ko:'낚시'},{en:'in the morning',ko:'아침에'}],ref,12);
assert.ok(r);assert.equal(r.cues[0].start,5);assert.equal(r.cues[1].end,8);
assert.equal(r.cues[0].end,r.cues[1].start);
// Repeated lines follow the sequence.
let repeated=[{start:0,end:1,en:'Go home now'},{start:1,end:2,en:'Wait for me'},{start:2,end:3,en:'Go home now'}];
r=A.match(repeated.map(c=>({en:c.en,ko:'번역'})),repeated,3);
assert.deepEqual(r.cues.map(c=>c.start),[0,1,2]);
assert.equal(A.match([{en:'Completely unrelated sentence'}],ref,12),null);
assert.equal(A.match([{ko:'첫째'},{ko:'둘째'}],ref,12,false),null);
r=A.match([{ko:'첫째'},{ko:'둘째'},{ko:'셋째'}],ref,12,true);
assert.deepEqual(r.cues.map(c=>c.start),[1,5,9]);
let candidates=[
 {title:'Other',artist:'Artist',duration:12,cues:ref},
 {title:'Song',artist:'Artist',duration:12,cues:ref},
 {title:'Song',artist:'Artist',duration:25,cues:ref}
];
assert.equal(A.select(rows,candidates,12,'Artist','Song').title,'Song');
assert.equal(A.select([{ko:'첫째'},{ko:'둘째'},{ko:'셋째'}],candidates,12,'Artist','Missing'),null);
let levels=Array.from({length:100},(_,i)=>i<10||i>=90?0:800);
let est=A.estimate(rows,10,levels);
assert.ok(est[0].start>=.8&&est.at(-1).end<=9.2);
assert.ok(est.every((c,i)=>c.end>c.start&&(!i||c.start===est[i-1].end)));
assert.throws(()=>A.estimate(rows,0,[]));
console.log('Automatic lyric matching and PCM-guided estimation passed');
