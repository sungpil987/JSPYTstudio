(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.LyricsTiming=api})(typeof globalThis!=='undefined'?globalThis:this,function(){
 'use strict';
 const EPS=.00001,MIN=.01;
 const clamp=(x,a,b)=>Math.max(a,Math.min(b,x));
 function edit(cues,index,videoStart,videoEnd,duration,offset,linkNext){
  if(!Number.isInteger(index)||index<0||index>=cues.length)throw Error('자막을 선택하세요.');
  if(![videoStart,videoEnd,duration,offset].every(Number.isFinite)||duration<=0)throw Error('시간을 숫자로 입력하세요.');
  if(videoStart<-EPS||videoEnd>duration+EPS||videoEnd-videoStart<MIN-EPS)throw Error('영상 길이 안에서 시작과 끝을 입력하세요.');
  let start=videoStart-offset,end=videoEnd-offset,old=cues[index],prev=cues[index-1],next=cues[index+1];
  if(start<-EPS||end>duration+EPS)throw Error('전체 싱크 보정과 자막 시간 범위를 확인하세요.');
  start=Math.max(0,start);end=Math.min(duration,end);
  if(prev&&start<prev.start+MIN-EPS)throw Error('이전 자막 시작보다 충분히 늦게 설정하세요.');
  if(next&&end>next.start+EPS&&!linkNext)throw Error('다음 자막과 겹쳐요. 끝을 줄이거나 다음 자막 연결을 켜세요.');
  let moveNext=!!next&&linkNext&&(Math.abs(old.end-next.start)<.0011||end>next.start+EPS);
  if(moveNext&&end>next.end-MIN+EPS)throw Error('다음 자막이 너무 짧아져요. 끝 시간을 줄이세요.');
  let out=cues.map(c=>({...c}));
  if(prev&&(prev.end>start+EPS||Math.abs(prev.end-old.start)<.0011))out[index-1].end=start;
  if(moveNext)out[index+1].start=end;
  out[index]={...old,start,end};
  return out;
 }
 function same(a,b){return a.length===b.length&&a.every((c,i)=>Math.abs(c.start-b[i].start)<EPS&&Math.abs(c.end-b[i].end)<EPS)}
 function shift(offset,delta){return Math.round(clamp((+offset||0)+delta,-30,30)*1000)/1000}
 return {edit,same,shift,clamp};
});
