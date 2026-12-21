(function(root,factory){
 const api=factory();
 if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsFind=api;
})(typeof globalThis!=='undefined'?globalThis:this,function(){
 'use strict';
 function norm(s){return String(s||'').normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{N}]/gu,'')}
 function score(x,artist,title,duration){
  let a=norm(x.artist),b=norm(artist),t=norm(x.title),q=norm(title);
  let exact=!!q&&t===q,artistExact=!!b&&a===b;
  let related=!!q&&!!t&&(t.includes(q)||q.includes(t));
  let diff=+x.duration>0&&duration>0?Math.abs(+x.duration-duration):null;
  return (exact?18:related?9:0)+(artistExact?5:b&&a&&(a.includes(b)||b.includes(a))?2:0)
   +(diff===null?0:Math.max(-15,4-diff*.6));
 }
 function confident(x,artist,title,duration){
  let t=norm(x.title),q=norm(title),a=norm(x.artist),b=norm(artist);
  return !!q&&t===q&&(!b||a===b)&&+x.duration>0&&Math.abs(+x.duration-duration)<=3;
 }
 function prepare(list,artist,title,duration,parse){
  let out=[],seen=new Map();
  for(let x of Array.isArray(list)?list:[]){
   if(!x||typeof x.lrc!=='string'||x.lrc.length>300000)continue;
   let cues;try{cues=parse(x.lrc,duration)}catch{continue}
   if(!Array.isArray(cues)||!cues.length||cues.length>1000)continue;
   let key=cues.map(c=>Math.round(c.start*1000)+':'+Math.round(c.end*1000)+':'+String(c.en||'').trim()).join('\n');
   let item={...x,cues,sources:[x.source||'가사 검색']};
   item.score=score(item,artist,title,duration);
   let old=seen.get(key);
   if(old){
    let sources=[...new Set([...old.sources,...item.sources])];
    if(item.score>old.score)Object.assign(old,item);
    old.sources=sources;continue
   }
   seen.set(key,item);out.push(item);
  }
  return out.sort((a,b)=>b.score-a.score);
 }
 return {norm,score,confident,prepare};
});
