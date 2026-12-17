(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsAlign=api})(typeof globalThis!=='undefined'?globalThis:this,function(){
 'use strict';
 const hasKo=s=>/[가-힣ㄱ-ㅎㅏ-ㅣ]/.test(s);
 const stop=new Set('a an the i me my it is am are was were be been to of in on at for and or but that this you your he she we they all with as so do did dont not'.split(' '));
 function clean(s){return String(s||'').normalize('NFKC').toLowerCase().replace(/['’‘\u0060]/g,'')}
 function profile(s){
  const base=clean(s), words=(base.match(/[\p{L}\p{N}]+/gu)||[]).map(w=>w.length>5&&w.endsWith('ing')?w.slice(0,-1):w);
  const core=base.replace(/\([^()]*\)|\[[^\[\]]*\]/g,'').replace(/[^\p{L}\p{N}]/gu,'');
  return {key:words.join(''),core,words:new Set(words),weight:0};
 }
 const weight=w=>stop.has(w) ? .25 : 1;
 function prepared(s){let p=profile(s);for(let w of p.words)p.weight+=weight(w);return p}
 function similarity(a,b){
  if(!a.key||!b.key)return 0;
  if(a.key===b.key)return 1;
  if(a.core&&a.core===b.core&&a.core.length>=3)return .97;
  let shared=0,count=0,distinct=0;
  for(let w of a.words)if(b.words.has(w)){shared+=weight(w);count++;if(!stop.has(w)&&w.length>=4)distinct++}
  if(!count)return 0;
  let score=2*shared/(a.weight+b.weight);
  let small=a.words.size<=b.words.size?a:b,large=small===a?b:a;
  if(small.words.size<=3&&distinct>0&&[...small.words].every(w=>large.words.has(w)))
   score=Math.max(score,.68+.12*small.words.size/Math.max(1,large.words.size));
  if(count<2&&!distinct)return 0;
  return Math.min(1,score);
 }
 function parse(raw){
  let text=String(raw).replace(/^\uFEFF/,'').replace(/\r/g,'').trim();
  if(!text)throw Error('번역한 가사를 먼저 붙여넣으세요.');
  if(text.length>2000000)throw Error('붙여넣은 내용이 너무 커요.');
  let fence=String.fromCharCode(96).repeat(3);
  if(text.startsWith(fence)){text=text.slice(3).replace(/^(?:json|text|plaintext|txt)\s*/i,'').trim();if(text.endsWith(fence))text=text.slice(0,-3).trim()}
  if(/^(?:\{\s*"|\[\s*(?:\{|")|\\\[)/.test(text))throw Error('JSON 형식을 확인하세요.');
  return text.split('\n').map(s=>s.trim().replace(/^>\s?/,'').replace(/^(?:[-*•]|\d+[.)])\s+/,'').trim())
   .map(s=>s.replace(/^\*\*(.*)\*\*$/,'$1').replace(/^__(.*)__$/,'$1')).filter(Boolean);
 }
 function plan(raw,cues,includeEmpty=false){
  let lines=parse(raw);
  if(!cues.length||!lines.length)throw Error('시간 표시 가사를 먼저 불러오세요.');
  if(lines.length>3000||cues.length>1000)throw Error('한 번에 처리할 자막이 너무 많아요.');
  let bilingual=lines.some(s=>!hasKo(s)),blocks=[];
  if(bilingual){
   for(let line of lines){
    if(!hasKo(line))blocks.push({en:line,ko:''});
    else{
     if(!blocks.length)blocks.push({en:'',ko:''});
     let b=blocks[blocks.length-1];b.ko=[b.ko,line].filter(Boolean).join(' ');
    }
   }
  }else blocks=lines.map(ko=>({en:'',ko}));
  if(!blocks.some(b=>b.ko))throw Error('영어 아래에 한글 번역을 넣어 주세요.');
  if(blocks.length>1500)throw Error('한 번에 처리할 줄 수가 너무 많아요.');
  if(blocks.some(b=>b.ko.length>1000))throw Error('한 줄의 번역이 너무 길어요.');
  const m=blocks.length,n=cues.length;
  let assigned=Array(m).fill(-1),reason=Array(m).fill('직접 연결'),confidence=Array(m).fill(0);
  if(bilingual){
   const a=blocks.map(b=>prepared(b.en)),b=cues.map(c=>prepared(c.en));
   const stride=n+1,dirs=new Uint8Array((m+1)*stride),scores=new Float32Array(m*n);
   let prev=new Float32Array(stride),curr=new Float32Array(stride);
   for(let i=1;i<=m;i++){
    curr[0]=prev[0]-.32;dirs[i*stride]=3;
    for(let j=1;j<=n;j++){
     let sim=similarity(a[i-1],b[j-1]);scores[(i-1)*n+j-1]=sim;
     let best=prev[j]-.32,dir=3,skip=curr[j-1]-.012;
     if(skip>best){best=skip;dir=2}
     if(sim>=.55){let match=prev[j-1]+2*sim-.8;if(match>best){best=match;dir=1}}
     curr[j]=best;dirs[i*stride+j]=dir;
    }
    let tmp=prev;prev=curr;curr=tmp;
   }
   let j=0;for(let k=1;k<=n;k++)if(prev[k]>prev[j]+.0001)j=k;
   let i=m;
   while(i>0&&j>0){
    let dir=dirs[i*stride+j];
    if(dir===1){
     let x=i-1,y=j-1,sim=scores[x*n+y],other=0;
     for(let k=0;k<n;k++)if(k!==y)other=Math.max(other,scores[x*n+k]);
     assigned[x]=y;confidence[x]=sim;
     reason[x]=other>=sim-.025?'반복 가사 확인':sim>=.965?'원문 일치':'비슷한 원문';
     i--;j--;
    }else if(dir===2)j--;else i--;
   }
   // Suggest the order for equally sized gaps between reliable anchors.
   let anchors=[[-1,-1]];
   for(let x=0;x<m;x++)if(assigned[x]>=0)anchors.push([x,assigned[x]]);
   anchors.push([m,n]);
   for(let k=1;k<anchors.length;k++){
    let [li,lj]=anchors[k-1],[ri,rj]=anchors[k],gap=ri-li-1;
    if(gap>0&&gap===rj-lj-1)for(let d=1;d<=gap;d++){assigned[li+d]=lj+d;reason[li+d]='순서 추정'}
   }
  }
  let rows=blocks.map((b,i)=>({...b,index:assigned[i],reason:reason[i],confidence:confidence[i]}));
  return includeEmpty?rows:rows.filter(b=>b.ko);
 }
 return {plan,parse};
});
