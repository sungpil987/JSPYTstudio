const $=id=>document.getElementById(id),phone=window.Phone
let p,key,s=0,tab=0,timer,serial=0,running=false,playing=false,clock,note,queue,ratio,full=true,dirty=false
const scene=()=>p.scenes[s],esc=x=>String(x).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const types=['제목','사진','비교 그래프','핵심 문장','목록','사진 전체','다큐 · 영상과 자막'],tabsList=['장면','스타일','더빙','쇼츠','프로젝트','자료·챕터','음악']
function toast(m){$('toast').textContent=m;$('toast').hidden=false;clearTimeout(note);note=setTimeout(()=>$('toast').hidden=true,3600)}
const split=t=>t.trim().split(/\n+|(?<=[.!?。])\s+/).flatMap(l=>l.trim().match(/.{1,65}(?:\s|$)|.{1,65}/gu)||[]).map(x=>x.trim()).filter(Boolean)
function fromText(){
 let a=split(scriptText.value);if(!a.length)return toast('대본을 입력하세요')
 let title=newTitle.value.trim()||a[0].slice(0,22)
 start({title,scenes:a.map((caption,i)=>({type:i?3:0,caption,title:i?caption.slice(0,32):title}))});scriptBox.close()
}
function demo(i){
 start(i?{title:'덴젤 커리의 Walkin',brand:'JOGIC',color:'#ff795c',scenes:[
 {title:'덴젤 커리의',accent:'Walkin',tag:'극락 가는 힙합 100곡',details:'첫 번째 비트\n비트 전환\n플로우의 변화',caption:'이 곡을 처음 듣는다면 중간에 귀를 기울여 보세요.'},
 {type:1,title:'처음엔 느긋한',accent:'붐뱁 리듬',image:photos[1],tag:'KAL BANX',caption:'처음엔 덴젤 커리가 비트 위를 느긋하게 걷는 것 같아요.'},
 {type:4,title:'비트가 바뀌는 순간',details:'전반부   여유로운 플로우\n후반부   묵직한 베이스와 빠른 랩',caption:'베이스가 묵직해지면서 랩도 내달리기 시작하죠.'}]}:
 {title:'같은 타율, 다른 출루율',brand:'더그아웃',scenes:[
 {title:'같은 타율,',accent:'다른 출루율',tag:'안타 수가 같아도 차이가 날까?',details:'두 타자의 기록\n볼넷의 차이\n출루율 비교',caption:'타율이 똑같은 두 타자가 있습니다.'},
 {type:1,image:photos[0],title:'두 타자 모두',accent:'10타수 3안타',say:'그런데 비는 볼넷으로 두 번 더 나갔죠.',tag:'가상 기록',caption:'그런데 B는 볼넷으로 두 번 더 나갔죠.'},
 {type:2,title:'누가 더 자주 출루했을까?',tag:'사구와 희생플라이가 없는 경우',details:'타자 A|.300\n타자 B|.417',caption:'그래서 B는 출루율이 4할을 넘습니다.',say:'그래서 비는 출루율이 사 할을 넘습니다.'}]})
}
function clean(o){
 const str=(v,n=160)=>typeof v==='string'?v.slice(0,n):''
 let a=o.scenes||[{}];if(!Array.isArray(a)||!a.length||a.length>400)throw Error('장면은 1~400개까지 가능해요')
 return {series:str(o.series,80),musicId:validAudio(o.musicId),musicName:str(o.musicName,120),musicVolume:Math.max(0,Math.min(1,Number.isFinite(+o.musicVolume)?+o.musicVolume:.12)),musicLoop:o.musicLoop!==false,size:Math.min(1.45,Math.max(.65,+o.size||1)),lift:Math.max(0,Math.min(.4,+o.lift||0)),dim:Math.max(0,Math.min(.65,+o.dim||0)),italic:o.italic!==false,badge:o.badge!==false,tint:/^#[a-f0-9]{6}$/i.test(o.tint)?o.tint:'#bdefff',title:str(o.title,70)||'새 프로젝트',brand:str(o.brand,28)||'JSPYT',color:/^#[a-f0-9]{6}$/i.test(o.color)?o.color:'#ffab52',voice:str(o.voice),speed:Math.min(1.5,Math.max(.6,+o.speed||1)),pitch:Math.min(1.4,Math.max(.7,+o.pitch||1)),audio:o.audio!==false,images:{},scenes:a.map((c,i)=>{
 let img=c.image||o.images?.[c.photo]
 let line=str(c.caption,300)
 const duration=Math.max(0,+c.duration||0),start=Math.min(Math.max(0,+c.start||0),Math.max(0,duration-.1))
 const clipLength=Math.max(.1,Math.min(Math.max(.1,duration-start),+c.clipLength||Math.min(6,Math.max(.1,duration-start))))
 return {chapter:str(c.chapter,100),asset:str(c.asset,500),source:str(c.source,500),blank:c.blank===true,audioId:validAudio(c.audioId),audioName:str(c.audioName,120),audioSeconds:Math.max(0,+c.audioSeconds||0),follow:c.follow===true,clip:/^[a-f0-9-]{36}$/.test(c.clip)?c.clip:'',start,duration,clipLength,take:typeof c.take==='string'&&/^UklGR[a-zA-Z0-9+/=]+$/.test(c.take)?c.take:'',type:types[+c.type]?+c.type:0,title:str(c.title,80),accent:str(c.accent,40),tag:str(c.tag,60),details:str(c.details,500),caption:line,say:str(c.say,800),seconds:Math.max(1,Math.min(120,+c.seconds||Math.max(3,Math.ceil(line.length/6)))),short:c.short!==false,image:typeof img==='string'&&/^data:image\/(jpeg|png|webp);base64,/.test(img)?img:'',zoom:Math.min(3,Math.max(1,+c.zoom||1)),x:Math.max(0,Math.min(1,+(c.x??.5))),y:Math.max(0,Math.min(1,+(c.y??.5)))}
 })}
}
function packed(){
 let images={},seen=new Map(),scenes=p.scenes.map(({image,...a})=>{if(image){if(!seen.has(image))seen.set(image,'p'+seen.size);a.photo=seen.get(image);images[a.photo]=image}return a})
 return JSON.stringify({...p,images,scenes})
}
function start(o,id){try{let x=clean(o);p=x;key=id||String(Date.now());tab=s=0;home.hidden=true;editor.hidden=false;dirty=!id;resetTiming();refresh();persist()}catch(e){toast(e.message)}}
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
function goHome(){stopPlay();persist();if(dirty&&!confirm('저장되지 않은 변경 사항이 있어요. 나갈까요?'))return;p=null;editor.hidden=true;home.hidden=false;library()}
function goBack(){if(micItem){phone.endRecord();return}if(running)return;let d=document.querySelector('dialog[open]');if(d)d.close();else if(p)goHome();else phone.leave()}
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
  let item=p.scenes[at++];item.image=c.toDataURL('image/jpeg',.78);item.clip="";item.blank=false;if(item.type!==5&&item.type!==6)item.type=1;change()
 }if(pr===p)refresh()}catch(e){toast(e.message)}pics.value=''
}
async function draw(c,item,vert,hd,num,overlay=false){
 const q=p,src=item.type===6&&item.clip?cacheImg:item.image,im=!overlay&&src&&[1,5,6].includes(item.type)?await loadImg(src):null
 const W=vert?1080:1920,H=vert?1920:1080,A=q.color,G='#b3b7c0',F='#faf9f6',M=vert?72:108,B=W-2*M
 c.width=hd?W:W*2/3;c.height=hd?H:H*2/3
 const g=c.getContext('2d');g.scale(c.width/W,c.height/H);g.textBaseline='middle'
 function rect(x,y,w,h,col){g.fillStyle=col;g.fillRect(x,y,w,h)}
 function label(txt,x,y,size,color=F,max=B,lines=1,align='left'){
  if(!txt)return
  let arr=[]
  do{
   g.font='bold '+size+'px sans-serif';arr=['']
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
 label(item.caption,W/2,vert?1580:955,vert?54:44,F,vert?850:1650,vert?4:3,'center')
}
async function preview(frame=false){
 if(!frame){
  clearTimeout(clipTimer);clipIndex++
  let a=scene(),k=a.type===6&&a.clip?a.clip+'-'+a.start+'-'+a.clipLength:''
  if(cacheKey!==k||playing||(k&&!cacheImg)){cacheImg='';cacheKey=k;clipTime=Date.now();if(k)requestThumb(a);else phone.releaseClip()}
 }
 let n=++serial,c=document.createElement('canvas')
 try{await draw(c,scene(),tab===3,false,s);if(n!==serial)return
 let v=$('screenView');v.width=c.width;v.height=c.height;v.getContext('2d').drawImage(c,0,0)}catch(e){toast(e.message)}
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
 strip.innerHTML=p.scenes.map((x,i)=>'<button class="'+(i===s?'on':'')+'" onclick="stopPlay();s='+i+';refresh()">'+(i+1)+'　'+esc(x.type===6?x.caption||x.chapter||'다큐':x.title||types[x.type])+'<small>'+esc(x.chapter||'장면')+' · '+seconds(x).toFixed(1)+'초</small>'+'</button>').join('')
 strip.scrollLeft=Math.max(0,s*116-strip.clientWidth/2+55)
}
function refresh(){
 let x=scene();stripUI();preview();$('status').textContent=(s+1)+' / '+p.scenes.length
 tabs.innerHTML=tabsList.map((v,i)=>'<button class="'+(i===tab?'on':'')+'" onclick="stopPlay();tab='+i+';refresh();scrollTo(0,0)">'+v+'</button>').join('')
 let ui=''
 if(tab===0){
  ui='<div class="row"><select onchange="scene().type=+this.value;change();refresh()">'+types.map((v,i)=>'<option value="'+i+'" '+(x.type===i?'selected':'')+'>'+v+'</option>').join('')+'</select><button onclick="pics.click()">사진 여러 장</button></div>'
  ui+=x.type===6?filmOptions(x):field('title','제목')+field('accent','강조 문구')+field('tag','작은 제목')
  if(x.type===6)ui+=docFields(x);
  if(x.type!==6)ui+='<button style="width:100%;color:#bdefff" onclick="pickClip()">＋ 다큐 배경 영상 넣기</button>'
  if([0,2,4].includes(x.type))ui+=field('details',x.type===2?'한 줄에 항목|숫자 · 예) 타자 A|0.300 (최대 5개)':x.type===0?'목차 · 한 줄씩 최대 3개':'한 줄씩 최대 5개','scene()','area')
  ui+=field('caption','화면 자막 · 기본 더빙 문장','scene()','area')+field('seconds','최소 표시 시간 (초) · 더빙이 길면 자동 연장','scene()','number')
  ui+='<div class="row"><button onclick="edit(0)">＋ 추가</button><button onclick="edit(1)">복제</button><button onclick="edit(2)" class="danger">삭제</button></div><div class="row"><button onclick="edit(3)">이전으로 이동</button><button onclick="edit(4)">다음으로 이동</button></div>'
 }else if(tab===1){
  ui=styles()+field('brand','채널 이름','p')+field('color','강조 색상','p','color')+'<div class="row">'+['#ffab52','#ff795c','#84caff','#67dfb1','#ba98ff'].map(c=>'<button style="background:'+c+';height:35px" onclick="p.color=\''+c+'\';change();refresh()"></button>').join('')+'</div><h3>사진 구도</h3><button onclick="pics.click()">현재 장면부터 사진 넣기</button>'
  if(x.image||x.clip)ui+=range('zoom','확대',1,3)+range('x','가로 위치',0,1)+range('y','세로 위치',0,1)+'<button onclick="scene().image=\'\';scene().type=3;change();refresh()">사진 제거</button>'
 }else if(tab===2){
  ui=audioControls(x)+recordUI(x)+'<label><input type="checkbox" '+(p.audio?'checked':'')+' onchange="p.audio=this.checked;change()"> 녹음 없는 장면에 AI 더빙</label><label>휴대폰 오프라인 음성</label><select onchange="p.voice=this.value;change()"><option value="">기본 한국어</option>'+JSON.parse(phone.voices()).map(v=>'<option '+(p.voice===v?'selected':'')+'>'+esc(v)+'</option>').join('')+'</select>'
  ui+=range('speed','속도',.6,1.5,'p')+range('pitch','높낮이',.7,1.4,'p')+field('say','이 장면에서만 읽을 문장 · 비우면 자막 읽기','scene()','area')+'<div class="row"><button onclick="hear()">▶ 미리 듣기</button><button onclick="phone.stop()">정지</button></div><small>예시　Walkin → 워킨　/　KBO → 케이비오</small>'
 }else if(tab===3){
  ui='<h3>세로 영상에 넣을 장면</h3><div class="row"><button onclick="allShort(true)">전체 선택</button><button onclick="allShort(false)">선택 해제</button></div>'+p.scenes.map((x,i)=>'<div class="row"><input type="checkbox" style="flex:none" '+(x.short?'checked':'')+' onchange="p.scenes['+i+'].short=this.checked;change()"><button style="text-align:left" onclick="s='+i+';refresh()">'+(i+1)+'　'+esc(x.title||x.caption||types[x.type])+'</button></div>').join('')+'<button class="primary" onclick="output()">세로 MP4 내보내기</button>'
 }else if(tab===5)ui=assetsUI();else if(tab===6)ui=musicUI();else ui=projectExtras()+field('title','프로젝트 이름','p')+'<p class="dim">사진과 기존 인라인 녹음은 JSON에 포함돼요. 영상과 새 음성은 기기 내부 연결에 의존하므로 원본을 따로 보관하세요. 재설치 시 다시 연결해야 해요. 최대 60MB. 앱 삭제 전 백업하세요.</p><div class="row"><button onclick="phone.exportFile(packed())">파일로 백업</button><button onclick="persist();start({...p,title:p.title+\' 복사본\'})">복사본 만들기</button></div>'
 panel.innerHTML=ui;updateTimeline()
}
function allShort(v){p.scenes.forEach(x=>x.short=v);change();refresh()}
function edit(n){
 let a=p.scenes
 if(n<2){if(a.length>=400)return toast('최대 400장면');let x=n?{...scene()}:clean({}).scenes[0];if(!n&&scene().type===6){x.type=6;x.tag=scene().tag;}a.splice(++s,0,x)}
 else if(n===2){if(a.length===1||!confirm('이 장면을 삭제할까요?'))return;a.splice(s,1);s=Math.max(0,s-1)}
 else{let i=s+(n===3?-1:1);if(!a[i])return;[a[s],a[i]]=[a[i],a[s]];s=i}
 change();refresh();scrollTo(0,0)
}
function hear(){if(scene().audioId)return phone.listenFile(scene().audioId);if(scene().take)return phone.listen(scene().take);phone.hear(scene().say||scene().caption||'안녕하세요. 더빙 음성입니다.',p.voice,p.speed,p.pitch)}
function stopPlay(){playing=false;clearTimeout(clipTimer);clipIndex++;clearTimeout(clock);phone.stop();playBtn.textContent='▶ 재생'}
function togglePlay(){
 if(playing)return stopPlay()
 playing=true;playBtn.textContent='정지'
 function next(){if(s>=p.scenes.length){s--;stopPlay();return}if(tab===3&&!scene().short){s++;return next()}refresh();if(p.audio||scene().take||scene().audioId)hear();clock=setTimeout(()=>{s++;next()},1000*seconds(scene()))}
 next()
}
function output(){
 stopPlay();persist();ratio=tab===3;queue=p.scenes.filter(x=>!ratio||x.short)
 if(!queue.length)return toast('쇼츠에 넣을 장면을 선택하세요')
 let missing=queue.find(x=>x.type===6&&!x.image&&!x.clip&&!x.blank);if(missing)return toast((p.scenes.indexOf(missing)+1)+'번 장면에 사진이나 영상을 넣어 주세요')
 if(queue.some(x=>[1,5].includes(x.type)&&!x.image))return toast('빈 사진 장면에 사진을 넣어 주세요')
 phase.textContent=ratio?'쇼츠 저장 · 9:16':'롱폼 저장 · 16:9'
 desc.innerHTML=queue.length+'장면 · '+('직접 녹음 '+queue.filter(x=>x.take||x.audioId).length+'개 · 나머지 '+(p.audio?'AI':'무음'))+'<p class="dim">저장 중에는 앱을 열어 두세요. 재생은 예상 시간이며 출력 시 실제 음성 길이에 맞춰져요.</p>'
 meter.hidden=true;controls.innerHTML='<button onclick="renderBox.close()">닫기</button><button onclick="begin(false)">720p</button><button class="primary" onclick="begin(true)">1080p</button>';renderBox.showModal()
}
function begin(hd){resetTiming();renderProject=key;full=hd;running=true;meter.hidden=false;meter.value=0;phase.textContent='준비 중';desc.textContent='앱을 열어 두세요';controls.innerHTML='<button onclick="phone.abort()">취소</button>';let a=hd?1920:1280,b=hd?1080:720;phone.releaseClip();let ai=p.audio&&queue.some(x=>!x.take&&!x.audioId&&(x.say||x.caption).trim());phone.begin(ratio?b:a,ratio?a:b,ai||!!p.musicId||queue.some(x=>x.take||x.audioId),ai,p.voice,p.speed,p.pitch)}
async function sendFrame(i){
 try{phase.textContent='장면 준비 · '+(i+1)+' / '+queue.length;meter.value=i/queue.length*35
 let x=queue[i],c=document.createElement('canvas');let video=x.type===6&&!!x.clip;await draw(c,x,ratio,full,i,video)
 phone.frame(c.toDataURL(video?'image/png':'image/jpeg',.96).split(',')[1],p.audio&&!x.audioId?(x.say||x.caption):'',Math.ceil((x.seconds||3)*5),i===queue.length-1,x.take,JSON.stringify(Object.assign(video?{follow:x.follow,duration:x.duration,clipLength:x.clipLength,clip:x.clip,start:x.start,zoom:x.zoom,x:x.x,y:x.y}:{},{audioId:x.audioId||'',musicId:i===0?p.musicId:'',musicVolume:p.musicVolume,musicLoop:p.musicLoop})))
 }catch(e){phone.abort();finished(e.message)}
}
function encoding(v){phase.textContent='영상 변환 · '+v+'%';meter.value=35+.65*v}
function finished(m){running=false;phase.textContent=m?.startsWith('Movies/')?'갤러리에 저장했어요':'내보내기 중지';desc.textContent=m;meter.hidden=true;controls.innerHTML='<button onclick="renderBox.close()">확인</button>'+(m?.startsWith('Movies/')?'<button class="primary" onclick="saveSrt(true)">실제 SRT 저장</button>':'')}
micBox.oncancel=e=>{e.preventDefault();phone.endRecord()}
renderBox.oncancel=e=>{if(running)e.preventDefault()}
