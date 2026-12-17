// Narration-aware visual selection and opt-in Runway video generation.
const visualTerms=[
 ['신호등','traffic lights intersection'],['교차로','urban road intersection'],['지하철','subway train platform'],
 ['전철','commuter train station'],['엘리베이터','elevator doors'],['승강기','elevator doors'],
 ['병원','hospital medical ward'],['응급실','hospital emergency room'],['수술실','hospital operating room'],
 ['발전기','industrial generator'],['발전소','power station'],['송전탑','electric transmission towers'],
 ['전력망','electric power grid'],['정전','dark city blackout'],['전기가 끊','dark city blackout'],
 ['휴대폰','smartphone screen'],['기지국','cell tower'],['통신망','telecommunication infrastructure'],
 ['카드','payment terminal'],['현금인출기','ATM machine'],['냉장고','refrigerator food'],
 ['냉장','refrigerated food'],['냉동','frozen food freezer'],['마트','supermarket shelves'],
 ['유제품','dairy milk products'],['수도꼭지','running water faucet'],['정수','water treatment plant'],
 ['하수','wastewater treatment plant'],['수압','water pipes plumbing'],['수도','water supply pipes'],
 ['물탱크','rooftop water tank'],['주유소','gas station fuel pumps'],['연료','fuel tanker truck'],
 ['폭염','summer heat city sunlight'],['여름','summer city heat'],['겨울','snowy winter city'],
 ['태양광','rooftop solar panels'],['배터리','battery energy storage'],['관제실','electric grid control room'],
 ['공장','industrial factory assembly line'],['항구','shipping container port'],['물류','warehouse logistics'],
 ['대피','emergency shelter volunteers'],['배급','food water distribution'],['손전등','flashlight dark room'],
 ['도시','city skyline streets'],['아파트','apartment buildings'],['출근길','morning commute pedestrians'],
 ['숲','forest landscape'],['산불','wildfire forest'],['바다','ocean waves'],['지진','earthquake damaged buildings'],
 ['화산','volcano eruption'],['우주','outer space stars'],['지구','planet earth from space'],
 ['위성','satellite orbit earth'],['행성','planet in space'],['달 표면','moon surface landscape'],
 ['공룡','prehistoric dinosaur illustration'],['고대','ancient ruins'],['유적','archaeological ruins'],
 ['사막','desert dunes'],['빙하','glacier ice landscape'],['비행기','airplane airport runway'],
 ['공항','airport terminal'],['자동차','cars road traffic'],['다리','bridge landscape'],
 ['학교','school classroom'],['책','open book pages'],['컴퓨터','computer monitor'],
 ['로봇','industrial robot'],['인공지능','artificial intelligence computer'],['해저','underwater ocean floor'],
 ['지하','underground tunnel'],['터널','road tunnel'],['홍수','flooded city streets']
];
const visualStop=new Set('the a an of in on at to and or from with for is city cinematic realistic documentary footage wide aerial scene video image night day'.split(' '));
function narrationTerms(text){
 let s=String(text||''),matches=[];
 for(let [ko,en] of visualTerms){let i=s.indexOf(ko);if(i>=0)matches.push({ko,en,i});}
 // Prefer specific expressions and suppress overlapping shorter matches.
 matches.sort((a,b)=>b.ko.length-a.ko.length||a.i-b.i);
 let used=[],out=[];
 for(let m of matches){if(used.some(u=>m.i<u.i+u.ko.length&&u.i<m.i+m.ko.length))continue;used.push(m);out.push(m);}
 return out.sort((a,b)=>a.i-b.i).slice(0,3);
}
function visualWords(s){return [...new Set(String(s||'').toLowerCase().match(/[a-z]{3,}/g)||[])].filter(w=>!visualStop.has(w));}
function hintFor(x,i){
 let base=baseHintFor(x,i);
 if(x.searchHint)return base;
 // Curated project hints take precedence when a group has an explicit plan.
 let explicit=(p.searchHints||[]).some(h=>h.scene===i+1||(!h.scene&&h.group&&h.group===x.visualGroup));
 let terms=narrationTerms(x.say||x.caption);
 if(explicit){
  let hintWords=new Set(visualWords(base.query));
  let related=terms.some(t=>visualWords(t.en).some(w=>hintWords.has(w)));
  if(!terms.length||related)return base;
  return {...base,query:terms.slice(0,2).map(t=>t.en).join(' ').slice(0,160),kind:'video'};
 }
 return terms.length?{...base,query:terms.slice(0,2).map(t=>t.en).join(' ').slice(0,160),kind:'video'}:base;
}
function candidateScore(item,hint){
 let words=visualWords(hint.query),label=String(item.label||'').toLowerCase(),tokens=new Set(visualWords(label));
 return words.reduce((n,w)=>n+(tokens.has(w)?2:0),0)+(item.kind==='video'?2:0);
}
function isAiTagged(item){return /\b(ai[ -]generated|generative ai|generated (?:by|with) ai|midjourney|stable diffusion|dall[ -]?e|runway gen[ -]?\d)\b|인공지능 생성|ai 생성/i.test(String(item.label||''));}
let aiGenJob=null,aiGenTicket=0;
function utf8Limit(s,max){
 let enc=new TextEncoder(),out='';
 for(let ch of String(s||'')){if(enc.encode(out+ch).length>max)break;out+=ch;}return out;
}
function visualPrompt(x,related=[]){
 let narration=(related.length?related:[x]).map(a=>a.say||a.caption||'').filter(Boolean).join(' ');
 let h=hintFor(x,p.scenes.indexOf(x)),terms=narrationTerms(narration).map(t=>t.en).join(', ');
 let desc=h.query||terms||'documentary scene';
 let prompt='A single cinematic documentary shot, 16:9. Show '+desc+
  (terms?' ('+terms+')':'')+'. Realistic lighting, coherent motion, natural camera movement. No text, subtitles, logos or watermarks. Narration context in Korean: '+narration;
 return utf8Limit(prompt.slice(0,950),1700);
}
function aiSceneUI(x){
 return '<div class="card"><b>더빙 맞춤 AI 영상</b><label>현재 장면 생성 지시문</label><textarea id="aiPrompt" rows="5" maxlength="1200" onchange="scene().aiPrompt=this.value;change()">'+esc(x.aiPrompt||visualPrompt(x))+'</textarea><button class="primary wide" onclick="startAiVideo(false)">이 장면 AI 영상 생성·교체</button><small>Runway API 키가 필요합니다. 생성 요청에는 크레딧이 사용됩니다.</small></div>';
}
function aiProductionUI(){
 return '<div class="card production"><b>더빙 맞춤 영상</b><h3>AI 영상 생성·적용</h3><p class="dim">더빙과 장면 자료를 바탕으로 16:9 영상을 만듭니다. 생성한 영상은 장면 길이에 맞춰 자동 반복·자르기 됩니다.</p>'+
 '<label>Runway API 키 '+(phone.hasRunwayKey()?'· 저장됨':'· 미등록')+'</label><input id="runwayKey" type="password" autocomplete="off" placeholder="Runway Dev API 키"><div class="row"><button onclick="saveRunwayKey(false)">키 저장</button><button onclick="saveRunwayKey(true)">키 삭제</button></div>'+
 '<small>키는 이 기기의 Android Keystore로 암호화합니다. API 사용료가 발생하며 프롬프트가 Runway에 전송됩니다.</small>'+
 '<button class="primary wide" onclick="startAiVideo(true)">빈 장면 AI 영상 일괄 생성</button>'+
 '<button class="wide" onclick="startAiVideo(false)">현재 장면 생성·교체</button>'+
 '<label><input type="checkbox" '+(p.aiTaggedOnly?'checked':'')+' onchange="p.aiTaggedOnly=this.checked;change()"> 자료 자동 수집에서 AI 생성 표기 자료만 검색</label>'+
 '<small>표기는 검색 결과의 제목·태그 기준입니다. 출처와 사용 조건은 확인하세요. 자료 자동 수집 버튼에서 검색을 시작하세요.</small>'+
 '<button class="wide" onclick="forgetAiRequest()">현재 지시문 생성 기록 초기화</button><small>재생성하면 다시 비용이 발생할 수 있습니다. 중단된 요청은 같은 지시문으로 다시 실행하면 이어서 조회합니다.</small></div>';
}
function saveRunwayKey(remove){
 let el=$('runwayKey'),v=remove?'':el.value.trim();
 if(!remove&&!v)return toast('API 키를 입력하세요');
 if(!phone.setRunwayKey(v))return toast('키 형식 또는 기기 암호화 저장을 확인하세요');
 el.value='';refresh();toast(remove?'키 삭제':'API 키 저장');
}
function aiCurrentPrompt(){let x=scene();return utf8Limit(($('aiPrompt')?.value||x.aiPrompt||visualPrompt(x)).trim().slice(0,950),1700);}
function forgetAiRequest(){
 if(!p)return;let prompt=aiCurrentPrompt();
 if(!confirm('현재 지시문의 요청 기록을 지울까요? Runway에서 이미 결제된 작업인지 확인하세요. 다시 생성하면 비용이 발생할 수 있습니다.'))return;
 toast(phone.forgetRunway(prompt)?'요청 기록 초기화':'초기화 실패');
}
function aiTasks(all){
 if(!all){let x=scene();return x&&x.type===6&&!x.blank?[{targets:[{x,i:s}],prompt:aiCurrentPrompt()}]:[];}
 let groups=new Map();
 p.scenes.forEach((x,i)=>{
  if(x.type!==6||x.blank||x.image||x.clip)return;
  let k=x.visualGroup?'g'+x.visualGroup:'s'+i;
  if(!groups.has(k))groups.set(k,[]);groups.get(k).push({x,i});
 });
 return [...groups.values()].map(targets=>({targets,prompt:targets[0].x.aiPrompt||visualPrompt(targets[0].x,targets.slice(0,4).map(a=>a.x))}));
}
function startAiVideo(all){
 if(!p||productionBusy||running)return;
 if(!phone.hasRunwayKey())return toast('제작·출력에서 Runway API 키를 먼저 저장하세요');
 let tasks=aiTasks(all);if(!tasks.length)return toast('생성할 다큐 장면이 없어요');
 if(tasks.some(t=>!t.prompt))return toast('생성 지시문을 확인하세요');
 if(!confirm(tasks.length+'개 5초 영상 생성을 요청할까요? 새 요청은 Gen-4.5 기준 약 '+(tasks.length*60)+'크레딧입니다. 기존 요청은 재조회하며, 프롬프트가 Runway로 전송됩니다.'+(all?'':' 현재 배경은 성공 후 교체합니다.')))return;
 stopPlay();productionBusy=true;aiGenJob={project:p,tasks,at:0,done:0,stop:false,ticket:''};
 $('aiLog').textContent='';$('aiStop').disabled=false;$('aiClose').disabled=true;$('aiMeter').value=0;$('aiBox').showModal();nextAiVideo();
}
function nextAiVideo(){
 let j=aiGenJob;if(!j)return;
 if(j.stop||j.project!==p||j.at>=j.tasks.length)return finishAiVideo('');
 let t=j.tasks[j.at];j.ticket=String(++aiGenTicket);
 $('aiSummary').textContent=(j.at+1)+' / '+j.tasks.length+' · 영상 생성·조회 중';
 phone.aiGenerate(j.ticket,utf8Limit(t.prompt.slice(0,950),1700));
}
function aiGenResult(ticket,data,error){
 let j=aiGenJob;if(!j||ticket!==j.ticket)return;
 if(error||!data)return finishAiVideo(error||'영상 응답 없음');
 let t=j.tasks[j.at],changes=[];
 if(j.project===p){for(let {x,i} of t.targets){
  if(p.scenes[i]!==x||x.blank)continue;
  changes.push([x,{...x}]);
  Object.assign(x,{image:'',clip:data.id,duration:data.duration,start:0,clipLength:data.duration,follow:false,loopMode:'auto',repeat:true,
   mediaCredit:'Runway Gen-4.5 · AI 생성 · '+(data.taskId||''),mediaReview:true,mediaIllustration:true,mediaFallback:false});
 }
 dirty=true;persist();
 if(dirty){for(let [x,old] of changes){for(let k of Object.keys(x))if(!(k in old))delete x[k];Object.assign(x,old);}dirty=true;persist();return finishAiVideo('프로젝트 저장 실패 · 기존 배경 유지');}
 resetTiming();
 }
 j.done++;j.at++;$('aiLog').textContent+='연결 · '+changes.length+'장면\n';$('aiMeter').value=100*j.at/j.tasks.length;
 setTimeout(nextAiVideo,0);
}
function stopAiVideo(){if(!aiGenJob)return;aiGenJob.stop=true;$('aiStop').disabled=true;phone.aiCancel();}
function finishAiVideo(error){
 let j=aiGenJob;if(!j)return;aiGenJob=null;productionBusy=false;
 $('aiStop').disabled=true;$('aiClose').disabled=false;
 $('aiSummary').textContent=(j.stop?'대기 중단 · ':'')+j.done+' / '+j.tasks.length+'개 연결'+(error?' · '+error:'');
 if(j.project===p){refresh();persist();}
}
