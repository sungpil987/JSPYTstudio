package kr.jspyt.studio;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

final class WhisperEngine {
 static final String[] IDS={"base.en","small.en","base"};
 static final String[] SHA1={
  "137c40403d78fd54d454da0f9bd998f78703390c",
  "db8a495a91d927739e50b3fc1cc4c6b8f6c2d022",
  "465707469ff3a37a2b9b8d8f89f2f99de7299dac"
 };
 static final long[] SIZE={150L*1024*1024,480L*1024*1024,150L*1024*1024};
 static final boolean loaded;
 static {
  boolean ok=false;
  try{System.loadLibrary("jogic_whisper");ok=true;}catch(UnsatisfiedLinkError ignored){}
  loaded=ok;
 }
 private static native void nativeReset();
 private static native void nativeCancel();
 private static native long nativeOpen(String path,int model);
 private static native byte[] nativeRun(long handle,float[] samples,boolean multilingual);
 private static native void nativeClose(long handle);
 static void cancel(){if(loaded)nativeCancel();}
 static int index(String id)throws IOException{
  for(int i=0;i<IDS.length;i++)if(IDS[i].equals(id))return i;
  throw new IOException("지원하지 않는 음성 모델이에요");
 }
 static File dir(File folder){return new File(folder,"whisper");}
 static File model(File folder,int i){return new File(dir(folder),"ggml-"+IDS[i]+".bin");}
 static File marker(File folder,int i){return new File(dir(folder),IDS[i]+".sha1");}
 static boolean installed(File folder,int i){
  File f=model(folder,i),m=marker(folder,i);
  if(!f.isFile()||f.length()<1024*1024||!m.isFile()||m.length()!=40)return false;
  try(DataInputStream in=new DataInputStream(new FileInputStream(m))){
   byte[] b=new byte[40];in.readFully(b);return SHA1[i].equals(new String(b,StandardCharsets.US_ASCII));
  }catch(IOException e){return false;}
 }
 static JSONObject state(File folder)throws Exception{
  JSONArray list=new JSONArray();for(int i=0;i<IDS.length;i++)if(installed(folder,i))list.put(IDS[i]);
  return new JSONObject().put("available",loaded).put("installed",list);
 }
 interface Check{void run()throws Exception;}
 interface Progress{void update(int percent)throws Exception;}
 static boolean hostAllowed(String h){
  if(h==null)return false;h=h.toLowerCase(Locale.ROOT);
  return h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.endsWith(".hf.co");
 }
 static InputStream open(String address)throws Exception{
  URL u=new URL(address);
  for(int i=0;i<8;i++){
   if(!"https".equals(u.getProtocol())||!hostAllowed(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))
    throw new IOException("모델 다운로드 주소 오류");
   HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);
   c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","JSPYTStudio/4.9");
   int status=c.getResponseCode();
   if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("리디렉션 오류");u=new URL(u,loc);continue;}
   if(status!=200){c.disconnect();throw new IOException("모델 다운로드 HTTP "+status);}
   final HttpURLConnection conn=c;
   return new FilterInputStream(c.getInputStream()){public void close()throws IOException{try{super.close();}finally{conn.disconnect();}}};
  }throw new IOException("모델 다운로드 리디렉션 제한");
 }
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
 static void install(File folder,String id,Check check,Progress progress)throws Exception{
  if(!loaded)throw new IOException("이 기기에서 음성 인식 라이브러리를 열 수 없어요");
  int i=index(id);if(installed(folder,i))return;
  File d=dir(folder);if(!d.isDirectory()&&!d.mkdirs())throw new IOException("저장 공간 오류");
  if(d.getUsableSpace()<SIZE[i]+64L*1024*1024)throw new IOException("모델 저장 공간이 부족해요");
  File tmp=new File(d,id+".part"),mark=marker(folder,i),dest=model(folder,i);
  MessageDigest sha=MessageDigest.getInstance("SHA-1");long total=0;int last=-1;
  try{
   try(InputStream in=open("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-"+id+".bin?download=true");
       OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp),65536)){
    byte[] buf=new byte[65536];int n;
    while((n=in.read(buf))!=-1){
     check.run();total+=n;if(total>SIZE[i]+32L*1024*1024)throw new IOException("모델 크기 제한");
     out.write(buf,0,n);sha.update(buf,0,n);
     int pct=(int)Math.min(99,total*100/SIZE[i]);if(pct!=last){progress.update(pct);last=pct;}
    }
   }
   check.run();if(!SHA1[i].equals(hex(sha.digest())))throw new IOException("모델 무결성 확인 실패");
   if(dest.exists()&&!dest.delete())throw new IOException("기존 모델 교체 실패");
   if(!tmp.renameTo(dest))throw new IOException("모델 저장 실패");
   try(FileOutputStream out=new FileOutputStream(mark)){out.write(SHA1[i].getBytes(StandardCharsets.US_ASCII));}
   progress.update(100);
  }finally{tmp.delete();}
 }
 // Average source frames when downsampling. Interpolate when upsampling.
 static float[] window(WavPcm pcm,long start,long end)throws Exception{
  int n=(int)(end-start);float[] out=new float[n];
  for(int i=0;i<n;i++){
   double a=(start+i)*pcm.rate/16000.0,b=(start+i+1)*pcm.rate/16000.0;
   if(pcm.rate>=16000){
    long lo=(long)Math.floor(a),hi=Math.max(lo+1,(long)Math.ceil(b));double sum=0,weight=0;
    for(long k=lo;k<hi;k++){
     double w=Math.max(0,Math.min(b,k+1)-Math.max(a,k));sum+=pcm.frame(k)*w;weight+=w;
    }
    out[i]=(float)(sum/Math.max(weight,1e-9)/32768.0);
   }else{
    long k=(long)a;double f=a-k;out[i]=(float)((pcm.frame(k)*(1-f)+pcm.frame(k+1)*f)/32768.0);
   }
  }return out;
 }
 static JSONArray transcribe(File folder,File audio,String id,Check check,Progress progress)throws Exception{
  if(!loaded)throw new IOException("음성 인식 라이브러리를 열 수 없어요");
  int i=index(id);if(!installed(folder,i))throw new IOException("먼저 음성 모델을 내려받으세요");
  nativeReset();check.run();long ctx=0;JSONArray result=new JSONArray();
  try(WavPcm pcm=new WavPcm(audio)){
   long total=Math.round(pcm.frames*16000.0/pcm.rate);
   if(total<=0||total>1200L*16000)throw new IOException("20분 이하의 음원이 필요해요");
   progress.update(1);ctx=nativeOpen(model(folder,i).getPath(),i);check.run();
   final long stride=20L*16000,span=24L*16000,edge=2L*16000;
   double previous=-1;
   for(long start=0;start<total;start+=stride){
    check.run();long end=Math.min(total,start+span);
    float[] samples=window(pcm,start,end);check.run();
    byte[] raw=nativeRun(ctx,samples,i==2);check.run();
    JSONArray words=new JSONArray(new String(raw,StandardCharsets.UTF_8));
    double lower=(start==0?0:start+edge)/16000.0,upper=(end==total?total:end-edge)/16000.0;
    double shift=start/16000.0;
    for(int j=0;j<words.length()&&result.length()<12000;j++){
     JSONObject w=words.getJSONObject(j);double a=w.getDouble("start")+shift,b=w.getDouble("end")+shift,mid=(a+b)/2;
     if(mid<lower||mid>=upper||b<=a||a<previous-.05)continue;
     a=Math.max(a,previous);if(b<=a)continue;
     w.put("start",a);w.put("end",b);result.put(w);previous=b;
    }
    progress.update((int)Math.min(99,Math.round(end*100.0/total)));
    if(end==total)break;
   }
   check.run();progress.update(100);return result;
  }finally{if(ctx!=0)nativeClose(ctx);}
 }
}
