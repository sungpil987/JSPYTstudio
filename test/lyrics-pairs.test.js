const assert=require('node:assert/strict'),P=require('../assets/lyrics-pairs.js');
const cues=[{start:0,end:2,en:'The rain stopped',ko:''},{start:2,end:4,en:'We walk home',ko:''}];
let p=P.propose('The rain stopped\n비가 그쳤어\n\nWe walk home\n우린 집으로 걸어가',cues);
assert.equal(p.direct,true);
let out=P.build(cues,p,p.from,p.to,4);
assert.deepEqual(out.map(c=>[c.start,c.end,c.en,c.ko,c.translated]),[[0,2,'The rain stopped','비가 그쳤어',true],[2,4,'We walk home','우린 집으로 걸어가',true]]);
assert.equal(cues[0].ko,'');
p=P.propose('The rain stopped\n비가 그쳤어\nWe walk home\n우린 집으로 걸어가',cues);
assert.equal(p.direct,true);
p=P.propose('A different spelling\n다른 표기\n\nA second sentence\n두 번째 문장',cues);
assert.equal(p.direct,true);assert.equal(P.build(cues,p,0,1,4)[1].ko,'두 번째 문장');
const longer=[{start:0,end:1,en:'Intro',ko:'인트로'},{start:1,end:2,en:'The rain stopped',ko:''},{start:2,end:3,en:'Ooh',ko:'기존'},{start:3,end:4,en:'We walk home',ko:''},{start:4,end:5,en:'Outro',ko:'끝'}];
p=P.propose('The rain stopped\n비가 그쳤어\n\nWe walk home\n우린 집으로 걸어가',longer);
assert.equal(p.mode,'mapped');assert.equal(p.direct,true);
out=P.buildMapped(longer,p,5);
assert.equal(out[0].ko,'인트로');assert.equal(out[2].ko,'기존');assert.equal(out[3].ko,'우린 집으로 걸어가');assert.equal(out[4].ko,'끝');
p=P.propose('The rain stopped\n비가 그쳤어\n\nOoh\n\nWe walk home\n우린 집으로',longer);
assert.equal(p.direct,true);out=P.buildMapped(longer,p,5);assert.equal(out[2].ko,'');assert.equal(out[2].translated,true);
p=P.propose('Unknown line\n첫 줄\n\nAnother line\n둘째 줄\n\nLast line\n마지막 줄',cues);
assert.equal(p.direct,false);out=P.build(cues,p,0,1,4);
assert.equal(out.length,3);assert.deepEqual(out.map(c=>c.ko),['첫 줄','둘째 줄','마지막 줄']);
assert.equal(out[0].start,0);assert.equal(out.at(-1).end,4);
for(let i=0;i<out.length;i++){assert.ok(out[i].end>out[i].start);if(i)assert.ok(out[i].start>=out[i-1].end-1e-8)}
assert.throws(()=>P.build(cues,p,1,0,4),/범위/);
assert.equal(P.propose('한글만\n두 줄',cues),null);
assert.equal(P.propose('{"translations":[{"id":0,"ko":"안녕"}]}',cues),null);
let audio=P.propose('First line\n첫 줄\n\nSecond line\n둘째 줄',[]);
assert.equal(audio.mode,'audio');out=P.buildAudio(audio,1,9,10);
assert.equal(out[0].start,1);assert.equal(out[1].end,9);assert.equal(out[1].ko,'둘째 줄');
assert.throws(()=>P.buildAudio(audio,9,1,10),/시작과 끝/);
assert.throws(()=>P.buildAudio(audio,0,11,10),/시작과 끝/);
console.log('Paired lyric paste tests passed');

// Regression: copied translations often place English and Korean on one line.
const inlineCues=[
 {start:0,end:1,en:'I thought that headache had gone away',ko:''},
 {start:1,end:2,en:'I guess buffered aspirin is not enough',ko:''},
 {start:2,end:3,en:'Going fishing',ko:''},
 {start:3,end:4,en:'(What are you doing there?)',ko:''},
 {start:4,end:5,en:"Bitch, I'm going fishing",ko:''},
 {start:5,end:6,en:'Benjamins',ko:''},
 {start:6,end:7,en:'I believe he was fired',ko:''}
];
const inline="I thought that headache had gone away 두통이 이제 좀 사라진 줄 알았는데\n\nI guess buffered aspirin is not enough 아스피린 정도로는 부족한가 보네\n\nGoing fishing 낚시나 하러 가야겠어\n\n(What are you doing there?)\n\nBitch, I'm going fishing 새끼야, 난 낚시나 하러 간다\n\nBenjamins 100달러짜리 지폐들\n\nI believe he was fired 아마 그 사람은 해고당했을 거야";
p=P.propose(inline,inlineCues);
assert.ok(p);assert.equal(p.rows.length,7);assert.equal(p.direct,true);
out=P.build(inlineCues,p,p.from,p.to,7);
assert.equal(out[0].en,inlineCues[0].en);assert.equal(out[0].ko,'두통이 이제 좀 사라진 줄 알았는데');
assert.equal(out[3].ko,'');assert.equal(out[3].translated,true);
assert.equal(out[5].en,'Benjamins');assert.equal(out[5].ko,'100달러짜리 지폐들');
assert.equal(out[6].ko,'아마 그 사람은 해고당했을 거야');
p=P.propose(inline,[]);
assert.equal(p.mode,'audio');assert.equal(P.buildAudio(p,0,7,7)[6].en,'I believe he was fired');
p=P.propose('Hello | 안녕\n\nGood night — 잘 자',cues);
assert.deepEqual(p.rows.map(r=>[r.en,r.ko]),[['Hello','안녕'],['Good night','잘 자']]);
const manyCues=Array.from({length:50},(_,i)=>({start:i,end:i+1,en:'Sample verse number '+i,ko:''}));
p=P.propose(manyCues.map((c,i)=>c.en+' 한국어 번역 '+i).join('\n\n'),manyCues);
assert.equal(p.direct,true);out=P.build(manyCues,p,0,49,50);
assert.equal(out.length,50);assert.equal(out[49].ko,'한국어 번역 49');
assert.equal(P.propose('GOAT라면서 빈털터리일 순 없잖아\n제이지가 Jay-Z처럼',cues),null);
console.log('Inline bilingual paste tests passed');
