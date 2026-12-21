(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsCore=api})(typeof globalThis!=='undefined'?globalThis:this,function(){
 'use strict';
 const clamp=(n,a,b)=>Math.max(a,Math.min(b,n));
 function stamp(h,m,s,ms){return (+h)*3600+(+m)*60+(+s)+Number(('0.'+(ms||'0')))}
 function splitLanguages(text){
  const a=String(text||'').replace(/\r/g,'').split('\n').map(s=>s.trim()).filter(Boolean);
  const en=[],ko=[];for(const line of a)(/[가-힣ㄱ-ㅎㅏ-ㅣ]/.test(line)?ko:en).push(line);
  return {en:en.join(' '),ko:ko.join(' ')};
 }
 function parseLrc(text,duration){
  text=String(text).replace(/^\uFEFF/,'').replace(/\r/g,'');
  const off=Number((text.match(/\[offset:([+-]?\d+)\]/i)||[])[1]||0)/1000,rows=[];
  for(const line of text.split('\n')){
   const re=/\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]/g;let m,marks=[];
   while((m=re.exec(line))){if(+m[2]>=60)continue;marks.push(Math.max(0,+m[1]*60+ +m[2]+Number('0.'+(m[3]||'0'))-off))}
   if(!marks.length)continue;
   let body=line.replace(/\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]/g,'').replace(/<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>/g,'').trim();
   if(!body)continue;for(const t of marks)if(!duration||t<duration)rows.push({start:t,...splitLanguages(body)});
  }
  rows.sort((a,b)=>a.start-b.start);const out=[];
  for(const x of rows){let prev=out.at(-1);if(prev&&Math.abs(prev.start-x.start)<.0005){if(x.en&&x.en!==prev.en)prev.en=[prev.en,x.en].filter(Boolean).join(' / ');if(x.ko&&x.ko!==prev.ko)prev.ko=[prev.ko,x.ko].filter(Boolean).join(' / ')}else out.push(x)}
  out.forEach((x,i)=>x.end=i+1<out.length?out[i+1].start:(duration||x.start+5));
  return out.filter(x=>x.end>x.start);
 }
 function parseSrt(text,duration){
  text=String(text).replace(/^\uFEFF/,'').replace(/\r/g,'');let out=[];
  const re=/(\d{1,3}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,3}):(\d{2}):(\d{2})[,.](\d{3})[^\n]*\n([\s\S]*?)(?=\n\s*\n|$)/g;
  let m;while((m=re.exec(text))){let start=stamp(...m.slice(1,5)),end=stamp(...m.slice(5,9));if(duration)end=Math.min(duration,end);
   if(end>start&&(!duration||start<duration)){let langs=splitLanguages(m[9]);if(langs.en||langs.ko)out.push({start,end,...langs})}}
  out.sort((a,b)=>a.start-b.start);return out;
 }
 function parse(text,duration){return /-->/.test(text)?parseSrt(text,duration):parseLrc(text,duration)}
 function at(cues,t,offset=0){t=t-offset+1e-9;let lo=0,hi=cues.length-1,found=-1;while(lo<=hi){let m=(lo+hi)>>>1;if(cues[m].start<=t){found=m;lo=m+1}else hi=m-1}return found>=0&&t<cues[found].end?found:-1}
 function time(n){let ms=Math.max(0,Math.round(n*1000)),pad=(v,k=2)=>String(v).padStart(k,'0');return pad(Math.floor(ms/3600000))+':'+pad(Math.floor(ms/60000)%60)+':'+pad(Math.floor(ms/1000)%60)+','+pad(ms%1000,3)}
 function srt(cues,options,duration){
  let out=[];for(const c of cues){let start=Math.max(0,c.start+(+options.offset||0)),end=Math.min(duration||Infinity,c.end+(+options.offset||0));
   let txt=[options.english?c.en:'',options.korean?c.ko:''].filter(Boolean).join('\n');if(end>start&&txt)out.push((out.length+1)+'\n'+time(start)+' --> '+time(end)+'\n'+txt+'\n')}
  return out.join('\n');
 }
 function translations(raw,cues){
  let s=String(raw).replace(/^\uFEFF/,'').trim(),f=String.fromCharCode(96).repeat(3);
  if(!s)throw Error('번역 JSON을 먼저 붙여넣으세요');
  if(s.length>2000000)throw Error('번역 JSON이 너무 커요');
  if(s.startsWith(f)){s=s.slice(3).replace(/^json\s*/i,'').trim();if(s.endsWith(f))s=s.slice(0,-3).trim()}
  // Chat responses sometimes escape brackets for Markdown. Preserve all
  // backslashes inside JSON strings, where they can carry real meaning.
  function unescapeMarkdown(input){
   let out='',quoted=false,escaped=false;
   for(let i=0;i<input.length;i++){
    let ch=input[i];
    if(quoted){out+=ch;if(escaped)escaped=false;else if(ch==='\\')escaped=true;else if(ch==='"')quoted=false;continue}
    if(ch==='"'){quoted=true;out+=ch;continue}
    if(ch==='\\'&&i+1<input.length&&'[]{}'.includes(input[i+1])){out+=input[++i];continue}
    out+=ch;
   }
   return out;
  }
  let obj,parsed=false;
  for(let attempt=0;attempt<3;attempt++){
   try{obj=JSON.parse(s);parsed=true}catch{
    try{obj=JSON.parse(unescapeMarkdown(s));parsed=true}catch{break}
   }
   if(typeof obj!=='string')break;
   s=obj.trim();parsed=false;
  }
  if(!parsed||typeof obj==='string'||obj===null)throw Error('JSON을 읽지 못했어요. 번역 결과 전체를 다시 붙여넣으세요.');
  let arr=Array.isArray(obj)?obj:obj.translations;
  if(!Array.isArray(arr)||arr.length!==cues.length)throw Error('번역 줄 수가 맞지 않아요. 요청문과 결과의 줄 수를 확인하세요.');
  let result=new Array(cues.length),seen=new Set();
  for(let i=0;i<arr.length;i++){
   let x=arr[i],id=typeof x==='string'?i:x&&x.id,ko=typeof x==='string'?x:x&&x.ko;
   if(!Number.isInteger(id)||id<0||id>=cues.length||seen.has(id)||typeof ko!=='string'||ko.length>1000)
    throw Error('번역 ID나 내용이 올바르지 않아요. 각 ID가 한 번씩 있는지 확인하세요.');
   seen.add(id);result[id]=ko;
  }
  return result;
 }
 function isAdlib(s){
  s=String(s||'').trim();
  if(/^(?:\([^()]*\)|\[[^\[\]]*\])+$/.test(s))return true;
  let words=s.toLowerCase().match(/[a-z]+/g)||[];
  return !/[가-힣ㄱ-ㅎㅏ-ㅣ0-9]/.test(s)&&words.length>0&&words.every(w=>/^(?:yeah|yea|ye|yah|ya|uh|uhh|ah|ahh|oh|ohh|ooh|oooh|woo|wooh|woah|whoa|ayy|ay|hey|huh|mm|mmm|hmm|ha|haha|skrrt|skrt|okay|ok|yuh|adlib)$/.test(w));
 }
 function pasteTranslations(raw,cues){
  let text=String(raw).replace(/^\uFEFF/,'').replace(/\r/g,'').trim();
  if(!text)throw Error('번역한 가사를 먼저 붙여넣으세요.');
  if(text.length>2000000)throw Error('붙여넣은 내용이 너무 커요.');
  let fence=String.fromCharCode(96).repeat(3);
  if(text.startsWith(fence)){text=text.slice(3).replace(/^(?:json|text|plaintext|txt)\s*/i,'').trim();if(text.endsWith(fence))text=text.slice(0,-3).trim()}
  if(/^(?:\{\s*"|\[\s*(?:\{|")|\\\[)/.test(text))return translations(text,cues);
  const hasKo=s=>/[가-힣ㄱ-ㅎㅏ-ㅣ]/.test(s);
  const norm=s=>String(s||'').normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{N}]/gu,'');
  const adlib=isAdlib;
  let lines=text.split('\n').map(s=>s.trim().replace(/^>\s?/,'').replace(/^(?:[-*•]|\d+[.)])\s+/,'').trim())
   .map(s=>s.replace(/^\*\*(.*)\*\*$/,'$1').replace(/^__(.*)__$/,'$1'));
  let groups=[],group=[];
  for(let s of lines){if(s)group.push(s);else if(group.length){groups.push(group);group=[]}}
  if(group.length)groups.push(group);
  lines=groups.flat();
  if(!cues.length||!lines.length)throw Error('시간 표시 가사를 먼저 불러오세요.');
  let sources=cues.map(c=>norm(c.en));
  let sourceSet=new Set(sources.filter(Boolean));
  let bilingual=lines.some(s=>!hasKo(s)&&sourceSet.has(norm(s)));
  if(bilingual){
   let out=Array(cues.length).fill(''),cursor=0,current=-1,parts=[],written=0;
   function finish(){
    if(current<0)return;
    let ko=parts.join(' ').trim();
    if(!ko&&!adlib(cues[current].en))throw Error((current+1)+'번째 영어 가사 아래에 한글 번역이 없어요.');
    if(ko){out[current]=ko;written++}
    current=-1;parts=[];
   }
   for(let line of lines){
    let key=norm(line);
    if(!hasKo(line)&&sourceSet.has(key)){
     finish();
     let i=cursor;
     while(i<cues.length&&sources[i]!==key&&adlib(cues[i].en))i++;
     if(i>=cues.length||sources[i]!==key)throw Error('영어 가사 순서가 달라요. 원문과 번역을 같은 순서로 붙여넣으세요.');
     current=i;cursor=i+1;
    }else{
     if(current<0||!hasKo(line))throw Error('영어와 한글을 구분하지 못했어요. 원문 아래에 번역을 넣어 주세요.');
     parts.push(line);
    }
   }
   finish();
   while(cursor<cues.length&&adlib(cues[cursor].en))cursor++;
   if(cursor!==cues.length||!written)throw Error('가사 일부가 빠졌어요. 전체 가사를 붙여넣으세요.');
   if(out.some(s=>s.length>1000))throw Error('한 줄의 번역이 너무 길어요.');
   return out;
  }
  if(!lines.every(hasKo))throw Error('한글 번역만 한 줄씩 넣거나 영어 아래에 한글을 넣어 주세요.');
  let values=lines;
  if(groups.length===cues.length&&groups.some(g=>g.length>1))values=groups.map(g=>g.join(' '));
  else if(groups.length===cues.filter(c=>!adlib(c.en)).length&&groups.some(g=>g.length>1))values=groups.map(g=>g.join(' '));
  if(values.some(s=>s.length>1000))throw Error('한 줄의 번역이 너무 길어요.');
  if(values.length===cues.length)return values;
  if(values.length===cues.filter(c=>!adlib(c.en)).length){
   let j=0;return cues.map(c=>adlib(c.en)?'':values[j++]);
  }
  throw Error('번역 '+values.length+'줄과 원본 '+cues.length+'줄이 맞지 않아요. 줄마다 한 자막씩 넣어 주세요.');
 }
 return {clamp,parseLrc,parseSrt,parse,at,time,srt,translations,pasteTranslations,isAdlib};
});
