package kr.jspyt.studio;
import android.app.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.speech.tts.*;
import android.content.*;
import android.net.Uri;
import android.util.Base64;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import org.json.*;

public class Studio extends Activity {
 final Narrator mic=new Narrator(this);
 final PreviewMix previewMix=new PreviewMix(this);
 final AutoMedia autoMedia=new AutoMedia(this);
 final NeuralVoice neural=new NeuralVoice(this);
 final RunwayVideo runway=new RunwayVideo(this);
 final NightmareImage nightmare=new NightmareImage(this);
 final ArrayList<JSONObject> clips=new ArrayList<>();
 final ExecutorService previews=Executors.newSingleThreadExecutor();
 volatile int latest;
 Footage previewSource;String previewId="";
 void resetPreview(){
  if(previewSource!=null)previewSource.close();previewSource=null;previewId="";
 }
 public void onRequestPermissionsResult(int code,String[] perms,int[] results){
  super.onRequestPermissionsResult(code,perms,results);
  if(code==12)js("permissionDone("+(results.length>0&&results[0]==0)+")");
 }
 WebView web; android.widget.FrameLayout root; LivePreview live; volatile TextToSpeech tts;volatile boolean ready,cancel,dead,busy;
 ExecutorService jobs=Executors.newSingleThreadExecutor(); File dir;
 ValueCallback<Uri[]> chooser; String backup,bundleData,narrationPlan;volatile boolean bundleBusy;
 volatile String waiting="";volatile CountDownLatch latch;volatile boolean spoken;
 ArrayList<Integer> ends=new ArrayList<>();int width,height,fps=30;boolean sound;
 void js(String s){runOnUiThread(()->{if(!dead)web.evaluateJavascript(s,null);});}
 public void onCreate(Bundle b){
  super.onCreate(b);dir=new File(getCacheDir(),"render");dir.mkdirs();clear();
  web=new WebView(this);web.setBackgroundColor(0xff111319);
  if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
  WindowManager.LayoutParams attrs=getWindow().getAttributes();attrs.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;getWindow().setAttributes(attrs);
  web.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets safe=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(safe.left,safe.top,safe.right,safe.bottom);}else{android.view.DisplayCutout cut=i.getDisplayCutout();int l=cut==null?0:cut.getSafeInsetLeft(),t=cut==null?0:cut.getSafeInsetTop(),r=cut==null?0:cut.getSafeInsetRight(),bottom=cut==null?0:cut.getSafeInsetBottom();v.setPadding(Math.max(l,i.getSystemWindowInsetLeft()),Math.max(t,i.getSystemWindowInsetTop()),Math.max(r,i.getSystemWindowInsetRight()),Math.max(bottom,i.getSystemWindowInsetBottom()));}return WindowInsets.CONSUMED;});
  web.getSettings().setJavaScriptEnabled(true);web.getSettings().setAllowFileAccess(false);
  web.getSettings().setAllowContentAccess(false);web.getSettings().setBlockNetworkLoads(true);
  web.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}});
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onJsConfirm(WebView w,String url,String msg,JsResult result){
    new AlertDialog.Builder(Studio.this).setMessage(msg).setNegativeButton("취소",(d,i)->result.cancel()).setPositiveButton("확인",(d,i)->result.confirm()).setOnCancelListener(d->result.cancel()).show();return true;
   }
   public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams p){
    if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;
    boolean multi=p.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE;
    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(multi?"image/*":"*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multi),7);return true;
   }
  });
  root=new android.widget.FrameLayout(this);root.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));live=new LivePreview(this,root);setContentView(root);immersive();web.requestApplyInsets();web.addJavascriptInterface(new Bridge(),"Phone");web.loadUrl("file:///android_asset/index.html");
  tts=new TextToSpeech(this,status->runOnUiThread(()->{
   if(dead||status!=TextToSpeech.SUCCESS||tts==null)return;
   tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
    public void onStart(String id){}
    public void onDone(String id){finishVoice(id,true);}
    public void onError(String id){finishVoice(id,false);}
   });
   ready=tts.setLanguage(Locale.KOREA)>=0;
  }));
 }
 void finishVoice(String id,boolean ok){if(id.equals(waiting)&&latch!=null){spoken=ok;latch.countDown();}}
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code==35){
   if(result!=RESULT_OK||data==null||data.getData()==null){js("musicResult(null,'선택 취소')");return;}
   Uri u=data.getData();bundleBusy=true;
   jobs.execute(()->{try{
    String id=UUID.randomUUID().toString(),name=AudioImport.name(this,u);
    double seconds=AudioImport.decode(this,u,audioFile(id));
    JSONObject o=new JSONObject().put("id",id).put("name",name).put("seconds",seconds);
    js("musicResult("+o.toString()+",'')");
   }catch(Exception e){js("musicResult(null,"+JSONObject.quote("오디오 가져오기 실패 · "+e.getMessage())+")");}
   finally{bundleBusy=false;}});return;
  }
  if(code==33){String plan=narrationPlan;narrationPlan=null;if(result!=RESULT_OK||data==null||data.getData()==null){js("narrationResult([], '선택 취소')");return;}Uri u=data.getData();bundleBusy=true;jobs.execute(()->{try{JSONArray a=VoiceBatch.split(this,u,plan);js("narrationResult("+a.toString()+",'')");}catch(Exception e){js("narrationResult([],"+JSONObject.quote("음성 분할 실패 · "+e.getMessage())+")");}finally{bundleBusy=false;}});return;}
  if(code==34){if(result!=RESULT_OK||data==null){js("gotVideos([])");return;}ArrayList<Uri> list=new ArrayList<>();ClipData cd=data.getClipData();if(cd!=null){for(int i=0;i<Math.min(100,cd.getItemCount());i++)list.add(cd.getItemAt(i).getUri());}else if(data.getData()!=null)list.add(data.getData());previews.execute(()->{JSONArray a=new JSONArray();for(Uri u:list){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);String id=UUID.nameUUIDFromBytes(u.toString().getBytes("UTF-8")).toString();getSharedPreferences("clips",0).edit().putString(id,u.toString()).apply();try(Footage x=new Footage(this,id)){x.get(0,0,100000L,false,180,180).recycle();JSONObject o=new JSONObject();String name=u.getLastPathSegment();try(android.database.Cursor cr=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(cr!=null&&cr.moveToFirst())name=cr.getString(0);}o.put("name",name==null?id:name);o.put("id",id);o.put("duration",x.duration/1000000.0);a.put(o);}}catch(Exception ignored){}}js("gotVideos("+a.toString()+")");});return;}
  if(code==31||code==32){String payload=bundleData;bundleData=null;if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri u=data.getData();bundleBusy=true;js("toast('전체 프로젝트 처리 중 · 앱을 열어 두세요')");jobs.execute(()->{try{if(code==31){try(OutputStream out=getContentResolver().openOutputStream(u)){BundleIO.write(this,payload,out);}js("bundleResult('ZIP 백업 완료','')");}else{String id;try(InputStream in=getContentResolver().openInputStream(u)){id=BundleIO.restore(this,in);}js("bundleResult('ZIP 복원 완료',"+JSONObject.quote(id)+")");}}catch(Exception e){js("bundleResult("+JSONObject.quote("ZIP 실패 · "+e.getMessage())+",'')");}finally{bundleBusy=false;}});return;}
  if(code==10&&result==RESULT_OK&&data!=null&&data.getData()!=null){
   Uri u=data.getData();
   previews.execute(()->{try{
    getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
    String id=UUID.nameUUIDFromBytes(u.toString().getBytes("UTF-8")).toString();
    getSharedPreferences("clips",0).edit().putString(id,u.toString()).apply();
    try(Footage f=new Footage(this,id)){
     f.get(0,0,Math.min(1000000L,f.duration),false,180,180).recycle();js("gotClip('"+id+"',"+(f.duration/1000000.0)+")");
    }
   }catch(Exception e){js("toast('영상 연결 실패 · 기기에 저장된 MP4를 선택하세요')");}});
  }
  if(code==7&&chooser!=null){
   Uri[] uris=null;
   if(result==RESULT_OK&&data!=null){
    ClipData clip=data.getClipData();
    if(clip!=null){uris=new Uri[Math.min(clip.getItemCount(),100)];for(int i=0;i<uris.length;i++)uris[i]=clip.getItemAt(i).getUri();}
    else if(data.getData()!=null)uris=new Uri[]{data.getData()};
   }
   chooser.onReceiveValue(uris);chooser=null;
  }
  if(code==8&&backup!=null){
   String s=backup;backup=null;
   if(result==RESULT_OK&&data!=null)jobs.execute(()->{
    try(OutputStream o=getContentResolver().openOutputStream(data.getData())){o.write(s.getBytes("UTF-8"));js("toast('프로젝트 파일 저장 완료')");}
    catch(Exception e){js("toast('파일 저장 실패')");}
   });
  }
 }
 void clear(){File[] fs=dir.listFiles();if(fs!=null)for(File f:fs)f.delete();}
 void done(String msg){clear();busy=false;runOnUiThread(()->{if(!dead){web.setKeepScreenOn(false);js("finished("+JSONObject.quote(msg)+")");}});}
 void check()throws IOException{if(cancel||dead)throw new IOException("내보내기를 취소했어요");}
 void configure(String name,float rate,float pitch)throws Exception{
  if(!ready)throw new IOException("설정에서 한국어 음성 데이터를 설치하거나 무음을 선택하세요");
  if(name.isEmpty())tts.setLanguage(Locale.KOREA);
  else {boolean found=false;for(Voice v:tts.getVoices())if(name.equals(v.getName())&&!v.isNetworkConnectionRequired()){found=tts.setVoice(v)==0;break;}
   if(!found)throw new IOException("사용 가능한 한국어 음성을 다시 선택하세요");}
  if(tts.getVoice()==null||tts.getVoice().isNetworkConnectionRequired())throw new IOException("오프라인 한국어 음성이 필요해요");
  tts.setSpeechRate(rate);tts.setPitch(pitch);
 }
 File project(String key){if(!key.matches("[0-9]{10,16}"))throw new IllegalArgumentException();return new File(getFilesDir(),key+".json");}
 File audioFile(String id){if(id==null||!id.matches("[a-f0-9-]{36}"))throw new IllegalArgumentException("음성 ID 오류");File folder=new File(getFilesDir(),"audio");folder.mkdirs();return new File(folder,id+".wav");}
 public class Bridge {
  @JavascriptInterface public String neuralStatus(String voice){return neural.status(voice);}
  @JavascriptInterface public void neuralPrepare(String ticket,String voice){neural.prepare(ticket,voice);}
  @JavascriptInterface public void neuralGenerate(String ticket,String text,String voice,float speed,int quality,float gap,boolean demo){neural.generate(ticket,text,voice,speed,quality,gap,demo);}
  @JavascriptInterface public void neuralCancel(){neural.cancel();}
  @JavascriptInterface public void neuralRelease(){neural.release();}
  @JavascriptInterface public void neuralDemoListen(){try{mic.playFile(new File(getCacheDir(),"supertonic-demo.wav"));}catch(Exception e){js("toast('샘플 음성을 재생할 수 없어요')");}}
  @JavascriptInterface public boolean hasNightmareToken(){return nightmare.hasToken();}
  @JavascriptInterface public boolean setNightmareToken(String token){return nightmare.setToken(token);}
  @JavascriptInterface public void checkNightmare(String ticket){nightmare.checkConnection(ticket);}
  @JavascriptInterface public void generateNightmareImage(String ticket,String prompt){nightmare.generate(ticket,prompt);}
  @JavascriptInterface public void cancelNightmare(){nightmare.cancel();}
  @JavascriptInterface public boolean hasRunwayKey(){return runway.hasKey();}
  @JavascriptInterface public boolean setRunwayKey(String key){return runway.setKey(key);}
  @JavascriptInterface public boolean forgetRunway(String prompt){return runway.forget(prompt);}
  @JavascriptInterface public void aiGenerate(String ticket,String prompt){runway.generate(ticket,prompt);}
  @JavascriptInterface public void aiCancel(){runway.cancel();}
  @JavascriptInterface public void searchMedia(String ticket,String query,String prefer,boolean space){autoMedia.search(ticket,query,prefer,space);}
  @JavascriptInterface public void setStockKey(String provider,String value){if(!provider.equals("pexels")&&!provider.equals("pixabay"))return;if(value==null||value.length()>200||!value.matches("[A-Za-z0-9_-]*"))return;getSharedPreferences("stock",0).edit().putString(provider,value).apply();}
  @JavascriptInterface public boolean hasStockKey(String provider){return (provider.equals("pexels")||provider.equals("pixabay"))&&!getSharedPreferences("stock",0).getString(provider,"").isEmpty();}
  @JavascriptInterface public void collectMedia(String ticket,String url,String kind){autoMedia.fetch(ticket,url,kind);}
  @JavascriptInterface public void cancelMedia(){autoMedia.cancel();}
  @JavascriptInterface public boolean mediaHostAllowed(String url){try{AutoMedia.allowed(url);return true;}catch(Exception e){return false;}}
  @JavascriptInterface public boolean supportsRate(int w,int h,int fps){return Movie.supportsRate(w,h,fps);}
  @JavascriptInterface public void startLive(String spec,String overlay){runOnUiThread(()->{if(!dead)live.start(spec,overlay);});}
  @JavascriptInterface public void liveBounds(String spec){runOnUiThread(()->{if(!dead)live.bounds(spec);});}
  @JavascriptInterface public void stopLive(){runOnUiThread(()->{if(live!=null)live.stop();});}
  @JavascriptInterface public void syncLive(int token,float offset){runOnUiThread(()->{if(!dead)live.sync(token,offset);});}
  @JavascriptInterface public int liveRenderEdge(){return live==null?0:live.renderEdge;}
  @JavascriptInterface public boolean livePlaying(){return live!=null&&live.isPlaying;}
  @JavascriptInterface public void pickVideos(){runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),34));}
  @JavascriptInterface public void pickNarration(String plan){runOnUiThread(()->{if(busy||bundleBusy){js("narrationResult([], '다른 작업 처리 중')");return;}narrationPlan=plan;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE),33);});}
  @JavascriptInterface public void saveBundle(String data){runOnUiThread(()->{if(busy||bundleBusy){js("toast('다른 작업 처리 중')");return;}bundleData=data;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"JSPYT_"+System.currentTimeMillis()+".zip"),31);});}
  @JavascriptInterface public void openBundle(){runOnUiThread(()->{if(busy||bundleBusy){js("toast('다른 작업 처리 중')");return;}startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),32);});}
  @JavascriptInterface public String storeAudio(String data){try{if(data.length()>28000000)return "";byte[] bytes=Base64.decode(data,Base64.DEFAULT);if(bytes.length<44||bytes.length>20000000||bytes[0]!='R'||bytes[1]!='I'||bytes[8]!='W')return "";String id=UUID.randomUUID().toString();try(FileOutputStream out=new FileOutputStream(audioFile(id))){out.write(bytes);}return id;}catch(Exception e){return "";}}
  @JavascriptInterface public String sentenceCuts(String id,double from,double until,String weights){try{return SentenceCuts.find(audioFile(id),from,until,weights).toString();}catch(Exception e){try{return new JSONObject().put("error",String.valueOf(e.getMessage())).toString();}catch(Exception ignored){return "{}";}}}
  @JavascriptInterface public String peaks(String id){try{return Movie.peaks(audioFile(id));}catch(Exception e){return "[]";}}
  @JavascriptInterface public void pickMusic(){runOnUiThread(()->{
   if(busy||bundleBusy){js("musicResult(null,'다른 파일 처리 중입니다')");return;}
   startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE),35);
  });}
  @JavascriptInterface public void mixPreview(String spec){runOnUiThread(()->{if(!dead)previewMix.sync(spec);});}
  @JavascriptInterface public void stopMix(){runOnUiThread(()->previewMix.stop());}
  @JavascriptInterface public void listenPart(String id,float start,float end,float gain){stop();try{mic.playPart(audioFile(id),start,end,gain);}catch(Exception e){js("toast('음성 파일을 다시 연결하세요')");}}
  @JavascriptInterface public void listenFile(String id){stop();try{mic.playFile(audioFile(id));}catch(Exception e){js("toast('음성 파일을 다시 연결하세요')");}}
  @JavascriptInterface public void copyText(String text){runOnUiThread(()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("JSPYT",text));js("toast('복사했어요')");});}
  @JavascriptInterface public void exportText(String data,String name,String mime){backup=data;runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,name),8));}
  @JavascriptInterface public void pickVideo(){
   runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),10));
  }
  @JavascriptInterface public void thumb(String id,float start,float elapsed,float clipLength,int seq,boolean repeat,int edge){
   latest=seq;
   previews.execute(()->{
    if(latest!=seq||dead)return;
    try{
     if(!previewId.equals(id)){resetPreview();previewSource=new Footage(Studio.this,id);previewId=id;}
     String url=previewSource.preview((long)(start*1000000),(long)(elapsed*1000000),(long)(clipLength*1000000),repeat,edge);
     if(seq==latest)js("clipFrame("+seq+",'"+url+"')");
    }catch(Exception e){resetPreview();js("clipFrame("+seq+",'')");}
   });
  }
  @JavascriptInterface public void releaseClip(){previews.execute(Studio.this::resetPreview);}
  @JavascriptInterface public void record(){
   if(busy)return;
   if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
    runOnUiThread(()->requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},12));return;
   }
   stop();mic.start();
  }
  @JavascriptInterface public void endRecord(){mic.finish();}
  @JavascriptInterface public void listen(String data){stop();mic.play(data);}
  @JavascriptInterface public void listenLegacyAt(String data,float offset){stop();mic.playAt(data,offset);}
  @JavascriptInterface public void leave(){runOnUiThread(()->finish());}
  @JavascriptInterface public String list(){
   JSONArray ids=new JSONArray();for(String s:getFilesDir().list())if(s.matches("[0-9]{10,16}[.]json"))ids.put(s.split("[.]")[0]);return ids.toString();
  }
  @JavascriptInterface public String read(String key){
   try{return new String(new android.util.AtomicFile(project(key)).readFully(),"UTF-8");}catch(Exception e){return "";}
  }
  @JavascriptInterface public boolean save(String key,String data){
   android.util.AtomicFile f=new android.util.AtomicFile(project(key));FileOutputStream o=null;
   try{o=f.startWrite();o.write(data.getBytes("UTF-8"));f.finishWrite(o);return true;}catch(Exception e){f.failWrite(o);return false;}
  }
  @JavascriptInterface public void remove(String key){new android.util.AtomicFile(project(key)).delete();}
  @JavascriptInterface public void exportFile(String data){backup=data;runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"JSPYT_"+System.currentTimeMillis()+".json"),8));}
  @JavascriptInterface public String voices(){
   JSONArray names=new JSONArray();try{if(ready)for(Voice v:tts.getVoices())if(v.getLocale().getLanguage().equals("ko")&&!v.isNetworkConnectionRequired())names.put(v.getName());}catch(Exception ignored){}
   return names.toString();
  }
  @JavascriptInterface public void hear(String text,String voice,float speed,float pitch){
   if(busy)return;try{configure(voice,speed,pitch);if(tts.speak(text,0,null,"demo")<0)throw new IOException("음성 재생 실패");}catch(Exception e){js("toast("+JSONObject.quote(e.getMessage())+")");}
  }
  @JavascriptInterface public void stop(){mic.stopPlayer();if(tts!=null&&ready)tts.stop();}
  @JavascriptInterface public void abort(){cancel=true;stop();if(latch!=null)latch.countDown();}
  @JavascriptInterface public void begin(int w,int h,boolean audio,boolean ai,String voice,float speed,float pitch,int frameRate){
   if(busy||bundleBusy||autoMedia.busy()||neural.busy()||runway.active||nightmare.busy()){js("finished('다른 파일 작업 중입니다')");return;}fps=frameRate==15||frameRate==20||frameRate==60?frameRate:30;busy=true;cancel=false;ends.clear();clips.clear();width=w;height=h;sound=audio;stop();
   runOnUiThread(()->web.setKeepScreenOn(true));
   jobs.execute(()->{try{clear();if(ai)configure(voice,speed,pitch);js("sendFrame(0)");}catch(Exception e){done(e.getMessage());}});
  }
  @JavascriptInterface public void frame(String jpg,String text,int ticks,boolean last,String take,String spec,String photo){
   if(!busy)return;
   jobs.execute(()->{try{
    check();int i=ends.size();JSONObject current=new JSONObject(spec);
    if(i>0&&current.optBoolean("follow")&&current.optString("clip").equals(clips.get(i-1).optString("clip"))){
     JSONObject prev=clips.get(i-1);
     current.put("start",prev.optDouble("start",0));
     current.put("sourceOffset",prev.optDouble("sourceOffset",0)+(ends.get(i-1)-(i==1?0:ends.get(i-2)))/(double)fps);
    }
    clips.add(current);
    try(OutputStream o=new FileOutputStream(new File(dir,i+".jpg"))){o.write(Base64.decode(jpg,Base64.DEFAULT));}if(current.optBoolean("photo")){try(OutputStream o=new FileOutputStream(new File(dir,i+".photo"))){o.write(Base64.decode(photo,Base64.DEFAULT));}}
    File wav=null;
    if(!current.optString("audioId").isEmpty()){wav=audioFile(current.optString("audioId"));if(!wav.isFile())throw new IOException("음성 파일 다시 연결 · 장면 "+(i+1));}
    else if(!take.isEmpty()){wav=new File(dir,"take.wav");Narrator.write(wav,take);}
    else if(sound&&!text.trim().isEmpty()){
     wav=new File(dir,"line.wav");wav.delete();spoken=false;latch=new CountDownLatch(1);waiting=UUID.randomUUID().toString();
     if(tts.synthesizeToFile(text,null,wav,waiting)<0||!latch.await(90,TimeUnit.SECONDS))throw new IOException("더빙 실패. 한국어 음성 데이터를 확인하세요");
     check();if(!spoken)throw new IOException("더빙 오류. 다른 음성을 선택하세요");
    }
    File pcm=new File(dir,"audio");
    try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(pcm,true)))){Movie.appendAligned(wav,out,Math.min(600,Math.max(current.optBoolean("continuous")?1:5,ticks)),current.optDouble("voiceStart",0),current.optDouble("voiceEnd",0),current.optDouble("voiceGain",1),current.optBoolean("continuous"),fps,current.optBoolean("autoDuration",true));}
    ends.add((int)(pcm.length()/(2*(Movie.RATE/fps))));js("sceneTiming("+i+","+(ends.get(i)/(double)fps)+")");check();
    if(!last){js("sendFrame("+(i+1)+")");return;}
    JSONObject mix=clips.get(0);String music=mix.optString("musicId");if(!music.isEmpty()){File bg=audioFile(music);if(!bg.isFile())throw new IOException("배경음악 다시 연결");Movie.mix(pcm,bg,new File(dir,"music.pcm"),mix.optDouble("musicVolume",.12),mix.optBoolean("musicLoop",true),()->check());}
    for(int k=0;k<clips.size();k++){JSONObject sp=clips.get(k);long frameBytes=2L*(Movie.RATE/fps),from=k==0?0:ends.get(k-1)*frameBytes,to=ends.get(k)*frameBytes;for(String track:new String[]{"bg","fx"}){String id=sp.optString(track+"Id");if(!id.isEmpty()){File a=audioFile(id);if(!a.isFile())throw new IOException("장면 "+(k+1)+" 오디오 다시 연결");long offset=track.equals("fx")?(long)(Math.max(0,sp.optDouble("fxOffset",0))*24000)*2:0;if(from+offset<to)Movie.mixRange(pcm,a,new File(dir,"music.pcm"),sp.optDouble(track+"Volume",.12),track.equals("bg"),from+offset,to,()->check());}}}
    int[] lastPct={-1};Movie.render(Studio.this,clips,dir,width,height,ends,sound,fps,p->{check();if(lastPct[0]!=p){lastPct[0]=p;js("encoding("+p+")");}});
    check();done(Movie.publish(Studio.this,dir));
   }catch(Exception e){done(cancel?"취소했어요":"출력 실패 · "+e.toString());}});
  }
 }
 void immersive(){if(Build.VERSION.SDK_INT>=30){WindowInsetsController c=getWindow().getInsetsController();if(c!=null){c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);c.hide(WindowInsets.Type.systemBars());}}else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}
 public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)immersive();}
 public void onBackPressed(){js("goBack()");}
 protected void onPause(){previewMix.stop();if(live!=null)live.stop();mic.finish();mic.stopPlayer();js("stopPlay();persist()");super.onPause();}
 protected void onDestroy(){dead=true;nightmare.close();runway.close();previewMix.stop();neural.close();autoMedia.close();if(live!=null)live.stop();mic.finish();previews.execute(this::resetPreview);previews.shutdown();new Bridge().abort();if(tts!=null)tts.shutdown();jobs.shutdownNow();web.destroy();super.onDestroy();}
}
