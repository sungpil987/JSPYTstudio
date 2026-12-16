// Native MediaPlayer preview. Canvas draws only the caption/gradient overlay once per scene.
let liveToken=0,liveActive=false,liveFailed='',liveRectKey='',liveOverlayTimer=0,lastLiveSync=0,liveScene=null;
function liveKey(a){return a&&a.clip?a.clip:''}
function resetLiveFallback(){liveFailed=''}
function previewScale(q){return q.previewQuality==='high'?1:q.previewQuality==='low'?1/3:1/2}
function previewEdge(){return p.previewQuality==='high'?1920:p.previewQuality==='low'?640:960}
function updatePreviewMode(){if(!p)return;$('previewMode').textContent=liveActive?'실시간 영상 · '+(p.previewQuality==='high'?'고화질':p.previewQuality==='low'?'절전':'균형'):scene().clip?(p.livePreview?'영상 프레임 · 정지/탐색':'프레임 미리보기'):'사진 미리보기'}
function setPreviewQuality(q){if(!p||!['low','balanced','high'].includes(q)||running)return;p.previewQuality=q;resetLiveFallback();change();updatePreviewMode()}
function clipContinuity(a){let list=p.scenes,idx=list.indexOf(a);if(idx<0||!a.clip)return {start:a.start,offset:0};let first=idx;while(first>0&&list[first].follow&&list[first-1].clip===a.clip)first--;let offset=0;for(let i=first;i<idx;i++)offset+=seconds(list[i]);return {start:list[first].start,offset}}
function previewClipStart(a){return clipContinuity(a).start}
function previewClipOffset(a){return clipContinuity(a).offset}
function syncLiveClock(){if(!liveActive||liveScene!==scene()||!playing)return;let now=performance.now();if(now-lastLiveSync<350)return;lastLiveSync=now;phone.syncLive(liveToken,previewClipOffset(scene())+scenePlaybackOffset())}
function canLivePreview(a){return !!(p&&p.livePreview&&playing&&!running&&a&&a.type===6&&a.clip&&liveFailed!==liveKey(a))}
function hideLivePreview(){if(liveActive){liveActive=false;liveScene=null;liveToken++;liveRectKey='';phone.stopLive();updatePreviewMode()}clearTimeout(liveOverlayTimer)}
function liveBounds(){let v=$('screenView'),r=v.getBoundingClientRect(),scale=window.devicePixelRatio||1,aspect=v.width/Math.max(1,v.height),w=Math.min(r.width,r.height*aspect),h=w/aspect;return {left:Math.round((r.left+(r.width-w)/2)*scale),top:Math.round((r.top+(r.height-h)/2)*scale),width:Math.round(w*scale),height:Math.round(h*scale),visible:!document.hidden&&!document.querySelector('dialog[open]')&&!editor.hidden&&w>0&&h>0}}
function syncLiveBounds(){if(!liveActive)return;let b=liveBounds(),k=JSON.stringify(b);if(k!==liveRectKey){liveRectKey=k;phone.liveBounds(k)}}
async function showLivePreview(){let a=scene(),project=p,seq=++serial,token=++liveToken;liveActive=true;liveScene=a;lastLiveSync=performance.now();liveRectKey='';updatePreviewMode();try{let c=document.createElement('canvas');await draw(c,a,tab===3,false,s,true);if(seq!==serial||token!==liveToken||p!==project||!canLivePreview(a))return;let v=$('screenView');if(v.width!==c.width||v.height!==c.height){v.width=c.width;v.height=c.height}let b=liveBounds();liveRectKey=JSON.stringify(b);let spec={...b,id:a.clip,token,start:previewClipStart(a),offset:previewClipOffset(a)+scenePlaybackOffset(),length:safeVideoLength(a),repeat:a.repeat,zoom:a.zoom,x:a.x,y:a.y,edge:previewEdge()};phone.startLive(JSON.stringify(spec),c.toDataURL('image/png').split(',')[1]);}catch(e){nativeLiveError(token)}}
function nativeLiveError(token){if(token!==liveToken||!p)return;liveFailed=liveKey(scene());hideLivePreview();toast('원본 영상 재생 불가 · 기본 미리보기 사용');preview()}
window.addEventListener('scroll',syncLiveBounds,{passive:true});window.addEventListener('resize',syncLiveBounds);document.addEventListener('visibilitychange',syncLiveBounds);
new MutationObserver(syncLiveBounds).observe(document.body,{subtree:true,attributes:true,attributeFilter:['open','hidden']});
if(typeof ResizeObserver!=='undefined')new ResizeObserver(syncLiveBounds).observe($('previewWrap'));
library();
