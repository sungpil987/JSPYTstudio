'use strict';
const $=id=>document.getElementById(id),C=LyricsCore;
const defaults={artist:'',title:'',mode:'soft',videoMode:'crop',offset:0,english:true,korean:true,italic:true,color:'#ffd632',size:.038,margin:.055,opacity:.5,resolution:'720',fps:'15',cues:[]};
let data={...defaults,cues:[]},duration=0,audioName='',hasCover=false,busy=false,playing=false,at=0,saveTimer,noticeTimer,searchResult=null,shown=40,editing=-1,pendingSearch=false,answer=null;
let hasVideo=false,backdrop='cover',videoName='',videoDuration=0,videoToken='',audioReady=false;
let hasGif=false,gifName='',gifDuration=0,gifFrames=0;
let timingIndex=-1,timingCues=null,timingHistory=[],playPending=null;
const T=LyricsTiming;
const keys=['artist','title','mode','videoMode','offset','english','korean','italic','color','size','margin','opacity','resolution','fps'];
function notify(msg){if(!msg)return;$('notice').textContent=msg;$('notice').hidden=false;clearTimeout(noticeTimer);noticeTimer=setTimeout(()=>$('notice').hidden=true,4200)}
function ask(msg){return new Promise(resolve=>{answer=resolve;$('askText').textContent=msg;$('askBox').showModal()})}
function finishAsk(v){$('askBox').close();let f=answer;answer=null;if(f)f(v)}
$('askNo').onclick=()=>finishAsk(false);$('askYes').onclick=()=>finishAsk(true);$('askBox').addEventListener('cancel',()=>{let f=answer;answer=null;if(f)f(false)});
function val(k){let el=$(k);return el.type==='checkbox'?el.checked:el.type==='number'||el.type==='range'?+el.value:el.value}
function setFields(){for(let k of keys){let el=$(k);if(el.type==='checkbox')el.checked=!!data[k];else el.value=data[k]}}
function syncFields(){for(let k of keys)data[k]=val(k);data.offset=C.clamp(Number(data.offset)||0,-30,30)}
function save(){clearTimeout(saveTimer);saveTimer=setTimeout(()=>Song.save(JSON.stringify(data)),350)}
function time(t){let m=Math.floor(Math.max(0,t)/60),s=Math.floor(Math.max(0,t)%60);return String(m).padStart(2,'0')+':'+String(s).padStart(2,'0')}
function spec(){let h=+data.resolution;return {...data,cues:timingCues||data.cues,width:h===1080?1920:1280,height:h,fps:+data.fps}}
// The preview and MP4 use the same frame grid and native compositor.
let previewQueued=false,previewForced=false,previewSpec='',lastPreviewFrame=-1,lastPreviewCue=-999;
function setBackdropState(o){
 if('cover' in o)hasCover=!!o.cover;
 hasVideo=!!o.video;hasGif=!!o.gif;
 backdrop=o.backdrop==='video'&&hasVideo?'video':o.backdrop==='gif'&&hasGif?'gif':'cover';
 gifName=o.gifName||'';gifDuration=o.gifDuration||0;gifFrames=o.gifFrames||0;
 videoName=o.videoName||'';videoDuration=o.videoDuration||0;videoToken=o.videoToken||'';
 status();preview(true);
}
function preview(force=false){
 if(force){previewForced=true;previewSpec=JSON.stringify(spec())}
 if(previewQueued)return;
 previewQueued=true;
 requestAnimationFrame(()=>{
  previewQueued=false;
  if(playing&&playPending===null){let clock=Song.clock().split(',');if(clock[1]==='1')at=C.clamp((+clock[0]||0)/1000,0,duration)}
  let fps=+data.fps||15,ms=Math.max(0,Math.round(at*1000)),frame=Math.floor(ms*fps/1000);
  let idx=C.at(timingCues||data.cues,frame/fps,data.offset);
  let moving=(backdrop==='video'&&hasVideo)||(backdrop==='gif'&&hasGif);
  let forceNow=previewForced;previewForced=false;
  if(!forceNow&&idx===lastPreviewCue&&(!moving||frame===lastPreviewFrame))return;
  if(!previewSpec)previewSpec=JSON.stringify(spec());
  try{
   let jpg=Song.preview(previewSpec,ms);
   if(!jpg){if(forceNow)notify('미리보기 프레임을 읽지 못했어요.');return}
   let src='data:image/jpeg;base64,'+jpg;$('preview').src=src;
   if($('timingBox').open)$('timingPreview').src=src;
   if($('manualBox').open)$('manualPreview').src=src;
   lastPreviewCue=idx;lastPreviewFrame=frame;
  }catch(e){if(forceNow)notify('미리보기 실패')}
 });
}
function status(){ $('audioName').textContent=duration?audioName+' · '+time(duration):'아직 선택한 음원이 없어요.';
 $('coverStatus').textContent=(hasCover?'커버 있음':'커버 없음')+(backdrop==='cover'&&hasCover?' · 사용 중':'');
 $('gifStatus').textContent=hasGif?gifName+' · '+gifFrames+'프레임 · '+(gifDuration/1000).toFixed(1)+'초'+(backdrop==='gif'?' · 사용 중':''):'GIF 커버 없음';
 $('useGif').disabled=!hasGif||backdrop==='gif';
 $('videoStatus').textContent=hasVideo?videoName+' · '+time(videoDuration/1000)+(backdrop==='video'?' · 사용 중':''):'배경 영상 없음';
 $('useCover').disabled=!hasCover||backdrop==='cover';$('useVideo').disabled=!hasVideo||backdrop==='video';
 $('seek').max=Math.max(1,duration);$('seek').value=at;$('clock').textContent=time(at)+' / '+time(duration);
 $('play').textContent=playing?'Ⅱ':'▶';$('play').disabled=busy||!duration;
 $('quickManual').disabled=$('easyOpen').disabled=$('manual').disabled=$('manualBatchOpen').disabled=busy||!duration;
 if($('manualBox').open)manualStatus();
 if($('easyBox').open)easyStatus();
 if($('timingBox').open){$('timingSeek').max=Math.max(1,duration);$('timingSeek').value=at;$('timingClock').textContent=clockTime(at);$('timingPlay').textContent=playing?'Ⅱ':'▶'}
}
function lock(b,label='처리 중'){busy=b;$('controls').disabled=b;$('job').hidden=!b;$('jobText').textContent=label;$('progress').value=0;$('cancel').hidden=label!=='영상 출력';status()}
function normalize(rows){
 if(rows.length>1000)throw Error('자막은 1000개까지 지원해요');
 rows=rows.filter(c=>Number.isFinite(c.start)&&Number.isFinite(c.end)&&c.end>c.start&&(c.en||c.ko)).map(c=>({start:Math.max(0,c.start),end:Math.min(duration||Infinity,c.end),en:String(c.en||'').slice(0,1000),ko:String(c.ko||'').slice(0,1000),translated:!!c.translated||!!c.ko})).filter(c=>c.end>c.start).sort((a,b)=>a.start-b.start);
 let out=[];for(let c of rows){let prev=out.at(-1);if(prev&&Math.abs(c.start-prev.start)<.0005){prev.en=[prev.en,c.en].filter(Boolean).join(' / ').slice(0,1000);prev.ko=[prev.ko,c.ko].filter(Boolean).join(' / ').slice(0,1000);prev.translated=prev.translated||c.translated;prev.end=Math.max(prev.end,c.end)}else out.push(c)}
 out.forEach((c,i)=>{if(i+1<out.length)c.end=Math.min(c.end,out[i+1].start)});return out.filter(c=>c.end>c.start);
}
function applyCues(rows){let n=normalize(rows);if(!n.length)throw Error('읽을 수 있는 시간 표시 자막이 없어요');clearPairUndo();data.cues=n;shown=40;at=0;lastPreviewCue=-999;save();list();status();preview(true)}
function list(){
 let root=$('cueList');root.replaceChildren();
 data.cues.slice(0,shown).forEach((c,i)=>{
  let div=document.createElement('div');div.className='cue';let b=document.createElement('button');
  let small=document.createElement('small');small.textContent=(i+1)+' · '+clockTime(c.start+data.offset)+'–'+clockTime(c.end+data.offset);
  let text=document.createElement('div');text.textContent=[c.en,c.ko||(c.translated?'':'번역 없음')].filter(Boolean).join('\n');text.style.whiteSpace='pre-wrap';
  b.append(small,text);b.onclick=()=>edit(i);
  let tb=document.createElement('button');tb.className='cueTime';tb.textContent='시간';tb.onclick=()=>openTiming(i);
  div.append(b,tb);root.append(div);
 });$('more').hidden=shown>=data.cues.length;
}
$('more').onclick=()=>{shown+=40;list()};
function edit(i){let c=data.cues[i];editing=i;$('editEn').value=c.en;$('editKo').value=c.ko;pauseSong();at=C.clamp(c.start+data.offset,0,duration);status();preview(true);$('editBox').showModal()}
$('editCancel').onclick=()=>$('editBox').close();
$('editSave').onclick=()=>{
 if(editing<0)return;
 let c=data.cues[editing];Object.assign(c,{en:$('editEn').value.trim(),ko:$('editKo').value.trim(),translated:true});
 $('editBox').close();at=C.clamp(c.start+data.offset,0,duration);save();list();status();preview(true);
};
// Manual cue entry and tap timing use the same video-time axis as the preview.
const M=LyricsManual;
let manualEditing=-1,manualMode='single',manualLines=[],manualMarks=[],manualPending=null,manualRecording=false,manualBefore=null,manualInitial='',manualDrag=false;
function manualError(msg=''){$('manualError').textContent=msg;$('manualError').hidden=!msg}
function manualTime(){
 if(playing){
  if(playPending!==null)throw Error('재생이 시작된 뒤 다시 눌러 주세요.');
  let p=Song.clock().split(',');
  if(p[1]==='1')return M.round(C.clamp((+p[0]||0)/1000,0,duration));
 }
 return M.round(at);
}
function manualStatus(){
 $('manualSeek').max=Math.max(1,duration);
 if(!manualDrag)$('manualSeek').value=at;
 $('manualClock').textContent=clockTime(at);
 $('manualPlay').textContent=playing?'Ⅱ':'▶';
}
function manualFields(){return [$('manualEn').value,$('manualKo').value,$('manualStart').value,$('manualEnd').value].join('|')}
function manualModeSet(mode){
 manualMode=mode;
 $('manualSingle').hidden=mode!=='single';$('manualBatch').hidden=mode!=='batch';
 $('manualSingleTab').disabled=mode==='single';$('manualBatchTab').disabled=mode==='batch'||manualEditing>=0;
 manualError();
}
function openManual(mode='single',i=-1){
 if(!duration||busy)return notify('음원을 먼저 선택하세요.');
 let t=at;try{t=manualTime()}catch(e){return notify(e.message)}
 pauseSong();at=t;manualEditing=i;manualLines=[];manualMarks=[];manualPending=null;manualRecording=false;manualDrag=false;
 $('manualTitle').textContent=i>=0?'가사와 시간 수정':'가사 직접 추가';
 $('manualRaw').value='';$('manualFormat').value='lines';
 $('manualConfig').hidden=false;$('manualRecording').hidden=true;
 $('manualEn').value=i>=0?data.cues[i].en:'';
 $('manualKo').value=i>=0?data.cues[i].ko:'';
 let start=i>=0?C.clamp(data.cues[i].start+data.offset,0,duration):Math.min(t,Math.max(0,duration-.01));
 let end=i>=0?C.clamp(data.cues[i].end+data.offset,0,duration):Math.min(duration,start+3);
 $('manualStart').value=start.toFixed(3);$('manualEnd').value=end.toFixed(3);
 $('manualSaveNext').hidden=i>=0;manualInitial=manualFields();
 manualModeSet(i>=0?'single':mode);
 $('manualBox').showModal();
 if($('preview').getAttribute('src'))$('manualPreview').src=$('preview').src;
 seekSong(start,false);manualStatus();
}
$('manual').onclick=()=>openManual('single');
$('manualBatchOpen').onclick=()=>openManual('batch');
$('manualSingleTab').onclick=()=>manualModeSet('single');
$('manualBatchTab').onclick=()=>manualModeSet('batch');
$('manualPlay').onclick=toggleSong;
$('manualSeek').addEventListener('pointerdown',()=>{manualDrag=true;if(playing)pauseSong()});
$('manualSeek').oninput=()=>seekSong(+$('manualSeek').value,false);
$('manualSeek').onchange=()=>{manualDrag=false;status()};
$('manualSeek').addEventListener('pointercancel',()=>{manualDrag=false;status()});
$('manualStartHere').onclick=()=>{
 try{
  let t=manualTime();$('manualStart').value=t.toFixed(3);
  if(+$('manualEnd').value<=t)$('manualEnd').value=Math.min(duration,t+3).toFixed(3);
  manualError();
 }catch(e){manualError(e.message)}
};
$('manualEndHere').onclick=()=>{try{$('manualEnd').value=manualTime().toFixed(3);manualError()}catch(e){manualError(e.message)}};
function manualChanged(next){
 manualBefore={before:data.cues.map(c=>({...c})),after:JSON.stringify(next)};
 $('manualUndo').hidden=false;clearPairUndo();data.cues=next;save();list();status();preview(true);
}
async function manualCommit(rows,editing=-1){
 let proposal;
 try{proposal=M.plan(data.cues,rows,duration,data.offset,editing)}catch(e){manualError(e.message);return false}
 if(proposal.conflicts.length&&!(await ask('기존 자막 '+proposal.conflicts.length+'개와 시간이 겹쳐요. 겹치는 기존 자막을 통째로 교체할까요?')))return false;
 manualChanged(proposal.cues);return true;
}
async function manualSave(next){
 if(!$('manualStart').value.trim()||!$('manualEnd').value.trim())return manualError('시작과 끝 시간을 입력하세요.');
 let row={start:+$('manualStart').value,end:+$('manualEnd').value,en:$('manualEn').value,ko:$('manualKo').value};
 if(!(await manualCommit([row],manualEditing)))return;
 if(playing)pauseSong();
 if(next&&row.end<duration-.01){
  manualEditing=-1;$('manualTitle').textContent='가사 직접 추가';
  $('manualEn').value='';$('manualKo').value='';
  $('manualStart').value=row.end.toFixed(3);$('manualEnd').value=Math.min(duration,row.end+3).toFixed(3);
  manualInitial=manualFields();manualError();seekSong(row.end,false);notify('자막 저장 완료');
 }else{$('manualBox').close();seekSong(row.start,false);notify('자막 저장 완료')}
}
$('manualSave').onclick=()=>manualSave(false);
$('manualSaveNext').onclick=()=>manualSave(true);
function manualRecordStatus(){
 let i=manualMarks.length,done=i>=manualLines.length;
 $('manualProgress').textContent='완료 '+i+' / '+manualLines.length+'줄';
 $('manualLine').textContent=done?'모든 줄의 시간을 찍었어요.':[manualLines[i].en,manualLines[i].ko].filter(Boolean).join('\n');
 $('manualMark').textContent=manualPending===null?'시작 찍기':'끝 찍고 다음 줄';
 $('manualMark').disabled=done;
 $('manualMarkUndo').disabled=manualPending===null&&!i;
 $('manualMarkEnd').disabled=manualPending===null||i!==manualLines.length-1;
 $('manualApplyMarks').disabled=!i||manualPending!==null;
}
$('manualPrepare').onclick=()=>{
 try{
  manualLines=M.parse($('manualRaw').value,$('manualFormat').value==='pairs');
  manualMarks=[];manualPending=null;manualRecording=true;
  $('manualConfig').hidden=true;$('manualRecording').hidden=false;manualError();manualRecordStatus();
 }catch(e){manualError(e.message)}
};
function recordMark(t){
 try{
  let r=M.mark(manualMarks,manualPending,t,manualLines.length,duration);
  manualMarks=r.marks;manualPending=r.pending;manualError();manualRecordStatus();
  if(manualMarks.length===manualLines.length&&playing)pauseSong();
 }catch(e){manualError(e.message)}
}
$('manualMark').onclick=()=>{try{recordMark(manualTime())}catch(e){manualError(e.message)}};
$('manualMarkEnd').onclick=()=>recordMark(duration);
$('manualMarkUndo').onclick=()=>{
 if(manualPending!==null)manualPending=null;else manualMarks.pop();
 manualError();manualRecordStatus();
};
$('manualRestart').onclick=async()=>{
 if((manualMarks.length||manualPending!==null)&&!(await ask('찍은 시간을 지우고 가사 입력으로 돌아갈까요?')))return;
 manualRecording=false;manualMarks=[];manualPending=null;
 $('manualConfig').hidden=false;$('manualRecording').hidden=true;manualError();
};
$('manualApplyMarks').onclick=async()=>{
 if(!manualMarks.length||manualPending!==null)return;
 if(manualMarks.length<manualLines.length&&!(await ask('찍은 '+manualMarks.length+'줄만 적용하고 나머지는 건너뛸까요?')))return;
 let rows=manualMarks.map((m,i)=>({...manualLines[i],...m}));
 if(await manualCommit(rows)){
  pauseSong();$('manualBox').close();seekSong(rows[0].start,false);notify('자막 '+rows.length+'개 저장 완료');
 }
};
async function closeManual(){
 let changed=manualFields()!==manualInitial||manualMarks.length||manualPending!==null||(!manualRecording&&$('manualRaw').value.trim());
 if(changed&&!(await ask('저장하지 않은 직접 편집 내용을 버릴까요?')))return;
 pauseSong();$('manualBox').close();status();preview(true);
}
$('manualClose').onclick=closeManual;
$('manualBox').addEventListener('cancel',e=>{e.preventDefault();closeManual()});
$('manualUndo').onclick=async()=>{
 if(!manualBefore)return;
 if(JSON.stringify(data.cues)!==manualBefore.after)return notify('이후 자막이 바뀌어 되돌릴 수 없어요.');
 if(!(await ask('직접 편집하기 전으로 되돌릴까요?')))return;
 data.cues=manualBefore.before;manualBefore=null;$('manualUndo').hidden=true;save();list();status();preview(true);
};
// Paste once, then reuse existing times or estimate a new timeline.
let easyRows=[],easyStarts=[],easyRangeChanged=false,easyRecording=false,easySaving=false,easyDragResume=false;
function easyError(msg=''){$('easyError').textContent=msg;$('easyError').hidden=!msg}
function easyBounds(){return [Math.max(0,data.offset),Math.min(duration,duration+data.offset)]}
function easyParse(){
 let rows=M.parse($('easyRaw').value,true),hasTranslation=rows.some(r=>!!r.ko);
 return rows.map(r=>({...r,translated:hasTranslation}));
}
function easyHint(){
 let raw=$('easyRaw').value.trim();
 $('easyAuto').disabled=$('easyRecord').disabled=!raw;
 if(!raw){$('easyHint').textContent='';return}
 try{
  let rows=easyParse(),reuse=!easyRangeChanged&&!!M.reuse(rows,data.cues);
  $('easyHint').textContent=rows.length+'줄 · '+(reuse?'기존 자막 시간을 순서대로 사용':'선택 범위에 시간을 추정 배치');
 }catch(e){$('easyHint').textContent=e.message;$('easyAuto').disabled=$('easyRecord').disabled=true}
}
function easyStatus(){
 if(!easyRecording)return;
 let n=easyStarts.length,total=easyRows.length,done=n>=total;
 $('easySeek').max=Math.max(1,duration);
 $('easySeek').value=at;$('easyClock').textContent=clockTime(at);
 $('easyPlay').textContent=playing?'Ⅱ':'▶';
 $('easyProgress').textContent='시작 찍기 '+n+' / '+total;
 $('easyLine').textContent=done?'모든 줄의 시작을 찍었어요.': [easyRows[n].en,easyRows[n].ko].filter(Boolean).join('\n');
 $('easyNext').textContent=done?'마지막 가사가 끝날 때 적용을 누르세요.':
  n+1<total?'다음 줄\n'+[easyRows[n+1].en,easyRows[n+1].ko].filter(Boolean).join('\n'):'마지막 줄';
 $('easyTap').disabled=done;
 $('easyUndo').disabled=!n;$('easyFinish').disabled=!n;
 $('easyFinish').textContent=done?'끝내고 적용':'여기서 끝내고 적용';
}
function openEasy(){
 if(!duration||busy)return notify('음원을 먼저 선택하세요.');
 let t;try{t=manualTime()}catch(e){return notify(e.message)}
 pauseSong();at=t;easyRows=[];easyStarts=[];easyRecording=false;easySaving=false;easyRangeChanged=false;
 $('easyRaw').value='';$('easyConfig').hidden=false;$('easyRecording').hidden=true;
 $('easyLoad').hidden=!data.cues.length;
 let [lo,hi]=easyBounds();$('easyFrom').value=lo.toFixed(3);$('easyTo').value=hi.toFixed(3);
 easyError();easyHint();$('easyBox').showModal();status();preview(true);
}
$('quickManual').onclick=$('easyOpen').onclick=openEasy;
$('easyRaw').addEventListener('input',()=>{easyError();easyHint()});
for(let id of ['easyFrom','easyTo'])$(id).addEventListener('input',()=>{easyRangeChanged=true;easyError();easyHint()});
$('easyPaste').onclick=async()=>{
 let raw=Song.pasteText();
 if(!raw)return easyError('클립보드에 붙여넣을 텍스트가 없거나 20만 자를 넘어요.');
 if($('easyRaw').value.trim()&&!(await ask('입력한 가사를 클립보드 내용으로 바꿀까요?')))return;
 $('easyRaw').value=raw;easyError();easyHint();
};
$('easyLoad').onclick=async()=>{
 if($('easyRaw').value.trim()&&!(await ask('입력한 가사를 현재 자막으로 바꿀까요?')))return;
 $('easyRaw').value=data.cues.map(c=>[c.en,c.ko].filter(Boolean).join('\n')).join('\n\n');
 easyError();easyHint();
};
async function easyCommit(next){
 if(easySaving)return;
 easySaving=true;
 try{
  if(data.cues.length&&!(await ask('기존 자막 '+data.cues.length+'개를 새 가사로 바꿀까요? 적용 후 되돌릴 수 있어요.')))return;
  pauseSong();manualChanged(next);$('easyBox').close();easyRecording=false;
  seekSong(C.clamp(next[0].start+data.offset,0,duration),false);notify('가사 '+next.length+'줄 적용 완료');
 }finally{easySaving=false}
}
$('easyAuto').onclick=async()=>{
 try{
  let rows=easyParse(),next=!easyRangeChanged?M.reuse(rows,data.cues):null;
  if(!next){
   if(!$('easyFrom').value.trim()||!$('easyTo').value.trim())throw Error('시작과 끝 시간을 입력하세요.');
   let [lo,hi]=easyBounds(),from=+$('easyFrom').value,to=+$('easyTo').value;
   if(from<lo||to>hi)throw Error('표시 가능한 음원 범위 안에서 시간을 선택하세요.');
   next=M.plan([],M.estimate(rows,from,to,duration),duration,data.offset).cues;
  }
  easyError();await easyCommit(next);
 }catch(e){easyError(e.message)}
};
$('easyRecord').onclick=()=>{
 try{
  let rows=easyParse(),[lo,hi]=easyBounds();if(hi<=lo)throw Error('표시 가능한 음원 범위가 없어요.');
  easyRows=rows;easyStarts=[];easyRecording=true;easyDragResume=false;
  $('easyConfig').hidden=true;$('easyRecording').hidden=false;easyError();
  seekSong(lo,false);easyStatus();if(audioReady)toggleSong();
 }catch(e){easyError(e.message)}
};
$('easyPlay').onclick=toggleSong;
$('easySeek').addEventListener('pointerdown',()=>{easyDragResume=playing;if(playing)pauseSong()});
$('easySeek').oninput=()=>seekSong(+$('easySeek').value,false);
$('easySeek').onchange=()=>{if(easyDragResume){easyDragResume=false;startSong()}status()};
$('easySeek').addEventListener('pointercancel',()=>{easyDragResume=false;status()});
function easyTapAt(t){
 try{
  let [lo,hi]=easyBounds();
  if(t<lo)throw Error('표시 가능한 음원 위치에서 찍어 주세요.');
  easyStarts=M.addStart(easyStarts,t,easyRows.length,hi);
  easyError();easyStatus();
 }catch(e){easyError(e.message)}
}
$('easyTap').onclick=()=>{try{easyTapAt(manualTime())}catch(e){easyError(e.message)}};
$('easyUndo').onclick=()=>{easyStarts.pop();easyError();easyStatus()};
$('easyFinish').onclick=async()=>{
 try{
  if(!easyStarts.length)return;
  let t=Math.min(manualTime(),easyBounds()[1]);pauseSong();at=t;status();
  let rows=M.timed(easyRows,easyStarts,t,duration);
  let next=M.plan([],rows,duration,data.offset).cues;
  if(easyStarts.length<easyRows.length&&!(await ask('찍은 '+easyStarts.length+'줄만 적용하고 나머지는 건너뛸까요?')))return;
  await easyCommit(next);
 }catch(e){easyError(e.message)}
};
$('easyBack').onclick=async()=>{
 if(easyStarts.length&&!(await ask('찍은 시간을 지우고 가사 입력으로 돌아갈까요?')))return;
 pauseSong();easyRecording=false;easyStarts=[];$('easyConfig').hidden=false;$('easyRecording').hidden=true;easyError();status();
};
async function closeEasy(){
 if(easySaving)return;
 if($('easyRaw').value.trim()&&!(await ask('저장하지 않은 가사 입력을 닫을까요?')))return;
 pauseSong();easyRecording=false;$('easyBox').close();status();preview(true);
}
$('easyClose').onclick=closeEasy;
$('easyBox').addEventListener('cancel',e=>{e.preventDefault();closeEasy()});
$('editTiming').onclick=()=>{let i=editing;$('editBox').close();openManual('single',i)};
$('editDelete').onclick=async()=>{
 let i=editing;if(i<0||!data.cues[i])return;
 if(!(await ask('이 자막을 삭제할까요?')))return;
 manualChanged(data.cues.filter((_,j)=>j!==i));$('editBox').close();notify('자막 삭제 완료');
};
function clockTime(t){
 let ms=Math.max(0,Math.round(t*1000)),m=Math.floor(ms/60000),s=Math.floor(ms/1000)%60;
 return String(m).padStart(2,'0')+':'+String(s).padStart(2,'0')+'.'+String(ms%1000).padStart(3,'0');
}
function setFontName(name){
 $('fontStatus').textContent=name?'사용 중인 폰트 · '+name:'기본 폰트';
 $('defaultFont').disabled=!name;
}
$('pickFont').onclick=()=>{pauseSong();status();Song.pickFont()};
$('defaultFont').onclick=()=>Song.defaultFont();
function setOffset(v){
 data.offset=v;$('offset').value=v;save();list();status();preview(true);
}
document.querySelectorAll('[data-shift]').forEach(b=>b.onclick=()=>setOffset(T.shift(data.offset,+b.dataset.shift)));
$('offsetReset').onclick=()=>setOffset(0);
let timingInitial='';
function timingFields(){return $('timingStart').value+'|'+$('timingEnd').value+'|'+$('linkNext').checked}
function timingError(msg=''){$('timingError').textContent=msg;$('timingError').hidden=!msg}
function timingUpdate(){
 timingCues=null;
 try{
  if(!$('timingStart').value.trim()||!$('timingEnd').value.trim())throw Error('시작과 끝 시간을 입력하세요.');
  timingCues=T.edit(data.cues,timingIndex,+$('timingStart').value,+$('timingEnd').value,duration,data.offset,$('linkNext').checked);
  timingError();$('timingSave').disabled=false;
 }catch(e){timingError(e.message);$('timingSave').disabled=true}
 preview(true);
}
function timingLoad(i,seek=true){
 timingIndex=i;let c=data.cues[i];
 $('timingStart').value=C.clamp(c.start+data.offset,0,duration).toFixed(3);
 $('timingEnd').value=C.clamp(c.end+data.offset,0,duration).toFixed(3);
 $('timingTitle').textContent=(i+1)+' / '+data.cues.length;
 $('timingText').textContent=[c.en,c.ko].filter(Boolean).join('\n');
 $('timingPrev').disabled=i===0;$('timingNext').disabled=i===data.cues.length-1;$('timingUndo').disabled=!timingHistory.length;
 timingInitial=timingFields();
 if(seek)seekSong(C.clamp(c.start+data.offset,0,duration),false);
 timingUpdate();status();
}
function openTiming(i){
 if(!duration||!data.cues.length)return notify('음원과 가사를 먼저 불러오세요');
 pauseSong();timingHistory=[];timingCues=null;$('linkNext').checked=true;
 $('timingBox').showModal();if($('preview').getAttribute('src'))$('timingPreview').src=$('preview').src;
 timingLoad(C.clamp(i,0,data.cues.length-1)); 
}
$('openTiming').onclick=()=>{
 let i=C.at(data.cues,at,data.offset);
 if(i<0)i=data.cues.findIndex(c=>c.start+data.offset>=at);
 openTiming(i<0?Math.max(0,data.cues.length-1):i);
};
function timingCommit(){
 if(!timingCues){timingUpdate();if(!timingCues)return false}
 if(!T.same(data.cues,timingCues)){
  timingHistory.push(data.cues);if(timingHistory.length>50)timingHistory.shift();
  data.cues=timingCues;save();list();
 }
 timingCues=null;return true;
}
$('timingSave').onclick=()=>{
 if(timingCommit()){timingLoad(timingIndex,false);notify('자막 시간 저장 완료')}
};
function timingGo(d){
 let i=timingIndex+d;if(i<0||i>=data.cues.length)return;
 if(!timingCommit())return;
 pauseSong();timingLoad(i);
}
$('timingPrev').onclick=()=>timingGo(-1);$('timingNext').onclick=()=>timingGo(1);
$('timingUndo').onclick=async()=>{
 if(!timingHistory.length)return;
 if(timingFields()!==timingInitial&&!(await ask('현재 입력을 버리고 이전 저장 시간을 되돌릴까요?')))return;
 data.cues=timingHistory.pop();save();list();timingLoad(timingIndex,false);
};
async function closeTiming(){
 if(timingFields()!==timingInitial&&!(await ask('저장하지 않은 시간 변경을 버릴까요?')))return;
 pauseSong();timingCues=null;timingIndex=-1;$('timingBox').close();status();preview(true);
}
$('timingClose').onclick=closeTiming;
$('timingBox').addEventListener('cancel',e=>{e.preventDefault();closeTiming()});
for(let id of ['timingStart','timingEnd','linkNext'])$(id).addEventListener('input',timingUpdate);
function nudgeTime(id,delta){
 let n=Number($(id).value);if(!Number.isFinite(n))return;
 $(id).value=C.clamp(n+delta,0,duration).toFixed(3);timingUpdate();
}
$('startMinus').onclick=()=>nudgeTime('timingStart',-.1);$('startPlus').onclick=()=>nudgeTime('timingStart',.1);
$('endMinus').onclick=()=>nudgeTime('timingEnd',-.1);$('endPlus').onclick=()=>nudgeTime('timingEnd',.1);
$('startHere').onclick=()=>{$('timingStart').value=at.toFixed(3);timingUpdate()};
$('endHere').onclick=()=>{$('timingEnd').value=at.toFixed(3);timingUpdate()};
$('timingView').onclick=()=>{let s=Number($('timingStart').value);if(Number.isFinite(s))seekSong(s,false)};
$('timingPlay').onclick=toggleSong;
let timingDrag=false;
$('timingSeek').addEventListener('pointerdown',()=>{timingDrag=playing;if(playing){pauseSong();status()}});
$('timingSeek').oninput=()=>seekSong(+$('timingSeek').value,playing);
$('timingSeek').onchange=()=>{if(timingDrag){timingDrag=false;seekSong(at,true)}};
$('timingSeek').addEventListener('pointercancel',()=>{timingDrag=false});
for(let k of keys){$(k).addEventListener('input',()=>{syncFields();save();if(k==='offset'){list();status()}if(!['artist','title'].includes(k))preview(true)})}
$('back').onclick=()=>{syncFields();Song.save(JSON.stringify(data));Song.close()};
$('audio').onclick=async()=>{if(duration&&!(await ask('새 음원을 고르면 기존 커버와 자막이 교체돼요. 계속할까요?')))return;pauseSong();Song.pickAudio()};
$('cover').onclick=()=>Song.pickCover();
$('video').onclick=()=>Song.pickVideo();
$('useCover').onclick=()=>Song.backdrop('cover');
$('useVideo').onclick=()=>Song.backdrop('video');
$('useGif').onclick=()=>Song.backdrop('gif');
$('import').onclick=()=>Song.pickSubs();
function search(){if(!duration)return notify('먼저 음원을 선택하세요');if(!data.artist.trim()||!data.title.trim())return notify('아티스트와 곡 제목을 입력하세요');
 syncFields();save();lock(true,'검색');Song.search(data.artist.trim(),data.title.trim());
}
$('search').onclick=search;
function candidate(parent,title,sub,click){
 let box=document.createElement('div');box.className='candidate';let b=document.createElement('button'),label=document.createElement('span'),small=document.createElement('small');
 label.textContent=title;small.textContent=sub;b.append(label,small);b.onclick=click;box.append(b);parent.append(box);
}
function results(r){
 searchResult=r;$('lyricsResults').replaceChildren();$('coverResults').replaceChildren();
 $('searchInfo').textContent=(r.errors||[]).join(' · ')||'검색 완료 · 아래에서 버전을 확인하세요.';
 if(r.coverLoaded)hasCover=true;
 let lr=$('lyricsResults'),cr=$('coverResults');
 (r.lyrics||[]).forEach((x,i)=>{
  let diff=Math.abs((+x.duration||0)-duration);
  candidate(lr,(i+1)+'. '+x.artist+' — '+x.title,(x.album||'앨범 미상')+' · '+time(x.duration)+' · 길이 차 '+diff.toFixed(1)+'초',()=>useLyrics(x,diff));
 });
 (r.covers||[]).forEach(x=>candidate(cr,'커버 · '+(x.title||x.id),x.year||'발매 정보',async()=>{if(hasCover&&!(await ask('현재 커버를 선택한 커버로 바꿀까요?')))return;lock(true,'커버 검색');Song.cover(x.id)}));
 if(!r.lyrics?.length)lr.textContent='시간 표시 가사가 없어요. SRT/LRC를 직접 가져올 수 있어요.';
 if(!r.covers?.length)cr.textContent='커버를 찾지 못했어요. 기기에서 선택하세요.';
 if(!data.cues.length&&r.lyrics?.length){let x=r.lyrics[0],diff=Math.abs((+x.duration||0)-duration);if(diff<=3){try{applyCues(C.parseLrc(x.lrc,duration));notify('가사 자동 적용 · 싱크를 확인하세요')}catch(e){notify(e.message)}}}
 status();preview(true);
}
async function useLyrics(x,diff){
 let msg=diff>3?'음원 길이 차이가 '+diff.toFixed(1)+'초예요. 싱크가 어긋날 수 있어요. 적용할까요?':data.cues.length?'현재 자막을 이 버전으로 교체할까요?':'';
 if(msg&&!(await ask(msg)))return;
 try{applyCues(C.parseLrc(x.lrc,duration));notify('가사 적용 완료')}catch(e){notify(e.message)}
}
$('copyPrompt').onclick=()=>{
 if(!data.cues.length)return notify('가사를 먼저 불러오세요');
 let prompt='아래 원문을 자연스러운 한국어 힙합 자막으로 번역해 줘. 문맥과 슬랭을 살려. 영어 원문 한 줄 아래에 한국어 번역 한 줄을 쓰고, 자막마다 빈 줄을 넣어 줘. 추임새는 영어만 남겨 줘. 영어 원문과 순서, 반복을 그대로 유지해. 설명, 제목, 번호, JSON, 마크다운 없이 가사와 번역만 출력해.\n\n'+data.cues.map(c=>c.en).join('\n\n');
 Song.copy(prompt);
};
function pasteError(msg=''){$('pasteError').textContent=msg;$('pasteError').hidden=!msg}
$('paste').onclick=()=>{if(!duration)return notify('음원을 먼저 선택하세요');$('pasteText').value='';pasteError();$('pasteBox').showModal()};
$('pasteText').addEventListener('input',()=>pasteError());
$('pasteCancel').onclick=()=>$('pasteBox').close();
function applyPasted(ko){
 for(let [i,value] of ko){data.cues[i].ko=value;data.cues[i].translated=true}
 if($('reviewBox').open)$('reviewBox').close();
 $('pasteBox').close();save();list();preview(true);status();notify('번역 적용 완료');
}
let reviewRows=[],reviewShown=0;
function reviewCount(){
 let count=reviewRows.filter(r=>r.index>=0&&r.ko.trim()).length;
 $('reviewCount').textContent='연결 '+count+'개 · 미연결 '+(reviewRows.length-count)+'개';
}
function renderReview(){
 let root=$('reviewList');root.replaceChildren();
 for(let i=0;i<Math.min(reviewShown,reviewRows.length);i++){
  let r=reviewRows[i],row=document.createElement('div');row.className='reviewRow';
  let title=document.createElement('small');title.textContent=(i+1)+'번째 번역 · '+(r.index<0?'미연결':r.reason);
  let pasted=document.createElement('div');pasted.textContent=r.en||'한글만 붙여넣음';pasted.style.overflowWrap='anywhere';
  let label=document.createElement('label');label.textContent='연결할 자막 번호 ';
  let num=document.createElement('input');num.type='number';num.min='1';num.max=String(data.cues.length);num.step='1';num.placeholder='건너뜀';num.value=r.index>=0?String(r.index+1):'';
  let source=document.createElement('div');source.className='reviewSource';
  function showSource(){
   let c=data.cues[r.index];source.textContent=c?C.time(c.start)+' · '+c.en:'연결된 원문 없음';
  }
  num.oninput=()=>{
   let v=Number(num.value);r.index=Number.isInteger(v)&&v>=1&&v<=data.cues.length?v-1:-1;
   title.textContent=(i+1)+'번째 번역 · '+(r.index<0?'미연결':'직접 연결');showSource();reviewCount();reviewError();
  };
  let ko=document.createElement('textarea');ko.maxLength=1000;ko.value=r.ko;ko.oninput=()=>{r.ko=ko.value;reviewCount();reviewError()};
  label.append(num);row.append(title,pasted,label,source,ko);root.append(row);showSource();
 }
 $('reviewMore').hidden=reviewShown>=reviewRows.length;reviewCount();
}
function reviewError(msg=''){$('reviewError').textContent=msg;$('reviewError').hidden=!msg}
function openReview(rows){
 reviewRows=rows;reviewShown=35;$('reviewAdlibs').checked=true;reviewError();renderReview();$('reviewBox').showModal();
}
$('reviewMore').onclick=()=>{reviewShown+=35;renderReview()};
$('reviewCancel').onclick=()=>$('reviewBox').close();
$('reviewApply').onclick=()=>{
 let values=new Map();
 for(let r of reviewRows){
  if(r.index<0||!r.ko.trim())continue;
  if(r.index>=data.cues.length||values.has(r.index))return reviewError('같은 자막 번호가 여러 번 연결됐어요. 번호를 확인하세요.');
  values.set(r.index,r.ko.trim());
 }
 if(!values.size)return reviewError('적용할 번역에 자막 번호를 연결하세요.');
 if($('reviewAdlibs').checked)data.cues.forEach((c,i)=>{if(!c.ko&&!values.has(i)&&C.isAdlib(c.en)){c.translated=true}});
 applyPasted(values);
};
let pairProposal=null,pairDraft=null,pairShown=35,pairsUndo=null;
function clearPairUndo(){pairsUndo=null;$('undoPairs').hidden=true}
function pairMessage(msg=''){$('pairError').textContent=msg;$('pairError').hidden=!msg}
function commitPairs(draft){
 pairsUndo={before:data.cues.map(c=>({...c})),after:JSON.stringify(draft)};
 data.cues=draft;$('undoPairs').hidden=false;
 if($('pairBox').open)$('pairBox').close();
 $('pasteBox').close();save();list();status();preview(true);notify('영어·한글 가사 '+pairProposal.rows.length+'개 적용 완료');
}
$('undoPairs').onclick=()=>{
 if(!pairsUndo)return;
 if(JSON.stringify(data.cues)!==pairsUndo.after)return notify('이후 자막을 수정해서 자동 되돌리기를 할 수 없어요.');
 data.cues=pairsUndo.before;clearPairUndo();save();list();status();preview(true);notify('가사 붙여넣기를 되돌렸어요.');
};
function pairRange(){return [Number($('pairFrom').value)-1,Number($('pairTo').value)-1]}
function updatePairPreview(){
 let mode=$('pairMode').value,mapped=mode==='mapped',audio=mode==='audio',[from,to]=pairRange();
 $('pairFrom').disabled=mapped;$('pairTo').disabled=mapped;pairDraft=null;
 try{
  if(audio){
   if(!$('pairFrom').value.trim()||!$('pairTo').value.trim())throw Error('시작과 끝 초를 입력하세요.');
   pairDraft=LyricsPairs.buildAudio(pairProposal,+$('pairFrom').value,+$('pairTo').value,duration);
  }else pairDraft=mapped?LyricsPairs.buildMapped(data.cues,pairProposal,duration):LyricsPairs.build(data.cues,pairProposal,from,to,duration);
  pairMessage();$('pairApply').disabled=false;
 }catch(e){pairMessage(e.message);$('pairApply').disabled=true}
 let rows=pairProposal.rows,root=$('pairList');root.replaceChildren();
 $('pairCount').textContent='붙여넣은 가사 '+rows.length+'개 · '+(audio?'음원 길이 기준 추정':mapped?'기존 시간 연결':'선택 범위 시간 배치');
 if(pairDraft)for(let i=0;i<Math.min(pairShown,rows.length);i++){
  let r=rows[i],c=pairDraft[audio?i:mapped?r.index:from+i],el=document.createElement('div');el.className='pairRow';
  el.textContent=C.time(c.start+data.offset)+' · '+r.en+(r.ko?'\n'+r.ko:'');root.append(el);
 }
 $('pairMore').hidden=!pairDraft||pairShown>=rows.length;
}
function openPairs(p){
 pairProposal=p;pairShown=35;
 let audio=p.mode==='audio';
 $('pairFrom').min=$('pairTo').min=audio?'0':'1';$('pairFrom').max=$('pairTo').max=String(audio?duration:data.cues.length);
 $('pairFrom').step=$('pairTo').step=audio?'.01':'1';
 $('pairFrom').value=audio?'0':p.from+1;$('pairTo').value=audio?String(duration):p.to+1;
 $('pairFromLabel').textContent=audio?'시작 초':'시작 자막 번호';$('pairToLabel').textContent=audio?'끝 초':'끝 자막 번호';
 $('pairHelp').textContent=audio?'시간 표시 가사가 없어 음원 길이와 영어 단어 수로 시간을 추정해요. 인트로와 아웃트로를 제외한 범위를 조절하고 적용 후 싱크를 확인하세요.':'붙여넣은 영어와 한글을 모두 사용해요. 기존 시간에 연결하거나 선택 범위 안에서 시간을 나눌 수 있어요.';
 $('pairMode').options[0].disabled=audio||!p.mapped;$('pairMode').options[1].disabled=audio;
 $('pairMode').options[2].disabled=!audio;$('pairMode').value=p.mode;$('pairMode').disabled=audio;
 updatePairPreview();$('pairBox').showModal();
}
for(let id of ['pairMode','pairFrom','pairTo'])$(id).addEventListener('input',()=>{pairShown=35;updatePairPreview()});
$('pairMore').onclick=()=>{pairShown+=35;updatePairPreview()};
$('pairCancel').onclick=()=>$('pairBox').close();
$('pairApply').onclick=()=>{if(pairDraft)commitPairs(pairDraft)};
$('pasteApply').onclick=()=>{
 let raw=$('pasteText').value;
 try{
  let p=LyricsPairs.propose(raw,data.cues);
  if(p){
   pairProposal=p;
   if(p.direct){
    let draft=p.mode==='mapped'?LyricsPairs.buildMapped(data.cues,p,duration):LyricsPairs.build(data.cues,p,p.from,p.to,duration);
    commitPairs(draft);
   }else openPairs(p);
   return;
  }
 }catch(e){pasteError(e.message);return}
 try{let ko=C.pasteTranslations(raw,data.cues);applyPasted(ko.map((v,i)=>[i,v]))}
 catch(original){
  try{openReview(LyricsAlign.plan(raw,data.cues))}
  catch(e){pasteError(/JSON/.test(e.message)?original.message:e.message)}
 }
};
$('translate').onclick=async()=>{
 let key=$('apiKey').value.trim();if(!data.cues.length)return notify('가사를 먼저 불러오세요');if(!key)return notify('API 키를 입력하세요');
 if(!(await ask('가사 텍스트를 OpenAI에 전송해요. API 사용료가 발생할 수 있어요. 진행할까요?')))return;
 $('apiKey').value='';lock(true,'번역');Song.translate(key,data.artist,data.title,JSON.stringify(data.cues));
};
$('saveSrt').onclick=()=>{if(!data.cues.length)return notify('자막이 없어요');let text=C.srt(data.cues,data,duration);Song.saveSubs(text,(data.title||'Jogic')+'.srt')};
$('render').onclick=async()=>{
 syncFields();if(!duration||(!hasCover&&!(hasVideo&&backdrop==='video')&&!(hasGif&&backdrop==='gif')))return notify('음원과 커버 또는 배경 영상이 필요해요');
 if(!data.cues.length||(!data.english&&!data.korean))return notify('자막과 표시할 언어를 선택하세요');
 if(data.korean&&data.cues.some(c=>c.en&&!c.ko&&!c.translated))return notify('한글이 없는 자막을 번역하거나 한글 표시를 꺼 주세요');
 if(!audioReady){lock(true,'음원 싱크 준비');Song.prepareAudio();return}
 if(!(await ask('현재 설정으로 MP4를 만들까요?')))return;
 pauseSong();save();lock(true,'영상 출력');Song.render(JSON.stringify(spec()));
};
$('cancel').onclick=()=>Song.cancel();
function pauseSong(){Song.pause();playing=false;playPending=null}
function startSong(){playing=true;let id=Song.play(Math.round(at*1000));playPending={id,at:performance.now()}}
function toggleSong(){
 if(!duration||busy)return;
 if(!audioReady){lock(true,'음원 싱크 준비');Song.prepareAudio();return}
 if(playing){pauseSong();status()}
 else{if(at>=duration-.1)at=0;startSong();status()}
}
function seekSong(t,resume=playing){
 if(playing)pauseSong();
 at=C.clamp(t,0,duration);
 if(resume&&!busy)startSong();
 status();preview(true);
}
$('play').onclick=toggleSong;
let dragPlaying=false;
$('seek').addEventListener('pointerdown',()=>{dragPlaying=playing;if(playing){pauseSong()}});
$('seek').oninput=()=>{at=+$('seek').value;status();preview()};
$('seek').onchange=()=>{if(dragPlaying){dragPlaying=false;startSong()}status();preview(true)};
$('seek').addEventListener('pointercancel',()=>{dragPlaying=false});
let lastStatus=0;
function playbackTick(now){
 if(playing){
  let parts=Song.clock().split(','),next=C.clamp((+parts[0]||0)/1000,0,duration);
  if(playPending!==null&&(parts[2]!==String(playPending.id)||parts[1]!=='1')){
   if(now-playPending.at<10000){requestAnimationFrame(playbackTick);return}
   playing=false;playPending=null;status();notify('재생을 시작하지 못했어요.');
  }else if(parts[1]!=='1'){
   playing=false;at=next;status();preview(true);
  }else{playPending=null;at=next;if(now-lastStatus>=100){status();lastStatus=now}preview()}
 }
 requestAnimationFrame(playbackTick);
}
requestAnimationFrame(playbackTick);
function songEvent(type,raw){
 let o;try{o=JSON.parse(raw)}catch{return}
 if(type==='working'){lock(true,o.message);return}
 if(type==='idle'){lock(false);if(pendingSearch){pendingSearch=false;setTimeout(search,250)}return}
 if(type==='error'){if(playPending!==null)pauseSong();notify(o.message);status();return}
 if(type==='audioReady'){audioReady=true;duration=o.duration/1000;status();preview(true);return}
 if(type==='audio'){
  audioReady=true;duration=o.duration/1000;audioName=o.name;setBackdropState(JSON.parse(Song.state()));clearPairUndo();data.cues=[];searchResult=null;shown=40;
  let stem=o.name.replace(/\.[^.]+$/,''),parts=stem.split(/\s+[-–—]\s+/);
  data.artist=o.artist|| (parts.length>1?parts[0]:'');data.title=o.title||(parts.length>1?parts.slice(1).join(' - '):stem);
  at=0;playing=false;setFields();list();save();status();preview(true);
  $('lyricsResults').replaceChildren();$('coverResults').replaceChildren();$('searchInfo').textContent='';
  pendingSearch=!!(data.artist&&data.title);notify('음원 가져오기 완료');return;
 }
 if(type==='search'){results(o);return}
 if(type==='backdrop'){setBackdropState(o);notify(o.backdrop==='video'?'배경 영상 적용 완료':o.backdrop==='gif'?'GIF 커버 적용 완료':'커버 적용 완료');return}
 if(type==='cover'){hasCover=true;status();preview(true);notify(o.message);return}
 if(type==='font'){setFontName(o.name);preview(true);notify(o.name?'폰트 적용 완료':'기본 폰트 적용 완료');return}
 if(type==='subfile'){try{let rows=C.parse(o.text,duration);if(!rows.length)throw Error('시간 표시 자막을 찾지 못했어요');if(data.cues.length){ask('기존 자막을 가져온 파일로 바꿀까요?').then(ok=>{if(ok){try{applyCues(rows)}catch(e){notify(e.message)}}})}else applyCues(rows)}catch(e){notify(e.message)}return}
 if(type==='translation'){try{let ko=C.translations(JSON.stringify({translations:o.rows}),data.cues);data.cues.forEach((c,i)=>{c.ko=ko[i];c.translated=true});save();list();status();preview(true);notify('자동 번역 완료 · 검수를 권장해요')}catch(e){notify(e.message)}return}
 if(type==='progress'){$('progress').value=o.value;$('jobText').textContent='영상 출력 '+o.value+'%';$('cancel').hidden=false;return}
 if(type==='rendered'||type==='saved'||type==='copied')notify(o.message);
}
try{
 let state=JSON.parse(Song.state());duration=(state.duration||0)/1000;audioReady=!!state.audioReady;audioName=state.name||'';hasCover=!!state.cover;
 setFontName(state.fontName||'');
 setBackdropState(state);
 if(state.draft){let old=JSON.parse(state.draft);data={...defaults,...old,cues:Array.isArray(old.cues)?old.cues:[]}}
 if(!duration)data.cues=[];else data.cues=normalize(data.cues);
 setFields();list();status();preview(true);
 if(duration&&!audioReady){lock(true,'음원 싱크 준비');Song.prepareAudio()}
}catch(e){setFields();status();notify('저장된 설정을 읽지 못했어요')}
