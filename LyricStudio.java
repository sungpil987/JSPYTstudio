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
 final Handler main=new Handler(Looper.getMainLooper());
 WebView web;File folder,audio,cover,video,gif;SharedPreferences prefs;MediaPlayer player;
 SongGif previewGif;
 volatile String videoMime="video/mp4";SongBackdrop.Preview previewVideo;
 volatile boolean busy,cancel,closed;volatile int position;volatile boolean playing;
 Bitmap previewCover,previewBase;String previewMode="";String pendingText="",pendingName="";
 volatile Typeface selectedFont;
 void event(String type,JSONObject obj){if(closed)return;String call="songEvent("+JSONObject.quote(type)+","+JSONObject.quote(obj.toString())+")";runOnUiThread(()->{if(!closed)web.evaluateJavascript(call,null);});}
 void message(String type,String msg){try{event(type,new JSONObject().put("message",msg==null?"오류":msg));}catch(Exception ignored){}}
 public void onCreate(Bundle b){
  super.onCreate(b);folder=new File(getFilesDir(),"lyricstudio");folder.mkdirs();audio=new File(folder,"source.bin");cover=new File(folder,"cover.jpg");video=new File(folder,"background-video.bin");gif=new File(folder,"cover.gif");
  prefs=getSharedPreferences("lyricstudio",0);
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
 final Runnable tick=new Runnable(){public void run(){
  if(closed||!playing||player==null)return;
  try{position=player.getCurrentPosition();if(!player.isPlaying()){playing=false;}}catch(Exception e){playing=false;}
  if(playing)main.postDelayed(this,100);
 }};
 void stopPlayer(){playing=false;main.removeCallbacks(tick);if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}position=0;}
 void playAt(int ms){
  if(!audio.isFile()||busy)return;
  try{
   if(player==null){player=new MediaPlayer();player.setDataSource(audio.getPath());player.prepare();
    player.setOnCompletionListener(p->{playing=false;position=p.getDuration();});}
   int at=Math.max(0,Math.min(ms,Math.max(0,player.getDuration()-1)));
   player.seekTo(at,MediaPlayer.SEEK_CLOSEST);position=at;player.start();playing=true;main.removeCallbacks(tick);main.post(tick);
  }catch(Exception e){stopPlayer();message("error","재생할 수 없어요");}
 }
 void pausePlayer(){if(player!=null){try{if(player.isPlaying())player.pause();position=player.getCurrentPosition();}catch(Exception ignored){}}playing=false;main.removeCallbacks(tick);}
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
 void importAudio(Uri uri)throws Exception{
  File temp=new File(folder,"source.tmp");long bytes=0;
  try{
   try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
    if(in==null)throw new IOException("오디오 파일 열기 실패");byte[] buf=new byte[65536];int n;
    while((n=in.read(buf))!=-1){bytes+=n;if(bytes>300L*1024*1024)throw new IOException("300MB 이하 음원을 선택하세요");out.write(buf,0,n);}
   }
   long ms=SongAudio.duration(temp);String artist="",title="";
   MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(temp.getPath());artist=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);title=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);}catch(Exception ignored){}finally{r.release();}
   String name=AudioImport.name(this,uri);
   boolean replacing=audio.isFile();
   if(!temp.renameTo(audio))throw new IOException("음원 저장 실패");
   if(replacing){new AtomicFile(cover).delete();clearPreview();}
   prefs.edit().putLong("duration",ms).putString("name",name).commit();
   JSONObject o=new JSONObject().put("duration",ms).put("name",name).put("artist",artist==null?"":artist).put("title",title==null?"":title);event("audio",o);
  }finally{temp.delete();}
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
   JSONObject obj=new JSONObject(spec);SongVideo.Style style=new SongVideo.Style(obj,selectedFont);
   if(gifActive()){
    if(previewGif==null){clearPreview();previewGif=new SongGif(gif);}
    previewGif.seek(ms);frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(frame);
    previewGif.draw(c,720,405,style.mode);SongVideo.draw(c,null,720,405,style,style.at(ms/1000.0));
   }else if(videoActive()){
    if(previewVideo==null){clearPreview();previewVideo=new SongBackdrop.Preview(video);}
    Bitmap picture=previewVideo.frame(ms);
    try{
     frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(frame);
     SongBackdrop.drawVideo(c,picture,720,405,obj.optString("videoMode","crop"));
     SongVideo.draw(c,null,720,405,style,style.at(ms/1000.0));
    }finally{picture.recycle();}
   }else{
    if(previewBase==null||!previewMode.equals(style.mode)){clearPreview();if(cover.isFile())previewCover=decodeImage(cover,1600);
     previewBase=SongVideo.background(previewCover,720,405,style.mode);previewMode=style.mode;}
    frame=Bitmap.createBitmap(720,405,Bitmap.Config.ARGB_8888);
    SongVideo.draw(new Canvas(frame),previewBase,720,405,style,style.at(ms/1000.0));
   }
   ByteArrayOutputStream out=new ByteArrayOutputStream();frame.compress(Bitmap.CompressFormat.JPEG,86,out);return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
  }catch(Exception e){return "";}finally{if(frame!=null)frame.recycle();}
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
 public class Bridge {
  @JavascriptInterface public String state(){
   try{return backdropState().put("draft",prefs.getString("draft","")).put("duration",audio.isFile()?prefs.getLong("duration",0):0)
    .put("name",prefs.getString("name","")).put("fontName",selectedFont==null?"":prefs.getString("fontName","")).toString();}catch(Exception e){return "{}";}
  }
  @JavascriptInterface public void save(String s){if(s!=null&&s.length()<=2000000)try{new JSONObject(s);prefs.edit().putString("draft",s).apply();}catch(Exception ignored){}}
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
  @JavascriptInterface public void search(String artist,String title){
   if(artist==null||title==null||artist.length()>150||title.length()>150)return;
   work("검색",()->{
    JSONObject result=SongLookup.search(artist,title,prefs.getLong("duration",0)/1000.0);
    check();if(!cover.isFile()){JSONArray covers=result.getJSONArray("covers");
     for(int i=0;i<Math.min(5,covers.length());i++){try{check();coverBytes(SongLookup.cover(covers.getJSONObject(i).getString("id")));result.put("coverLoaded",true);break;}catch(Exception ignored){}}
    }
    event("search",result);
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
  @JavascriptInterface public String overlay(String spec,int ms){if(spec==null||spec.length()>2000000)return "";return LyricStudio.this.overlay(spec,ms);}
  @JavascriptInterface public String preview(String spec,int ms){if(spec==null||spec.length()>2000000)return "";return LyricStudio.this.preview(spec,ms);}
  @JavascriptInterface public void play(int ms){runOnUiThread(()->playAt(ms));}
  @JavascriptInterface public void pause(){runOnUiThread(()->pausePlayer());}
  @JavascriptInterface public String clock(){return position+","+(playing?"1":"0");}
  @JavascriptInterface public void render(String raw){
   if(raw==null||raw.length()>2000000)return;
   work("영상 출력",()->{
    boolean useVideo=videoActive(),useGif=gifActive();
    if(!audio.isFile()||(!useVideo&&!useGif&&!cover.isFile()))throw new IOException("음원과 커버 또는 영상을 먼저 선택하세요");
    JSONObject spec=new JSONObject(raw);File dir=new File(getCacheDir(),"songrender");remove(dir);dir.mkdirs();Bitmap art=null;
    try{
     if(!useVideo&&!useGif)art=decodeImage(cover,2400);
     SongVideo.render(audio,art,useVideo?video:null,useGif?gif:null,spec,dir,()->check(),p->{check();try{event("progress",new JSONObject().put("value",p));}catch(JSONException ignored){}},selectedFont);
     check();String path=publish(new File(dir,"out.mp4"),spec.optString("title","Jogic"));message("rendered",path);
    }finally{if(art!=null)art.recycle();remove(dir);}
   });
  }
  @JavascriptInterface public void cancel(){cancel=true;}
  @JavascriptInterface public void close(){runOnUiThread(()->{if(!busy)finish();else message("error","작업을 먼저 중단하세요");});}
 }
 protected void onPause(){pausePlayer();super.onPause();}
 public void onBackPressed(){if(busy){message("error","작업을 먼저 중단하세요");return;}super.onBackPressed();}
 protected void onDestroy(){closed=true;cancel=true;stopPlayer();clearPreview();jobs.shutdownNow();if(web!=null){web.removeJavascriptInterface("Song");web.destroy();}super.onDestroy();}
}
