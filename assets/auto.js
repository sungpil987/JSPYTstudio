// Explicitly reviewed asset manifest. Does not scrape search results or download webpages.
let autoJob=null,autoTicket=0,autoErrors=[];
function cleanRemoteAssets(raw){
 if(!Array.isArray(raw))return [];
 let str=(v,n)=>typeof v==='string'?v.trim().slice(0,n):'',out=[];
 for(let a of raw.slice(0,400)){
  if(!a||typeof a!=='object')continue;let group=Math.floor(+a.group||0),at=Math.floor(+a.scene||0),kind=a.kind==='video'?'video':'photo',url=str(a.url,3000),page=str(a.page,1500),credit=str(a.credit,300),license=str(a.license,300);
  if((group<1||group>400)&&(at<1||at>400))continue;
  if(!/^https:\/\//i.test(url)||!/^https:\/\//i.test(page)||!credit||!license)continue;
  out.push({group:group>=1&&group<=400?group:0,scene:at>=1&&at<=400?at:0,kind,url,page,credit,license,label:str(a.label,200),illustration:a.illustration===true});
 }return out;
}
function remoteTargets(a){return p.scenes.map((x,i)=>({x,i})).filter(({x,i})=>a.scene?i===a.scene-1:a.group&&x.visualGroup===a.group)}
function directPlan(onlyScene=null){
 let assigned=new Set(),tasks=[],byScene=new Map();
 for(let a of p.remoteAssets)if(a.scene)byScene.set(a.scene,a);
 for(let a of [...p.remoteAssets.filter(x=>x.scene),...p.remoteAssets.filter(x=>!x.scene)]){
  let targets=remoteTargets(a).filter(({x,i})=>(onlyScene===null||i===onlyScene)&&!assigned.has(i)&&!x.image&&!x.clip&&!x.blank&&x.type===6&&(!byScene.has(i+1)||a.scene===i+1));
  if(!targets.length)continue;targets.forEach(x=>assigned.add(x.i));tasks.push({a,targets});
 }return tasks;
}
function oldAutoProductionUI(){
 let tasks=autoPlan(),n=tasks.reduce((n,t)=>n+t.targets.length,0),missing=p.scenes.filter(a=>a.type===6&&!a.blank&&!a.image&&!a.clip).length;
 return '<div class="card production"><b>AUTO PRODUCTION 4.0</b><h3>사진·영상 자동 수집</h3><div class="summarygrid"><div><small>다운로드 자료</small><strong>'+tasks.length+'</strong></div><div><small>자동 배치 장면</small><strong>'+n+'</strong></div><div><small>전체 빈 배경</small><strong>'+missing+'</strong></div><div><small>수집 주소 없는 장면</small><strong>'+Math.max(0,missing-n)+'</strong></div></div><button class="primary wide" onclick="startAuto()">자료 자동 수집 시작</button><button class="wide" onclick="chooseAssetPlan()">자료 주소 JSON 추가 / 업데이트</button><button class="wide" onclick="copyMediaCredits()">연결한 자료 출처 복사</button><small>다운로드 주소·출처·제작자·사용 조건이 있는 자료만 수집합니다. 기존 배경은 건드리지 않아요. Wi-Fi 권장. 수집 주소가 없는 장면은 별도로 준비해야 합니다.</small>'+ (autoErrors.length?'<p class="need">최근 실패 '+autoErrors.length+'개 · 수집 버튼으로 재시도</p>':'')+'<details><summary>등록된 자료 '+p.remoteAssets.length+'개</summary>'+p.remoteAssets.map(a=>'<div class="asset"><span>'+esc(a.scene?'장면 '+a.scene:'그룹 '+a.group)+' · '+esc(a.label||a.kind)+'<br><small>'+esc(a.credit)+' · '+esc(a.license)+'</small></span></div>').join('')+'</details></div>';
}
function oldAutoSceneUI(x){let count=autoPlan(s).length;return '<div class="card"><b>자동 자료</b><p class="note">'+(count?'이 장면에 연결된 다운로드 주소가 있어요.':x.image||x.clip?'이미 배경이 연결되어 있어요.':'자동 수집 주소가 아직 없어요.')+'</p>'+(count?'<button class="primary wide" onclick="startAuto(s)">현재 장면 자료 받기</button>':'')+'</div>'}
function chooseAssetPlan(){if(productionBusy||running)return;stopPlay();$('assetPlanFile').click()}
$('assetPlanFile').onchange=async()=>{try{let file=$('assetPlanFile').files[0],pr=p;if(!file||file.size>2000000)return toast('2MB 이하 자료 JSON을 선택하세요');let o=JSON.parse(await file.text());if(pr!==p)return;let a=cleanRemoteAssets(Array.isArray(o)?o:o.remoteAssets);if(!a.length)throw Error('유효한 자료 주소가 없습니다');let map=new Map(p.remoteAssets.map(x=>[(x.scene?'s'+x.scene:'g'+x.group),x]));for(let x of a)map.set(x.scene?'s'+x.scene:'g'+x.group,x);p.remoteAssets=[...map.values()].slice(0,400);change();persist();refresh();toast(a.length+'개 자료 주소 등록')}catch(e){toast(e.message)}finally{$('assetPlanFile').value=''}};
function mediaCredit(a){return [a.label||'자료',a.credit,a.license,a.page,a.illustration?'설명용·가상 장면':''].filter(Boolean).join(' | ')}
function mediaCreditText(){return [...new Set(p.scenes.filter(x=>(x.image||x.clip)&&x.mediaCredit).map(x=>x.mediaCredit))].join('\n')}
function copyMediaCredits(){phone.copyText(mediaCreditText()||'연결한 자동 자료 출처 없음')}
function oldStartAuto(onlyScene=null){
 if(!p||productionBusy||running)return;let tasks=autoPlan(onlyScene);if(!tasks.length)return toast('수집할 빈 장면과 자료 주소가 없어요');
 if(!confirm(tasks.length+'개 자료를 인터넷에서 내려받아 빈 장면에 연결할까요? 원본의 사용 조건을 확인해 주세요. 영상 하나 최대 100MB, 전체 수집 최대 600MB.'))return;
 stopPlay();productionBusy=true;autoErrors=[];autoJob={project:p,tasks,at:0,count:0,bytes:0,stop:false,ticket:'',current:null};
 $('autoLog').textContent='';$('autoCancel').disabled=false;$('autoClose').disabled=true;$('autoMeter').value=0;$('autoBox').showModal();autoNext();
}
$('autoBox').addEventListener('cancel',e=>{if(autoJob)e.preventDefault()});
function autoLogLine(t){let div=document.createElement('p');div.textContent=t;$('autoLog').append(div);$('autoLog').scrollTop=$('autoLog').scrollHeight}
function oldAutoNext(){
 let job=autoJob;if(!job)return;if(job.stop||job.project!==p||job.at>=job.tasks.length||job.bytes>=600*1024*1024)return autoFinish();
 let task=job.tasks[job.at];job.current=task;job.ticket=String(++autoTicket);$('autoSummary').textContent=(job.at+1)+' / '+job.tasks.length+' 자료 · '+(task.a.label||'다운로드 중');
 if(!phone.mediaHostAllowed(task.a.url)){autoMediaResult(job.ticket,null,'지원하지 않는 자료 주소');return}
 phone.collectMedia(job.ticket,task.a.url,task.a.kind);
}
function oldAutoMediaResult(ticket,data,error){
 let job=autoJob;if(!job||ticket!==job.ticket)return;let task=job.current;
 if(!job.stop&&job.project===p&&data&&!error){
  job.bytes+=Number(data.bytes)||0;let snapshots=[],count=0;
  if(job.bytes>600*1024*1024)error='전체 다운로드 한도 초과';
  else if((data.kind==='photo'&&typeof data.image==='string'&&data.image.startsWith('data:image/jpeg;base64,'))||(data.kind==='video'&&/^[a-f0-9-]{36}$/.test(data.id)&&data.duration>0)){
   for(let {x,i} of task.targets){if(p.scenes[i]!==x||x.image||x.clip||x.blank)continue;snapshots.push([x,{...x}]);let a=task.a;
    if(data.kind==='photo')Object.assign(x,{type:6,image:data.image,clip:'',follow:false,blank:false});
    else Object.assign(x,{type:6,image:'',clip:data.id,duration:data.duration,start:0,clipLength:data.duration,follow:false,loopMode:'auto',repeat:true,blank:false});
    x.mediaCredit=mediaCredit(a);count++;
   }
   if(count){dirty=true;persist();if(dirty){for(let [x,snapshot] of snapshots)Object.assign(x,snapshot);dirty=true;persist();error='프로젝트 저장 한도 · 배치하지 않음';count=0;}else{resetTiming();job.count+=count;autoLogLine('완료 · '+(task.a.label||task.a.group)+' · '+count+'장면');}}
  }else error='자료 파일 형식 오류';
 }
 if(error&&!job.stop){autoErrors.push({label:task.a.label,error});autoLogLine('실패 · '+(task.a.label||task.a.group)+' · '+error)}
 job.at++;$('autoMeter').value=100*job.at/job.tasks.length;setTimeout(autoNext,0);
}
function cancelAuto(){if(!autoJob)return;autoJob.stop=true;$('autoCancel').disabled=true;$('autoSummary').textContent='수집 중단 중';phone.cancelMedia()}
function oldAutoFinish(){let job=autoJob;if(!job)return;autoJob=null;productionBusy=false;$('autoCancel').disabled=true;$('autoClose').disabled=false;$('autoSummary').textContent=(job.stop?'중단 · ':'완료 · ')+job.count+'장면 연결 · 실패 '+autoErrors.length+'개 · '+(job.bytes/1048576).toFixed(1)+'MB';if(job.at<job.tasks.length&&!job.stop)autoLogLine('수집 한도 도달 · 다시 실행하면 남은 자료를 수집할 수 있어요');if(p===job.project){refresh();persist()}}

