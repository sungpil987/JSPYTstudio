let micItem=null,micTimer=0,clipTimer,clipTime=0,clipIndex=0,cacheKey='',cacheImg='',pendingItem
function filmDemo(){
 start({brand:'JOGIC',title:'Walkin',scenes:[
 {type:6,tag:'Denzel Curry',image:photos[1],caption:'한 곡 안에서 걸음이 달라지는 순간이 있어요.'},
 {type:6,tag:'Walkin',image:photos[1],zoom:1.45,y:.72,caption:'드럼을 따라가다 보면, 랩도 같이 속도를 내죠.'}
 ]})
}
function filmDraw(g,W,H,item,q,vert,im,overlay){
 if(!overlay){
  g.fillStyle='#15171a';g.fillRect(0,0,W,H)
  if(im){
   let z=Math.max(W/im.width,H/im.height)*item.zoom,w=W/z,h=H/z
   g.drawImage(im,(im.width-w)*item.x,(im.height-h)*item.y,w,h,0,0,W,H)
  }else if(!item.blank){
   g.fillStyle='#a9b7be';g.textAlign='center';g.font='42px sans-serif';g.fillText(item.clip?'영상 불러오는 중':'사진 또는 배경 영상을 선택하세요',W/2,H/2)
  }
 }
 let shade=g.createLinearGradient(0,0,0,H)
 shade.addColorStop(0,'rgba(0,0,0,.45)');shade.addColorStop(.28,'rgba(0,0,0,0)');shade.addColorStop(.61,'rgba(0,0,0,0)');shade.addColorStop(1,'rgba(0,0,0,.62)')
 g.fillStyle=shade;g.fillRect(0,0,W,H)
 if(q.dim){g.fillStyle='rgba(0,0,0,'+q.dim+')';g.fillRect(0,0,W,H)}
 const top=vert?166:110,x=vert?60:65
 g.save();g.shadowBlur=9;g.shadowColor='#000';g.fillStyle='#fff';g.textAlign='left';g.font='italic 50px sans-serif'
 g.fillText(item.tag,x,top,W*.70);g.restore()
 if(q.badge){
  g.fillStyle=q.tint;g.beginPath();g.arc(W-x-58,top,58,0,Math.PI*2);g.fill()
  g.textAlign='center';g.fillStyle='#14222b';g.font='bold 30px sans-serif';g.fillText(q.brand.slice(0,8),W-x-58,top,96)
 }
 let size=Math.round((vert?58:61)*q.size),max=W*(vert?.80:.88),lines
 do{
  lines=[''];g.font='900 '+size+'px sans-serif'
  for(let word of item.caption.trim().split(/\s+/)){
   let i=lines.length-1,test=lines[i]?lines[i]+' '+word:word
   if(g.measureText(test).width<=max)lines[i]=test
   else if(g.measureText(word).width<=max)lines.push(word)
   else for(let ch of word){if(g.measureText(lines[lines.length-1]+ch).width>max)lines.push('');lines[lines.length-1]+=ch}
  }
  if(lines.length<=(vert?4:2)||size<=32)break
  size-=2
 }while(true)
 g.textAlign='center';g.fillStyle=q.tint;g.strokeStyle='rgba(0,0,0,.56)';g.lineWidth=5;g.lineJoin='round'
 let y=H*(vert?.79:.90)-q.lift*H
 lines.forEach((str,i)=>{
  g.save();g.translate(W*(vert?.475:.5),y-(lines.length-1-i)*size*1.24)
  if(q.italic)g.transform(1,0,-.14,1,0,0)
  g.shadowColor='#000';g.shadowBlur=8;g.shadowOffsetY=4;g.strokeText(str,0,0,max);g.shadowBlur=0;g.shadowOffsetY=0;g.fillText(str,0,0,max);g.restore()
 })
}
function filmAll(){
 if(!confirm('전체 장면을 다큐 형식으로 바꿀까요? 기존 제목과 그래프 데이터는 유지됩니다.'))return
 for(let a of p.scenes)a.type=6
 change();refresh()
}
function pickClip(){stopPlay();pendingItem=scene();phone.pickVideo()}
function gotClip(id,duration){
 if(!p||!p.scenes.includes(pendingItem))return
 Object.assign(pendingItem,{type:6,blank:false,follow:false,clip:id,start:0,duration,clipLength:Math.min(6,duration),zoom:1,x:.5,y:.5})
 change();refresh();toast('배경 영상 연결 · 원본 소리 끔')
}
function safeVideoLength(x){return Math.max(.1,Math.min(x.duration||.1,x.clipLength||6))}
function clampClipStart(x,v){
 let max=Math.max(0,(x.duration||.1)-safeVideoLength(x))
 x.start=Math.min(max,Math.max(0,+v||0))
}
function clampClipLength(x,v){
 x.clipLength=Math.min(Math.max(.1,x.duration-x.start),Math.max(.1,+v||.1))
 if(x.start+x.clipLength>x.duration)x.start=Math.max(0,x.duration-x.clipLength)
}
function clipControls(x){
 let maxStart=Math.max(0,x.duration-safeVideoLength(x)),maxLength=Math.max(.1,x.duration-x.start)
 return '<div class="card"><small>원본 '+x.duration.toFixed(1)+'초 · 선택 구간 재생 후 마지막 화면 유지</small>'+
 '<label>재생 시작　<span>'+x.start.toFixed(1)+'초</span></label><input type="range" min="0" max="'+maxStart.toFixed(1)+'" step=".1" value="'+x.start.toFixed(1)+'" oninput="clampClipStart(scene(),this.value);syncClipUI(this)">'+
 '<input type="number" aria-label="재생 시작 초" min="0" max="'+maxStart.toFixed(1)+'" step=".1" value="'+x.start.toFixed(1)+'" oninput="clampClipStart(scene(),this.value);syncClipUI(this)">'+
 '<label>재생 길이　<span>'+safeVideoLength(x).toFixed(1)+'초</span></label><input type="range" min=".1" max="'+maxLength.toFixed(1)+'" step=".1" value="'+safeVideoLength(x).toFixed(1)+'" oninput="clampClipLength(scene(),this.value);syncClipUI(this)">'+
 '<input type="number" aria-label="재생 길이 초" min=".1" max="'+maxLength.toFixed(1)+'" step=".1" value="'+safeVideoLength(x).toFixed(1)+'" oninput="clampClipLength(scene(),this.value);syncClipUI(this)">'+
 '</div>'
}
function syncClipUI(input){
 let card=input.closest('.card'),x=scene(),ranges=card.querySelectorAll('input[type=range]'),numbers=card.querySelectorAll('input[type=number]'),labels=card.querySelectorAll('label span')
 let maxStart=Math.max(0,x.duration-safeVideoLength(x)),maxLength=Math.max(.1,x.duration-x.start)
 ranges[0].max=numbers[0].max=maxStart.toFixed(1);ranges[0].value=numbers[0].value=x.start.toFixed(1)
 ranges[1].max=numbers[1].max=maxLength.toFixed(1);ranges[1].value=numbers[1].value=safeVideoLength(x).toFixed(1)
 labels[0].textContent=x.start.toFixed(1)+'초';labels[1].textContent=safeVideoLength(x).toFixed(1)+'초'
 change()
}
function filmOptions(x){
 return '<div class="row"><button onclick="pics.click()">사진 선택</button><button onclick="pickClip()">배경 영상</button></div>'+
 (x.clip?clipControls(x)+(x.follow?'<div class="row"><small>앞 장면의 배경 영상 뒤에서 이어져요</small><button onclick="scene().follow=false;change();refresh()">시작점 직접 지정</button></div>':'')+'<div class="row"><button onclick="carry()">다음 장면에 이어 붙이기</button><button onclick="scene().clip=\'\';change();refresh()">연결 해제</button></div>':'')+
 ((x.image||x.clip)?'<button style="width:100%;color:#bdefff" onclick="fillBackground()">다음 빈 장면까지 배경 이어 쓰기</button>':'')+field('tag','왼쪽 위 이름 · 비우면 숨김')+'<button class="ghost" onclick="filmAll()">전체 장면에 다큐 형식 적용</button>'
}
function carry(){
 let a=scene(),b=p.scenes[s+1];if(!b)return toast('다음 장면을 먼저 추가하세요')
 let {clip,duration,zoom,x,y}=a
 Object.assign(b,{blank:false,clip,duration,clipLength:safeVideoLength(a),zoom,x,y,follow:true,type:6,start:Math.round(Math.min(duration-safeVideoLength(a),a.start+seconds(a))*10)/10})
 s++;change();refresh()
}
function styles(){
 return '<h3>다큐 자막</h3><div class="row">'+['#bdefff','#ffffff','#ffe38f','#c9ffdc'].map(col=>'<button style="background:'+col+';color:#111;height:43px" onclick="p.tint=\''+col+'\';change();refresh()">'+(p.tint===col?'✓':'')+'</button>').join('')+'</div>'+
 range('size','자막 크기',.65,1.45,'p')+range('lift','위로 이동',0,.4,'p')+range('dim','배경 어둡게',0,.65,'p')+
 '<div class="row"><button class="'+(p.italic?'on':'')+'" onclick="p.italic=!p.italic;change();refresh()">기울임</button><button class="'+(p.badge?'on':'')+'" onclick="p.badge=!p.badge;change();refresh()">채널 배지</button></div>'
}
function clipFrame(n,url){
 if(n!==clipIndex||!p||!scene().clip||running)return
 if(!url){toast('동영상을 다시 선택하세요');return}
 cacheImg=url;preview(true)
 if(playing)clipTimer=setTimeout(()=>requestThumb(scene()),100)
}
function requestThumb(a){
 clearTimeout(clipTimer)
 if(!a.clip||a.type!==6||running)return
 phone.thumb(a.clip,a.start,playing?(Date.now()-clipTime)/1000:0,safeVideoLength(a),++clipIndex)
}
function recordUI(x){
 return '<div class="card"><b>내 목소리'+(x.take?' · '+takeLength(x).toFixed(1)+'초':'')+'</b><p>'+esc(x.say||x.caption||'먼저 장면에서 자막을 입력하세요.')+'</p><div class="row"><button style="background:#ff7366;color:#191419" onclick="recordNow()">'+(x.take?'다시 녹음':'● 녹음')+'</button>'+(x.take?'<button onclick="hear()">▶ 듣기</button><button onclick="dropTake()">삭제</button>':'')+'</div><small>녹음이 있으면 이 장면은 내 목소리로 저장돼요.</small></div>'
}
function takeLength(a){return Math.max(0,(a.take.length*.75-44)/32000)}
function seconds(a){return Math.max(1,a.seconds,a.audioId?a.audioSeconds+.25:a.take?takeLength(a)+.25:p.audio?(a.say||a.caption).length/5/p.speed:0)}
function dropTake(){if(confirm('이 장면의 녹음을 지울까요?')){scene().take='';change();refresh()}}
function recordNow(){
 stopPlay();micItem=scene();micScript.textContent=micItem.say||micItem.caption;micStatus.textContent='마이크 준비 중';endMic.disabled=true;micBox.showModal();phone.record()
}
function permissionDone(ok){if(!micItem)return;if(ok)phone.record();else micEnd('','녹음하려면 마이크 권한을 허용하세요')}
function micStarted(){
 if(!micItem){phone.endRecord();return}
 let time=Date.now();endMic.disabled=false;micStatus.textContent='● 녹음 중'
 micTimer=setInterval(()=>micStatus.textContent='● 녹음 중　'+((Date.now()-time)/1000).toFixed(1)+' / 120초',200)
}
function micEnd(data,msg){
 clearInterval(micTimer);micBox.close()
 if(data&&micItem&&p&&p.scenes.includes(micItem)){
  let id=phone.storeAudio(data);if(!id){msg='녹음 저장 실패'}else{Object.assign(micItem,{take:'',audioId:id,audioName:'직접 녹음',audioSeconds:Math.max(0,(data.length*.75-44)/32000)});change();persist();refresh();msg='내 목소리 저장 완료'}
 }
 micItem=null;toast(msg)
}
function fillBackground(){
 const a=scene()
 if(!a.clip&&!a.image)return toast('먼저 사진이나 영상을 선택하세요')
 let targets=[]
 for(let i=s+1;i<p.scenes.length;i++){
  let x=p.scenes[i];if(x.image||x.clip)break
  targets.push(x)
 }
 if(!targets.length)return toast('바로 뒤에 배경이 비어 있는 장면이 없어요')
 if(!confirm('다음 '+targets.length+'개 장면까지 이 배경을 이어 쓸까요? 기존 자막과 녹음은 유지돼요.'))return
 let {clip,duration,zoom,x,y,image,start}=a,prev=a
 for(let b of targets){
  if(clip)start=Math.min(Math.max(0,start+seconds(prev)),Math.max(0,duration-safeVideoLength(prev)))
  Object.assign(b,{blank:false,clip,duration,clipLength:clip?safeVideoLength(prev):undefined,zoom,x,y,image:clip?'':image,type:6,start,follow:!!clip})
  prev=b
 }
 change();persist();refresh();toast(targets.length+'개 장면에 적용했어요')
}
