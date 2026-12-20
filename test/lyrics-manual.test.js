const assert=require('node:assert/strict'),M=require('../assets/lyrics-manual.js');
assert.deepEqual(M.parse('안녕\n다음 줄'),[{en:'',ko:'안녕',translated:true},{en:'',ko:'다음 줄',translated:true}]);
assert.deepEqual(M.parse('Hello | 안녕\nGood night\n잘 자',true),[
 {en:'Hello',ko:'안녕',translated:true},{en:'Good night',ko:'잘 자',translated:true}]);
assert.deepEqual(M.parse('Hello\n안녕\n(Yeah)\nNext\n다음',true).map(x=>[x.en,x.ko]),
 [['Hello','안녕'],['(Yeah)',''],['Next','다음']]);
assert.deepEqual(M.parse('Going fishing 낚시하러 가자').map(x=>[x.en,x.ko]),[['Going fishing','낚시하러 가자']]);
assert.throws(()=>M.parse('   '));assert.throws(()=>M.parse('x'.repeat(1001)));
const old=[{start:1,end:2,en:'one',ko:''},{start:4,end:5,en:'two',ko:''}];
let p=M.plan(old,[{start:2,end:3,en:'new',ko:'새 줄'}],10);
assert.equal(p.conflicts.length,0);assert.equal(p.cues.length,3);assert.equal(old.length,2);
p=M.plan(old,[{start:1.5,end:4.5,ko:'교체'}],10);
assert.deepEqual(p.conflicts,[0,1]);assert.equal(p.cues.length,1);
p=M.plan(old,[{start:1.1,end:2.1,en:'edited'}],10,.1,0);
assert.equal(p.conflicts.length,0);assert.equal(p.cues[0].start,1);assert.equal(p.cues[0].end,2);
assert.throws(()=>M.plan(old,[{start:-1,end:2,en:'x'}],10));
assert.throws(()=>M.plan(old,[{start:2,end:2,en:'x'}],10));
assert.throws(()=>M.plan(old,[{start:2,end:3,en:'x'},{start:2.5,end:4,en:'y'}],10));
assert.throws(()=>M.plan(old,[{start:2,end:3,en:'x'}],10,0,4));
let m=M.mark([],null,1.23456,2,10);assert.equal(m.pending,1.235);
assert.throws(()=>M.mark(m.marks,m.pending,1.23,2,10));
m=M.mark(m.marks,m.pending,2,2,10);assert.equal(m.pending,null);
assert.throws(()=>M.mark(m.marks,null,1.9,2,10));
m=M.mark(m.marks,null,3,2,10);m=M.mark(m.marks,m.pending,4,2,10);
assert.deepEqual(m.marks,[{start:1.235,end:2},{start:3,end:4}]);
assert.throws(()=>M.mark(m.marks,null,5,2,10));
console.log('Manual lyric entry and tap timing tests passed');
