(function(root,factory){
 const api=factory();
 if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsAuto=api;
})(typeof globalThis!=='undefined'?globalThis:this,function(){
 'use strict';
 const round=n=>Math.round(n*1000)/1000;
 const clamp=(n,a,b)=>Math.max(a,Math.min(b,n));
 const stop=new Set('a an the i me my it is am are was were be been to of in on at for and or but that this you your he she we they all with as so do did dont not yeah uh oh'.split(' '));
 function words(s){
  return (String(s||'').normalize('NFKC').toLowerCase().match(/[a-z0-9]+(?:['’][a-z]+)*/g)||[])
   .map(w=>w.replace(/['’]/g,'').replace(/ing$/,'in'));
 }
 function oneEdit(a,b){
  if(a.length<5||b.length<5||a[0]!==b[0]||Math.abs(a.length-b.length)>1)return false;
  let i=0,j=0,d=0;
  while(i<a.length&&j<b.length){
   if(a[i]===b[j]){i++;j++;continue}
   if(++d>1)return false;
   if(a.length>=b.length)i++;
   if(b.length>=a.length)j++;
  }
  return d+(a.length-i)+(b.length-j)<=1;
 }
 function similarity(a,b){return a===b?(stop.has(a)?2:4):oneEdit(a,b)?2:0}
 function adlib(s){
  let w=words(s);
  return !!w.length&&w.every(x=>/^(yeah|yea|ye|yah|ya|uh|uhh|ah|oh|ooh|woo|woah|whoa|ayy|ay|hey|huh|mm|mmm|hmm|ha|haha|skrrt|okay|ok|yuh)$/.test(x));
 }
 function usable(ref,duration){
  return ref.length>0&&ref.length<=1000&&ref.every((c,i)=>Number.isFinite(c.start)&&Number.isFinite(c.end)&&
   c.start>=0&&c.end>c.start&&c.end<=duration+.001&&(!i||c.start>=ref[i-1].end-.001));
 }
 function ordered(rows,ref){
  let selected=ref;
  if(rows.length!==selected.length)selected=ref.filter(c=>!adlib(c.en));
  if(!rows.length||rows.length!==selected.length)return null;
  return {cues:selected.map((c,i)=>({...c,en:rows[i].en||c.en,ko:rows[i].ko||'',translated:true})),
   coverage:1,matched:rows.length,mode:'order'};
 }
 // Align words in sequence, then project each pasted line onto the reference timeline.
 function match(rows,ref,duration,allowOrder=false){
  if(!rows.length||!usable(ref,duration))return null;
  if(rows.every(r=>!String(r.en||'').trim()))return allowOrder?ordered(rows,ref):null;
  let input=[],source=[],ranges=[];
  for(let i=0;i<rows.length;i++){
   let w=words(rows[i].en);ranges.push([input.length,input.length+w.length]);input.push(...w);
  }
  for(let i=0;i<ref.length;i++){
   let w=words(ref[i].en),sum=w.reduce((n,x)=>n+x.length,0),used=0;
   for(let s of w){
    let start=ref[i].start+(ref[i].end-ref[i].start)*used/sum;used+=s.length;
    source.push({word:s,start,end:ref[i].start+(ref[i].end-ref[i].start)*used/sum,
     cueStart:ref[i].start,cueEnd:ref[i].end});
   }
  }
  let m=input.length,n=source.length;
  if(!m||!n||m*n>7000000||m>4000||n>4000)return null;
  let stride=n+1,dir=new Uint8Array((m+1)*stride),prev=new Int32Array(stride),cur=new Int32Array(stride);
  for(let i=1;i<=m;i++){
   cur[0]=-2*i;dir[i*stride]=2;
   for(let j=1;j<=n;j++){
    let best=prev[j]-2,d=2,skip=cur[j-1]-1;
    if(skip>best){best=skip;d=3}
    let sim=similarity(input[i-1],source[j-1].word);
    if(sim&&prev[j-1]+sim>=best){best=prev[j-1]+sim;d=1}
    cur[j]=best;dir[i*stride+j]=d;
   }
   let swap=prev;prev=cur;cur=swap;
  }
  let j=0;for(let k=1;k<=n;k++)if(prev[k]>prev[j])j=k;
  let i=m,map=new Int32Array(m);map.fill(-1);
  while(i>0&&j>0){
   let d=dir[i*stride+j];
   if(d===1){map[--i]=--j}
   else if(d===2)i--;else j--;
  }
  let count=0,distinct=new Set();
  for(let k=0;k<m;k++)if(map[k]>=0){count++;if(!stop.has(input[k])&&input[k].length>=3)distinct.add(input[k])}
  let coverage=count/m;
  if(coverage<.76||count<Math.min(4,m)||distinct.size<Math.min(2,new Set(input.filter(x=>!stop.has(x)&&x.length>=3)).size)
   ||(m<4&&coverage<1))return null;
  let spans=ranges.map(([a,b])=>{
   let first=-1,last=-1;
   for(let k=a;k<b;k++)if(map[k]>=0){if(first<0)first=k;last=k}
   if(first<0)return null;
   let x=source[map[first]],y=source[map[last]],step=(x.end-x.start+y.end-y.start)/2;
   return {start:Math.max(x.cueStart,x.start-(first-a)*step),
    end:Math.min(y.cueEnd,y.end+(b-1-last)*step)};
  });
  // Fill isolated unmatched lines between the surrounding starts.
  let anchors=[];for(let k=0;k<spans.length;k++)if(spans[k])anchors.push(k);
  if(!anchors.length)return null;
  let starts=spans.map(s=>s?s.start:null),first=anchors[0],last=anchors.at(-1);
  for(let k=0;k<first;k++)starts[k]=ref[0].start+(starts[first]-ref[0].start)*k/first;
  for(let a=1;a<anchors.length;a++){
   let l=anchors[a-1],r=anchors[a];
   for(let k=l+1;k<r;k++)starts[k]=starts[l]+(starts[r]-starts[l])*(k-l)/(r-l);
  }
  for(let k=last+1;k<rows.length;k++)starts[k]=starts[last]+(ref.at(-1).end-starts[last])*(k-last)/(rows.length-last);
  let cues=rows.map((r,k)=>{
   let start=round(starts[k]),end=round(Math.min(spans[k]?.end??Infinity,k+1<rows.length?starts[k+1]:ref.at(-1).end));
   if(!spans[k])end=round(k+1<rows.length?starts[k+1]:ref.at(-1).end);
   return {...r,start,end,translated:true};
  });
  if(!usable(cues,duration)||cues.some(c=>c.end-c.start<.01))return null;
  return {cues,coverage,matched:count,distinct:distinct.size,mode:'words'};
 }
 function name(s){return String(s||'').normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{N}]/gu,'')}
 function select(rows,candidates,duration,artist='',title=''){
  let best=null,input=rows.flatMap(r=>words(r.en));
  // Check word overlap cheaply before running sequence alignment on a phone.
  let shortlist=candidates.map(c=>{
   let hasDuration=Number.isFinite(+c.duration)&&+c.duration>0;
   let diff=hasDuration?Math.abs(+c.duration-duration):0;
   if(hasDuration&&diff>Math.max(5,duration*.03))return null;
   let known=new Set((c.cues||[]).flatMap(x=>words(x.en)));
   let overlap=input.length?input.filter(w=>known.has(w)).length/input.length:0;
   if(input.length&&overlap<.55)return null;
   if(!hasDuration&&overlap<.8)return null;
   let priority=overlap*100+(name(c.title)===name(title)?3:0)+(name(c.artist)===name(artist)?2:0)-diff*.25-(hasDuration?0:2);
   return {c,diff,hasDuration,priority};
  }).filter(Boolean).sort((a,b)=>b.priority-a.priority).slice(0,5);
  for(let {c,diff,hasDuration} of shortlist){
   let sameTitle=!!name(title)&&name(c.title)===name(title);
   let sameArtist=!artist||name(c.artist)===name(artist);
   let orderedOK=sameTitle&&sameArtist&&hasDuration&&diff<=3;
   let result=match(rows,c.cues||[],duration,orderedOK);
   if(!result)continue;
   // A short or generic phrase cannot identify a recording on its own.
   if(result.mode==='words'&&(result.matched<4||result.distinct<2)&&!(sameTitle&&sameArtist&&hasDuration&&diff<=3))continue;
   let score=result.coverage*100+Math.min(result.matched,80)*.08+(sameTitle?3:0)+(sameArtist?2:0)-diff*.25;
   if(!best||score>best.score)best={...result,score,title:c.title,artist:c.artist};
  }
  return best;
 }
 // Approximate placement using PCM level changes when a timed reference is unavailable.
 function estimate(rows,duration,levels=[]){
  if(!rows.length||!Number.isFinite(duration)||duration<rows.length*.01)throw Error('가사와 음원 길이를 확인하세요.');
  let peak=levels.reduce((a,b)=>Math.max(a,b),0),lo=0,hi=duration;
  if(peak>0){
   let threshold=Math.max(2,peak*.018),first=levels.findIndex(v=>v>threshold),last=levels.length-1;
   while(last>=0&&levels[last]<=threshold)last--;
   if(first>=0&&last>=first){lo=Math.max(0,first*.1-.1);hi=Math.min(duration,(last+1)*.1+.1)}
  }
  if(hi-lo<rows.length*.01){lo=0;hi=duration}
  let weights=rows.map(r=>Math.max(1,words(r.en||r.ko).length||Math.ceil(String(r.ko||'').length/6)));
  let sum=weights.reduce((a,b)=>a+b,0),used=0,starts=[round(lo)],min=Math.max(.01,Math.min(.18,(hi-lo)/rows.length*.4));
  for(let i=1;i<rows.length;i++){
   used+=weights[i-1];let target=lo+(hi-lo)*used/sum,prev=starts[i-1];
   let radius=Math.min(1.2,(hi-lo)/rows.length*.42),lower=Math.max(prev+min,target-radius),upper=Math.min(hi-(rows.length-i)*min,target+radius);
   let t=clamp(target,lower,upper),score=Infinity;
   if(peak&&lower<=upper){
    for(let b=Math.ceil(lower*10);b<=Math.floor(upper*10);b++){
     let a=levels[Math.max(0,b-1)]||0,z=levels[Math.min(levels.length-1,b)]||0;
     let s=(a+z)/(2*peak)+.18*Math.abs(b/10-target)/Math.max(.1,radius);
     if(s<score){score=s;t=b/10}
    }
   }
   starts.push(round(t));
  }
  return rows.map((r,i)=>({...r,start:starts[i],end:round(i+1<rows.length?starts[i+1]:hi)}));
 }
 return {words,match,select,estimate};
});
