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
 WebView web; volatile TextToSpeech tts;volatile boolean ready,cancel,dead,busy;
 ExecutorService jobs=Executors.newSingleThreadExecutor(); File dir;
 ValueCallback<Uri[]> chooser; String backup;
 volatile String waiting="";volatile CountDownLatch latch;volatile boolean spoken;
 ArrayList<Integer> ends=new ArrayList<>();int width,height;boolean sound;
 void js(String s){runOnUiThread(()->{if(!dead)web.evaluateJavascript(s,null);});}
 public void onCreate(Bundle b){
  super.onCreate(b);dir=new File(getCacheDir(),"render");dir.mkdirs();clear();
  web=new WebView(this);web.setBackgroundColor(0xff111319);
  web.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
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
  setContentView(web);web.addJavascriptInterface(new Bridge(),"Phone");web.loadUrl("file:///android_asset/index.html");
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
 public class Bridge {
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
  @JavascriptInterface public void stop(){if(tts!=null)tts.stop();}
  @JavascriptInterface public void abort(){cancel=true;stop();if(latch!=null)latch.countDown();}
  @JavascriptInterface public void begin(int w,int h,boolean audio,String voice,float speed,float pitch){
   if(busy)return;busy=true;cancel=false;ends.clear();width=w;height=h;sound=audio;stop();
   runOnUiThread(()->web.setKeepScreenOn(true));
   jobs.execute(()->{try{clear();if(sound)configure(voice,speed,pitch);js("sendFrame(0)");}catch(Exception e){done(e.getMessage());}});
  }
  @JavascriptInterface public void frame(String jpg,String text,int ticks,boolean last){
   if(!busy)return;
   jobs.execute(()->{try{
    check();int i=ends.size();
    try(OutputStream o=new FileOutputStream(new File(dir,i+".jpg"))){o.write(Base64.decode(jpg,Base64.DEFAULT));}
    File wav=null;
    if(sound&&!text.trim().isEmpty()){
     wav=new File(dir,"line.wav");wav.delete();spoken=false;latch=new CountDownLatch(1);waiting=UUID.randomUUID().toString();
     if(tts.synthesizeToFile(text,null,wav,waiting)<0||!latch.await(90,TimeUnit.SECONDS))throw new IOException("더빙 실패. 한국어 음성 데이터를 확인하세요");
     check();if(!spoken)throw new IOException("더빙 오류. 다른 음성을 선택하세요");
    }
    File pcm=new File(dir,"audio");
    try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(pcm,true)))){Movie.append(wav,out,Math.min(600,Math.max(5,ticks)));}
    ends.add((int)(pcm.length()/9600));check();
    if(!last){js("sendFrame("+(i+1)+")");return;}
    int[] lastPct={-1};Movie.render(dir,width,height,ends,sound,p->{check();if(lastPct[0]!=p){lastPct[0]=p;js("encoding("+p+")");}});
    check();done(Movie.publish(Studio.this,dir));
   }catch(Exception e){done(cancel?"취소했어요":"출력 실패 · "+e.toString());}});
  }
 }
 public void onBackPressed(){js("goBack()");}
 protected void onPause(){js("persist()");super.onPause();}
 protected void onDestroy(){dead=true;new Bridge().abort();if(tts!=null)tts.shutdown();jobs.shutdownNow();web.destroy();super.onDestroy();}
}
