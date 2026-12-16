const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const studio=fs.readFileSync('assets/studio.js','utf8');
const splitCode=studio.slice(studio.indexOf('function split('),studio.indexOf('function fromText('));
const split=vm.runInNewContext(splitCode+';split');
const parts=s=>Array.from(split(s));
assert.deepEqual(parts('우리가 만든 도시입니다. 하지만 사람은 없습니다.'),['우리가 만든 도시입니다.','하지만 사람은 없습니다.']);
assert.deepEqual(parts('첫 문장입니다.다음 문장입니다!'),['첫 문장입니다.','다음 문장입니다!']);
assert.deepEqual(parts('기온은 3.14도입니다. 다음입니다.'),['기온은 3.14도입니다.','다음입니다.']);
assert.deepEqual(parts('“정말인가요?” 다음입니다.\n끝입니다.'),['“정말인가요?”','다음입니다.','끝입니다.']);
assert.deepEqual(parts('가'.repeat(180)+'.'),['가'.repeat(180)+'.']);
assert.deepEqual(parts('Dr. Kim arrived. Next scene.'),['Dr. Kim arrived.','Next scene.']);
console.log('Sentence splitting passed');
async function testCopy(){
 const code=fs.readFileSync('assets/sentences.js','utf8');
 let result,notice;
 const context={split,productionBusy:false,running:false,dirty:false,setTimeout,
  p:{title:'원본',remoteAssets:[{scene:2}],searchHints:[],scenes:[
   {type:6,caption:'첫 문장입니다. 다음 문장입니다.',say:'첫 문장입니다. 다음 문장입니다.',audioId:'a',audioSeconds:4,clip:'video',fxId:'fx'},
   {type:6,caption:'마지막입니다.',say:'마지막입니다.'}]},
  phone:{sentenceCuts:()=>JSON.stringify({cuts:[0,1.7,4],seconds:4,uncertain:false})},
  confirm:()=>true,stopPlay(){},persist(){},start:x=>result=x,refresh(){},toast:x=>notice=x};
 vm.runInNewContext(code,context);
 await context.splitProjectSentences();
 assert.equal(result.scenes.length,3);
 assert.equal(result.scenes[1].caption,'다음 문장입니다.');
 assert.equal(result.scenes[0].voiceEnd,result.scenes[1].voiceStart);
 assert.equal(result.scenes[1].voiceEnd,4);
 assert.equal(result.scenes[1].follow,true);
 assert.equal(result.scenes[1].fxId,'');
 assert.equal(result.remoteAssets[0].scene,3);
 assert.equal(result.autoDuration,true);
 assert.ok(notice);
}
testCopy().catch(e=>{console.error(e);process.exitCode=1});
