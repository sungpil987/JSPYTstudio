package kr.jspyt.studio;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.util.*;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import org.json.*;

public class LyricStudio extends Activity {
 final ExecutorService jobs=Executors.newSingleThreadExecutor();
 final ExecutorService lookup=Executors.newFixedThreadPool(3);
 final java.util.concurrent.atomic.AtomicInteger generation=new java.util.concurrent.atomic.AtomicInteger();
 volatile Future<JSONObject> fastJob;
 volatile String fastKey="";
 volatile long fastTime;
 synchronized Future<JSONObject> quick(String artist,String title,double duration){
  String key=artist+"\n"+title+"\n"+duration;
  if(key.equals(fastKey)&&fastJob!=null&&!fastJob.isCancelled()&&System.nanoTime()-fastTime<120000000000L)return fastJob;
  if(fastJob!=null)fastJob.cancel(true);
  fastKey=key;fastTime=System.nanoTime();
  fastJob=lookup.submit(()->LyricFinder.find(artist,title,duration,()->{if(closed||Thread.currentThread().isInterrupted())throw new InterruptedIOException();},true));
  return fastJob;
 }
 final Handler main=new Handler(Looper.getMainLooper());
 WebView web;File folder,audio,cover,video,gif;SharedPreferences prefs;MediaPlayer player;
 SongGif previewGif;
 volatile String videoMime="video/mp4";SongBackdrop.Reader previewVideo;
 volatile boolean busy,cancel,closed,audioReady,playing,starting;
 volatile int position,playbackId;
 final java.util.concurrent.atomic.AtomicInteger requests=new java.util.concurrent.atomic.AtomicInteger();
 static final class Clock {
  final long mediaUs,systemNs;final float rate;
  Clock(long us,long ns,float r){mediaUs=us;systemNs=ns;rate=r;}
 }
 volatile Clock anchor;
 String previewSpec="";SongVideo.Style previewStyle;Typeface previewFont;
 Bitmap previewCover,previewBase;String previewMode="";String pendingText="",pendingName="";
 volatile Typeface selectedFont;
 void event(String type,JSONObject obj){if(closed)return;String call="songEvent("+JSONObject.quote(type)+","+JSONObject.quote(obj.toString())+")";runOnUiThread(()->{if(!closed)web.evaluateJavascript(call,null);});}
 void message(String type,String msg){try{event(type,new JSONObject().put("message",msg==null?"오류":msg));}catch(Exception ignored){}}
 public void onCreate(Bundle b){
  super.onCreate(b);folder=new File(getFilesDir(),"lyricstudio");folder.mkdirs();audio=new File(folder,"source.bin");cover=new File(folder,"cover.jpg");video=new File(folder,"background-video.bin");gif=new File(folder,"cover.gif");
  prefs=getSharedPreferences("lyricstudio",0);audioReady=SongAudio.canonical(audio)!=null;
  if(video.isFile())try{videoMime=new SongBackdrop.Info(video).mime;}catch(Exception ignored){}
  File savedFont=SongFont.saved(folder,prefs.getString("fontFile",""));
  if(savedFont!=null&&savedFont.isFile())try{selectedFont=Typeface.createFromFile(savedFont);}catch(RuntimeException ignored){}
  web=new WebView(this);web.setBackgroundColor(0xff101722);WebSettings w=web.getSettings();
  w.setJavaScriptEnabled(true);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMediaPlaybackRequiresUserGesture(false);
  web.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
   public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return SongBackdrop.response(LyricStudio.this,r,video,videoMime);}
  });
  web.setWebChromeClient(new WebChromeClient());web.addJavascriptInterface(new Bridge(),"Song");setContentView(web);
  web.loadUrl(SongBackdrop.ORIGIN+"/lyrics.html");
 }
 int clockPosition(){
  Clock c=anchor;long ms=position;
  if(c!=null&&playing){
   double us=c.mediaUs+Math.max(0,System.nanoTime()-c.systemNs)/1000.0*c.rate;
   ms=Math.max(0,Math.round(us/1000.0));
  }
  return (int)Math.min(prefs.getLong("duration",Integer.MAX_VALUE),Math.min(Integer.MAX_VALUE,ms));
 }
 void sampleClock(MediaPlayer p){
  try{
   MediaTimestamp t=p.getTimestamp();
   if(t!=null&&t.getMediaClockRate()>0&&t.getAnchorMediaTimeUs()>=0){
    anchor=new Clock(t.getAnchorMediaTimeUs(),t.getAnchorSystemNanoTime(),t.getMediaClockRate());return;
   }
  }catch(Exception ignored){}
  try{position=p.getCurrentPosition();anchor=new Clock(position*1000L,System.nanoTime(),1f);}
  catch(Exception ignored){}
 }
 final Runnable tick=new Runnable(){public void run(){
  if(closed||!playing||player==null)return;
  sampleClock(player);
  if(clockPosition()>=prefs.getLong("duration",Integer.MAX_VALUE))return;
  main.postDelayed(this,40);
 }};
 void releasePlayer(){
  playing=false;starting=false;anchor=null;main.removeCallbacks(tick);
  MediaPlayer p=player;player=null;if(p!=null)try{p.release();}catch(Exception ignored){}
 }
 void stopPlayer(){releasePlayer();position=0;}
 void playAt(int ms){
  if(!audioReady||!audio.isFile()||busy)return;
  releasePlayer();
  try{
   MediaPlayer p=new MediaPlayer();player=p;p.setDataSource(audio.getPath());p.prepare();
   int at=Math.max(0,Math.min(ms,Math.max(0,p.getDuration()-1)));
   position=at;starting=true;
   Runnable start=()->{
    if(player!=p||!starting||busy)return;
    try{p.start();starting=false;playing=true;sampleClock(p);main.removeCallbacks(tick);main.post(tick);}
    catch(Exception e){stopPlayer();message("error","재생할 수 없어요");}
   };
   p.setOnCompletionListener(done->{if(player==done){position=(int)prefs.getLong("duration",0);releasePlayer();}});
   p.setOnErrorListener((bad,what,extra)->{if(player==bad){stopPlayer();message("error","재생할 수 없어요");}return true;});
   p.setOnSeekCompleteListener(done->{if(done==p)start.run();});
   if(at==0)start.run();else p.seekTo(at,MediaPlayer.SEEK_CLOSEST);
  }catch(Exception e){stopPlayer();message("error","재생할 수 없어요");}
 }
 void pausePlayer(){
  int at=clockPosition();releasePlayer();position=at;
 }
 synchronized void clearPreview(){
  if(previewBase!=null){previewBase.recycle();previewBase=null;}if(previewCover!=null){previewCover.recycle();previewCover=null;}
  if(previewVideo!=null){previewVideo.close();previewVideo=null;}
  if(previewGif!=null){previewGif.close();previewGif=null;}previewMode="";
 }
 static Bitmap decodeImage(File f,int edge)throws Exception{
  if(!f.isFile())throw new IOException("커버가 없어요");
  BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),opt);
  if(opt.outWidth<1||opt.outHeight<1)throw new IOException("이미지 형식 오류");
  int sample=1;while(Math.max(opt.outWidth,opt.outHeight)/sample>edge*2)sample*=2;
  opt.inJustDecodeBounds=false;opt.inSampleSize=sample;Bitmap b=BitmapFactory.decodeFile(f.getPath(),opt);
  if(b==null)throw new IOException("이미지 열기 실패");
  if(Math.max(b.getWidth(),b.getHeight())>edge){float fct=edge/(float)Math.max(b.getWidth(),b.getHeight());Bitmap scaled=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*fct)),Math.max(1,Math.round(b.getHeight()*fct)),true);if(scaled!=b)b.recycle();b=scaled;}
  return b;
 }
 void writeCover(Bitmap b)throws Exception{
  AtomicFile dest=new AtomicFile(cover);FileOutputStream out=null;
  try{out=dest.startWrite();if(!b.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException("커버 저장 실패");dest.finishWrite(out);}
  catch(Exception e){if(out!=null)dest.failWrite(out);throw e;}
  clearPreview();
 }
 void coverBytes(byte[] bytes)throws Exception{
  BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
  if(opt.outWidth<1||opt.outHeight<1)throw new IOException("커버 이미지 오류");
  int sample=1;while(Math.max(opt.outWidth,opt.outHeight)/sample>3200)sample*=2;
  opt.inJustDecodeBounds=false;opt.inSampleSize=sample;Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
  if(b==null)throw new IOException("커버 이미지 오류");
  try{writeCover(b);}finally{b.recycle();}
 }
 void prepareSavedAudio()throws Exception{
  if(audioReady||!audio.isFile())return;
  File dest=new File(folder,"timeline.tmp"),raw=new File(folder,"timeline.pcm");
  try{
   SongAudio.Pcm pcm=SongAudio.prepare(audio,dest,raw,()->check());
   long ms=Math.round(pcm.seconds()*1000);
   if(!dest.renameTo(audio))throw new IOException("음원 저장 실패");
   prefs.edit().putLong("duration",ms).commit();audioReady=true;
   event("audioReady",new JSONObject().put("duration",ms));
  }finally{dest.delete();raw.delete();}
 }
 void importAudio(Uri uri)throws Exception{
  File temp=new File(folder,"source.tmp"),dest=new File(folder,"timeline.tmp"),rawPcm=new File(folder,"timeline.pcm");long bytes=0;
  try{
   try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
    if(in==null)throw new IOException("오디오 파일 열기 실패");byte[] buf=new byte[65536];int n;
    while((n=in.read(buf))!=-1){check();bytes+=n;if(bytes>300L*1024*1024)throw new IOException("300MB 이하 음원을 선택하세요");out.write(buf,0,n);}
   }
   SongAudio.duration(temp);String artist="",title="";
   MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(temp.getPath());artist=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);title=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);}catch(Exception ignored){}finally{r.release();}
   SongAudio.Pcm pcm=SongAudio.prepare(temp,dest,rawPcm,()->check());
   long ms=Math.round(pcm.seconds()*1000);String name=AudioImport.name(this,uri);
   boolean replacing=audio.isFile();
   if(!dest.renameTo(audio))throw new IOException("음원 저장 실패");
   audioReady=true;
   if(replacing){new AtomicFile(cover).delete();clearPreview();}
   prefs.edit().putLong("duration",ms).putString("name",name).commit();
   JSONObject o=new JSONObject().put("duration",ms).put("name",name).put("artist",artist==null?"":artist).put("title",title==null?"":title);event("audio",o);
  }finally{temp.delete();dest.delete();rawPcm.delete();}
 }
 void importCover(Uri uri)throws Exception{
  InputStream raw=getContentResolver().openInputStream(uri);if(raw==null)throw new IOException("이미지 열기 실패");
  try(BufferedInputStream in=new BufferedInputStream(raw)){
   in.mark(6);byte[] sig=new byte[6];int got=0,n;while(got<6&&(n=in.read(sig,got,6-got))>0)got+=n;in.reset();
   if(got==6&&GifFrames.isGif(sig)){importGif(in,AudioImport.name(this,uri));return;}
   coverBytes(SongLookup.read(in,20*1024*1024));
  }
  setBackdrop("cover");message("cover","커버 적용 완료");
 }
 void importGif(InputStream in,String name)throws Exception{
  File temp=new File(folder,"cover-gif.tmp");long bytes=0;
  try{
   try(OutputStream out=new FileOutputStream(temp)){
    byte[] buf=new byte[65536];int n;
    while((n=in.read(buf))!=-1){check();bytes+=n;if(bytes>GifFrames.MAX_FILE)throw new IOException("50MB 이하 GIF를 선택하세요");out.write(buf,0,n);}
   }
   long ms;int count;
   try(GifFrames frames=new GifFrames(temp)){
    frames.frameAt(0);ms=frames.duration;count=frames.count();
   }
   synchronized(this){
    clearPreview();if(!temp.renameTo(gif))throw new IOException("GIF 저장 실패");
    prefs.edit().putString("gifName",name==null?"GIF 커버":name).putLong("gifDuration",ms)
     .putInt("gifFrames",count).putString("backdrop","gif").commit();
   }
   event("backdrop",backdropState());
  }finally{temp.delete();}
 }
 boolean videoActive(){return video.isFile()&&"video".equals(prefs.getString("backdrop","cover"));}
 boolean gifActive(){return gif.isFile()&&"gif".equals(prefs.getString("backdrop","cover"));}
 JSONObject backdropState()throws Exception{
  return new JSONObject().put("cover",cover.isFile()).put("backdrop",videoActive()?"video":gifActive()?"gif":"cover")
   .put("gif",gif.isFile()).put("gifName",prefs.getString("gifName","")).put("gifDuration",prefs.getLong("gifDuration",0))
   .put("gifFrames",prefs.getInt("gifFrames",0)).put("video",video.isFile()).put("videoName",prefs.getString("videoName",""))
   .put("videoDuration",prefs.getLong("videoDuration",0)).put("videoToken",prefs.getString("videoToken",""));
 }
 synchronized void setBackdrop(String kind)throws Exception{
  if("gif".equals(kind)&&!gif.isFile())throw new IOException("GIF 커버를 먼저 선택하세요");
  if("video".equals(kind)&&!video.isFile())throw new IOException("배경 영상을 먼저 선택하세요");
  if("cover".equals(kind)&&!cover.isFile())throw new IOException("커버를 먼저 선택하세요");
  prefs.edit().putString("backdrop",kind).commit();clearPreview();event("backdrop",backdropState());
 }
 void importVideo(Uri uri)throws Exception{
  File temp=new File(folder,"background-video.tmp");long bytes=0;
  try{
   try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
    if(in==null)throw new IOException("영상 열기 실패");byte[] buf=new byte[65536];int n;
    while((n=in.read(buf))!=-1){check();bytes+=n;if(bytes>SongBackdrop.LIMIT)throw new IOException("1GB 이하 영상을 선택하세요");out.write(buf,0,n);}
   }
   SongBackdrop.Info info=new SongBackdrop.Info(temp);String name=AudioImport.name(this,uri);
   synchronized(this){
    clearPreview();if(!temp.renameTo(video))throw new IOException("영상 저장 실패");
    videoMime=info.mime;
    prefs.edit().putString("videoName",name==null?"배경 영상":name).putLong("videoDuration",info.durationUs/1000)
     .putString("videoToken",java.util.UUID.randomUUID().toString()).putString("backdrop","video").commit();
   }
   event("backdrop",backdropState());
  }finally{temp.delete();}
 }
 void importFont(Uri uri)throws Exception{
  SongFont.Result result;
  try(InputStream in=getContentResolver().openInputStream(uri)){result=SongFont.copy(in,folder);}
  String oldName=prefs.getString("fontFile",""),name=AudioImport.name(this,uri);
  if(name==null||name.equals("음악")||name.length()>200)name="사용자 폰트";
  if(!prefs.edit().putString("fontFile",result.file.getName()).putString("fontName",name).commit()){
   result.file.delete();throw new IOException("폰트를 저장하지 못했어요");
  }
  selectedFont=result.face;
  File old=SongFont.saved(folder,oldName);if(old!=null&&!old.equals(result.file))old.delete();
  event("font",new JSONObject().put("name",name));
 }
 void resetFont(){
  if(busy){message("error","다른 작업 처리 중이에요");return;}
  String oldName=prefs.getString("fontFile","");
  if(!prefs.edit().remove("fontFile").remove("fontName").commit()){message("error","폰트 설정을 저장하지 못했어요");return;}
  selectedFont=null;File old=SongFont.saved(folder,oldName);if(old!=null)old.delete();
  try{event("font",new JSONObject().put("name",""));}catch(JSONException ignored){}
 }
 void work(String label,Task task){
  synchronized(this){if(busy){message("error","다른 작업 처리 중이에요");return;}busy=true;cancel=false;}
  main.post(()->{pausePlayer();web.setKeepScreenOn(true);message("working",label);});
  jobs.execute(()->{try{task.run();}catch(Exception e){message("error",cancel?"작업을 중단했어요":label+" 실패 · "+String.valueOf(e.getMessage()));}
   finally{busy=false;main.post(()->{if(!closed){web.setKeepScreenOn(false);message("idle","");}});}
  });
 }
 interface Task {void run()throws Exception;}
 void check()throws Exception{if(cancel||closed)throw new IOException("취소");}
 void pick(int code,String mime){
  if(busy){message("error","다른 작업 처리 중이에요");return;}
  try{pausePlayer();startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime),code);}
  catch(Exception e){message("error","파일 선택기를 열 수 없어요");}
 }
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
  if(code==1){generation.incrementAndGet();fastKey="";}
  if(code==1)work("음원 가져오기",()->importAudio(uri));
  if(code==2)work("커버 가져오기",()->importCover(uri));
  if(code==3)work("자막 가져오기",()->{
   byte[] b;try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("파일 열기 실패");b=SongLookup.read(in,2*1024*1024);}
   event("subfile",new JSONObject().put("text",new String(b,StandardCharsets.UTF_8)));
  });
  if(code==4){String text=pendingText;pendingText="";work("자막 저장",()->{
   try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("저장 실패");out.write(text.getBytes(StandardCharsets.UTF_8));}
   message("saved","SRT 저장 완료");
  });}
  if(code==5)work("폰트 가져오기",()->importFont(uri));
  if(code==6)work("배경 영상 가져오기",()->importVideo(uri));
 }
 String publish(File f,String title)throws Exception{
  String name=title.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").trim();if(name.isEmpty())name="Jogic";if(name.length()>90)name=name.substring(0,90);
  ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.DISPLAY_NAME,"Jogic_"+name+"_"+System.currentTimeMillis()+".mp4");
  cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/Jogic");cv.put(MediaStore.Video.Media.IS_PENDING,1);
  ContentResolver resolver=getContentResolver();Uri uri=resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);
  if(uri==null)throw new IOException("저장 공간을 확인하세요");
  try{
   try(InputStream in=new FileInputStream(f);OutputStream out=resolver.openOutputStream(uri)){
    if(out==null)throw new IOException("저장 실패");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){check();out.write(b,0,n);}
   }
   cv.clear();cv.put(MediaStore.Video.Media.IS_PENDING,0);if(resolver.update(uri,cv,null,null)<1)throw new IOException("저장 실패");
  }catch(Exception e){resolver.delete(uri,null,null);throw e;}
  return "Movies/Jogic";
 }
 static void remove(File f){if(f.isDirectory()){File[] a=f.listFiles();if(a!=null)for(File x:a)remove(x);}f.delete();}
 synchronized String preview(String spec,int ms){
  Bitmap frame=null;
  try{
   if(previewStyle==null||!previewSpec.equals(spec)||previewFont!=selectedFont){
    previewStyle=new SongVideo.Style(new JSONObject(spec),selectedFont);previewSpec=spec;previewFont=selectedFont;
   }
   SongVideo.Style style=previewStyle;
   int fps=style.fps;
   if(fps!=15&&fps!=24&&fps!=30)fps=15;
   long frameIndex=Math.max(0,ms)* (long)fps/1000;
   long us=SongVideo.frameUs(frameIndex,fps),frameMs=SongVideo.frameMs(frameIndex,fps);
   int cue=style.at(frameIndex/(double)fps);
   if(gifActive()){
    if(previewGif==null){clearPreview();previewGif=new SongGif(gif);}
    previewGif.seek(frameMs);frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(frame);
    previewGif.draw(c,720,405,style.mode);SongVideo.draw(c,null,720,405,style,cue);
   }else if(videoActive()){
    if(previewVideo==null){clearPreview();previewVideo=new SongBackdrop.Reader(video);}
    Bitmap picture=previewVideo.frame(us,720,405);
    frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(frame);
    SongBackdrop.drawVideo(c,picture,720,405,style.videoMode);
    SongVideo.draw(c,null,720,405,style,cue);
   }else{
    if(previewBase==null||!previewMode.equals(style.mode)){clearPreview();if(cover.isFile())previewCover=decodeImage(cover,1600);
     previewBase=SongVideo.background(previewCover,720,405,style.mode);previewMode=style.mode;}
    frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);
    SongVideo.draw(new Canvas(frame),previewBase,720,405,style,cue);
   }
   ByteArrayOutputStream out=new ByteArrayOutputStream();frame.compress(Bitmap.CompressFormat.JPEG,86,out);return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
  }catch(Exception e){Log.w("JogicPreview","Frame failed",e);return "";}finally{if(frame!=null)frame.recycle();}
 }
 synchronized String overlay(String spec,int ms){
  Bitmap frame=null;
  try{
   SongVideo.Style style=new SongVideo.Style(new JSONObject(spec),selectedFont);
   frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);
   SongVideo.draw(new Canvas(frame),null,720,405,style,style.at(ms/1000.0));
   ByteArrayOutputStream out=new ByteArrayOutputStream();frame.compress(Bitmap.CompressFormat.PNG,100,out);
   return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
  }catch(Exception e){return "";}finally{if(frame!=null)frame.recycle();}
 }
 void showProof(File file,String title){
  if(closed||isFinishing()){file.delete();return;}
  android.widget.VideoView view=new android.widget.VideoView(this);
  android.widget.MediaController controls=new android.widget.MediaController(this);
  view.setMediaController(controls);
  android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
  frame.addView(view,new android.widget.FrameLayout.LayoutParams(-1,-2,android.view.Gravity.CENTER));
  frame.setMinimumHeight(getResources().getDisplayMetrics().widthPixels*9/16);
  boolean[] saving={false};
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("최종 MP4 확인").setView(frame)
   .setNegativeButton("편집으로",null).setPositiveButton("이 파일 저장",null).create();
  dialog.setOnDismissListener(d->{view.stopPlayback();if(!saving[0])file.delete();});
  dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(busy)return;
   saving[0]=true;dialog.dismiss();
   work("MP4 저장",()->{try{message("rendered",publish(file,title));}finally{file.delete();}});
  });
  view.setOnErrorListener((mp,w,e)->{message("error","최종 영상 재생 실패");dialog.dismiss();return true;});
  view.setVideoPath(file.getAbsolutePath());view.start();
 }
 public class Bridge {
  @JavascriptInterface public String state(){
   try{return backdropState().put("draft",prefs.getString("draft","")).put("duration",audio.isFile()?prefs.getLong("duration",0):0)
    .put("audioReady",audioReady).put("name",prefs.getString("name","")).put("fontName",selectedFont==null?"":prefs.getString("fontName","")).toString();}catch(Exception e){return "{}";}
  }
  @JavascriptInterface public void save(String s){if(s!=null&&s.length()<=2000000)try{new JSONObject(s);prefs.edit().putString("draft",s).apply();}catch(Exception ignored){}}
  @JavascriptInterface public void prepareAudio(){work("음원 싱크 준비",()->prepareSavedAudio());}
  @JavascriptInterface public String voiceState(){
   try{return WhisperEngine.state(folder).toString();}catch(Exception e){return "{\"available\":false,\"installed\":[]}";}
  }
  void voiceProgress(int percent)throws Exception{
   event("voiceProgress",new JSONObject().put("value",percent));
  }
  @JavascriptInterface public void voiceInstall(String model){
   work("음성 모델 다운로드",()->{
    WhisperEngine.install(folder,model,()->check(),p->voiceProgress(p));
    check();event("voiceInstalled",new JSONObject().put("model",model));
   });
  }
  @JavascriptInterface public void voiceSync(String model){
   work("음원 가사 인식",()->{
    JSONArray words=WhisperEngine.transcribe(folder,audio,model,()->check(),p->voiceProgress(p));
    check();event("voiceReady",new JSONObject().put("words",words));
   });
  }
  @JavascriptInterface public void pickAudio(){runOnUiThread(()->pick(1,"audio/*"));}
  @JavascriptInterface public void pickCover(){runOnUiThread(()->pick(2,"image/*"));}
  @JavascriptInterface public void pickVideo(){runOnUiThread(()->pick(6,"video/*"));}
  @JavascriptInterface public void backdrop(String kind){
   if(!"cover".equals(kind)&&!"video".equals(kind)&&!"gif".equals(kind))return;
   runOnUiThread(()->{if(busy)return;try{setBackdrop(kind);}catch(Exception e){message("error",e.getMessage());}});
  }
  @JavascriptInterface public void pickSubs(){runOnUiThread(()->pick(3,"*/*"));}
  @JavascriptInterface public void pickFont(){runOnUiThread(()->pick(5,"*/*"));}
  @JavascriptInterface public void defaultFont(){runOnUiThread(()->resetFont());}
  @JavascriptInterface public void saveSubs(String text,String name){
   if(text==null||text.length()>2000000)return;pendingText=text;runOnUiThread(()->{
    try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,name.replaceAll("[\\\\/\\r\\n]","_")),4);}catch(Exception e){message("error","파일 저장기 열기 실패");}
   });
  }
  @JavascriptInterface public void search(String artist,String title,int token){
   if(artist==null||title==null||artist.length()>150||title.length()>150)return;
   int g=generation.incrementAndGet();
   double duration=prefs.getLong("duration",0)/1000.0;
   Future<JSONObject> task=quick(artist,title,duration);
   lookup.execute(()->{
    try{JSONObject found=new JSONObject(task.get().toString());
     if(generation.get()==g&&!closed)event("search",found.put("token",token));
    }catch(Exception ignored){}
   });
   if(artist.isEmpty())return;
   lookup.execute(()->{
    try{
     JSONObject result=SongLookup.search(artist,title,duration).put("token",token);
     if(closed||generation.get()!=g)return;
     event("covers",result);
     JSONArray covers=result.getJSONArray("covers");
     for(int i=0;i<Math.min(5,covers.length())&&!cover.isFile()&&!closed&&generation.get()==g;i++){
      try{
       byte[] bytes=SongLookup.cover(covers.getJSONObject(i).getString("id"));
       synchronized(LyricStudio.this){
        if(closed||generation.get()!=g||busy||cover.isFile())return;
        coverBytes(bytes);event("autoCover",new JSONObject().put("token",token));return;
       }
      }catch(Exception ignored){}
     }
    }catch(Exception ignored){}
   });
  }
  @JavascriptInterface public void findLyrics(String artist,String title){
   if(artist==null||title==null||artist.length()>150||title.length()>150)return;
   work("여러 곳에서 가사 검색",()->{
    JSONObject found=LyricFinder.find(artist,title,prefs.getLong("duration",0)/1000.0,()->check());
    check();event("lyricResults",found);
   });
  }
  @JavascriptInterface public void subtitleSearch(String key,String query){
   if(key==null||query==null||query.length()>300)return;
   work("OpenSubtitles 검색",()->{
    JSONArray rows=SubtitleFinder.search(key,query);check();
    event("subtitleResults",new JSONObject().put("rows",rows));
   });
  }
  @JavascriptInterface public void subtitleDownload(String key,int id){
   work("SRT 가져오기",()->{
    String s=SubtitleFinder.download(key,id);check();
    event("subtitleReady",new JSONObject().put("text",s));
   });
  }
  @JavascriptInterface public void webSearch(String query,int engine){
   if(query==null||query.length()>300)return;
   runOnUiThread(()->{
    try{
     String[] sites={"https://www.google.com/search","https://www.bing.com/search","https://duckduckgo.com/"};
     Uri uri=Uri.parse(sites[engine>=0&&engine<sites.length?engine:0]).buildUpon().appendQueryParameter("q",query).build();
     startActivity(new Intent(Intent.ACTION_VIEW,uri));
    }catch(Exception e){message("error","브라우저를 열 수 없어요");}
   });
  }
  @JavascriptInterface public void subtitleSite(){
   runOnUiThread(()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.opensubtitles.com/consumers")));}
    catch(Exception e){message("error","브라우저를 열 수 없어요");}});
  }
  @JavascriptInterface public void autoPrepare(String artist,String title){
   if(artist==null||title==null||artist.length()>150||title.length()>150)return;
   work("가사 자동 싱크",()->{
    JSONObject out=new JSONObject();JSONArray levels=new JSONArray(),lyrics=new JSONArray();
    try{
     SongAudio.Pcm pcm=SongAudio.canonical(audio);
     if(pcm!=null)try(InputStream in=pcm.open()){
      for(int v:SongEnvelope.read(in,pcm.rate,pcm.channels,pcm.frames,()->check()))levels.put(v);
     }
    }catch(Exception e){check();}
    check();
    try{JSONObject found=quick(artist,title,prefs.getLong("duration",0)/1000.0).get(5,TimeUnit.SECONDS);
     lyrics=found.getJSONArray("lyrics");out.put("providers",found.getJSONArray("providers"));}
    catch(Exception e){out.put("lookupFailed",true);}
    check();out.put("levels",levels);out.put("lyrics",lyrics);event("autoReady",out);
   });
  }
  @JavascriptInterface public void cover(String id){work("커버 검색",()->{coverBytes(SongLookup.cover(id));setBackdrop("cover");message("cover","커버 적용 완료");});}
  @JavascriptInterface public void translate(String key,String artist,String title,String rows){
   if(rows==null||rows.length()>1000000)return;
   work("번역",()->{JSONArray a=SongLookup.translate(key,artist,title,new JSONArray(rows));event("translation",new JSONObject().put("rows",a));});
  }
  @JavascriptInterface public void copy(String s){
   if(s==null||s.length()>1000000)return;runOnUiThread(()->{
    ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Jogic",s));message("copied","클립보드에 복사했어요");
   });
  }
  @JavascriptInterface public String pasteText(){
   try{
    android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
    ClipData clip=cm.getPrimaryClip();
    if(clip==null||clip.getItemCount()==0)return "";
    CharSequence text=clip.getItemAt(0).getText();
    return text!=null&&text.length()<=200000?text.toString():"";
   }catch(Exception e){return "";}
  }
  @JavascriptInterface public String overlay(String spec,int ms){if(spec==null||spec.length()>2000000)return "";return LyricStudio.this.overlay(spec,ms);}
  @JavascriptInterface public String preview(String spec,int ms){if(spec==null||spec.length()>2000000)return "";return LyricStudio.this.preview(spec,ms);}
  @JavascriptInterface public int play(int ms){
   int id=requests.incrementAndGet();runOnUiThread(()->{playAt(ms);playbackId=id;});return id;
  }
  @JavascriptInterface public void pause(){runOnUiThread(()->pausePlayer());}
  @JavascriptInterface public String clock(){return clockPosition()+","+((playing||starting)?"1":"0")+","+playbackId;}
  @JavascriptInterface public void render(String raw){encode(raw,false);}
  @JavascriptInterface public void proof(String raw){encode(raw,true);}
  private void encode(String raw,boolean proof){
   if(raw==null||raw.length()>2000000)return;
   work("영상 출력",()->{
    boolean useVideo=videoActive(),useGif=gifActive();
    if(!audioReady||!audio.isFile()||(!useVideo&&!useGif&&!cover.isFile()))throw new IOException("음원과 커버 또는 영상을 먼저 선택하세요");
    JSONObject spec=new JSONObject(raw);File dir=new File(getCacheDir(),"songrender");remove(dir);dir.mkdirs();Bitmap art=null;
    try{
     if(!useVideo&&!useGif)art=decodeImage(cover,2400);
     SongVideo.render(audio,art,useVideo?video:null,useGif?gif:null,spec,dir,()->check(),p->{check();try{event("progress",new JSONObject().put("value",p));}catch(JSONException ignored){}},selectedFont);
     check();File movie=new File(dir,"out.mp4");String title=spec.optString("title","Jogic");
     if(proof){
      File result=File.createTempFile("proof-",".mp4",getCacheDir());
      if(!movie.renameTo(result)){result.delete();throw new IOException("미리보기 파일 준비 실패");}
      main.post(()->showProof(result,title));
     }else message("rendered",publish(movie,title));
    }finally{if(art!=null)art.recycle();remove(dir);}
   });
  }
  @JavascriptInterface public void cancel(){cancel=true;WhisperEngine.cancel();}
  @JavascriptInterface public void close(){runOnUiThread(()->{if(!busy)finish();else message("error","작업을 먼저 중단하세요");});}
 }
 protected void onPause(){pausePlayer();super.onPause();}
 public void onBackPressed(){if(busy){message("error","작업을 먼저 중단하세요");return;}super.onBackPressed();}
 protected void onDestroy(){closed=true;cancel=true;stopPlayer();clearPreview();lookup.shutdownNow();jobs.shutdownNow();if(web!=null){web.removeJavascriptInterface("Song");web.destroy();}super.onDestroy();}
}
