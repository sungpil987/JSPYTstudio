package kr.jspyt.studio;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

// Talks only to the user's Nightmare server on this device. Tokens stay in memory.
final class NightmareImage {
 private final Studio host;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile String token="";
 private volatile boolean active,cancelled,closed;
 private volatile HttpURLConnection connection;
 NightmareImage(Studio host){this.host=host;}
 boolean busy(){return active;}
 boolean hasToken(){return !token.isEmpty();}
 synchronized boolean setToken(String value){
  if(active)return false;
  if(value==null)return false;
  value=value.trim();
  if(!value.isEmpty()&&!value.matches("[a-fA-F0-9]{48}"))return false;
  token=value;return true;
 }
 private void check()throws IOException{
  if(cancelled||closed||host.dead)throw new IOException("대기를 중단했어요");
 }
 private String request(String path,String secret,JSONObject body)throws Exception{
  check();
  HttpURLConnection c=(HttpURLConnection)new URL("http://127.0.0.1:8820"+path).openConnection(Proxy.NO_PROXY);
  connection=c;
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20*60*1000);
  c.setRequestProperty("Authorization","Bearer "+secret);c.setRequestProperty("Accept","application/json");
  try{
   if(body!=null){
    c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
   }
   int code=c.getResponseCode();
   if(code!=200)throw new IOException(code==401||code==403?"Nightmare 토큰을 확인하세요":code==409?"Nightmare에서 다른 작업 실행 중":"Nightmare API 응답 HTTP "+code);
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   try(InputStream in=c.getInputStream()){
    byte[] buf=new byte[16384];int n;
    while((n=in.read(buf))!=-1){check();if(out.size()+n>32*1024*1024)throw new IOException("사진 응답 용량 한도 초과");out.write(buf,0,n);}
   }
   return out.toString("UTF-8");
  }finally{c.disconnect();connection=null;}
 }
 private static String jpeg(JSONObject response)throws Exception{
  JSONArray images=response.optJSONArray("images");
  if(images==null||images.length()==0)throw new IOException("생성된 사진이 없어요");
  String b64=images.getString(0);int comma=b64.indexOf(',');
  if(b64.startsWith("data:")&&comma>=0)b64=b64.substring(comma+1);
  byte[] raw=Base64.decode(b64,Base64.DEFAULT);
  BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
  if(opt.outWidth<1||opt.outHeight<1||opt.outWidth>8192||opt.outHeight>8192)throw new IOException("사진 크기 확인 필요");
  opt.inJustDecodeBounds=false;opt.inSampleSize=1;
  while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>1600)opt.inSampleSize*=2;
  Bitmap bitmap=BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
  if(bitmap==null)throw new IOException("사진을 열 수 없어요");
  try{
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   if(!bitmap.compress(Bitmap.CompressFormat.JPEG,82,out))throw new IOException("사진 변환 실패");
   return "data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
  }finally{bitmap.recycle();}
 }
 synchronized void checkConnection(String ticket){start(ticket,null);}
 synchronized void generate(String ticket,String prompt){start(ticket,prompt==null?"":prompt);}
 private synchronized void start(String ticket,String prompt){
  if(ticket==null||!ticket.matches("[0-9]{1,16}"))return;
  if(closed||active||host.busy||host.bundleBusy||host.autoMedia.busy()||host.neural.busy()||host.runway.active){
   reply(ticket,null,"다른 작업 처리 중");return;
  }
  String secret=token;
  if(secret.isEmpty()){reply(ticket,null,"Nightmare 토큰을 먼저 입력하세요");return;}
  if(prompt!=null&&(prompt.trim().isEmpty()||prompt.length()>1000)){reply(ticket,null,"생성 설명 길이를 확인하세요");return;}
  active=true;cancelled=false;
  host.runOnUiThread(()->host.web.setKeepScreenOn(true));
  worker.execute(()->{
   JSONObject data=null;String error="";
   try{
    if(prompt==null){
     JSONArray models=new JSONArray(request("/sdapi/v1/sd-models",secret,null));
     data=new JSONObject().put("models",models.length());
    }else{
     JSONObject body=new JSONObject().put("prompt",prompt).put("negative_prompt","text, watermark, logo")
       .put("width",768).put("height",432).put("batch_size",1);
     data=new JSONObject().put("image",jpeg(new JSONObject(request("/sdapi/v1/txt2img",secret,body))));
    }
   }catch(Exception e){
    error=cancelled?"대기를 중단했어요":e instanceof ConnectException||e instanceof SocketTimeoutException
      ?"Nightmare API 연결 실패 · 같은 폰에서 API를 켰는지 확인하세요"
      :e instanceof IOException?String.valueOf(e.getMessage()):"Nightmare 응답을 처리할 수 없어요";
   }finally{active=false;connection=null;host.runOnUiThread(()->host.web.setKeepScreenOn(false));reply(ticket,data,error);}
  });
 }
 private void reply(String ticket,JSONObject data,String error){
  host.js("nightmareImageResult("+JSONObject.quote(ticket)+","+(data==null?"null":data.toString())+","+JSONObject.quote(error)+")");
 }
 void cancel(){
  cancelled=true;HttpURLConnection c=connection;
  if(c!=null)new Thread(c::disconnect,"nightmare-stop").start();
 }
 synchronized void close(){closed=true;token="";cancel();worker.shutdownNow();}
}
