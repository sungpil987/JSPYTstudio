let renderTimes=[],renderProject='',audioTarget=null;
const validAudio=v=>/^[a-f0-9-]{36}$/.test(v||'')?v:'';
function resetTiming(){renderTimes=[];renderProject=''}
function sceneTiming(i,end){renderTimes[i]=end}
function fmt(t){t=Math.max(0,Math.floor(t||0));return String(Math.floor(t/60)).padStart(2,'0')+':'+String(t%60).padStart(2,'0')}
function srtTime(t){let n=Math.max(0,Math.round(t*1000));return [Math.floor(n/3600000),Math.floor(n/60000)%60,Math.floor(n/1000)%60].map(x=>String(x).padStart(2,'0')).join(':')+','+String(n%1000).padStart(3,'0')}
function parseDoc(text){let chapter='',out=[];for(let raw of text.split(/\r?\n/)){let l=raw.trim();if(!l)continue;if(/^#{1,6}\s|^CHAPTER\b|^챕터\s*\d/i.test(l)){chapter=l.replace(/^#+\s*/,'');continue}for(let line of split(l)){if(line.length>300)throw Error('300자 넘는 문장은 나눠 주세요');out.push({type:6,chapter,tag:chapter,caption:line,say:line,seconds:Math.max(3,Math.ceil(line.length/5)),short:false})}}if(!out.length||out.length>400)throw Error('대본을 1~400장면으로 가져오세요');return out}
fromText=function(){try{let a=parseDoc(scriptText.value);start({title:newTitle.value.trim()||a[0].caption.slice(0,24),brand:newBrand.value.trim()||'미지각',tint:'#ffffff',color:'#76c5db',italic:false,badge:false,scenes:a});scriptBox.close()}catch(e){toast(e.message)}};
function mijigakDemo(){let entries=[
['00 · 프롤로그','평범한 어느 날 아침. 모든 인간이 한순간에 사라졌습니다.','출근길 → 텅 빈 횡단보도','busy city morning traffic'],
['01 · 첫 1시간','기계는 움직이지만 그 기계를 관리할 사람은 없습니다.','무인 공장, 정차 차량, 빈 집','automated factory'],
['02 · 24시간','전력망은 생산과 소비의 균형을 유지해야 합니다. 도시마다 정전 시점은 다릅니다.','도시 야경 → 정전','https://www.eia.gov/'],
['03 · 일주일','배수 펌프가 멈춘 일부 지하 공간에는 물이 차오를 수 있습니다. 원자로의 잔열도 관리가 필요합니다.','지하철, 발전소','https://www.nrc.gov/'],
['04 · 한 달','인간에게 의존하던 동물은 새로운 환경에서 살아남아야 합니다.','반려동물, 야생동물','wildlife forest deer'],
['05 · 1년','도시는 아직 서 있지만 작은 틈으로부터 자연이 돌아옵니다.','새싹, 프리피야트 실제 기록','https://commons.wikimedia.org/'],
['06 · 10년','기후와 토양에 따라 도시마다 다른 생태계가 만들어집니다.','녹지와 폐도시','https://doi.org/10.1016/j.cub.2015.08.017'],
['07 · 100년','철근과 콘크리트는 습기와 풍화의 영향을 받습니다. 모든 건물이 같은 속도로 무너지지는 않습니다.','같은 도시의 미래, 부식된 구조물','concrete corrosion'],
['08 · 1000년','종이와 저장장치, 우리가 남긴 물질은 서로 다른 속도로 변합니다.','도서관, 서버실, 플라스틱','https://marinedebris.noaa.gov/'],
['09 · 1만 년','보존 조건이 좋다면 인류의 흔적은 아주 먼 미래에도 발견될 수 있습니다.','유적, 보이저, 골든 레코드','https://science.nasa.gov/mission/voyager/golden-record-contents/'],
['10 · 에필로그','인간이 없어도 지구의 시간은 흐릅니다. 세상은 아직 해석되지 않았습니다.','숲, 현재의 도시, 지구','https://images.nasa.gov/']];
start({title:'EP.001 인류가 사라진 세계 · 예제',brand:'미지각',series:'SIMULATION 001',tint:'#ffffff',color:'#76c5db',italic:false,badge:false,scenes:entries.map(([chapter,say,asset,source])=>({type:6,chapter,tag:chapter,caption:say,say,asset,source,seconds:Math.max(4,Math.ceil(say.length/5)),short:false}))})}
function template(kind){let names=kind==='mystery'?['사건의 시작','배경','기록과 증거','가설','검증과 반론','결론']:['가상의 상황','조건 설정','즉각적인 변화','연쇄 효과','장기 변화','결론'];start({title:'새 다큐',brand:'미지각',series:kind==='mystery'?'MYSTERY FILE':'SIMULATION',italic:false,badge:false,tint:'#ffffff',color:kind==='mystery'?'#d6b477':'#76c5db',scenes:names.map(chapter=>({type:6,chapter,tag:chapter,blank:true,seconds:4,short:false}))})}
function docFields(x){return '<div class="card"><b>챕터 / 자료</b>'+field('chapter','챕터 이름')+field('visualGroup','자료 그룹 번호 (0 = 미지정)','scene()','number')+field('asset','필요한 사진·영상 / 생성 프롬프트','scene()','area')+field('source','출처 / 라이선스','scene()','area')+'<label><input type="checkbox" '+(x.blank?'checked':'')+' onchange="scene().blank=this.checked;change()"> 검은 배경 허용</label><div class="row"><button onclick="phone.copyText(scene().asset)">자료 문구 복사</button><button onclick="phone.copyText(scene().source)">출처 복사</button></div></div>'}
function assetsUI(){let missing=p.scenes.filter(a=>a.type===6&&!a.blank&&!a.image&&!a.clip).length;return '<div class="card"><b>제작 현황</b><h2>'+p.scenes.length+'개 장면 · 빈 배경 '+missing+'개</h2><div class="row"><button onclick="jumpMissing()">다음 빈 배경</button><button onclick="copyAssets()">자료 목록 복사</button></div><label>챕터 또는 검색어</label><input placeholder="장면 / 자료 / 출처" oninput="filterAssets(this.value)"><div id="assetList">'+assetRows('')+'</div></div>'}
function assetRows(q){q=q.toLowerCase();return p.scenes.map((a,i)=>({a,i})).filter(({a})=>[a.chapter,a.asset,a.caption,a.source].join(' ').toLowerCase().includes(q)).map(({a,i})=>'<div class="asset"><button onclick="s='+i+';tab=0;refresh();scrollTo(0,0)">'+(i+1)+'</button><span><small>'+esc(a.chapter||'챕터 없음')+'</small><br>'+esc(a.asset||a.caption||'자료 없음')+'<br><small class="'+(a.image||a.clip||a.blank?'good':'need')+'">'+(a.clip?'영상 연결':a.image?'사진 연결':a.blank?'검은 화면':'배경 필요')+(a.audioId||a.take?' · 더빙 연결':'')+'</small></span></div>').join('')||'<p>일치하는 장면 없음</p>'}
function filterAssets(q){$('assetList').innerHTML=assetRows(q)}
function jumpMissing(){let i=p.scenes.findIndex((a,i)=>i>s&&a.type===6&&!a.image&&!a.clip&&!a.blank);if(i<0)i=p.scenes.findIndex(a=>a.type===6&&!a.image&&!a.clip&&!a.blank);if(i<0)return toast('빈 배경 없음');s=i;tab=0;refresh();scrollTo(0,0)}
function copyAssets(){phone.copyText(p.scenes.map((a,i)=>(i+1)+'. '+a.chapter+'\n'+a.asset+'\n'+a.source).join('\n\n'))}
function audioControls(x){return '<div class="card"><b>외부 음성 파일</b><p>'+esc(x.audioId?x.audioName+' · '+x.audioSeconds.toFixed(1)+'초':'연결 없음')+'</p><div class="row"><button onclick="chooseAudio(false)">MP3·WAV·M4A 가져오기</button>'+(x.audioId?'<button onclick="hear()">듣기</button><button onclick="scene().audioId=\'\';scene().audioSeconds=0;change();refresh()">해제</button>':'')+'</div><small>기기가 해독할 수 있는 오디오 · 최대 120초. 연결된 음성은 기본 TTS보다 우선합니다.</small></div>'}
function musicUI(){return '<div class="card"><b>전체 영상 배경음악</b><h3>'+esc(p.musicName||'배경음악 없음')+'</h3><div class="row"><button onclick="chooseAudio(true)">음악 파일 추가</button>'+(p.musicId?'<button onclick="listenMusic(p.musicId)">원본 듣기</button><button onclick="p.musicId=\'\';p.musicName=\'\';change();refresh()">해제</button>':'')+'</div>'+range('musicVolume','음량 (0~1)',0,1,'p')+'<label><input type="checkbox" '+(p.musicLoop?'checked':'')+' onchange="p.musicLoop=this.checked;change()"> 끝나면 반복</label><button class="wide" onclick="phone.stop()">듣기 정지</button><small>길이 제한 없이 기기 저장 공간에 맞춰 가져옵니다. 재생 시 음악과 더빙을 함께 들을 수 있어요.</small></div>'}
function listenMusic(id){stopPlay();phone.listenFile(id)}
function chooseAudio(music){
 stopPlay();audioTarget={p,scene:music===true?null:scene(),music:music===true,kind:typeof music==='string'?music:'voice'};
 if(music===true||music==='bg'||music==='fx'){productionBusy=true;phone.pickMusic();return}
 $('audioFile').click();
}
function musicResult(data,error){
 let target=audioTarget;audioTarget=null;productionBusy=false;
 if(error)return toast(error);
 if(!data||!validAudio(data.id)||!target||target.p!==p||(!target.music&&!p.scenes.includes(target.scene)))return toast('음악 연결을 적용하지 못했어요');
 if(target.music){p.musicId=data.id;p.musicName=data.name}
 else if(target.kind==='bg')Object.assign(target.scene,{bgId:data.id,bgName:data.name});
 else Object.assign(target.scene,{fxId:data.id,fxName:data.name});
 change();persist();refresh();toast('음악 연결 완료 · 재생을 눌러 확인하세요');
}
$('audioFile').onchange=async()=>{let file=$('audioFile').files[0],target=audioTarget,ac;try{if(!file||!target)return;if(file.size>50000000)throw Error('50MB 이하 파일을 선택하세요');toast('음성 변환 중');let C=window.AudioContext||window.webkitAudioContext;if(!C)throw Error('오디오 변환 미지원');ac=new C();let a=await ac.decodeAudioData(await file.arrayBuffer()),limit=120;if(a.duration>limit+.05)throw Error('최대 '+limit+'초 파일을 선택하세요');if(target.p!==p||(!target.music&&!p.scenes.includes(target.scene)))throw Error('프로젝트가 변경됐어요');
let length=Math.max(1,Math.floor(a.duration*16000)),wav=new Uint8Array(44+length*2),d=new DataView(wav.buffer),str=(at,t)=>[...t].forEach((c,i)=>wav[at+i]=c.charCodeAt(0));
str(0,'RIFF');d.setUint32(4,36+length*2,true);str(8,'WAVEfmt ');d.setUint32(16,16,true);d.setUint16(20,1,true);d.setUint16(22,1,true);d.setUint32(24,16000,true);d.setUint32(28,32000,true);d.setUint16(32,2,true);d.setUint16(34,16,true);str(36,'data');d.setUint32(40,length*2,true);
let data=Array.from({length:a.numberOfChannels},(_,i)=>a.getChannelData(i));for(let i=0;i<length;i++){let at=i*a.sampleRate/16000,k=Math.min(a.length-1,Math.floor(at)),z=Math.min(a.length-1,k+1),v=0;for(let ch of data)v+=(ch[k]+(ch[z]-ch[k])*(at-k))/data.length;d.setInt16(44+i*2,Math.round(Math.max(-1,Math.min(1,v))*32767),true)}
let binary='';for(let i=0;i<wav.length;i+=16384)binary+=String.fromCharCode(...wav.subarray(i,i+16384));let id=phone.storeAudio(btoa(binary));if(!id)throw Error('음성 저장 실패');if(target.music){p.musicId=id;p.musicName=file.name}else if(target.kind==='bg')Object.assign(target.scene,{bgId:id,bgName:file.name});else if(target.kind==='fx')Object.assign(target.scene,{fxId:id,fxName:file.name});else Object.assign(target.scene,{audioId:id,audioName:file.name,audioSeconds:a.duration,continuous:false,voiceStart:0,voiceEnd:0,take:''});change();persist();refresh();toast('음성 연결 완료')
}catch(e){toast(e.message||'음성 변환 실패')}finally{if(ac)ac.close().catch(()=>{});$('audioFile').value='';audioTarget=null}};
function srtText(actual){let a=actual?queue:p.scenes,at=0,n=0;return a.map((x,i)=>{let end=actual?renderTimes[i]:at+seconds(x),start=at;at=end;return x.caption.trim()?(++n)+'\n'+srtTime(start)+' --> '+srtTime(end)+'\n'+subtitleText(x.caption,p)+'\n':''}).filter(Boolean).join('\n')}
function saveSrt(actual){if(actual&&(renderProject!==key||renderTimes.length!==queue.length))return toast('먼저 영상 출력');phone.exportText(srtText(actual),'JSPYT_'+(actual?'actual':'estimated')+'_'+Date.now()+'.srt','application/x-subrip')}
function projectExtras(){return '<div class="card"><b>프로젝트 도구</b>'+field('series','시리즈 번호','p')+'<div class="row"><button onclick="saveSrt(false)">예상 SRT 저장</button><button onclick="phone.copyText(p.scenes.map(x=>x.say||x.caption).join(\'\\n\'))">전체 대본 복사</button></div><button class="wide" onclick="phone.copyText(p.scenes.map(x=>x.source).filter(Boolean).filter((x,i,a)=>a.indexOf(x)===i).join(\'\\n\'))">출처 목록 복사</button><small>실제 SRT는 MP4 저장 완료 화면에서 저장하세요.</small>'+fpsUI()+bundleUI()+'</div>'}
