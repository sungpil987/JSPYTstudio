package kr.jspyt.studio;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.os.SystemClock;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

// Runway text-to-video. Credentials stay in Android Keystore encrypted storage.
final class RunwayVideo {
 static final String ALIAS="jspyt_runway_v1", API="https://api.dev.runwayml.com";
 final Studio host;
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 volatile boolean active,cancelled;
 volatile HttpURLConnection connection;
 RunwayVideo(Studio h){host=h;}
 SharedPreferences prefs(){return host.getSharedPreferences("runway_private",0);}
 SecretKey key()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  if(!ks.containsAlias(ALIAS)){
   KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
   g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
   g.generateKey();
  }
  return (SecretKey)ks.getKey(ALIAS,null);
 }
 synchronized boolean setKey(String value){
  if(active||value==null||value.length()>300||!value.matches("[A-Za-z0-9_.-]*"))return false;
  try{
   if(value.isEmpty())return prefs().edit().remove("secret").commit();
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
   String encoded=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
   return prefs().edit().putString("secret",encoded).commit();
  }catch(Exception e){return false;}
 }
 boolean hasKey(){return !prefs().getString("secret","").isEmpty();}
 String readKey()throws Exception{
  String[] a=prefs().getString("secret","").split(":",-1);
  if(a.length!=2)throw new IOException("Runway API 키를 먼저 저장하세요");
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
  c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(a[0],Base64.NO_WRAP)));
  return new String(c.doFinal(Base64.decode(a[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
 }
 static String signature(String s)throws Exception{
  byte[] b=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
  StringBuilder out=new StringBuilder();for(byte v:b)out.append(String.format(Locale.ROOT,"%02x",v&255));return out.toString();
 }
 void check()throws IOException{if(cancelled||host.dead||Thread.currentThread().isInterrupted())throw new IOException("기기 대기 중단 · 제출된 생성은 계속될 수 있어요");}
 JSONObject api(String path,String secret,JSONObject body)throws Exception{
  check();HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();connection=c;
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);
  c.setRequestProperty("Authorization","Bearer "+secret);c.setRequestProperty("X-Runway-Version","2024-11-06");
  c.setRequestProperty("Accept","application/json");
  try{
   if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
   int code=c.getResponseCode();
   if(code<200||code>=300)throw new IOException(code==401||code==403?"Runway 키 또는 이용 권한 확인 ("+code+")":"Runway 요청 실패 (HTTP "+code+")");
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){check();if(out.size()+n>1024*1024)throw new IOException("응답 크기 초과");out.write(b,0,n);}}
   return new JSONObject(out.toString("UTF-8"));
  }finally{c.disconnect();connection=null;}
 }
 static boolean outputHost(String host){
  if(host==null)return false;host=host.toLowerCase(Locale.ROOT);
  return host.endsWith(".cloudfront.net")||host.equals("runwayml.com")||host.endsWith(".runwayml.com")||host.endsWith(".runway.com");
 }
 File download(String address)throws Exception{
  URL u=new URL(address);File f=File.createTempFile("runway-",".mp4",host.getCacheDir());boolean ok=false;
  try{
   for(int i=0;i<5;i++){
    check();if(!"https".equals(u.getProtocol())||!outputHost(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("지원하지 않는 Runway 출력 주소");
    HttpURLConnection c=(HttpURLConnection)u.openConnection();connection=c;c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);
    try{
     int code=c.getResponseCode();
     if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("출력 주소 오류");u=new URL(u,loc);continue;}
     if(code!=200)throw new IOException("영상 다운로드 실패 (HTTP "+code+")");
     long limit=AutoMedia.VIDEO_LIMIT;if(c.getContentLengthLong()>limit)throw new IOException("영상 용량 한도 초과");
     try(InputStream in=c.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(f))){
      byte[] b=new byte[65536];int n;long total=0,deadline=SystemClock.elapsedRealtime()+120000;
      while((n=in.read(b))!=-1){check();total+=n;if(total>limit||SystemClock.elapsedRealtime()>deadline)throw new IOException("영상 다운로드 한도 초과");out.write(b,0,n);}
     }
     ok=true;return f;
    }finally{c.disconnect();connection=null;}
   }throw new IOException("출력 주소 이동 한도 초과");
  }finally{if(!ok)f.delete();}
 }
 JSONObject storeVideo(File f)throws Exception{
  double duration;MediaMetadataRetriever m=new MediaMetadataRetriever();
  try{m.setDataSource(f.getPath());duration=Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION))/1000.0;
   android.graphics.Bitmap b=m.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,160,160);
   if(b==null||duration<=0||!Double.isFinite(duration))throw new IOException("영상 디코딩 실패");b.recycle();
  }finally{m.release();}
  check();String id=UUID.randomUUID().toString();File dir=new File(host.getFilesDir(),"videos");dir.mkdirs();File dest=new File(dir,id+".mp4");
  boolean ok=false;try{
   try(InputStream in=new FileInputStream(f);OutputStream out=new FileOutputStream(dest)){BundleIO.copy(in,out,AutoMedia.VIDEO_LIMIT,AutoMedia.VIDEO_LIMIT);}
   check();if(!host.getSharedPreferences("clips",0).edit().putString(id,Uri.fromFile(dest).toString()).commit())throw new IOException("영상 저장 실패");
   JSONObject data=new JSONObject().put("kind","video").put("id",id).put("duration",duration).put("bytes",f.length());ok=true;return data;
  }finally{if(!ok)dest.delete();}
 }
 synchronized void generate(String ticket,String prompt){
  if(ticket==null||!ticket.matches("[0-9]{1,16}"))return;
  if(active||host.busy||host.bundleBusy||host.nightmare.busy()||host.autoMedia.busy()||host.neural.busy()){reply(ticket,null,"다른 작업 처리 중");return;}
  if(prompt==null||prompt.trim().isEmpty()||prompt.length()>1000||prompt.getBytes(StandardCharsets.UTF_8).length>1800){reply(ticket,null,"프롬프트 길이를 확인하세요");return;}
  active=true;cancelled=false;
  worker.execute(()->{
   File file=null;JSONObject data=null;String error="";
   try{
    String secret=readKey(),record="task_"+signature(prompt);String task=prefs().getString(record,"");
    if(task.equals("SUBMITTING"))throw new IOException("이전 제출 결과를 확인하지 못했어요. Runway 내역 확인 후 요청 기록을 초기화하세요");
    if(task.isEmpty()){
     if(!prefs().edit().putString(record,"SUBMITTING").commit())throw new IOException("요청 기록 저장 실패");
     JSONObject body=new JSONObject().put("model","gen4.5").put("promptText",prompt).put("ratio","1280:720").put("duration",5);
     JSONObject created=api("/v1/text_to_video",secret,body);task=created.optString("id","");
     if(!task.matches("[a-fA-F0-9-]{36}"))throw new IOException("요청 ID 확인 실패 · Runway 내역 확인 필요");
     if(!prefs().edit().putString(record,task).commit())throw new IOException("요청 ID 저장 실패 · Runway 내역 확인 필요");
    }
    long end=SystemClock.elapsedRealtime()+12*60*1000L;
    while(true){
     check();JSONObject result=api("/v1/tasks/"+task,secret,null);String status=result.optString("status");
     if(status.equals("SUCCEEDED")){
      JSONArray outputs=result.optJSONArray("output");if(outputs==null||outputs.length()==0)throw new IOException("영상 출력 없음");
      file=download(outputs.getString(0));data=storeVideo(file);data.put("taskId",task);break;
     }
     if(status.equals("FAILED")||status.equals("CANCELED")||status.equals("CANCELLED")||status.equals("THROTTLED"))
      throw new IOException("Runway 작업 "+status+" · 요청 기록 초기화 전 계정 내역을 확인하세요");
     if(SystemClock.elapsedRealtime()>end)throw new IOException("대기 시간 초과 · 다시 실행하면 기존 요청을 조회해요");
     Thread.sleep(4000);
    }
   }catch(Exception e){error=cancelled?"대기 중단 · 제출된 생성은 계속될 수 있어요":String.valueOf(e.getMessage());}
   finally{if(file!=null)file.delete();active=false;connection=null;reply(ticket,data,error);}
  });
 }
 void reply(String ticket,JSONObject data,String error){host.js("aiGenResult("+JSONObject.quote(ticket)+","+(data==null?"null":data.toString())+","+JSONObject.quote(error)+")");}
 synchronized boolean forget(String prompt){
  if(active||prompt==null||prompt.getBytes(StandardCharsets.UTF_8).length>1800)return false;
  try{return prefs().edit().remove("task_"+signature(prompt)).commit();}catch(Exception e){return false;}
 }
 void cancel(){cancelled=true;HttpURLConnection c=connection;if(c!=null)new Thread(c::disconnect,"runway-stop").start();}
 void close(){cancel();worker.shutdownNow();}
}
