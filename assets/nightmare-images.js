// Optional local companion. Nothing is sent until the user starts a request.
let nightmareJob=null,nightmareTicket=0,nightmareCheck='';
function localImagePrompt(x){
 let hint=hintFor(x,p.scenes.indexOf(x)).query,terms=narrationTerms(x.say||x.caption).map(t=>t.en).join(', ');
 return ('Cinematic documentary still, wide landscape 16:9. '+(hint||terms||'')+
  (terms&&terms!==hint?', '+terms:'')+'. Photorealistic lighting, coherent composition, no text or watermark. '+
  'Scene context: '+(x.say||x.caption||'')).slice(0,950);
}
function localImageSceneUI(x){
 return '<div class="card"><b>Nightmare 사진 생성</b><label>이 장면 사진 설명</label>'+
  '<textarea rows="5" maxlength="1000" oninput="scene().aiImagePrompt=this.value;change()">'+esc(x.aiImagePrompt||localImagePrompt(x))+'</textarea>'+
  '<button class="primary wide" onclick="startNightmareImages(false)">현재 장면 사진 생성·적용</button>'+
  '<small>제작·출력 탭에서 같은 폰의 Nightmare API 토큰을 입력하세요.</small></div>';
}
function localImageProductionUI(){
 return '<div class="card production"><b>무료 사진 생성 · Nightmare 연결</b>'+
  '<p class="dim">같은 휴대폰에서 Nightmare를 설치하고 이미지 모델과 로컬 API를 켜세요. 사진은 장면 배경으로 저장됩니다.</p>'+
  '<label>Nightmare API 토큰 '+(phone.hasNightmareToken()?'· 이번 실행에 연결됨':'· 미입력')+'</label>'+
  '<input id="nightmareToken" type="password" autocomplete="off" placeholder="Nightmare 설정의 토큰">'+
  '<div class="row"><button onclick="saveNightmareToken(false)">토큰 입력</button><button onclick="saveNightmareToken(true)">토큰 지우기</button><button onclick="checkNightmareConnection()">연결 확인</button></div>'+
  '<small>토큰은 앱 실행 중 메모리에만 보관합니다. Nightmare의 API는 로컬 네트워크에 노출될 수 있어요. 대기 중단 후에도 Nightmare에서 생성이 계속될 수 있어요. 작업 후 API를 꺼 주세요.</small>'+
  '<button class="primary wide" onclick="startNightmareImages(true)">빈 장면 사진 일괄 생성·적용</button>'+
  '<button class="wide" onclick="startNightmareImages(false)">현재 장면 사진 생성·적용</button>'+
  '<small>기존 배경은 일괄 생성에서 유지됩니다. 생성 사진은 사용 전에 모델과 앱의 라이선스를 확인하세요.</small></div>';
}
function saveNightmareToken(clear){
 let el=$('nightmareToken'),v=clear?'':el.value.trim();
 if(!clear&&!v)return toast('Nightmare 토큰을 입력하세요');
 if(!phone.setNightmareToken(v))return toast('토큰은 48자리 16진수여야 합니다');
 el.value='';refresh();toast(clear?'토큰 삭제':'토큰을 이번 실행에 저장했어요');
}
function checkNightmareConnection(){
 if(!phone.hasNightmareToken())return toast('Nightmare 토큰을 먼저 입력하세요');
 if(productionBusy||running||nightmareCheck)return;
 nightmareCheck=String(++nightmareTicket);phone.checkNightmare(nightmareCheck);
 toast('Nightmare 연결 확인 중');
}
function nightmareTargets(all){
 if(!p)return [];
 return p.scenes.map((x,i)=>({x,i})).filter(({x,i})=>all?(x.type===6&&!x.blank&&!x.image&&!x.clip):i===s);
}
function startNightmareImages(all){
 if(!p||productionBusy||running||nightmareCheck)return;
 if(!phone.hasNightmareToken())return toast('제작·출력에서 Nightmare 토큰을 먼저 입력하세요');
 let targets=nightmareTargets(all);
 if(!targets.length)return toast('생성할 다큐 장면이 없어요');
 if(!confirm(targets.length+'개 장면의 사진을 생성할까요?'+(all?' 기존 배경은 유지됩니다.':' 현재 배경은 성공한 뒤 교체되고 다큐 형식으로 바뀝니다.')+' 장면별 생성에 시간이 걸릴 수 있어요.'))return;
 stopPlay();productionBusy=true;
 nightmareJob={project:p,targets,at:0,done:0,stop:false,ticket:''};
 $('nightmareLog').textContent='';$('nightmareMeter').value=0;
 $('nightmareStop').disabled=false;$('nightmareClose').disabled=true;
 $('nightmareBox').showModal();nextNightmareImage();
}
function nextNightmareImage(){
 let j=nightmareJob;if(!j)return;
 if(j.stop||p!==j.project||j.at>=j.targets.length)return finishNightmareImages('');
 let t=j.targets[j.at];j.ticket=String(++nightmareTicket);
 $('nightmareSummary').textContent=(j.at+1)+' / '+j.targets.length+' · 사진 생성 중';
 phone.generateNightmareImage(j.ticket,(t.x.aiImagePrompt||localImagePrompt(t.x)).slice(0,1000));
}
function nightmareImageResult(ticket,data,error){
 if(ticket===nightmareCheck){
  nightmareCheck='';return toast(error||('Nightmare 연결 완료 · 모델 '+(data?.models||0)+'개'));
 }
 let j=nightmareJob;if(!j||j.ticket!==ticket)return;
 if(error||!data||typeof data.image!=='string'||!data.image.startsWith('data:image/jpeg;base64,'))
  return finishNightmareImages(error||'사진 응답 형식 오류');
 if(j.stop||p!==j.project)return finishNightmareImages('');
 let {x,i}=j.targets[j.at];
 if(p.scenes[i]!==x||(x.blank&&j.targets.length>1))return finishNightmareImages('장면이 변경되어 중단했어요');
 let old={...x};
 Object.assign(x,{type:6,image:data.image,clip:'',follow:false,blank:false,mediaCredit:'Nightmare · AI 생성 이미지',mediaReview:true,mediaIllustration:true,mediaFallback:false});
 dirty=true;persist();
 if(dirty){for(let k of Object.keys(x))if(!(k in old))delete x[k];Object.assign(x,old);dirty=true;persist();return finishNightmareImages('저장 한도 또는 공간 부족 · 기존 배경 유지')}
 j.done++;j.at++;$('nightmareLog').textContent+='연결 · '+(i+1)+'번 장면\n';
 $('nightmareMeter').value=100*j.at/j.targets.length;setTimeout(nextNightmareImage,0);
}
function stopNightmareImages(){
 if(!nightmareJob)return;
 nightmareJob.stop=true;$('nightmareStop').disabled=true;phone.cancelNightmare();
}
function finishNightmareImages(error){
 let j=nightmareJob;if(!j)return;
 nightmareJob=null;productionBusy=false;
 $('nightmareStop').disabled=true;$('nightmareClose').disabled=false;
 $('nightmareSummary').textContent=(j.stop?'대기 중단 · ':'')+j.done+' / '+j.targets.length+'개 연결'+(error?' · '+error:'');
 if(p===j.project){refresh();persist();}
}

// Keep the progress dialog open until the request has settled.
$('nightmareBox').addEventListener('cancel',e=>{if(nightmareJob)e.preventDefault()});
