const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const studio=fs.readFileSync('assets/studio.js','utf8'),film=fs.readFileSync('assets/film.js','utf8');
const splitCode=studio.slice(studio.indexOf('function split('),studio.indexOf('function fromText('));
const helpers=film.slice(film.indexOf('// Explicit newlines'),film.indexOf('function filmAll('));
const ctx={captionFont:(_q,size,weight)=>weight+' '+size+'px sans-serif'};
vm.runInNewContext(splitCode+'\n'+helpers,ctx);
const plain=x=>JSON.parse(JSON.stringify(x));
assert.equal(ctx.subtitleText('첫 문장입니다. 다음 문장입니다.',{}),'첫 문장입니다.\n다음 문장입니다.');
assert.equal(ctx.subtitleText('첫 문장입니다.\r\n다음 문장입니다.',{}),'첫 문장입니다.\n다음 문장입니다.');
assert.equal(ctx.subtitleText('첫 줄\n중간에서 나눔. 다음 문장.',{}),'첫 줄\n중간에서 나눔. 다음 문장.');
assert.equal(ctx.subtitleText('첫 문장. 다음 문장.',{subtitleSentences:false}),'첫 문장. 다음 문장.');
let drawn=[],stack=[],position=[0,0];
const g={font:'',measureText(t){return {width:Array.from(t).length*(parseInt(this.font.split(' ')[1])||40)*.65}},
 createLinearGradient(){return {addColorStop(){}}},fillRect(){},beginPath(){},arc(){},fill(){},
 save(){stack.push(position.slice())},restore(){position=stack.pop()},translate(x,y){position=[x,y]},transform(){},
 fillText(){},strokeText(t){drawn.push([t,position[1]])}};
assert.deepEqual(plain(ctx.wrapSubtitleLines(g,'가\n\n나',1000)),['가','','나']);
const q={size:1,lift:0,tint:'#ffffff'};
ctx.filmDraw(g,1920,1080,{caption:'우리가 만든 문명입니다.\n하지만 사람은 없습니다.',tag:'',blank:true},q,false,null,false);
assert.deepEqual(drawn.map(x=>x[0]),['우리가 만든 문명입니다.','하지만 사람은 없습니다.']);
assert.ok(drawn[0][1]<drawn[1][1]);
drawn=[];
ctx.filmDraw(g,1080,1920,{caption:'첫 문장입니다. 다음 문장입니다.',tag:'',blank:true},q,true,null,false);
assert.deepEqual(drawn.map(x=>x[0]),['첫 문장입니다.','다음 문장입니다.']);
assert.ok(drawn[0][1]<drawn[1][1]);
console.log('Subtitle line breaks passed');
