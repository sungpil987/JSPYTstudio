(function(root,factory){
 const api=factory(typeof module==='object'&&module.exports?require('./lyrics-pairs.js'):root.LyricsPairs);
 if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsManual=api;
})(typeof globalThis!=='undefined'?globalThis:this,function(pairs){
 'use strict';
 const EPS=.00001,round=n=>Math.round(n*1000)/1000;
 const hasKo=s=>/[가-힣ㄱ-ㅎㅏ-ㅣ]/.test(s);
 function parse(raw,paired=false){
  if(typeof raw!=='string'||raw.length>200000)throw Error('가사 입력이 너무 길어요.');
  let lines=raw.split(/\r?\n/).map(s=>s.trim()).filter(Boolean),out=[];
  for(let i=0;i<lines.length;i++){
   let line=lines[i],parts;
   if(line.includes('|'))parts=line.split('|').map(s=>s.trim());
   else parts=pairs.splitInline(line);
   let en='',ko='';
   if(parts.length>1){en=parts[0];ko=parts.slice(1).join(' ').trim()}
   else if(hasKo(line)){ko=line}
   else{
    en=line;
    if(paired&&i+1<lines.length&&hasKo(lines[i+1])&&pairs.splitInline(lines[i+1]).length===1&&!lines[i+1].includes('|'))ko=lines[++i];
   }
   if(en.length>1000||ko.length>1000)throw Error('한 줄은 1000자까지 입력할 수 있어요.');
   if(en||ko)out.push({en,ko,translated:!!ko});
  }
  if(!out.length||out.length>1000)throw Error('가사를 1~1000줄 입력하세요.');
  return out;
 }
 // Input times are on the video timeline. Stored cue times exclude the global offset.
 function plan(cues,rows,duration,offset=0,editing=-1){
  if(!Array.isArray(rows)||!rows.length||!Number.isFinite(duration)||duration<=0||!Number.isFinite(offset))throw Error('음원과 가사를 먼저 확인하세요.');
  if(!Number.isInteger(editing)||editing< -1||editing>=cues.length)throw Error('수정할 자막을 찾지 못했어요.');
  let added=rows.map(r=>{
   let en=String(r.en||'').trim(),ko=String(r.ko||'').trim();
   let start=round(Number(r.start)-offset),end=round(Number(r.end)-offset);
   if(!en&&!ko||en.length>1000||ko.length>1000)throw Error('가사를 입력하세요. 각 언어는 1000자까지 가능해요.');
   if(!Number.isFinite(start)||!Number.isFinite(end)||start<0||end>duration+EPS||end-start<.01-EPS)
    throw Error('음원 범위 안에서 시작과 끝을 0.01초 이상 떨어뜨려 입력하세요.');
   return {start,end,en,ko,translated:!!ko||!!r.translated};
  }).sort((a,b)=>a.start-b.start);
  for(let i=1;i<added.length;i++)if(added[i].start<added[i-1].end-EPS)throw Error('새 자막끼리 시간이 겹쳐요.');
  let conflicts=[];
  for(let i=0;i<cues.length;i++)if(i!==editing&&added.some(a=>a.start<cues[i].end-EPS&&a.end>cues[i].start+EPS))conflicts.push(i);
  let removed=new Set(conflicts);if(editing>=0)removed.add(editing);
  let result=cues.filter((_,i)=>!removed.has(i)).map(c=>({...c})).concat(added).sort((a,b)=>a.start-b.start);
  if(result.length>1000)throw Error('자막은 1000개까지 지원해요.');
  return {cues:result,conflicts};
 }
 function mark(marks,pending,t,total,duration){
  t=round(t);
  if(!Number.isFinite(t)||t<0||t>duration||marks.length>=total)throw Error('재생 위치를 확인하세요.');
  if(pending===null){
   if(marks.length&&t<marks[marks.length-1].end-EPS)throw Error('이전 자막 끝 이후에 시작을 찍어 주세요.');
   if(t>=duration-.01)throw Error('음원 끝보다 앞에서 시작을 찍어 주세요.');
   return {marks:marks.slice(),pending:t};
  }
  if(t-pending<.01-EPS)throw Error('시작보다 0.01초 이상 뒤에서 끝을 찍어 주세요.');
  return {marks:marks.concat([{start:pending,end:t}]),pending:null};
 }
 // A single start tap closes the preceding line. Times use the video clock.
 function addStart(starts,t,total,limit){
  t=round(t);
  if(!Number.isFinite(t)||t<0||t>limit-.01||starts.length>=total)
   throw Error('재생 위치를 확인하세요.');
  if(starts.length&&t-starts[starts.length-1]<.01-EPS)
   throw Error('다음 가사는 이전 시작보다 뒤에서 찍어 주세요.');
  return starts.concat(t);
 }
 function timed(rows,starts,end,limit){
  if(!starts.length||starts.length>rows.length||!Number.isFinite(end)||end>limit+EPS)
   throw Error('찍은 시간과 끝 위치를 확인하세요.');
  return starts.map((start,i)=>{
   let stop=i+1<starts.length?starts[i+1]:round(end);
   if(!Number.isFinite(start)||start<0||stop-start<.01-EPS)throw Error('끝은 마지막 시작보다 뒤여야 해요.');
   return {...rows[i],start,end:stop};
  });
 }
 // This is a proportional estimate; it does not detect vocals.
 function estimate(rows,from,to,limit){
  if(!rows.length||!Number.isFinite(from)||!Number.isFinite(to)||from<0||to>limit+EPS||to-from<rows.length*.01-EPS)
   throw Error('음원 안에서 가사를 나눌 충분한 시간 범위를 선택하세요.');
  let weights=rows.map(r=>Math.max(1,(r.en||r.ko||'').trim().split(/\s+/).length));
  let sum=weights.reduce((a,b)=>a+b,0),used=0;
  let starts=rows.map((r,i)=>{let t=round(from+(to-from)*used/sum);used+=weights[i];return t});
  return timed(rows,starts,to,limit);
 }
 // Existing timings can be reused in order when the line counts agree.
 function reuse(rows,cues){
  if(!rows.length||!cues.length)return null;
  let matched=cues;
  if(rows.length!==cues.length){
   const key=s=>String(s||'').toLowerCase().replace(/\([^()]*\)|\[[^\[\]]*\]/g,'').replace(/[^a-z0-9가-힣]/g,'');
   let pos=0;matched=[];
   for(let r of rows){
    let k=key(r.en);if(k.length<3)return null;
    while(pos<cues.length&&key(cues[pos].en)!==k)pos++;
    if(pos===cues.length)return null;
    matched.push(cues[pos++]);
   }
  }
  let translated=rows.some(r=>!!r.ko);
  return matched.map((c,i)=>({...c,en:rows[i].en||c.en,ko:rows[i].ko||'',translated}));
 }
 return {parse,plan,mark,round,addStart,timed,estimate,reuse};
});
