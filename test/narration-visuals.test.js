const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const ctx={TextEncoder,baseHintFor:()=>({query:'hospital emergency room',kind:'video'}),p:{searchHints:[],scenes:[]}};
vm.createContext(ctx);
vm.runInContext(fs.readFileSync('assets/narration-visuals.js','utf8'),ctx);
assert.equal(ctx.narrationTerms('병원 응급실에서 환자를 봅니다.')[1].en,'hospital emergency room');
assert.equal(ctx.hintFor({say:'도시의 신호등이 꺼집니다.'},0).query,'city skyline streets traffic lights intersection');
ctx.p.searchHints=[{group:1,scene:0}];
assert.equal(ctx.hintFor({visualGroup:1,say:'수도꼭지에서 물이 나옵니다.'},0).query,'running water faucet');
assert.equal(ctx.hintFor({visualGroup:1,say:'병원 응급실입니다.'},0).query,'hospital emergency room');
assert.equal(ctx.isAiTagged({label:'AI generated city street'}),true);
assert.equal(ctx.isAiTagged({label:'City street at night'}),false);
assert.ok(ctx.candidateScore({kind:'video',label:'hospital emergency room'}, {query:'hospital emergency room'})>
 ctx.candidateScore({kind:'video',label:'forest landscape'}, {query:'hospital emergency room'}));
assert.equal(ctx.utf8Limit('가나다',6),'가나');
console.log('Narration visual matching passed');
