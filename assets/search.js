// Search plan for empty scenes. Existing sources, audio, captions and intentional black frames stay intact.
const EP1_HINTS=[
 ['city morning pedestrian crossing','video'],['empty city crosswalk','photo',1],['abandoned modern city skyline','photo',1],['empty highway abandoned cars','video',1],['industrial robot factory assembly line','video'],['traffic light city street','video'],['electricity transmission towers','video'],['Earth city lights at night','video',0,1],['electric power control room','photo'],['dark city skyline night','photo',1],['Milky Way night sky city','photo',1],['empty subway station tunnel','video'],['flooded subway tunnel','photo',1],['nuclear power plant cooling towers','photo'],['industrial control panel alarm','photo',1],['industrial smokestacks smoke','video',1],['dog waiting at door','video'],['stray cat street livestock pasture','video'],['abandoned market garbage bins','photo',1],['deer urban street','photo',1],['plants growing cracks pavement','photo'],['Pripyat abandoned city Chernobyl','photo'],['ivy abandoned concrete building','photo'],['overgrown abandoned buildings','photo',1],['wolf deer forest wildlife','video'],['school of fish underwater','video'],['glacier melting','video',0,1],['corroded steel reinforced concrete','photo'],['abandoned bridge forest ruins','photo',1],['satellite orbit Earth','video',0,1],['abandoned library old books','photo',1],['ancient stone ruins pyramid','photo'],['plastic waste ocean beach','video'],['forest river landscape aerial','video',1],['archaeological excavation buried artifacts','photo',1],['Voyager Golden Record','photo',0,1],['city aerial nature landscape','video'],['forest sunrise rain','video'],['family walking city park','video'],['Earth rotating from space','video',0,1]
];
function cleanSearchHints(raw){if(!Array.isArray(raw))return [];return raw.slice(0,400).filter(x=>x&&typeof x.query==='string'&&(+x.group>0||+x.scene>0)).map(x=>({group:Math.max(0,Math.min(400,Math.floor(+x.group||0))),scene:Math.max(0,Math.min(400,Math.floor(+x.scene||0))),query:x.query.slice(0,160),kind:x.kind==='photo'?'photo':'video',illustration:!!x.illustration,space:!!x.space}))}
function baseHintFor(x,i){
 let h=p.searchHints.find(a=>a.scene===i+1)||p.searchHints.find(a=>!a.scene&&a.group&&a.group===x.visualGroup);
 if(h&&!x.searchHint)return h;
 let ep=/인류가 한순간에 사라진다면|인류가 사라진/.test(p.title)&&x.visualGroup>0&&x.visualGroup<=40?EP1_HINTS[x.visualGroup-1]:null;
 if(ep&&!x.searchHint)return {query:ep[0],kind:ep[1],illustration:!!ep[2],space:!!ep[3]};
 let q=x.searchHint||x.asset.replace(/^자료\s*\d+\s*[·:.-]?\s*/,'').replace(/실제 영상|가상 시뮬레이션|AI 이미지|사진 추천|자료 화면/g,'').split(/[.,·]/)[0].trim()||x.caption||x.say||x.chapter||p.title;
 return {query:q.slice(0,160),kind:/사진|문서|기록|그림|지도/.test(q)?'photo':'video',illustration:/가상|시뮬레이션|미래|만약/.test(x.asset+' '+x.caption),space:/우주|위성|보이저|NASA|태양|행성|지구 야간/i.test(q)};
}
function autoPlan(onlyScene=null){
 let direct=directPlan(onlyScene),assigned=new Set(),groups=new Map(),out=[];
 for(let task of direct){task.hint=hintFor(task.targets[0].x,task.targets[0].i);task.candidates=[task.a];task.searched=false;task.attempts=0;task.targets.forEach(x=>assigned.add(x.i));out.push(task)}
 p.scenes.forEach((x,i)=>{if((onlyScene!==null&&onlyScene!==i)||assigned.has(i)||x.image||x.clip||x.blank||x.type!==6)return;let hint=hintFor(x,i),k=x.visualGroup&&!x.searchHint?'g'+x.visualGroup+'|'+hint.query:'s'+i;if(!groups.has(k))groups.set(k,{hint,targets:[],candidates:[],searched:false,attempts:0});groups.get(k).targets.push({x,i})});
 out.push(...groups.values());return out;
}
function autoProductionUI(){let tasks=autoPlan(),n=tasks.reduce((a,t)=>a+t.targets.length,0),direct=tasks.filter(t=>t.a).length,review=p.scenes.filter(x=>(x.image||x.clip)&&x.mediaReview).length;
 return '<div class="card production"><b>AUTO DISCOVERY 4.1</b><h3>전체 빈 장면 자동 검색·배치</h3><div class="summarygrid"><div><small>자동 처리 장면</small><strong>'+n+'</strong></div><div><small>자료 검색 그룹</small><strong>'+tasks.length+'</strong></div><div><small>직접 주소 등록</small><strong>'+direct+'</strong></div><div><small>검토 필요 장면</small><strong>'+review+'</strong></div></div><button class="primary wide" onclick="startAuto()">전체 자동 수집 시작</button><label><input type="checkbox" '+(p.searchFallback?'checked':'')+' onchange="p.searchFallback=this.checked;change()"> 검색 실패 시 설명용 카드 자동 생성</label><small>빈 장면을 모두 처리합니다. 직접 주소 우선 → 검색 → 영상/사진 후보 재시도 → 선택 시 설명 카드. 자동 검색 자료는 적합성과 라이선스 확인이 필요하며 가상 장면은 설명용으로 표기합니다.</small><details><summary>검색 사이트 / 무료 API 키 설정</summary><p>Wikimedia Commons · Openverse · NASA 기본 연결</p><label>Pexels API 키 '+(phone.hasStockKey('pexels')?'(등록됨)':'(선택)')+'</label><input id="pexelsKey" type="password" autocomplete="off" placeholder="무료 API 키"><button onclick="saveStockKey(\'pexels\')">저장 / 비우면 삭제</button><label>Pixabay API 키 '+(phone.hasStockKey('pixabay')?'(등록됨)':'(선택)')+'</label><input id="pixabayKey" type="password" autocomplete="off" placeholder="무료 API 키"><button onclick="saveStockKey(\'pixabay\')">저장 / 비우면 삭제</button><small>키는 이 앱 기기에만 저장되며 JSON·ZIP·출처에는 포함되지 않습니다.</small></details><button class="wide" onclick="chooseAssetPlan()">직접 주소 JSON 추가</button><button class="wide" onclick="copyMediaCredits()">자료 출처 복사</button><button class="wide" onclick="jumpReview()">검토 필요 장면 찾기</button><small>Wi-Fi 권장 · 자료 1개 최대 100MB · 1회 600MB. 기존 배경은 보존합니다. 용량 한도에 도달하면 다시 시작해 남은 장면을 채울 수 있어요.</small>'+ (autoErrors.length?'<p>최근 미해결 '+autoErrors.length+'개</p>':'')+'</div>';
}
function saveStockKey(provider){let value=$(provider+'Key').value.trim();if(!/^[A-Za-z0-9_-]{0,200}$/.test(value))return toast('API 키 형식을 확인하세요');phone.setStockKey(provider,value);refresh();toast(value?'API 키 저장':'API 키 제거')}
function jumpReview(){let i=p.scenes.findIndex(x=>x.mediaFallback&&(x.image||x.clip));if(i<0)i=p.scenes.findIndex(x=>(x.image||x.clip)&&x.mediaReview);if(i<0)return toast('검토 필요 자료 없음');selectScene(i);tab=0;refresh()}
function autoSceneUI(x){let hint=hintFor(x,s);return '<div class="card"><b>자동 자료 검색</b><label>검색어 (영어 권장)</label><input maxlength="160" value="'+esc(x.searchHint||hint.query)+'" onchange="scene().searchHint=this.value;change();refresh()"><small>'+esc(hint.illustration?'가상 상황 · 실제 자료는 설명용으로 사용':'자료 검색어를 수정할 수 있어요')+'</small>'+(!x.image&&!x.clip&&!x.blank?'<button class="primary wide" onclick="startAuto(s)">현재 장면 자동 검색</button>':'')+(x.mediaFallback?'<p>검색 실패로 생성된 설명 카드입니다.</p>':'')+(x.mediaReview&&(x.image||x.clip)?'<p>검토 필요 · '+esc(x.mediaCredit)+'</p><button onclick="scene().mediaReview=false;change();refresh()">검토 완료</button>':'')+'</div>'}
function startAuto(onlyScene=null){
 if(!p||productionBusy||running)return;let tasks=autoPlan(onlyScene);if(!tasks.length)return toast('자동 수집할 빈 다큐 장면이 없어요');
 if(!confirm(tasks.reduce((n,t)=>n+t.targets.length,0)+'개 빈 장면을 검색하고 배치할까요? 자료 사이트 이용 조건을 확인해 주세요. 기존 배경은 유지합니다.'))return;
 stopPlay();productionBusy=true;autoErrors=[];autoJob={project:p,tasks,at:0,count:0,bytes:0,stop:false,ticket:'',current:null,phase:'',used:new Set()};
 $('autoLog').textContent='';$('autoCancel').disabled=false;$('autoClose').disabled=true;$('autoMeter').value=0;$('autoBox').showModal();autoNext();
}
function autoNext(){
 let job=autoJob;if(!job)return;if(job.stop||job.project!==p||job.at>=job.tasks.length||job.bytes>=600*1024*1024)return autoFinish();
 let task=job.tasks[job.at];job.current=task;job.ticket=String(++autoTicket);
 $('autoSummary').textContent=(job.at+1)+' / '+job.tasks.length+' · '+task.hint.query;
 if(task.candidates.length&&task.attempts<7){let c=task.candidates.shift();if(job.used.has(c.url)||!phone.mediaHostAllowed(c.url))return setTimeout(autoNext,0);task.selected=c;task.attempts++;job.phase='download';phone.collectMedia(job.ticket,c.url,c.kind);return}
 if(!task.searched){task.searched=true;job.phase='search';phone.searchMedia(job.ticket,task.hint.query+(p.aiTaggedOnly?' AI generated':''),task.hint.kind,!!task.hint.space);return}
 if(!task.retried&&task.attempts<7){task.retried=true;let q=task.hint.query.trim().split(/\s+/);if(q.length>3){job.phase='search';phone.searchMedia(job.ticket,q.slice(0,3).join(' ')+(p.aiTaggedOnly?' AI generated':''),task.hint.kind,!!task.hint.space);return}}
 if(p.searchFallback&&!p.aiTaggedOnly){let data=makeFallback(task);job.phase='fallback';task.selected={label:'자동 설명 카드',credit:'JSPYT 자체 제작',license:'앱 생성 그래픽',page:'',illustration:true};return autoMediaResult(job.ticket,data,'')}
 autoErrors.push({label:task.hint.query,error:'적합한 자료를 찾지 못함'});autoLogLine('미해결 · '+task.hint.query);advanceAuto();
}
function autoSearchResult(ticket,results,error){
 let job=autoJob;if(!job||job.ticket!==ticket||job.phase!=='search')return;if(job.stop)return autoFinish();let t=job.current;
 if(Array.isArray(results)){
  let candidates=results.filter(c=>!p.aiTaggedOnly||isAiTagged(c));
  candidates=candidates.map((c,i)=>({c,i,score:candidateScore(c,t.hint)}))
   .filter(a=>!visualWords(t.hint.query).length||a.score>(a.c.kind==='video'?2:0))
   .sort((a,b)=>b.score-a.score||a.i-b.i).map(a=>a.c);
  t.candidates.push(...candidates.slice(0,18));
 }if(error)autoLogLine('검색 안내 · '+t.hint.query+' · '+error);setTimeout(autoNext,0);
}
function makeFallback(task){let c=document.createElement('canvas');c.width=1280;c.height=720;let g=c.getContext('2d'),gradient=g.createLinearGradient(0,0,1280,720);gradient.addColorStop(0,'#0b1522');gradient.addColorStop(1,'#26465b');g.fillStyle=gradient;g.fillRect(0,0,1280,720);g.strokeStyle='#76c5db55';g.lineWidth=2;g.strokeRect(90,90,1100,540);g.fillStyle='#76c5db';g.font='24px sans-serif';g.fillText('MIJIGAK / EXPLAINER',120,155);g.font='bold 42px sans-serif';g.fillStyle='#edf3f5';let title=task.targets[0].x.asset.replace(/^자료\s*\d+\s*[·:.-]?\s*/,'').trim()||task.targets[0].x.chapter||task.hint.query;let lines=[''];for(let ch of title.slice(0,140)){if(g.measureText(lines.at(-1)+ch).width>980)lines.push('');lines[lines.length-1]+=ch}lines.slice(0,3).forEach((line,i)=>g.fillText(line,120,275+i*60));g.font='24px sans-serif';g.fillStyle='#adc3d2';g.fillText('설명용 그래픽 · 실제 촬영 자료 아님',120,570);return {kind:'photo',image:c.toDataURL('image/jpeg',.85),bytes:0}}
function autoMediaResult(ticket,data,error){
 let job=autoJob;if(!job||ticket!==job.ticket)return;if(job.stop)return autoFinish();let task=job.current,c=task.selected||task.a;
 if(data&&!error){job.bytes+=Number(data.bytes)||0;if(job.bytes>600*1024*1024){job.stop=true;autoLogLine('용량 한도 도달');return autoFinish()}
  let valid=data.kind==='photo'&&typeof data.image==='string'&&data.image.startsWith('data:image/jpeg;base64,')||data.kind==='video'&&/^[a-f0-9-]{36}$/.test(data.id)&&data.duration>0;
  if(valid){let snapshots=[],count=0;for(let {x,i} of task.targets){if(p.scenes[i]!==x||x.image||x.clip||x.blank)continue;snapshots.push([x,{...x}]);if(data.kind==='photo')Object.assign(x,{image:data.image,clip:'',follow:false,blank:false});else Object.assign(x,{image:'',clip:data.id,duration:data.duration,start:0,clipLength:data.duration,follow:false,loopMode:'auto',repeat:true,blank:false});x.mediaCredit=mediaCredit({...c,illustration:!!c.illustration||!!task.hint?.illustration});x.mediaReview=true;x.mediaIllustration=!!c.illustration||!!task.hint?.illustration;x.mediaFallback=job.phase==='fallback';count++}
   if(count){dirty=true;persist();if(dirty){for(let [x,old] of snapshots)Object.assign(x,old);dirty=true;persist();error='저장 한도 초과';}else{job.count+=count;if(c.url)job.used?.add(c.url);autoLogLine((job.phase==='fallback'?'설명 카드 · ':'연결 · ')+(c.label||task.hint?.query||'자료')+' · '+count+'장면');resetTiming();return advanceAuto()}}
   else return advanceAuto();
  }else error='미디어 형식 오류';
 }
 if(job.phase==='fallback'){autoErrors.push({label:task.hint.query,error:error||'카드 저장 실패'});return advanceAuto()}
 autoLogLine('다른 후보 재시도 · '+(c?.label||task.hint?.query||'자료')+' · '+(error||'다운로드 실패'));setTimeout(autoNext,0);
}
function advanceAuto(){let job=autoJob;if(!job)return;job.at++;$('autoMeter').value=100*job.at/job.tasks.length;setTimeout(autoNext,0)}
function autoFinish(){let job=autoJob;if(!job)return;autoJob=null;productionBusy=false;$('autoCancel').disabled=true;$('autoClose').disabled=false;let remaining=p.scenes.filter(x=>x.type===6&&!x.blank&&!x.image&&!x.clip).length;$('autoSummary').textContent=(job.stop?'중단 · ':'완료 · ')+job.count+'장면 연결 · 남은 빈 장면 '+remaining+'개 · 검토 필요';if(p===job.project){refresh();persist()}}

