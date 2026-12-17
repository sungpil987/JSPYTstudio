const $=id=>document.getElementById(id),phone=window.Phone
let p,key,s=0,tab=0,timer,serial=0,running=false,playing=false,clock,note,queue,ratio,full=true,dirty=false
const scene=()=>p.scenes[s],esc=x=>String(x).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const types=['제목','사진','비교 그래프','핵심 문장','목록','사진 전체','다큐 · 영상과 자막'],tabsList=['장면','스타일','더빙','쇼츠','프로젝트','자료·챕터','음악','제작·출력','업로드']
function toast(m){$('toast').textContent=m;$('toast').hidden=false;clearTimeout(note);note=setTimeout(()=>$('toast').hidden=true,3600)}
// Keep punctuation with its sentence, including Korean text without spaces.
function split(t){
 let text=String(t||'').replace(/\r\n?/g,'\n').trim(),out=[],start=0;
 let endings=/[.!?。！？]+["'”’」』)\]]*|\n+/gu,m;
 while((m=endings.exec(text))){
  let at=m.index,mark=m[0],next=text.slice(endings.lastIndex),before=text.slice(start,at);
  if(mark==='.'){
   let prev=text[at-1]||'',after=text[at+1]||'';
   if(/\d/.test(prev)&&/\d/.test(after))continue;
   if(/[A-Za-z]/.test(prev)&&/[a-z0-9]/.test(after))continue;
   if(/(?:\b(?:Mr|Mrs|Ms|Dr|Prof|St|vs|etc)|\b[A-Z])$/i.test(before)&&/^\s+[A-Za-z]/.test(next))continue;
  }
  let end=endings.lastIndex,part=text.slice(start,end).trim();
  if(mark[0]==='\n')part=before.trim();
  if(part)out.push(part);
  start=end;
 }
 let rest=text.slice(start).trim();if(rest)out.push(rest);
 return out;
}
function fromText(){
 let a=split(scriptText.value);if(!a.length)return toast('대본을 입력하세요')
 let title=newTitle.value.trim()||a[0].slice(0,22)
 start({title,scenes:a.map((caption,i)=>({type:i?3:0,caption,title:i?caption.slice(0,32):title}))});scriptBox.close()
}
function clean(o){
 const str=(v,n=160)=>typeof v==='string'?v.slice(0,n):''
 let a=o.scenes||[{}];if(!Array.isArray(a)||!a.length||a.length>400)throw Error('장면은 1~400개까지 가능해요')
 return {aiTaggedOnly:o.aiTaggedOnly===true,subtitleSentences:o.subtitleSentences!==false,autoDuration:o.autoDuration!==false,neuralVoice:/^[MF][1-5]$/.test(o.neuralVoice)?o.neuralVoice:'M2',neuralSpeed:Math.max(.7,Math.min(1.3,+o.neuralSpeed||.95)),neuralQuality:[4,8,12].includes(+o.neuralQuality)?+o.neuralQuality:8,neuralGap:Math.max(0,Math.min(1,Number.isFinite(+o.neuralGap)?+o.neuralGap:.2)),neuralMode:o.neuralMode===true,remoteAssets:cleanRemoteAssets(o.remoteAssets),searchFallback:o.searchFallback!==false,searchHints:cleanSearchHints(o.searchHints),fontData:validFontData(o.fontData),fontName:str(o.fontName,160),fontWeight:[400,500,600,700,900].includes(+o.fontWeight)?+o.fontWeight:400,uploadTitle:str(o.uploadTitle,100),uploadDescription:str(o.uploadDescription,5000),hashtags:str(o.hashtags,500),thumbnailText:str(o.thumbnailText,120),thumbnailPrompt:str(o.thumbnailPrompt,1000),fps:[15,20,30,60].includes(+o.fps)?+o.fps:30,livePreview:o.livePreview!==false,previewQuality:['low','balanced','high'].includes(o.previewQuality)?o.previewQuality:'balanced',series:str(o.series,80),musicId:validAudio(o.musicId),musicName:str(o.musicName,120),musicVolume:Math.max(0,Math.min(1,Number.isFinite(+o.musicVolume)?+o.musicVolume:.12)),musicLoop:o.musicLoop!==false,size:Math.min(1.45,Math.max(.65,+o.size||1)),lift:Math.max(0,Math.min(.4,+o.lift||0)),dim:Math.max(0,Math.min(.65,+o.dim||0)),italic:o.italic===true,badge:o.badge===true,tint:/^#[a-f0-9]{6}$/i.test(o.tint)?o.tint:'#bdefff',title:str(o.title,70)||'새 프로젝트',brand:str(o.brand,28)||'미지각',color:/^#[a-f0-9]{6}$/i.test(o.color)?o.color:'#ffab52',voice:str(o.voice),speed:Math.min(1.5,Math.max(.6,+o.speed||1)),pitch:Math.min(1.4,Math.max(.7,+o.pitch||1)),audio:o.audio!==false,images:{},scenes:a.map((c,i)=>{
 let img=c.image||o.images?.[c.photo]
 let line=str(c.caption,300)
 const duration=Math.max(0,+c.duration||0),start=Math.min(Math.max(0,+c.start||0),Math.max(0,duration-.1))
 const clipLength=Math.max(.1,Math.min(Math.max(.1,duration-start),+c.clipLength||Math.max(.1,duration-start)))
 return {motion:['in','out','left','right'].includes(c.motion)?c.motion:'none',motionAmount:Math.min(.35,Math.max(.03,+c.motionAmount||.10)),transition:['fade','dissolve'].includes(c.transition)?c.transition:'cut',transitionSeconds:Math.min(2,Math.max(.2,+c.transitionSeconds||.6)),loopMode:c.loopMode==='hold'?'hold':'auto',repeat:c.loopMode!=='hold',continuous:c.continuous===true,voiceStart:Math.max(0,+c.voiceStart||0),voiceEnd:Math.max(0,+c.voiceEnd||0),voiceGain:Math.max(0,Math.min(2,Number.isFinite(+c.voiceGain)?+c.voiceGain:1)),bgId:validAudio(c.bgId),bgName:str(c.bgName,120),bgVolume:Math.max(0,Math.min(1,Number.isFinite(+c.bgVolume)?+c.bgVolume:.12)),fxId:validAudio(c.fxId),fxName:str(c.fxName,120),fxVolume:Math.max(0,Math.min(1,Number.isFinite(+c.fxVolume)?+c.fxVolume:.4)),fxOffset:Math.max(0,Math.min(120,+c.fxOffset||0)),chapter:str(c.chapter,100),visualGroup:Math.max(0,Math.min(400,Math.floor(+c.visualGroup||0))),asset:str(c.asset,500),source:str(c.source,500),mediaCredit:str(c.mediaCredit,1800),mediaReview:c.mediaReview===true,mediaIllustration:c.mediaIllustration===true,mediaFallback:c.mediaFallback===true,searchHint:str(c.searchHint,160),aiPrompt:str(c.aiPrompt,1200),aiImagePrompt:str(c.aiImagePrompt,1000),blank:c.blank===true,audioId:validAudio(c.audioId),audioName:str(c.audioName,120),audioSeconds:Math.max(0,+c.audioSeconds||0),follow:c.follow===true,clip:/^[a-f0-9-]{36}$/.test(c.clip)?c.clip:'',start,duration,clipLength,take:typeof c.take==='string'&&/^UklGR[a-zA-Z0-9+/=]+$/.test(c.take)?c.take:'',type:types[+c.type]?+c.type:6,title:str(c.title,80),accent:str(c.accent,40),tag:str(c.tag,60),details:str(c.details,500),caption:line,say:str(c.say,1600),seconds:Math.max(c.continuous?.2:1,Math.min(120,+c.seconds||Math.max(3,Math.ceil(line.length/6)))),short:c.short!==false,image:typeof img==='string'&&/^data:image\/(jpeg|png|webp);base64,/.test(img)?img:'',zoom:Math.min(3,Math.max(1,+c.zoom||1)),x:Math.max(0,Math.min(1,+(c.x??.5))),y:Math.max(0,Math.min(1,+(c.y??.5)))}
 })}
}
function packed(){
 let images={},seen=new Map(),scenes=p.scenes.map(({image,...a})=>{if(image){if(!seen.has(image))seen.set(image,'p'+seen.size);a.photo=seen.get(image);images[a.photo]=image}return a})
 return JSON.stringify({...p,images,scenes})
}
function start(o,id){try{if(productionBusy)return toast('파일 처리 중입니다');cancelProduction();let x=clean(o);p=x;key=id||String(Date.now());tab=s=0;resetPlayer();home.hidden=true;editor.hidden=false;dirty=!id;resetTiming();refresh();persist();if(!id&&(p.remoteAssets.length||p.scenes.some(x=>x.type===6&&!x.blank&&!x.clip&&!x.image))){tab=7;refresh()}}catch(e){toast(e.message)}}
function persist(){
 clearTimeout(timer);if(!p||!dirty)return
 try{let str=packed();if(str.length>60000000||!phone.save(key,str))throw Error();dirty=false;$('status').textContent='저장됨 · '+p.scenes.length+'장면'}catch(e){$('status').textContent='저장 실패';toast('사진 용량이나 저장 공간을 확인하세요')}
}
function change(){resetTiming();dirty=true;$('status').textContent='저장 중';clearTimeout(timer);timer=setTimeout(persist,600);preview()}
function library(){
 recent.innerHTML=''
 for(let id of JSON.parse(phone.list()).sort().reverse()){
  try{let x=JSON.parse(phone.read(id));recent.insertAdjacentHTML('beforeend','<div class="row card"><button class="grow ghost" style="flex:5;text-align:left" onclick="start(JSON.parse(phone.read(\''+id+'\')),\''+id+'\')">'+esc(x.title)+'<br><small>'+x.scenes.length+'장면</small></button><button class="ghost danger" onclick="if(confirm(\'프로젝트를 삭제할까요?\')){phone.remove(\''+id+'\');library()}">삭제</button></div>')}catch{}
 }
 if(!recent.children.length)recent.innerHTML='<p class="dim">작업한 프로젝트가 여기에 자동 저장돼요.</p>'
}
function goHome(){if(document.body.classList.contains('preview-full')){toggleFullscreen(false);return}if(productionBusy)return toast('파일 처리 중입니다');stopPlay();persist();if(dirty&&!confirm('저장되지 않은 변경 사항이 있어요. 나갈까요?'))return;p=null;editor.hidden=true;home.hidden=false;library()}
function goBack(){if(document.body.classList.contains('preview-full')){toggleFullscreen(false);return}if(neuralJob){return toast('AI 더빙 창에서 중단할 수 있어요')}if(autoJob){return toast('자동 수집 창에서 취소할 수 있어요')}if(productionBusy)return toast('자료 처리 중입니다');if(micItem){phone.endRecord();return}if(running)return;let d=document.querySelector('dialog[open]');if(d)d.close();else if(p)goHome();else phone.leave()}
projectFile.onchange=async()=>{try{let f=projectFile.files[0];if(!f||f.size>64000000)throw Error();let x=JSON.parse(await f.text());if(!x.scenes)throw Error();start(x)}catch{toast('JSPYT JSON 파일을 확인하세요 (최대 60MB)')}projectFile.value=''}
function loadImg(url){return new Promise((ok,no)=>{let im=new Image();im.onload=()=>ok(im);im.onerror=()=>no(Error('사진을 열 수 없어요'));im.src=url})}
pics.onchange=async()=>{
 let at=s,pr=p
 try{for(let f of pics.files){
  if(pr!==p||at>=p.scenes.length)break
  let u=URL.createObjectURL(f),im
  try{im=await loadImg(u)}finally{URL.revokeObjectURL(u)}
  let c=document.createElement('canvas'),r=Math.min(1,1280/Math.max(im.width,im.height));c.width=im.width*r;c.height=im.height*r;c.getContext('2d').drawImage(im,0,0,c.width,c.height)
  if(pr!==p)break
  let item=p.scenes[at++];item.image=c.toDataURL('image/jpeg',.78);item.clip="";item.blank=false;item.mediaCredit="";item.mediaReview=false;item.mediaIllustration=false;item.mediaFallback=false;if(item.type!==5&&item.type!==6)item.type=1;change()
 }if(pr===p)refresh()}catch(e){toast(e.message)}pics.value=''
}
async function draw(c,item,vert,hd,num,overlay=false){
 const q=p;await ensureCaptionFont(q);const src=item.type===6&&item.clip?cacheImg:item.image,im=!overlay&&src&&[1,5,6].includes(item.type)?await loadImg(src):null
 const W=vert?1080:1920,H=vert?1920:1080,A=q.color,G='#b3b7c0',F='#faf9f6',M=vert?72:108,B=W-2*M
 const scale=hd?1:running?2/3:previewScale(q);c.width=Math.round(W*scale);c.height=Math.round(H*scale)
 const g=c.getContext('2d');g.scale(c.width/W,c.height/H);g.textBaseline='middle'
 function rect(x,y,w,h,col){g.fillStyle=col;g.fillRect(x,y,w,h)}
 function label(txt,x,y,size,color=F,max=B,lines=1,align='left'){
  if(!txt)return
  let arr=[]
  do{
   g.font=captionFont(q,size,700);arr=['']
   for(let ch of txt){if(g.measureText(arr.at(-1)+ch).width>max)arr.push('');arr[arr.length-1]+=ch}size-=2
  }while(arr.length>lines&&size>24)
  g.textAlign=align;g.fillStyle=color
  arr.slice(0,lines).forEach((v,i)=>g.fillText((i===lines-1&&arr.length>lines?v.slice(0,-1)+'…':v).trim(),x,y+(i-(Math.min(lines,arr.length)-1)/2)*(size+11),max))
 }
 function photo(x,y,w,h){
  if(!im){rect(x,y,w,h,'#20232c');label('＋ 사진 선택',x+w/2,y+h/2,42,G,w,1,'center');return}
  let r=Math.max(w/im.width,h/im.height)*item.zoom
  g.drawImage(im,(im.width-w/r)*item.x,(im.height-h/r)*item.y,w/r,h/r,x,y,w,h)
 }
 if(item.type===6)return filmDraw(g,W,H,item,q,vert,im,overlay)
 rect(0,0,W,H,'#101115')
 if(item.type===5){photo(0,0,W,H);let gr=g.createLinearGradient(0,0,0,H);gr.addColorStop(0,'#000b');gr.addColorStop(.36,'#0001');gr.addColorStop(1,'#000f');rect(0,0,W,H,gr)}
 const top=vert?180:78
 g.fillStyle=A;g.beginPath();g.arc(M+20,top,20,0,7);g.fill()
 label(q.brand,M+60,top,vert?38:32,F,B*.45);label(q.title,W-M,top,vert?30:27,G,B*.43,1,'right')
 rect(M,top+55,B,2,'#ffffff25')
 let rows=item.details.split('\n').filter(Boolean).slice(0,5)
 if(item.type===1){
  if(vert)photo(M,650,B,800);else photo(1080,175,732,680)
 }
 let left=item.type===1&&!vert?910:B, y=vert?414:350
 if(item.type===5)y=vert?1200:620
 if(item.type===2||item.type===4){
  label(item.tag,M,vert?320:210,36,G)
  label(item.title,M,vert?465:321,vert?75:79,F,B,2)
  let vals=rows.map(t=>Math.max(0,parseFloat(t.split('|')[1])||0)),peak=Math.max(...vals,.001)
  rows.forEach((row,i)=>{
   let yy=(vert?710:450)+i*(vert?158:98)
   if(item.type===2){
    let [name,v]=row.split('|')
    label(name,M,yy,vert?46:43,F,B*.22)
    rect(M+B*.26,yy-14,B*.5,28,'#25272f');rect(M+B*.26,yy-14,B*.5*vals[i]/peak,28,vals[i]===peak?A:G)
    label(v,W-M,yy,52,vals[i]===peak?A:F,B*.21,1,'right')
   }else{label('0'+(i+1),M,yy,36,A);label(row,M+100,yy,vert?46:48,F,B-105,2)}
  })
 }else{
  if(vert&&item.type!==1&&item.type!==5)y=item.type===3?790:610
  label(item.tag,M,y-(vert?123:137),36,G,left)
  label(item.title||(!item.accent?q.title:''),M,y,vert?82:102,F,left,2)
  label(item.accent,M,y+(vert?145:167),vert?84:104,A,left)
  if(item.type===0)rows.slice(0,3).forEach((v,i)=>{
   let x=vert?M:M+i*503,t=vert?960+155*i:710,b=vert?B:457
   rect(x,t,b,3,A);label('0'+(i+1),x,t+61,28,G);label(v,x+78,t+61,42,F,b-80)
  })
 }
 g.shadowColor='#000';g.shadowBlur=8
 if(item.caption.trim()){
  let max=vert?850:1650,{size,lines}=subtitleLayout(g,item,q,max,vert?54:44,n=>captionFont(q,n,700),vert?4:3,H*.28);
  g.textAlign='center';g.fillStyle=F;
  lines.forEach((line,i)=>g.fillText(line,W/2,(vert?1580:955)+(i-(lines.length-1)/2)*size*1.24,max));
 }
}
async function preview(frame=false){
 if(!p)return;updatePreviewMode();
 if(!frame&&canLivePreview(scene())){clearTimeout(clipTimer);clearTimeout(motionTimer);clipIndex++;await showLivePreview();return}
 if(!frame){hideLivePreview();
  clearTimeout(clipTimer);clearTimeout(motionTimer);clipIndex++;motionStarted=Date.now()-scenePlaybackOffset()*1000;
  let a=scene(),k=a.type===6&&a.clip?a.clip+'-'+a.start+'-'+a.clipLength:''
  if(cacheKey!==k||playing||k!=='' ){cacheImg='';cacheKey=k;clipTime=Date.now()-scenePlaybackOffset()*1000;if(k)requestThumb(a);else phone.releaseClip()}
 }
 let n=++serial,c=document.createElement('canvas')
 try{await draw(c,previewScene(scene()),tab===3,false,s);if(n!==serial)return
 let v=$('screenView');v.width=c.width;v.height=c.height;v.getContext('2d').drawImage(c,0,0);if(playing&&!scene().clip&&scene().motion!=='none'&&scene().image){clearTimeout(motionTimer);motionTimer=setTimeout(()=>{if(playing&&p)preview(true)},p.previewQuality==='high'?34:p.previewQuality==='balanced'?50:90)}}catch(e){toast(e.message)}
}
function field(k,name,obj='scene()',kind='text'){
 let v=(obj==='p'?p:scene())[k],evt=' oninput="'+obj+'.'+k+'='+(typeof v==='number'?'+':'')+'this.value;change()"'
 return '<label>'+name+'</label>'+(kind==='area'?'<textarea rows="3"'+evt+'>'+esc(v)+'</textarea>':'<input type="'+kind+'" value="'+esc(v)+'"'+evt+'>')
}
function range(k,name,min,max,obj='scene()'){
 let v=(obj==='p'?p:scene())[k]
 return '<label>'+name+'　<span>'+v+'</span></label><input type="range" min="'+min+'" max="'+max+'" step=".05" value="'+v+'" oninput="'+obj+'.'+k+'=+this.value;this.previousSibling.firstElementChild.textContent=this.value;change()">'
}
function stripUI(){
 strip.innerHTML=p.scenes.map((x,i)=>'<button class="'+(i===s?'on':'')+'" onclick="selectScene('+i+')">'+(i+1)+'　'+esc(x.type===6?x.caption||x.chapter||'다큐':x.title||types[x.type])+'<small>'+esc(x.chapter||'장면')+' · '+seconds(x).toFixed(1)+'초</small>'+'</button>').join('')
 strip.scrollLeft=Math.max(0,s*116-strip.clientWidth/2+55)
}
function refresh(){
 let x=scene();stripUI();preview();$('status').textContent=(s+1)+' / '+p.scenes.length
 tabs.innerHTML=tabsList.map((v,i)=>'<button class="'+(i===tab?'on':'')+'" onclick="stopPlay();tab='+i+';refresh();scrollTo(0,0)">'+v+'</button>').join('')
 let ui=''
 if(tab===0){
  ui='<div class="row"><select onchange="scene().type=+this.value;change();refresh()">'+types.map((v,i)=>'<option value="'+i+'" '+(x.type===i?'selected':'')+'>'+v+'</option>').join('')+'</select><button onclick="pics.click()">사진 여러 장</button></div>'
  ui+=x.type===6?filmOptions(x):field('title','제목')+field('accent','강조 문구')+field('tag','작은 제목')
  if(x.type===6)ui+=docFields(x)+autoSceneUI(x)+aiSceneUI(x)+batchButtons();
  ui+=localImageSceneUI(x);
  if(x.type!==6)ui+='<button style="width:100%;color:#bdefff" onclick="pickClip()">＋ 다큐 배경 영상 넣기</button>'+backgroundRemovalUI(x)
  if([0,2,4].includes(x.type))ui+=field('details',x.type===2?'한 줄에 항목|숫자 · 예) 타자 A|0.300 (최대 5개)':x.type===0?'목차 · 한 줄씩 최대 3개':'한 줄씩 최대 5개','scene()','area')
  ui+=field('caption','화면 자막 · 엔터로 줄바꿈','scene()','area')+'<button class="wide" onclick="formatSceneCaption()">현재 자막을 문장마다 줄바꿈</button>'+field('seconds','최소 표시 시간 (초) · 더빙이 길면 자동 연장','scene()','number')
  ui+='<div class="row"><button onclick="edit(0)">＋ 추가</button><button onclick="edit(1)">복제</button><button onclick="edit(2)" class="danger">삭제</button></div><div class="row"><button onclick="edit(3)">이전으로 이동</button><button onclick="edit(4)">다음으로 이동</button></div>'
 }else if(tab===1){
  ui=styles()+fontUI()+'<label><input type="checkbox" '+(p.subtitleSentences?'checked':'')+' onchange="p.subtitleSentences=this.checked;change();refresh()"> 마침표마다 자막 자동 줄바꿈</label><small>직접 입력한 엔터는 영상과 MP4에 그대로 적용됩니다.</small>'+field('brand','채널 이름','p')+field('color','강조 색상','p','color')+'<div class="row">'+['#ffab52','#ff795c','#84caff','#67dfb1','#ba98ff'].map(c=>'<button style="background:'+c+';height:35px" onclick="p.color=\''+c+'\';change();refresh()"></button>').join('')+'</div><h3>사진 구도</h3><button onclick="pics.click()">현재 장면부터 사진 넣기</button>'
  if(x.image||x.clip)ui+=range('zoom','확대',1,3)+range('x','가로 위치',0,1)+range('y','세로 위치',0,1)+backgroundRemovalUI(x)
   ui+=motionUI(x);
 }else if(tab===2){
  ui=sentenceTimingUI()+neuralUI()+fullVoiceUI()+audioControls(x)+trimUI(x)+recordUI(x)+'<label><input type="checkbox" '+(p.audio?'checked':'')+' onchange="p.audio=this.checked;change()"> 녹음 없는 장면에 AI 더빙</label><label>휴대폰 오프라인 음성</label><select onchange="p.voice=this.value;change()"><option value="">기본 한국어</option>'+JSON.parse(phone.voices()).map(v=>'<option '+(p.voice===v?'selected':'')+'>'+esc(v)+'</option>').join('')+'</select>'
  ui+=range('speed','속도',.6,1.5,'p')+range('pitch','높낮이',.7,1.4,'p')+field('say','이 장면에서만 읽을 문장 · 비우면 자막 읽기','scene()','area')+'<div class="row"><button onclick="hear()">▶ 미리 듣기</button><button onclick="phone.stop()">정지</button></div><small>어려운 숫자나 외래어는 읽을 문장에 풀어 적으세요.</small>'
 }else if(tab===3){
  ui='<h3>세로 영상에 넣을 장면</h3><div class="row"><button onclick="allShort(true)">전체 선택</button><button onclick="allShort(false)">선택 해제</button></div>'+p.scenes.map((x,i)=>'<div class="row"><input type="checkbox" style="flex:none" '+(x.short?'checked':'')+' onchange="p.scenes['+i+'].short=this.checked;change()"><button style="text-align:left" onclick="s='+i+';refresh()">'+(i+1)+'　'+esc(x.title||x.caption||types[x.type])+'</button></div>').join('')+'<button class="primary" onclick="output()">세로 MP4 내보내기</button>'
 }else if(tab===5)ui=assetsUI();else if(tab===6)ui=musicUI()+sceneSoundUI(x);else if(tab===7)ui=sentenceTimingUI()+localImageProductionUI()+aiProductionUI()+autoProductionUI()+productionUI();else if(tab===8)ui=uploadUI();else ui=projectExtras()+field('title','프로젝트 이름','p')+'<p class="dim">JSON은 대본과 사진을 담습니다. 다른 기기에서 계속 편집하려면 영상과 음성까지 포함하는 ZIP 전체 백업을 이용하세요. 앱 삭제 전에 반드시 백업하세요.</p><div class="row"><button onclick="phone.exportFile(packed())">파일로 백업</button><button onclick="persist();start({...p,title:p.title+\' 복사본\'})">복사본 만들기</button></div>'
 panel.innerHTML=ui;$('previewQuality').value=p.previewQuality;updatePreviewMode();updateTimeline();if(tab===2)drawWave()
}
function allShort(v){p.scenes.forEach(x=>x.short=v);change();refresh()}
function edit(n){
 if(productionBusy)return toast('자료 처리 중입니다');let a=p.scenes
 if(n<2){if(a.length>=400)return toast('최대 400장면');let x=n?{...scene()}:clean({}).scenes[0];if(!n&&scene().type===6){x.type=6;x.tag=scene().tag;}a.splice(++s,0,x)}
 else if(n===2){if(a.length===1||!confirm('이 장면을 삭제할까요?'))return;a.splice(s,1);s=Math.max(0,s-1)}
 else{let i=s+(n===3?-1:1);if(!a[i])return;[a[s],a[i]]=[a[i],a[s]];s=i}
 change();refresh();scrollTo(0,0)
}
function hear(){if(p.neuralMode&&!scene().audioId&&!scene().take)return startNeural('sample');if(scene().audioId)return phone.listenPart(scene().audioId,scene().voiceStart,scene().voiceEnd,scene().voiceGain);if(scene().take)return phone.listen(scene().take);phone.hear(scene().say||scene().caption||'안녕하세요. 더빙 음성입니다.',p.voice,p.speed,p.pitch)}
function output(selected=null,vertical=null){
 if(productionBusy)return toast('파일 처리 중입니다');stopPlay();persist();if(dirty)return toast('프로젝트 저장 실패 · 용량을 확인하세요');ratio=vertical===null?tab===3:vertical;queue=selected||p.scenes.filter(x=>!ratio||x.short)
 if(!queue.length)return toast('쇼츠에 넣을 장면을 선택하세요')
 if(p.neuralMode&&queue.some(x=>!x.audioId&&!x.take&&(x.say||x.caption).trim())){tab=2;refresh();return toast('Supertonic 더빙을 먼저 생성하세요. 더빙 탭에서 전체 생성')}
 let missing=queue.find(x=>x.type===6&&!x.image&&!x.clip&&!x.blank);if(missing)return toast((p.scenes.indexOf(missing)+1)+'번 장면에 사진이나 영상을 넣어 주세요')
 if(queue.some(x=>[1,5].includes(x.type)&&!x.image))return toast('빈 사진 장면에 사진을 넣어 주세요')
 phase.textContent=ratio?'쇼츠 저장 · 9:16':queue.length===p.scenes.length?'롱폼 저장 · 16:9':'선택 장면 저장 · 16:9'
 desc.innerHTML=queue.length+'장면 · '+('직접 녹음 '+queue.filter(x=>x.take||x.audioId).length+'개 · 나머지 '+(p.audio?'AI':'무음'))+'<p class="dim">저장 중에는 앱을 열어 두세요. 재생은 예상 시간이며 출력 시 실제 음성 길이에 맞춰져요.</p>'
 meter.hidden=true;controls.innerHTML='<button onclick="renderBox.close()">닫기</button><button class="primary" onclick="begin(false,15)">빠른 720p · 15fps</button><button onclick="begin(false)">720p</button><button onclick="begin(true)">1080p</button>';renderBox.showModal()
}
function begin(hd,override=0){let outFps=override||p.fps;if(outFps===60&&!phone.supportsRate(hd?(ratio?1080:1920):(ratio?720:1280),hd?(ratio?1920:1080):(ratio?1280:720),60)){toast('이 기기는 해당 해상도 60fps 출력을 지원하지 않아요. 720p 또는 30fps를 선택하세요.');return}hideLivePreview();resetTiming();renderProject=key;full=hd;running=true;meter.hidden=false;meter.value=0;phase.textContent='준비 중';desc.textContent='앱을 열어 두세요';controls.innerHTML='<button onclick="phone.abort()">취소</button>';let a=hd?1920:1280,b=hd?1080:720;phone.releaseClip();let ai=p.audio&&queue.some(x=>!x.take&&!x.audioId&&(x.say||x.caption).trim());phone.begin(ratio?b:a,ratio?a:b,ai||!!p.musicId||queue.some(x=>x.take||x.audioId||x.bgId||x.fxId),ai,p.voice,p.speed,p.pitch,outFps)}
async function sendFrame(i){
 try{phase.textContent='장면 준비 · '+(i+1)+' / '+queue.length;meter.value=i/queue.length*35
 let x=queue[i],c=document.createElement('canvas');let video=x.type===6&&!!x.clip,photo=x.type===6&&!video&&!!x.image&&x.motion!=='none',layer=video||photo;await draw(c,x,ratio,full,i,layer)
 phone.frame(c.toDataURL(layer?'image/png':'image/jpeg',.96).split(',')[1],p.audio&&!x.audioId?(x.say||x.caption):'',Math.max(1,Math.round((x.seconds||3)*5)),i===queue.length-1,x.take,JSON.stringify(Object.assign(layer?{photo:photo,follow:x.follow&&i>0&&p.scenes.indexOf(queue[i-1])===p.scenes.indexOf(x)-1,duration:x.duration,clipLength:x.clipLength,clip:video?x.clip:'',start:video?previewClipStart(x):x.start,sourceOffset:video?previewClipOffset(x):0,zoom:x.zoom,x:x.x,y:x.y,motion:x.motion,motionAmount:x.motionAmount,repeat:x.repeat}:{},{audioId:x.audioId||'',musicId:i===0?p.musicId:'',musicVolume:p.musicVolume,musicLoop:p.musicLoop,transition:x.transition,transitionSeconds:x.transitionSeconds,voiceStart:x.voiceStart,voiceEnd:x.voiceEnd,voiceGain:x.voiceGain,continuous:x.continuous,autoDuration:p.autoDuration,bgId:x.bgId,bgVolume:x.bgVolume,fxId:x.fxId,fxVolume:x.fxVolume,fxOffset:x.fxOffset})),photo?x.image.split(',')[1]:'')
 }catch(e){phone.abort();finished(e.message)}
}
function encoding(v){phase.textContent='영상 변환 · '+v+'%';meter.value=35+.65*v}
function finished(m){running=false;phase.textContent=m?.startsWith('Movies/')?'갤러리에 저장했어요':'내보내기 중지';desc.textContent=m;meter.hidden=true;controls.innerHTML='<button onclick="renderBox.close()">확인</button>'+(m?.startsWith('Movies/')?'<button class="primary" onclick="saveSrt(true)">실제 SRT 저장</button><button onclick="saveRenderedChapters()">챕터 시간 저장</button>':'')}
micBox.oncancel=e=>{e.preventDefault();phone.endRecord()}
renderBox.oncancel=e=>{if(running)e.preventDefault()}
