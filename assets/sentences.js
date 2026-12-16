// Create a separate project so the original edit and its narration remain available.
function sentenceTimingUI(){
 return '<div class="card"><b>문장·더빙 자동 맞춤</b><label><input type="checkbox" '+(p.autoDuration?'checked':'')+' onchange="p.autoDuration=this.checked;change();refresh()"> 더빙 끝에 맞춰 영상 자동 자르기</label><small>켜면 음성이 끝난 뒤 다음 장면으로 이어집니다. 출력은 영상 프레임 경계에 맞춰집니다.</small><button class="primary wide" onclick="splitProjectSentences()">마침표마다 장면 나누기 · 복사본 만들기</button><small>기존 사진과 영상을 유지합니다. 연결된 음성은 가까운 쉼 구간에서 나눕니다. 원본 프로젝트는 그대로 남습니다.</small></div>';
}
async function splitProjectSentences(){
 if(!p||running||productionBusy)return;
 let project=p,original=p.scenes.slice(),plans=original.map(x=>{
  if(x.type!==6)return null;
  let captions=split(x.caption||x.say),spoken=split(x.say||x.caption);
  return captions.length>1&&captions.length===spoken.length?{captions,spoken}:null;
 });
 let count=plans.filter(Boolean).length,total=original.length+plans.reduce((n,a)=>n+(a?a.captions.length-1:0),0);
 if(!count)return toast('나눌 수 있는 다큐 문장이 없어요. 자막과 읽을 문장의 문장 수를 확인하세요.');
 if(total>400)return toast('나눈 뒤 400장면을 넘어요. 프로젝트를 나눠 주세요.');
 if(!confirm(count+'개 장면을 문장별로 나눈 복사본을 만들까요? 기존 음성은 쉼 위치를 추정해 나누며 원본은 유지합니다.'))return;
 stopPlay();persist();if(dirty)return toast('원본 저장에 실패했어요.');
 productionBusy=true;let result=[],firstIndex=[],uncertain=0,skipped=0;
 try{
  for(let i=0;i<original.length;i++){
   let x=original[i],plan=plans[i];firstIndex[i]=result.length+1;
   if(!plan){result.push({...x});continue}
   let id=x.audioId,secondsTotal=x.audioSeconds,starts=null;
   if(!id&&x.take){id=phone.storeAudio(x.take);if(!id)throw Error('녹음 변환 실패 · '+(i+1)+'번');}
   if(id){
    let info=JSON.parse(phone.sentenceCuts(id,x.audioId?x.voiceStart:0,x.audioId?x.voiceEnd:0,JSON.stringify(plan.spoken.map(t=>Math.max(1,t.replace(/\s/g,'').length)))));
    if(info.error||!Array.isArray(info.cuts)||info.cuts.length!==plan.captions.length+1){result.push({...x});skipped++;continue}
    starts=info.cuts;secondsTotal=info.seconds;if(info.uncertain)uncertain++;
   }
   plan.captions.forEach((caption,j)=>{
    let say=plan.spoken[j],y={...x,caption,say,seconds:Math.max(1,Math.ceil(say.length/5))};
    if(j){y.follow=!!x.clip;y.transition='cut';y.fxId='';y.fxName='';}
    if(starts)Object.assign(y,{audioId:id,audioSeconds:secondsTotal,take:'',voiceStart:starts[j],voiceEnd:starts[j+1],continuous:true,seconds:starts[j+1]-starts[j]});
    result.push(y);
   });
   if(i%4===0)await new Promise(r=>setTimeout(r,0));
  }
  if(p!==project||p.scenes.some((x,i)=>x!==original[i]))throw Error('프로젝트가 변경됐어요.');
  let remap=a=>a.map(x=>x.scene?{...x,scene:firstIndex[x.scene-1]||0}:{...x}).filter(x=>x.scene||x.group);
  let copy={...project,title:(project.title+' 문장별').slice(0,70),autoDuration:true,scenes:result,remoteAssets:remap(project.remoteAssets),searchHints:remap(project.searchHints)};
  productionBusy=false;start(copy);tab=2;refresh();
  toast('문장별 복사본 생성 · 쉼 위치 확인 '+uncertain+'개 · 유지 '+skipped+'개');
 }catch(e){toast(e.message||'문장 분리 실패')}
 finally{productionBusy=false}
}
