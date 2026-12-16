// Local neural narration: each scene is synthesized and saved separately.
let neuralJob=null,neuralTicket=0;
function neuralStatus(){try{return JSON.parse(phone.neuralStatus(p.neuralVoice))}catch(e){return {}}}
function neuralUI(){let st=neuralStatus(),count=p.scenes.filter(a=>a.audioId||a.take).length;return '<div class="card production"><b>SUPERTONIC 3 · 오프라인 AI 더빙</b><h3>내레이션 스튜디오</h3><p class="dim">'+(st.ready?'모델 설치 완료 · 오프라인 생성 가능':'모델 최초 설치 필요 · 약 400MB · Wi-Fi 권장')+'</p><label>목소리</label>'+options('p','neuralVoice',['M1','M2','M3','M4','M5','F1','F2','F3','F4','F5'].map(v=>[v,v+(v==='M2'?' · 피터 추천':'')]))+range('neuralSpeed','말하기 속도',.7,1.3,'p')+'<label>합성 품질 (단계 수)</label>'+options('p','neuralQuality',[[4,'빠르게 · 4'],[8,'균형 · 8'],[12,'고품질 · 12']])+(p.autoDuration?'<small>자동 자르기 사용 중 · 마지막 여백 0초</small>':range('neuralGap','문장 끝 여백 (초)',0,1,'p'))+'<label><input type="checkbox" '+(p.neuralMode?'checked':'')+' onchange="p.neuralMode=this.checked;change();refresh()"> Supertonic 사용 · 미생성 장면의 기본 TTS 사용 안 함</label><div class="row"><button onclick="startNeural(\'install\')">'+(st.ready?'모델 설치 확인':'모델 다운로드')+'</button><button onclick="startNeural(\'sample\')">목소리 미리 듣기</button></div><button class="primary wide" onclick="startNeural(\'missing\')">전체 빈 장면 AI 더빙 생성</button><div class="row"><button onclick="startNeural(\'scene\')">현재 장면 생성 / 교체</button><button onclick="startNeural(\'all\')">전체 다시 생성</button></div><small>음성 연결 '+count+'/'+p.scenes.length+' · 실제 WAV 길이에 맞게 장면을 조정합니다. 생성 속도는 휴대폰 성능에 따라 달라요. 원본 모델: Supertone Supertonic 3 · OpenRAIL-M. 최초 모델 다운로드 후 인터넷 없이 동작합니다.</small></div>'}
function startNeural(mode){
 if(!p||running||productionBusy)return;stopPlay();let st=neuralStatus();if(!st.supported)return toast('이 기기의 CPU는 지원되지 않아요');
 let tasks=mode==='scene'?[{x:scene(),i:s}]:p.scenes.map((x,i)=>({x,i})).filter(({x})=>mode==='all'||(!x.audioId&&!x.take));tasks=tasks.filter(({x})=>(x.say||x.caption).trim());
 if(mode==='sample')tasks=[{x:{say:'평범한 어느 날 아침. 모든 것이 어제와 똑같았습니다. 단 하나만 제외하면 말이죠.'},i:-1}];
 if(mode!=='install'&&!tasks.length)return toast('생성할 대본이 없어요');
 if((mode==='all'||mode==='scene')&&tasks.some(({x})=>x.audioId||x.take)&&!confirm('기존 녹음 또는 더빙을 새 음성으로 교체할까요?'))return;
 if(!st.ready&&!confirm('Supertonic 3 모델 약 400MB를 내려받을까요? OpenRAIL-M 모델 사용 조건을 확인해 주세요. Wi-Fi 권장.'))return;
 productionBusy=true;neuralJob={project:p,mode,tasks,at:0,done:0,fail:0,stop:false,phase:'',ticket:'',voice:p.neuralVoice,speed:p.neuralSpeed,quality:p.neuralQuality,gap:p.autoDuration?0:p.neuralGap};
 $('neuralLog').textContent='';$('neuralCancel').disabled=false;$('neuralClose').disabled=true;$('neuralMeter').value=0;$('neuralBox').showModal();
 if(!st.ready||mode==='install'){neuralJob.phase='prepare';neuralJob.ticket=String(++neuralTicket);$('neuralSummary').textContent='음성 모델 준비';phone.neuralPrepare(neuralJob.ticket,neuralJob.voice)}else nextNeural();
}
$('neuralBox').addEventListener('cancel',e=>{if(neuralJob)e.preventDefault()});
function neuralProgress(ticket,message,percent){let q=neuralJob;if(!q||q.ticket!==ticket)return;$('neuralSummary').textContent=message;$('neuralMeter').value=q.phase==='prepare'?percent:100*(q.at+percent/100)/Math.max(1,q.tasks.length)}
function neuralLog(message){let el=document.createElement('p');el.textContent=message;$('neuralLog').append(el);$('neuralLog').scrollTop=$('neuralLog').scrollHeight}
function nextNeural(){
 let q=neuralJob;if(!q)return;if(q.stop||q.project!==p||q.at>=q.tasks.length)return finishNeural();
 let t=q.tasks[q.at];q.phase='generate';q.ticket=String(++neuralTicket);$('neuralSummary').textContent=(q.at+1)+' / '+q.tasks.length+' · '+q.voice+' 음성 생성';$('neuralMeter').value=100*q.at/q.tasks.length;phone.neuralGenerate(q.ticket,(t.x.say||t.x.caption).trim(),q.voice,q.speed,q.quality,q.gap,q.mode==='sample');
}
function applyNeuralResult(x,data,voice){if(!data||!data.id||!/^[a-f0-9-]{36}$/.test(data.id)||!Number.isFinite(data.seconds)||data.seconds<=0||!Number.isInteger(data.ticks)||data.ticks<1||data.ticks>600)throw Error('음성 결과 오류');Object.assign(x,{audioId:data.id,audioName:'Supertonic 3 '+voice,audioSeconds:data.seconds,voiceStart:0,voiceEnd:0,voiceGain:1,take:'',continuous:true,seconds:data.ticks/5})}
function neuralResult(ticket,data,error){
 let q=neuralJob;if(!q||q.ticket!==ticket)return;if(q.stop)return finishNeural();
 if(q.phase==='prepare'){if(error||!data||!data.prepared){q.fail++;neuralLog(error||'모델 준비 실패');return finishNeural()}neuralLog('모델 준비 완료');if(q.mode==='install')return finishNeural();return nextNeural()}
 if(q.mode==='sample'){if(!error&&data?.demo){q.done++;phone.neuralDemoListen();neuralLog('샘플 재생 중')}else{q.fail++;neuralLog(error||'샘플 생성 실패')}return finishNeural()}
 let t=q.tasks[q.at];if(error||!data){q.fail++;neuralLog((t.i+1)+'번 · '+(error||'생성 실패'))}else if(q.project===p&&p.scenes[t.i]===t.x){let old={...t.x},oldMode=p.neuralMode;try{applyNeuralResult(t.x,data,q.voice);p.neuralMode=true;dirty=true;persist();if(dirty)throw Error('프로젝트 저장 실패');q.done++;neuralLog((t.i+1)+'번 · '+data.seconds.toFixed(2)+'초')}catch(e){Object.assign(t.x,old);p.neuralMode=oldMode;dirty=true;persist();q.fail++;neuralLog((t.i+1)+'번 · '+e.message)}}
 q.at++;if(q.fail>=3&&q.done===0){neuralLog('연속 실패 · 모델 및 기기 상태 확인');return finishNeural()}setTimeout(nextNeural,0);
}
function cancelNeural(){if(!neuralJob)return;neuralJob.stop=true;$('neuralCancel').disabled=true;$('neuralSummary').textContent='중단 중 · 현재 합성 단계가 끝나면 정리';phone.neuralCancel()}
function finishNeural(){let q=neuralJob;if(!q)return;neuralJob=null;productionBusy=false;phone.neuralRelease();$('neuralCancel').disabled=true;$('neuralClose').disabled=false;$('neuralSummary').textContent=q.mode==='install'&&!q.fail&&!q.stop?'모델 준비 완료':(q.stop?'중단 · ':'완료 · ')+q.done+'개 생성 · 실패 '+q.fail+'개';if(!q.stop&&!q.fail)$('neuralMeter').value=100;if(p===q.project){resetTiming();refresh();persist()}}
