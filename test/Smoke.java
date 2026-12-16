package kr.jspyt.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import android.view.*;
import java.util.concurrent.*;
public class Smoke extends Instrumentation {
 WebView page;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 String eval(String code)throws Exception{
  ArrayBlockingQueue<String> q=new ArrayBlockingQueue<>(1);
  runOnMainSync(()->page.evaluateJavascript(code,r->q.offer(String.valueOf(r))));
  String v=q.poll(10,TimeUnit.SECONDS);if(v==null)throw new Exception("WebView timeout");return v;
 }
 void waitFor(String code)throws Exception{
  for(int i=0;i<225;i++){if("true".equals(eval(code)))return;Thread.sleep(400);}
  throw new Exception(code+" failed: "+eval("document.body.innerText.slice(-450)"));
 }
 public void onStart(){
  Bundle b=new Bundle();
  try{
   Activity act=startActivitySync(new Intent().setClassName("kr.jspyt.studio.doc35","kr.jspyt.studio.Studio").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->page=(WebView)((ViewGroup)((ViewGroup)act.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0));
   waitFor("typeof toggleFullscreen==='function' && typeof applyFont==='function' && !!window.Phone");
   waitFor("clean({scenes:[{repeat:false}]}).scenes[0].repeat && !clean({scenes:[{loopMode:'hold'}]}).scenes[0].repeat");Class<?> footage=act.getClassLoader().loadClass("kr.jspyt.studio.Footage");java.lang.reflect.Method sourceTime=footage.getDeclaredMethod("sourceTime",long.class,long.class,long.class,long.class,boolean.class);sourceTime.setAccessible(true);if(!sourceTime.invoke(null,5000000L,0L,11900000L,5000000L,true).equals(1900000L)||!sourceTime.invoke(null,5000000L,1000000L,3500000L,2000000L,true).equals(2500000L))throw new Exception("Loop frame math failed");b.putString("loop_math","PASS");
   eval("start({audio:false,scenes:[{type:6,blank:true,seconds:4,caption:'첫 장면'},{type:6,blank:true,seconds:4,caption:'둘째'}]});togglePlay()");waitFor("+document.getElementById('seek').value>=1");eval("stopPlay();scrubTo(5.2)");waitFor("s===1 && Math.abs(scenePlaybackOffset()-1.2)<.15 && timeLabel.textContent.startsWith('00:05')");eval("toggleFullscreen(true)");waitFor("document.body.classList.contains('preview-full')");eval("goBack()");waitFor("!document.body.classList.contains('preview-full')");eval("scrubTo(3.8);togglePlay()");waitFor("s===1 && playing");eval("stopPlay();updateTimeline()");b.putString("player","PASS");
   java.io.File font=new java.io.File("/system/fonts/Roboto-Regular.ttf");if(!font.isFile())throw new Exception("Test font unavailable");java.io.ByteArrayOutputStream fo=new java.io.ByteArrayOutputStream();try(java.io.InputStream fi=new java.io.FileInputStream(font)){byte[] buf=new byte[8192];int k;while((k=fi.read(buf))!=-1)fo.write(buf,0,k);}String encoded=android.util.Base64.encodeToString(fo.toByteArray(),android.util.Base64.NO_WRAP);
   eval("window.testFontParts=[]");for(int k=0;k<encoded.length();k+=24000)eval("window.testFontParts.push('"+encoded.substring(k,Math.min(encoded.length(),k+24000))+"')");
   eval("window.testFontData=window.testFontParts.join('');applyFont(new File([decodeFont(window.testFontData)],'test.ttf'))");waitFor("p.fontName==='test.ttf' && activeFontFace.status==='loaded' && !dirty && captionFont(p,60,900).includes('JSPYTCaption')");eval("window.fontProjectKey=key;goHome();start(JSON.parse(phone.read(window.fontProjectKey)),window.fontProjectKey)");waitFor("p.fontName==='test.ttf' && p.fontData===window.testFontData");eval("goHome()");b.putString("font","PASS");
   eval("mijigakDemo()");waitFor("p.scenes.length===11 && p.brand==='미지각'");eval("tab=7;refresh()");waitFor("panel.textContent.includes('제작 현황') && chaptersFor(p.scenes).length===11");eval("tab=8;refresh();p.uploadTitle='테스트 제목'");waitFor("uploadPackage().includes('테스트 제목') && parseSrt('1\\n00:00:00,000 --> 00:00:01,000\\nA').length===1");eval("p.scenes[0].visualGroup=1;p.scenes[1].visualGroup=1;batchState={project:p,at:0,kind:'photo',files:[{name:'001.jpg'}]}");waitFor("batchMapping('group')[0].length===2");eval("cancelBatch();goHome()");
   eval("window.confirm=()=>true;let bgcv=document.createElement('canvas');bgcv.width=16;bgcv.height=16;window.removalImage=bgcv.toDataURL('image/png');start({audio:false,scenes:[{type:6,image:window.removalImage,visualGroup:1,caption:'보존',say:'내레이션',seconds:4},{type:6,image:window.removalImage,visualGroup:1,caption:'둘째'},{type:6,image:window.removalImage,visualGroup:2,caption:'셋째'}]})");waitFor("panel.textContent.includes('사진 제거') && panel.textContent.includes('자료 그룹 배경 제거')");eval("removeBackground('photo')");waitFor("!p.scenes[0].image && p.scenes[1].image && p.scenes[0].caption==='보존' && p.scenes[0].say==='내레이션' && p.scenes[0].seconds===4 && !dirty");
   eval("selectScene(1);removeBackground('group')");waitFor("!p.scenes[1].image && !!p.scenes[2].image && !dirty");eval("goHome()");b.putString("background_removal","PASS");
   eval("let cv=document.createElement('canvas');cv.width=64;cv.height=36;let cg=cv.getContext('2d');cg.fillStyle='#29425a';cg.fillRect(0,0,64,36);cg.fillStyle='#ffffff';cg.fillRect(12,8,20,20);start({title:'Landscape test',fontData:window.testFontData,fontName:'test.ttf',audio:false,fps:30,scenes:[{type:6,image:cv.toDataURL('image/png'),motion:'in',caption:'첫 장면',seconds:1},{type:6,blank:true,caption:'두 번째',seconds:1,transition:'dissolve'}]});output();begin(false)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("landscape",eval("desc.textContent"));waitFor("renderTimes.length===queue.length && srtText(true).includes(' --> ')");
   eval("renderBox.close();goHome();start({title:'Vertical test',audio:false,fps:15,scenes:[{type:6,blank:true,caption:'세로 영상',seconds:1,short:true,transition:'fade'}]});tab=3;refresh();output();begin(true)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("vertical",eval("desc.textContent"));Context app=act.getApplicationContext();
   String id="00000000-0000-0000-0000-000000000001";
   android.net.Uri collection=android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
   try(android.database.Cursor cr=app.getContentResolver().query(collection,new String[]{"_id"},"width=1280",null,null)){
    if(!cr.moveToFirst())throw new Exception("No exported clip");
    app.getSharedPreferences("clips",0).edit().putString(id,ContentUris.withAppendedId(collection,cr.getLong(0)).toString()).commit();
   }
   eval("renderBox.close();goHome();start({title:'Recording test',audio:false,fps:15,scenes:[{type:6,blank:true,caption:'녹음',seconds:1},{type:6,blank:true,caption:'다음',seconds:1}]});tab=2;refresh();recordNow()");
   waitFor("!endMic.disabled");Thread.sleep(1150);eval("phone.endRecord()");
   waitFor("!micItem && scene().audioId.length>0");waitFor("JSON.parse(phone.peaks(scene().audioId)).length===96");eval("scene().voiceStart=.1;scene().voiceEnd=.8;scene().voiceGain=.7;scene().fxId=scene().audioId;scene().fxVolume=.1;scene().fxOffset=.1;change();refresh()");
   eval("scene().clip='"+id+"';scene().seconds=2;scene().start=0;scene().duration=2;scene().blank=false;scene().clipLength=1;scene().loopMode='auto';p.scenes[1].image='';p.scenes[1].seconds=1;window.confirm=()=>true;fillBackground();refresh()");
   waitFor("p.scenes[1].follow");waitFor("cacheImg.length>1000");eval("p.audio=false;scene().seconds=12;selectScene(0);togglePlay()");waitFor("liveActive && phone.livePlaying()");waitFor("scenePlaybackOffset()>2 && liveActive && phone.livePlaying()");eval("setPreviewQuality('low')");waitFor("p.previewQuality==='low' && phone.livePlaying() && phone.liveRenderEdge()>0 && phone.liveRenderEdge()<=640");eval("setPreviewQuality('high')");waitFor("p.previewQuality==='high' && phone.livePlaying()");eval("stopPlay();scrubTo(.6);togglePlay()");waitFor("phone.livePlaying() && scenePlaybackOffset()>=.6");eval("stopPlay();preview();scene().seconds=2;change();refresh()");waitFor("!phone.livePlaying()");b.putString("live_preview","PASS");
   eval("output();begin(false)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("recorded",eval("desc.textContent"));
   eval("renderBox.close();window.removalClip=scene().clip;window.removalAudio=scene().audioId;removeBackground('video')");waitFor("!p.scenes[0].clip && !p.scenes[0].follow && p.scenes[1].clip===window.removalClip && !p.scenes[1].follow && p.scenes[0].audioId===window.removalAudio && !dirty");eval("scene().clip=window.removalClip;scene().duration=2;scene().clipLength=1;scene().start=0;p.scenes[1].follow=true;change();refresh();removeBackground('chain')");waitFor("p.scenes.every(a=>!a.clip) && scene().audioId===window.removalAudio && !dirty");eval("scene().clip=window.removalClip;scene().duration=2;scene().clipLength=1;change();persist();refresh()");b.putString("video_removal","PASS");
   String audio=(String)new org.json.JSONTokener(eval("scene().audioId")).nextValue();Class<?> vb=act.getClassLoader().loadClass("kr.jspyt.studio.VoiceBatch");java.lang.reflect.Method split=vb.getDeclaredMethod("splitFile",act.getClass(),java.io.File.class,String.class);split.setAccessible(true);org.json.JSONArray parts=(org.json.JSONArray)split.invoke(null,act,new java.io.File(app.getFilesDir(),"audio/"+audio+".wav"),"{\"weights\":[1,1]}");if(parts.length()!=2)throw new Exception("Voice split failed");b.putString("voice_split","PASS");
   Class<?> bc=act.getClassLoader().loadClass("kr.jspyt.studio.BundleIO");java.lang.reflect.Method write=bc.getDeclaredMethod("write",act.getClass(),String.class,java.io.OutputStream.class),restore=bc.getDeclaredMethod("restore",act.getClass(),java.io.InputStream.class);write.setAccessible(true);restore.setAccessible(true);String payload=(String)new org.json.JSONTokener(eval("packed()")).nextValue();java.io.ByteArrayOutputStream archive=new java.io.ByteArrayOutputStream();write.invoke(null,act,payload,archive);String imported=(String)restore.invoke(null,act,new java.io.ByteArrayInputStream(archive.toByteArray()));waitFor("JSON.parse(phone.read('"+imported+"')).scenes.length===2");b.putString("backup","PASS");eval("renderBox.close();goHome();start({title:'60fps test',fps:60,audio:false,scenes:[{type:6,blank:true,seconds:1,caption:'60 fps'}]})");waitFor("p.fps===60");if("true".equals(eval("phone.supportsRate(1280,720,60)"))){eval("output();begin(false)");waitFor("!running && desc.textContent.startsWith('Movies/')");b.putString("fps60",eval("desc.textContent"));}else b.putString("fps60","encoder unsupported");b.putString("verification","PASS");finish(-1,b);
  }catch(Throwable e){b.putString("error",android.util.Log.getStackTraceString(e));finish(0,b);}
 }
}
