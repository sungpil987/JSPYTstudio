const assert=require('node:assert/strict'),V=require('../assets/lyrics-voice.js');
function words(s,t=0){
 return s.split(' ').map((text,i)=>({text,start:t+i*.3,end:t+i*.3+.24,p:.85}));
}
let rows=[
 {en:'I thought that headache had gone away',ko:'두통이 사라진 줄 알았어'},
 {en:'Going fishing in the morning',ko:'아침에 낚시하러 가'},
 {en:'We walk back home',ko:'집에 걸어가'}
];
let source=[...words('some introduction',0),...words(rows[0].en,3),
 ...words('yeah uh',7),...words(rows[1].en,9),...words(rows[2].en,14)];
let a=V.align(rows,source,20);
assert.ok(a&&a.high);assert.equal(a.cues[0].start,3);assert.equal(a.cues[1].start,9);
assert.equal(a.cues[2].start,14);assert.equal(a.cues[1].ko,rows[1].ko);
assert.equal(a.uncertain.length,0);
let repeated=[{en:'Go home now'},{en:'Wait for me'},{en:'Go home now'}];
a=V.align(repeated,[...words('Go home now',1),...words('Wait for me',4),...words('Go home now',8)],12);
assert.deepEqual(a.cues.map(c=>c.start),[1,4,8]);
assert.equal(V.align([{ko:'번역만'}],source,20),null);
assert.equal(V.align(rows,words('completely unrelated words'),20),null);
a=V.align([...rows.slice(0,1),{en:'A missing line of words',ko:'빠진 줄'},...rows.slice(1)],source,20);
assert.ok(a&&!a.high&&a.uncertain.includes(1));
let t=V.transcript([...words('Hello there my friend',1),...words('We go home.',6)],10);
assert.equal(t.length,2);assert.equal(t[1].start,6);assert.equal(t[1].en,'We go home.');
assert.deepEqual(V.transcript([{text:'noise',start:0,end:1,p:.01}],10),[]);
console.log('Voice alignment, repetition, uncertainty and transcript tests passed');
