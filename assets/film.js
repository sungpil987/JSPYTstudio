let micItem=null,micTimer=0,clipTimer,clipTime=0,clipIndex=0,cacheKey='',cacheImg='',pendingItem
// Explicit newlines take priority over automatic sentence breaks.
function subtitleText(text,q){
 let value=String(text||'').replace(/\r\n?/g,'\n');
 return q.subtitleSentences!==false&&!value.includes('\n')?split(value).join('\n'):value;
}
function wrapSubtitleLines(g,text,max){
 let lines=[];
 for(let paragraph of text.split('\n')){
  let line='';
  for(let word of paragraph.trim().split(/\s+/).filter(Boolean)){
   let joined=line?line+' '+word:word;
   if(g.measureText(joined).width<=max){line=joined;continue}
   if(line){lines.push(line);line=''}
   if(g.measureText(word).width<=max){line=word;continue}
   for(let ch of word){
    if(line&&g.measureText(line+ch).width>max){lines.push(line);line=''}
    line+=ch;
   }
  }
  lines.push(line);
 }
 return lines;
}
function subtitleLayout(g,item,q,max,initial,fontAt,preferred,height){
 let text=subtitleText(item.caption,q),target=Math.max(preferred,text.split('\n').length),size=initial,lines;
 for(;;){
  g.font=fontAt(size);lines=wrapSubtitleLines(g,text,max);
  if((lines.length<=target||size<=30)&&lines.length*size*1.24<=height||size<=12)break;
  size=Math.max(12,size-2);
 }
 return {size,lines};
}
function formatSceneCaption(){
 let x=scene(),lines=split(x.caption);
 if(!lines.length)return;
 if(!x.say)x.say=x.caption;
 x.caption=lines.join('\n');change();refresh();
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
 if(item.mediaIllustration&&!item.mediaFallback){g.save();g.font=captionFont(q,vert?28:25,400);g.textAlign='right';g.fillStyle='#e5eff5';g.shadowColor='#000';g.shadowBlur=4;g.fillText('설명용 자료 화면',W-x,vert?235:top+45);g.restore()}
 g.save();g.shadowBlur=9;g.shadowColor='#000';g.fillStyle='#fff';g.textAlign='left';g.font=captionFont(q,50,400,'italic')
 g.fillText(item.tag,x,top,W*.70);g.restore()
 if(q.badge){
  g.fillStyle=q.tint;g.beginPath();g.arc(W-x-58,top,58,0,Math.PI*2);g.fill()
  g.textAlign='center';g.fillStyle='#14222b';g.font=captionFont(q,30,700);g.fillText(q.brand.slice(0,8),W-x-58,top,96)
 }
 let max=W*(vert?.80:.88),y=H*(vert?.79:.90)-q.lift*H;
 let {size,lines}=subtitleLayout(g,item,q,max,Math.round((vert?58:61)*q.size),n=>captionFont(q,n,900),vert?4:2,Math.max(H*.12,y-H*.14));
 g.textAlign='center';g.fillStyle=q.tint;g.strokeStyle='rgba(0,0,0,.56)';g.lineWidth=5;g.lineJoin='round'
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
 Object.assign(pendingItem,{type:6,blank:false,follow:false,image:'',mediaCredit:'',mediaReview:false,mediaIllustration:false,mediaFallback:false,clip:id,start:0,duration,clipLength:duration,loopMode:'auto',repeat:true,zoom:1,x:.5,y:.5})
 change();refresh();toast('배경 영상 연결 · 원본 소리 끔')
}
function safeVideoLength(x){return Math.max(.1,Math.min(Math.max(.1,(x.duration||.1)-(x.start||0)),x.clipLength||x.duration||.1))}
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
 return '<div class="card"><small>원본 '+x.duration.toFixed(1)+'초 · 장면 길이에 맞춰 재생</small>'+
 '<label>재생 시작　<span>'+x.start.toFixed(1)+'초</span></label><input type="range" min="0" max="'+maxStart.toFixed(1)+'" step=".1" value="'+x.start.toFixed(1)+'" oninput="clampClipStart(scene(),this.value);syncClipUI(this)">'+
 '<input type="number" aria-label="재생 시작 초" min="0" max="'+maxStart.toFixed(1)+'" step=".1" value="'+x.start.toFixed(1)+'" oninput="clampClipStart(scene(),this.value);syncClipUI(this)">'+
 '<label>재생 길이　<span>'+safeVideoLength(x).toFixed(1)+'초</span></label><input type="range" min=".1" max="'+maxLength.toFixed(1)+'" step=".1" value="'+safeVideoLength(x).toFixed(1)+'" oninput="clampClipLength(scene(),this.value);syncClipUI(this)">'+
 '<input type="number" aria-label="재생 길이 초" min=".1" max="'+maxLength.toFixed(1)+'" step=".1" value="'+safeVideoLength(x).toFixed(1)+'" oninput="clampClipLength(scene(),this.value);syncClipUI(this)">'+
 loopUI(x)+'</div>'
}
function loopUI(x){return '<label>영상이 장면보다 짧을 때</label><select onchange="setLoopMode(this.value)"><option value="auto" '+(x.loopMode!=='hold'?'selected':'')+'>자동 반복 (권장)</option><option value="hold" '+(x.loopMode==='hold'?'selected':'')+'>마지막 화면 유지</option></select><small>자동 반복은 선택 구간을 반복하고 장면 종료 시 자릅니다. 더빙·자막 길이는 변경하지 않아요.</small>'}
function setLoopMode(mode){let a=scene();a.loopMode=mode==='hold'?'hold':'auto';a.repeat=a.loopMode==='auto';change();refresh()}
function allAutoLoop(){if(!p||running||productionBusy)return;if(!confirm('모든 영상 장면을 자동 반복으로 바꿀까요?'))return;stopPlay();let count=0;for(let a of p.scenes)if(a.clip){a.loopMode='auto';a.repeat=true;count++}change();persist();refresh();toast(count+'개 영상에 자동 반복 적용')}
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
 backgroundRemovalUI(x)+(x.clip?clipControls(x)+(x.follow?'<div class="row"><small>앞 장면의 배경 영상 뒤에서 이어져요</small><button onclick="scene().follow=false;change();refresh()">시작점 직접 지정</button></div>':'')+'<div class="row"><button onclick="carry()">다음 장면에 이어 붙이기</button></div>':'')+
 ((x.image||x.clip)?'<button style="width:100%;color:#bdefff" onclick="fillBackground()">다음 빈 장면까지 배경 이어 쓰기</button>':'')+field('tag','왼쪽 위 이름 · 비우면 숨김')+'<button class="ghost" onclick="filmAll()">전체 장면에 다큐 형식 적용</button>'
}
function carry(){
 let a=scene(),b=p.scenes[s+1];if(!b)return toast('다음 장면을 먼저 추가하세요')
 let {clip,duration,zoom,x,y}=a
 Object.assign(b,{blank:false,image:'',clip,duration,clipLength:safeVideoLength(a),loopMode:a.loopMode,repeat:a.repeat,zoom,x,y,follow:true,type:6,start:Math.round(Math.min(duration-safeVideoLength(a),a.start+seconds(a))*10)/10})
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
 if(playing)clipTimer=setTimeout(()=>requestThumb(scene()),p.previewQuality==='low'?130:80)
}
function requestThumb(a){
 clearTimeout(clipTimer)
 if(!a.clip||a.type!==6||running)return
 phone.thumb(a.clip,previewClipStart(a),previewClipOffset(a)+scenePlaybackOffset(),safeVideoLength(a),++clipIndex,a.repeat,previewEdge())
}
function recordUI(x){
 return '<div class="card"><b>내 목소리'+(x.audioId?' · '+x.audioSeconds.toFixed(1)+'초':x.take?' · '+takeLength(x).toFixed(1)+'초':'')+'</b><p>'+esc(x.say||x.caption||'먼저 장면에서 자막을 입력하세요.')+'</p><div class="row"><button style="background:#ff7366;color:#191419" onclick="recordNow()">'+(x.take||x.audioId?'다시 녹음':'● 녹음')+'</button>'+(x.take?'<button onclick="hear()">▶ 듣기</button><button onclick="dropTake()">삭제</button>':'')+'</div><small>녹음이 있으면 이 장면은 내 목소리로 저장돼요.</small></div>'
}
function takeLength(a){return Math.max(0,(a.take.length*.75-44)/32000)}
function seconds(a){if(p&&p.autoDuration!==false){let d=a.audioId&&a.audioSeconds>0?voiceDuration(a):a.take?takeLength(a):0;if(d>0)return Math.max(.02,Math.ceil(d*p.fps-1e-7)/p.fps);if(p.audio&&(a.say||a.caption).trim())return Math.max(.1,(a.say||a.caption).length/5/p.speed)}if(a.continuous&&a.audioId)return Math.max(.2,a.seconds,voiceDuration(a));return Math.max(1,a.seconds,a.audioId?voiceDuration(a)+.25:a.take?takeLength(a)+.25:p.audio?(a.say||a.caption).length/5/p.speed:0)}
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
  let id=phone.storeAudio(data);if(!id){msg='녹음 저장 실패'}else{Object.assign(micItem,{take:'',continuous:false,voiceStart:0,voiceEnd:0,audioId:id,audioName:'직접 녹음',audioSeconds:Math.max(0,(data.length*.75-44)/32000)});change();persist();refresh();msg='내 목소리 저장 완료'}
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
  Object.assign(b,{blank:false,clip,duration,clipLength:clip?safeVideoLength(prev):undefined,loopMode:clip?a.loopMode:'auto',repeat:clip?a.repeat:true,zoom,x,y,image:clip?'':image,type:6,start,follow:!!clip})
  prev=b
 }
 change();persist();refresh();toast(targets.length+'개 장면에 적용했어요')
}

function adjacentBackgrounds(){
 let a=scene(),ids=[s];if(!a.clip&&!a.image)return [];
 for(let i=s+1;i<p.scenes.length;i++){
  let b=p.scenes[i],same=a.clip?b.clip===a.clip&&b.follow:!b.clip&&b.image===a.image;
  if(!same)break;ids.push(i);
 }return ids;
}
function backgroundGroup(){
 let a=scene();return a.visualGroup?p.scenes.map((b,i)=>b.visualGroup===a.visualGroup&&(b.image||b.clip)?i:-1).filter(i=>i>=0):[];
}
function backgroundRemovalUI(a){
 if(!a.image&&!a.clip)return '<small>연결된 배경 없음</small>';
 let out='<div class="card"><b>배경 제거</b><div class="row">';
 if(a.image)out+='<button class="danger" onclick="removeBackground(\'photo\')">사진 제거</button>';
 if(a.clip)out+='<button class="danger" onclick="removeBackground(\'video\')">영상 제거</button>';
 out+='</div><button class="wide danger" onclick="removeBackground(\'all\')">현재 장면 배경 모두 제거</button>';
 let adjacent=adjacentBackgrounds(),group=backgroundGroup();
 if(adjacent.length>1)out+='<button class="wide danger" onclick="removeBackground(\'chain\')">현재부터 이어진 배경 제거 ('+adjacent.length+'장면)</button>';
 if(group.length>1)out+='<button class="wide danger" onclick="removeBackground(\'group\')">자료 그룹 배경 제거 ('+group.length+'장면)</button>';
 return out+'<small>대본·자막·더빙·장면 길이와 휴대폰 원본 파일은 그대로 유지됩니다.</small></div>';
}
function detachBackgrounds(indices,kind){
 const list=p.scenes,targets=new Set(indices);
 // Snapshot effective video starts before breaking any follow chain.
 const starts=list.map(a=>a.start);
 for(let i=1;i<list.length;i++){let a=list[i],b=list[i-1];if(a.clip&&a.follow&&a.clip===b.clip)starts[i]=Math.min(starts[i-1]+seconds(b),Math.max(0,a.duration-safeVideoLength(a)))}
 for(let i of targets){
  let a=list[i];if(!a)continue;
  if(kind!=='video')a.image='';
  if(kind!=='photo')Object.assign(a,{clip:'',follow:false,start:0,duration:0,clipLength:.1,loopMode:'auto',repeat:true});
  if(!a.clip&&!a.image){a.blank=false;a.mediaCredit='';a.mediaReview=false;a.mediaIllustration=false;a.mediaFallback=false;}
 }
 // Remaining scenes keep their previous calculated starting position.
 for(let i=0;i<list.length;i++){
  let a=list[i];
  if(a.follow&&(!a.clip||i===0||list[i-1].clip!==a.clip)){
   a.follow=false;if(a.clip)a.start=starts[i];
  }
 }
}
function removeBackground(kind){
 if(!p||running||productionBusy)return;
 let ids=kind==='chain'?adjacentBackgrounds():kind==='group'?backgroundGroup():[s];
 ids=ids.filter(i=>{let a=p.scenes[i];return kind==='photo'?!!a.image:kind==='video'?!!a.clip:!!(a.image||a.clip)});
 if(!ids.length)return toast('제거할 배경이 없어요');
 if(!confirm(ids.length+'개 장면의 '+(kind==='photo'?'사진':kind==='video'?'영상':'배경')+'을 제거할까요? 자막과 더빙, 원본 파일은 유지됩니다.'))return;
 stopPlay();detachBackgrounds(ids,kind);clearTimeout(clipTimer);clipIndex++;cacheKey='';cacheImg='';phone.releaseClip();change();persist();refresh();toast(dirty?'배경 제거됨 · 저장 공간을 확인하세요':ids.length+'개 장면 배경 제거 완료');
}
