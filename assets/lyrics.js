'use strict';
const $=id=>document.getElementById(id),C=LyricsCore;
const defaults={artist:'',title:'',mode:'soft',offset:0,english:true,korean:true,italic:true,color:'#ffd632',size:.038,margin:.055,opacity:.5,resolution:'720',fps:'15',cues:[]};
let data={...defaults,cues:[]},duration=0,audioName='',hasCover=false,busy=false,playing=false,at=0,active=-999,saveTimer,previewTimer,noticeTimer,searchResult=null,shown=40,editing=-1,pendingSearch=false,answer=null;
const keys=['artist','title','mode','offset','english','korean','italic','color','size','margin','opacity','resolution','fps'];
function notify(msg){if(!msg)return;$('notice').textContent=msg;$('notice').hidden=false;clearTimeout(noticeTimer);noticeTimer=setTimeout(()=>$('notice').hidden=true,4200)}
function ask(msg){return new Promise(resolve=>{answer=resolve;$('askText').textContent=msg;$('askBox').showModal()})}
function finishAsk(v){$('askBox').close();let f=answer;answer=null;if(f)f(v)}
$('askNo').onclick=()=>finishAsk(false);$('askYes').onclick=()=>finishAsk(true);$('askBox').addEventListener('cancel',()=>{let f=answer;answer=null;if(f)f(false)});
function val(k){let el=$(k);return el.type==='checkbox'?el.checked:el.type==='number'||el.type==='range'?+el.value:el.value}
function setFields(){for(let k of keys){let el=$(k);if(el.type==='checkbox')el.checked=!!data[k];else el.value=data[k]}}
function syncFields(){for(let k of keys)data[k]=val(k);data.offset=C.clamp(Number(data.offset)||0,-30,30)}
function save(){clearTimeout(saveTimer);saveTimer=setTimeout(()=>Song.save(JSON.stringify(data)),350)}
function time(t){let m=Math.floor(Math.max(0,t)/60),s=Math.floor(Math.max(0,t)%60);return String(m).padStart(2,'0')+':'+String(s).padStart(2,'0')}
function spec(){let h=+data.resolution;return {...data,width:h===1080?1920:1280,height:h,fps:+data.fps}}
function preview(force=false){
 let idx=C.at(data.cues,at,data.offset);if(!force&&idx===active)return;active=idx;
 clearTimeout(previewTimer);previewTimer=setTimeout(()=>{try{
  let jpg=Song.preview(JSON.stringify(spec()),Math.round(at*1000));if(jpg)$('preview').src='data:image/jpeg;base64,'+jpg;
 }catch(e){notify('미리보기 실패')}},50);
}
function status(){ $('audioName').textContent=duration?audioName+' · '+time(duration):'아직 선택한 음원이 없어요.';
 $('coverStatus').textContent=hasCover?'커버 적용됨':'커버 없음 · 검색하거나 기기에서 선택하세요.';
 $('cueCount').textContent=data.cues.length?data.cues.length+'개 자막 · 한글 '+data.cues.filter(c=>c.ko.trim()).length+'개':'자막 없음';
 $('seek').max=Math.max(1,duration);$('seek').value=at;$('clock').textContent=time(at)+' / '+time(duration);
 $('play').textContent=playing?'Ⅱ':'▶';$('play').disabled=busy||!duration;
}
function lock(b,label='처리 중'){busy=b;$('controls').disabled=b;$('job').hidden=!b;$('jobText').textContent=label;$('progress').value=0;$('cancel').hidden=label!=='영상 출력';status()}
function normalize(rows){
 if(rows.length>1000)throw Error('자막은 1000개까지 지원해요');
 rows=rows.filter(c=>Number.isFinite(c.start)&&Number.isFinite(c.end)&&c.end>c.start&&(c.en||c.ko)).map(c=>({start:Math.max(0,c.start),end:Math.min(duration||Infinity,c.end),en:String(c.en||'').slice(0,1000),ko:String(c.ko||'').slice(0,1000),translated:!!c.translated||!!c.ko})).filter(c=>c.end>c.start).sort((a,b)=>a.start-b.start);
 let out=[];for(let c of rows){let prev=out.at(-1);if(prev&&Math.abs(c.start-prev.start)<.0005){prev.en=[prev.en,c.en].filter(Boolean).join(' / ').slice(0,1000);prev.ko=[prev.ko,c.ko].filter(Boolean).join(' / ').slice(0,1000);prev.translated=prev.translated||c.translated;prev.end=Math.max(prev.end,c.end)}else out.push(c)}
 out.forEach((c,i)=>{if(i+1<out.length)c.end=Math.min(c.end,out[i+1].start)});return out.filter(c=>c.end>c.start);
}
function applyCues(rows){let n=normalize(rows);if(!n.length)throw Error('읽을 수 있는 시간 표시 자막이 없어요');data.cues=n;shown=40;at=0;active=-999;save();list();status();preview(true)}
function list(){
 let root=$('cueList');root.replaceChildren();
 data.cues.slice(0,shown).forEach((c,i)=>{
  let div=document.createElement('div');div.className='cue';let b=document.createElement('button');
  let small=document.createElement('small');small.textContent=(i+1)+' · '+c.start.toFixed(2)+'–'+c.end.toFixed(2)+'초';
  let text=document.createElement('div');text.textContent=[c.en,c.ko||(c.translated?'':'번역 없음')].filter(Boolean).join('\n');text.style.whiteSpace='pre-wrap';
  b.append(small,text);b.onclick=()=>edit(i);div.append(b);root.append(div);
 });$('more').hidden=shown>=data.cues.length;
}
$('more').onclick=()=>{shown+=40;list()};
function edit(i){let c=data.cues[i];editing=i;$('editStart').value=c.start.toFixed(2);$('editEnd').value=c.end.toFixed(2);$('editEn').value=c.en;$('editKo').value=c.ko;Song.pause();playing=false;at=C.clamp(c.start+data.offset,0,duration);status();preview(true);$('editBox').showModal()}
$('editCancel').onclick=()=>$('editBox').close();
$('editSave').onclick=()=>{
 let start=+$('editStart').value,end=+$('editEnd').value,prev=data.cues[editing-1],next=data.cues[editing+1];
 if(editing<0||!Number.isFinite(start)||!Number.isFinite(end)||start<0||end<=start||end>duration||(prev&&start<prev.end)||(next&&end>next.start))return notify('앞뒤 자막과 겹치지 않는 시간을 입력하세요');
 Object.assign(data.cues[editing],{start,end,en:$('editEn').value.trim(),ko:$('editKo').value.trim(),translated:true});
 $('editBox').close();at=C.clamp(start+data.offset,0,duration);save();list();status();preview(true);
};
for(let k of keys){$(k).addEventListener('input',()=>{syncFields();save();if(!['artist','title','resolution','fps'].includes(k))preview(true)})}
$('back').onclick=()=>{syncFields();Song.save(JSON.stringify(data));Song.close()};
$('audio').onclick=async()=>{if(duration&&!(await ask('새 음원을 고르면 기존 커버와 자막이 교체돼요. 계속할까요?')))return;Song.pause();playing=false;Song.pickAudio()};
$('cover').onclick=()=>Song.pickCover();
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
 let rows=data.cues.map((c,i)=>({id:i,en:c.en}));
 let prompt='아래 곡 가사를 자연스러운 한국어 힙합 자막으로 번역해 줘. 문맥과 슬랭을 살리고 각 id를 그대로 유지해. 추임새는 ko를 빈 문자열로 둬. 설명이나 마크다운 없이 {"translations":[{"id":0,"ko":"번역"}]} 형식의 JSON만 반환해.\n'+data.artist+' - '+data.title+'\n'+JSON.stringify(rows);
 Song.copy(prompt);
};
function pasteError(msg=''){$('pasteError').textContent=msg;$('pasteError').hidden=!msg}
$('paste').onclick=()=>{if(!data.cues.length)return notify('가사를 먼저 불러오세요');$('pasteText').value='';pasteError();$('pasteBox').showModal()};
$('pasteText').addEventListener('input',()=>pasteError());
$('pasteCancel').onclick=()=>$('pasteBox').close();
$('pasteApply').onclick=()=>{try{let ko=C.translations($('pasteText').value,data.cues);data.cues.forEach((c,i)=>{c.ko=ko[i];c.translated=true});$('pasteBox').close();save();list();preview(true);status();notify('번역 적용 완료')}catch(e){pasteError(e.message)}};
$('translate').onclick=async()=>{
 let key=$('apiKey').value.trim();if(!data.cues.length)return notify('가사를 먼저 불러오세요');if(!key)return notify('API 키를 입력하세요');
 if(!(await ask('가사 텍스트를 OpenAI에 전송해요. API 사용료가 발생할 수 있어요. 진행할까요?')))return;
 $('apiKey').value='';lock(true,'번역');Song.translate(key,data.artist,data.title,JSON.stringify(data.cues));
};
$('saveSrt').onclick=()=>{if(!data.cues.length)return notify('자막이 없어요');let text=C.srt(data.cues,data,duration);Song.saveSubs(text,(data.title||'Jogic')+'.srt')};
$('render').onclick=async()=>{
 syncFields();if(!duration||!hasCover)return notify('음원과 커버가 필요해요');
 if(!data.cues.length||(!data.english&&!data.korean))return notify('자막과 표시할 언어를 선택하세요');
 if(data.korean&&data.cues.some(c=>c.en&&!c.ko&&!c.translated))return notify('한글이 없는 자막을 번역하거나 한글 표시를 꺼 주세요');
 if(!(await ask('현재 설정으로 MP4를 만들까요?')))return;
 Song.pause();playing=false;save();lock(true,'영상 출력');Song.render(JSON.stringify(spec()));
};
$('cancel').onclick=()=>Song.cancel();
$('play').onclick=()=>{if(!duration||busy)return;if(playing){Song.pause();playing=false;status()}else{if(at>=duration-.1)at=0;playing=true;Song.play(Math.round(at*1000));status()}};
let dragPlaying=false;
$('seek').addEventListener('pointerdown',()=>{dragPlaying=playing;if(playing){Song.pause();playing=false}});
$('seek').oninput=()=>{at=+$('seek').value;status();preview()};
$('seek').onchange=()=>{if(dragPlaying){dragPlaying=false;playing=true;Song.play(Math.round(at*1000))}status();preview(true)};
$('seek').addEventListener('pointercancel',()=>{dragPlaying=false});
setInterval(()=>{if(!playing)return;let parts=Song.clock().split(',');at=C.clamp((+parts[0]||0)/1000,0,duration);if(parts[1]!=='1'){playing=false}status();preview()},150);
function songEvent(type,raw){
 let o;try{o=JSON.parse(raw)}catch{return}
 if(type==='working'){lock(true,o.message);return}
 if(type==='idle'){lock(false);if(pendingSearch){pendingSearch=false;setTimeout(search,250)}return}
 if(type==='error'){notify(o.message);return}
 if(type==='audio'){
  duration=o.duration/1000;audioName=o.name;hasCover=JSON.parse(Song.state()).cover;data.cues=[];searchResult=null;shown=40;
  let stem=o.name.replace(/\.[^.]+$/,''),parts=stem.split(/\s+[-–—]\s+/);
  data.artist=o.artist|| (parts.length>1?parts[0]:'');data.title=o.title||(parts.length>1?parts.slice(1).join(' - '):stem);
  at=0;playing=false;setFields();list();save();status();preview(true);
  $('lyricsResults').replaceChildren();$('coverResults').replaceChildren();$('searchInfo').textContent='';
  pendingSearch=!!(data.artist&&data.title);notify('음원 가져오기 완료');return;
 }
 if(type==='search'){results(o);return}
 if(type==='cover'){hasCover=true;status();preview(true);notify(o.message);return}
 if(type==='subfile'){try{let rows=C.parse(o.text,duration);if(!rows.length)throw Error('시간 표시 자막을 찾지 못했어요');if(data.cues.length){ask('기존 자막을 가져온 파일로 바꿀까요?').then(ok=>{if(ok){try{applyCues(rows)}catch(e){notify(e.message)}}})}else applyCues(rows)}catch(e){notify(e.message)}return}
 if(type==='translation'){try{let ko=C.translations(JSON.stringify({translations:o.rows}),data.cues);data.cues.forEach((c,i)=>{c.ko=ko[i];c.translated=true});save();list();status();preview(true);notify('자동 번역 완료 · 검수를 권장해요')}catch(e){notify(e.message)}return}
 if(type==='progress'){$('progress').value=o.value;$('jobText').textContent='영상 출력 '+o.value+'%';$('cancel').hidden=false;return}
 if(type==='rendered'||type==='saved'||type==='copied')notify(o.message);
}
try{
 let state=JSON.parse(Song.state());duration=(state.duration||0)/1000;audioName=state.name||'';hasCover=!!state.cover;
 if(state.draft){let old=JSON.parse(state.draft);data={...defaults,...old,cues:Array.isArray(old.cues)?old.cues:[]}}
 if(!duration)data.cues=[];else data.cues=normalize(data.cues);
 setFields();list();status();preview(true);
}catch(e){setFields();status();notify('저장된 설정을 읽지 못했어요')}
