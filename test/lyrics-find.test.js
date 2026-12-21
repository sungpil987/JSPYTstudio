const assert=require('node:assert/strict');
const F=require('../assets/lyrics-find.js'),C=require('../assets/lyrics-core.js'),A=require('../assets/lyrics-auto.js');
const lrc='[00:01.00]Going fishing in the morning\n[00:05.00]We walk back home';
const srt='1\n00:00:01,000 --> 00:00:03,000\nGoing fishing in the morning\n\n2\n00:00:05,000 --> 00:00:08,000\nWe walk back home';
let items=F.prepare([
 {source:'Internet Archive',format:'LRC',title:'Song',duration:0,lrc},
 {source:'LRCLIB',format:'LRC',title:'Song',artist:'Artist',duration:10,lrc},
 {source:'Open',format:'SRT',title:'Different',duration:20,lrc:srt},
 {source:'Broken',lrc:'not timed'}
],'Artist','Song',10,C.parse);
assert.equal(items.length,2);
assert.equal(items[0].source,'LRCLIB');
assert.deepEqual(items[0].sources.sort(),['Internet Archive','LRCLIB'].sort());
assert.equal(items[1].cues[1].end,8);
assert.ok(F.confident(items[0],'Artist','Song',10));
assert.ok(!F.confident(items[0],'Other','Song',10));
assert.ok(!F.confident(items[0],'Artist','Song',18));
assert.ok(!F.confident({title:'Song',artist:'Artist',duration:0},'Artist','Song',10));
assert.equal(F.prepare(null,'','',10,C.parse).length,0);
let rows=[{en:'Going fishing in the morning',ko:'아침에 낚시'},{en:'We walk back home',ko:'집으로 걸어가'}];
assert.ok(A.select(rows,[{title:'Song',artist:'Artist',duration:0,cues:C.parse(lrc,10)}],10,'Artist','Song'));
assert.equal(A.select([{ko:'첫째'}],[{title:'Song',artist:'Artist',duration:0,cues:C.parse(lrc,10)}],10,'Artist','Song'),null);
console.log('Multi-source lyric ranking, deduplication, SRT and matching passed');
