(function(root,factory){
 const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsVoice=api;
})(typeof globalThis!=='undefined'?globalThis:this,function(){
 'use strict';
 const clamp=(x,a,b)=>Math.max(a,Math.min(b,x)),round=x=>Math.round(x*1000)/1000;
 const stop=new Set('a an the i me my it is am are was were be to of in on at for and or but that this you your he she we they all with as so do did'.split(' '));
 function tokens(s){
  return (String(s||'').normalize('NFKC').toLowerCase().match(/[\p{L}\p{N}]+(?:['’][\p{L}]+)*/gu)||[])
   .map(x=>x.replace(/['’]/g,'').replace(/ing$/,'in'));
 }
 function near(a,b){
  if(a===b)return stop.has(a)?2:5;
  if(a.length<5||b.length<5||a[0]!==b[0]||Math.abs(a.length-b.length)>1)return 0;
  let i=0,j=0,d=0;
  while(i<a.length&&j<b.length){
   if(a[i]===b[j]){i++;j++;continue}
   if(++d>1)return 0;
   if(a.length>=b.length)i++;if(b.length>=a.length)j++;
  }
  return d+a.length-i+b.length-j<=1?2.5:0;
 }
 function expand(raw,duration){
  let out=[];
  for(let w of Array.isArray(raw)?raw:[]){
   let ts=tokens(w.text),a=+w.start,b=+w.end,p=clamp(+w.p||0,0,1);
   if(!ts.length||!Number.isFinite(a)||!Number.isFinite(b)||b<=a||a<0||b>duration+.02)continue;
   ts.forEach((word,i)=>out.push({word,start:a+(b-a)*i/ts.length,end:a+(b-a)*(i+1)/ts.length,p}));
  }
  return out;
 }
 function align(rows,raw,duration){
  if(!Array.isArray(rows)||!rows.length||rows.length>1000||!Number.isFinite(duration)||duration<=0)return null;
  let input=[],ranges=[];
  rows.forEach((r,i)=>{let t=tokens(r.en);ranges.push([input.length,input.length+t.length]);input.push(...t)});
  let src=expand(raw,duration),m=input.length,n=src.length;
  if(!m||!n||m>5000||n>6000||m*n>16000000)return null;
  const stride=n+1,dir=new Uint8Array((m+1)*stride);
  let prev=new Float32Array(stride),cur=new Float32Array(stride);
  for(let i=1;i<=m;i++){
   cur[0]=-3*i;dir[i*stride]=2;
   for(let j=1;j<=n;j++){
    let best=prev[j]-3,d=2,skip=cur[j-1]-.8;
    if(skip>best){best=skip;d=3}
    let sim=near(input[i-1],src[j-1].word);
    if(sim){let v=prev[j-1]+sim-Math.max(0,.35-src[j-1].p)*1.5;if(v>=best){best=v;d=1}}
    cur[j]=best;dir[i*stride+j]=d;
   }
   let swap=prev;prev=cur;cur=swap;
  }
  let j=0;for(let k=1;k<=n;k++)if(prev[k]>prev[j])j=k;
  let map=new Int32Array(m);map.fill(-1);
  for(let i=m;i>0&&j>0;){
   let d=dir[i*stride+j];if(d===1){map[--i]=--j}else if(d===2)i--;else j--;
  }
  let matches=0,prob=0,distinct=new Set(),anchors=[],quality=[];
  let spans=ranges.map(([a,b],line)=>{
   let first=-1,last=-1,count=0;
   for(let k=a;k<b;k++)if(map[k]>=0){
    if(first<0)first=k;last=k;count++;matches++;prob+=src[map[k]].p;
    if(!stop.has(input[k])&&input[k].length>=3)distinct.add(input[k]);
   }
   let ratio=count/Math.max(1,b-a);quality.push(ratio);
   if(first<0||count<Math.min(2,b-a)||ratio<.45)return null;
   let x=src[map[first]],y=src[map[last]];
   return {line,start:Math.max(0,x.start-Math.min(.8,(first-a)*.23)),
    end:Math.min(duration,y.end+Math.min(.8,(b-1-last)*.23))};
  });
  for(let s of spans)if(s){
   let p=anchors.at(-1);
   if(!p||s.start-p.start>=.03*(s.line-p.line))anchors.push(s);
   else spans[s.line]=null;
  }
  if(!anchors.length||matches<Math.min(3,m))return null;
  let starts=Array(rows.length).fill(null);
  anchors.forEach(s=>starts[s.line]=s.start);
  const weight=i=>Math.max(1,ranges[i][1]-ranges[i][0]);
  function spread(l,r,from,to){
   let sum=0;for(let i=l;i<r;i++)sum+=weight(i);
   let used=0;for(let i=l;i<r;i++){starts[i]=from+(to-from)*used/sum;used+=weight(i)}
  }
  let first=anchors[0],last=anchors.at(-1);
  if(first.line){let w=0;for(let i=0;i<first.line;i++)w+=weight(i);
   spread(0,first.line,Math.max(0,first.start-w*.28),first.start)}
  for(let k=1;k<anchors.length;k++){
   let l=anchors[k-1],r=anchors[k];if(r.line>l.line+1)spread(l.line+1,r.line,
    Math.min(r.start-.03*(r.line-l.line-1),Math.max(l.start+.03,l.end)),r.start);
  }
  if(last.line<rows.length-1){
   let w=0;for(let i=last.line+1;i<rows.length;i++)w+=weight(i);
   let from=Math.min(duration-.01,Math.max(last.start+.03,last.end));
   spread(last.line+1,rows.length,from,Math.min(duration,from+w*.3));
  }
  let cues=rows.map((r,i)=>{
   let a=round(starts[i]),next=i+1<rows.length?starts[i+1]:duration;
   let span=spans[i],end=round(Math.min(next,span?Math.max(a+.03,span.end):next));
   return {...r,start:a,end,translated:!!r.ko||!!r.translated};
  });
  if(cues.some((c,i)=>!Number.isFinite(c.start)||c.start<0||c.end-c.start<.009||c.end>duration+.001||(i&&c.start<cues[i-1].end-.001)))return null;
  let coverage=matches/m,anchored=anchors.length/rows.length,mean=prob/Math.max(1,matches);
  let uncertain=quality.map((q,i)=>q<.65||!spans[i]?i:-1).filter(i=>i>=0);
  return {cues,coverage,anchored,mean,uncertain,high:coverage>=.82&&anchored>=.8&&mean>=.25&&distinct.size>=Math.min(3,m)};
 }
 function transcript(raw,duration){
  let words=(Array.isArray(raw)?raw:[]).filter(w=>typeof w.text==='string'&&w.text.trim()&&+w.p>=.08&&
   Number.isFinite(+w.start)&&Number.isFinite(+w.end)&&+w.start>=0&&+w.end>+w.start&&+w.end<=duration+.01);
  let cues=[],line=[];
  function flush(){
   if(!line.length)return;
   let start=round(+line[0].start),end=round(Math.min(duration,+line.at(-1).end));
   let en=line.map(w=>w.text.trim()).join(' ').replace(/\s+([,.!?;:])/g,'$1');
   if(end>start&&en)cues.push({start,end,en,ko:'',translated:false});
   line=[];
  }
  for(let w of words){
   let p=line.at(-1);
   if(p&&(+w.start- +p.end>.7||line.length>=9||+w.end- +line[0].start>5.5||/[.!?]$/.test(p.text)))flush();
   line.push(w);
  }
  flush();return cues.slice(0,1000);
 }
 return {tokens,align,transcript};
});
