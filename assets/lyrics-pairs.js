(function(root,factory){const api=factory(typeof module==='object'&&module.exports?require('./lyrics-align.js'):root.LyricsAlign);if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsPairs=api})(typeof globalThis!=='undefined'?globalThis:this,function(align){
 'use strict';
 const hasKo=s=>/[가-힣ㄱ-ㅎㅏ-ㅣ]/.test(s);
 // Accept both English\nKorean and English Korean on the same physical line.
 // A Korean line may contain English names, so only split when English precedes
 // the first Korean character and looks like a separate source phrase.
 function splitInline(line){
  let k=line.search(/[가-힣ㄱ-ㅎㅏ-ㅣ]/);
  if(k<=0)return [line];
  let tokenStart=k;
  while(tokenStart>0&&!/\s/.test(line[tokenStart-1]))tokenStart--;
  let tokenPrefix=line.slice(tokenStart,k),before=line.slice(0,tokenStart).trim();
  let cut=k;
  // Keep a leading number or bracket with the Korean translation.
  if(/[A-Za-z]/.test(before)&&(/^[\d.,'"“‘(\[+-]*$/.test(tokenPrefix)||/^[A-Z][A-Z0-9.-]{1,8}$/.test(tokenPrefix)))cut=tokenStart;
  let en=line.slice(0,cut).trim().replace(/\s+[|｜/：:–—-]\s*$/,'').trim();
  let ko=line.slice(cut).trim();
  if(!/[A-Za-z]/.test(en)||!hasKo(ko))return [line];
  // A single mixed token at the start is often a Korean translation
  // containing an English name, such as "GOAT라면서".
  if(!/\s/.test(en)&&tokenStart===0&&k===tokenPrefix.length)return [line];
  return [en,ko];
 }
 function propose(raw,cues){
  let lines;
  try{lines=align.parse(raw).flatMap(splitInline)}catch{return null}
  if(!lines.length||hasKo(lines[0])||!lines.some(hasKo)||lines.every(hasKo))return null;
  if(!cues.length){
   let rows=[];
   for(let line of lines){
    if(!hasKo(line))rows.push({en:line,ko:''});
    else if(rows.length){let r=rows[rows.length-1];r.ko=[r.ko,line].filter(Boolean).join(' ')}
    else return null;
   }
   if(rows.length>1000||rows.some(r=>r.en.length>1000||r.ko.length>1000))throw Error('자막 개수 또는 글자 수가 너무 많아요.');
   return {rows,from:0,to:-1,direct:false,mode:'audio'};
  }
  let rows=align.plan(lines.join('\n'),cues,true);
  if(!rows.length||rows.some(r=>!r.en))return null;
  if(rows.some(r=>r.en.length>1000||r.ko.length>1000))throw Error('한 자막의 글자 수가 너무 길어요.');
  let m=rows.length,n=cues.length;
  // When the whole song has one pasted pair per cue, use the supplied order.
  // A strong conflicting anchor warrants a range review.
  let conflict=rows.some((r,i)=>r.confidence>=.85&&r.reason!=='반복 가사 확인'&&r.index!==i);
  if(m===n&&!conflict)return {rows,from:0,to:n-1,direct:true,mode:'range'};
  let mapped=rows.every((r,i)=>r.index>=0&&r.confidence>=.65&&(i===0||r.index>rows[i-1].index));
  let anchored=rows.map((r,i)=>({i,j:r.index,score:r.confidence,reason:r.reason}))
   .filter(x=>x.j>=0&&x.score>=.9&&x.reason!=='반복 가사 확인');
  if(mapped&&anchored.length===m)return {rows,from:rows[0].index,to:rows[m-1].index,direct:true,mode:'mapped',mapped};
  let usable=rows.map((r,i)=>({i,j:r.index,score:r.confidence})).filter(x=>x.j>=0&&x.score>=.75);
  let from=0,to=n-1;
  if(usable.length){
   from=Math.max(0,usable[0].j-usable[0].i);
   to=Math.min(n-1,usable[usable.length-1].j+(m-1-usable[usable.length-1].i));
   if(to<from){from=0;to=n-1}
  }
  return {rows,from,to,direct:false,mode:mapped?'mapped':'range',mapped};
 }
 function buildMapped(cues,proposal,duration){
  if(!proposal.mapped)throw Error('연결할 자막 번호를 확인하세요.');
  let out=cues.slice();
  for(let r of proposal.rows){
   let c=cues[r.index];
   if(!c||c.start<0||c.end>duration+.001||c.end<=c.start)throw Error('자막 시간을 확인하세요.');
   out[r.index]={...c,en:r.en,ko:r.ko,translated:true};
  }
  return out;
 }
 function buildAudio(proposal,start,end,duration){
  let rows=proposal.rows;
  if(!Number.isFinite(start)||!Number.isFinite(end)||!Number.isFinite(duration)||start<0||end>duration||end<=start)
   throw Error('음원 길이 안에서 시작과 끝 초를 입력하세요.');
  let weights=rows.map(r=>Math.max(1,r.en.trim().split(/\s+/).length)),sum=weights.reduce((a,b)=>a+b,0),used=0;
  let out=rows.map((r,i)=>{
   let a=start+(end-start)*used/sum;used+=weights[i];
   return {start:a,end:i===rows.length-1?end:start+(end-start)*used/sum,en:r.en,ko:r.ko,translated:true};
  });
  if(out.some(c=>c.end-c.start<.001))throw Error('시간을 나눌 공간이 부족해요. 범위를 넓혀 주세요.');
  return out;
 }
 function build(cues,proposal,from,to,duration){
  let rows=proposal.rows,m=rows.length,n=to-from+1;
  if(!Number.isInteger(from)||!Number.isInteger(to)||from<0||to>=cues.length||n<1||!m)throw Error('자막 범위를 확인하세요.');
  if(cues.length-n+m>1000)throw Error('자막은 1000개까지 지원해요.');
  let out=[];
  if(m===n){
   out=rows.map((r,i)=>({...cues[from+i],en:r.en,ko:r.ko,translated:true}));
  }else{
   // Use confident source anchors and interpolate only the gaps.
   let nodes=[[0,0]],lastI=0,lastJ=0;
   for(let i=1;i<m;i++){
    let r=rows[i],j=r.index-from;
    if(r.confidence>=.75&&i>lastI&&j>lastJ&&j<n){
     nodes.push([i,j]);lastI=i;lastJ=j;
    }
   }
   nodes.push([m,n]);
   let pos=new Array(m+1),k=0;
   for(let i=0;i<=m;i++){
    while(k+1<nodes.length-1&&i>nodes[k+1][0])k++;
    let [a,b]=nodes[k],[c,d]=nodes[k+1];pos[i]=b+(d-b)*(i-a)/(c-a);
   }
   function timeAt(p){
    if(p>=n-1e-8)return cues[to].end;
    let j=Math.max(0,Math.floor(p+1e-8)),f=Math.max(0,p-j);
    let a=cues[from+j].start,b=j+1<n?cues[from+j+1].start:cues[to].end;
    return a+(b-a)*f;
   }
   out=rows.map((r,i)=>{
    let start=timeAt(pos[i]),end=timeAt(pos[i+1]),j=Math.floor(pos[i]+1e-8);
    if(Math.abs(pos[i]-j)<1e-8&&Math.abs(pos[i+1]-(j+1))<1e-8)
     end=Math.min(end,cues[from+j].end);
    return {...cues[from+Math.min(n-1,j)],start,end,en:r.en,ko:r.ko,translated:true};
   });
  }
  for(let c of out)if(!Number.isFinite(c.start)||!Number.isFinite(c.end)||c.start<0||c.end-c.start<.001||c.end>duration+.001)throw Error('시간을 나눌 공간이 부족해요. 범위를 넓혀 주세요.');
  return [...cues.slice(0,from),...out,...cues.slice(to+1)];
 }
 return {propose,build,buildMapped,buildAudio,splitInline};
});
