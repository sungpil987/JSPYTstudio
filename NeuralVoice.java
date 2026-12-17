package kr.jspyt.studio;

import ai.onnxruntime.*;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

// Supertonic 3 inference adapted from the MIT-licensed official Java example.
// Model weights are separately licensed under OpenRAIL-M; see model card and LICENSE.
final class NeuralVoice {
 static final String ROOT="https://huggingface.co/supertone-oss-archive/supertonic-3/resolve/aafc6e32416a594460b32413efc49d7fe4ce6d46/";
 static final String[] CORE={"onnx/tts.json","onnx/unicode_indexer.json","onnx/duration_predictor.onnx","onnx/text_encoder.onnx","onnx/vector_estimator.onnx","onnx/vocoder.onnx"};
 static final long MAX_MODEL=450L*1024*1024;
 final Studio host;final ExecutorService worker=Executors.newSingleThreadExecutor();
 volatile boolean active,cancelled;volatile HttpURLConnection connection;
 Engine engine;
 NeuralVoice(Studio host){this.host=host;}
 boolean busy(){return active;}
 static boolean validVoice(String v){return v!=null&&v.matches("[MF][1-5]");}
 File root(){return new File(host.getFilesDir(),"supertonic3-aafc6e32");}
 File file(String path){return new File(root(),path);}
 boolean ready(String v){if(!validVoice(v))return false;for(String name:CORE)if(!file(name).isFile()||file(name).length()<100)return false;return file("voice_styles/"+v+".json").isFile()&&file("voice_styles/"+v+".json").length()>100;}
 String status(String v){try{JSONObject x=new JSONObject();x.put("ready",ready(v));x.put("busy",active);x.put("supported",Arrays.asList(android.os.Build.SUPPORTED_ABIS).contains("arm64-v8a")||Arrays.asList(android.os.Build.SUPPORTED_ABIS).contains("x86_64"));long size=0;for(String n:CORE)size+=file(n).length();x.put("mb",Math.round(size/1048576.0));return x.toString();}catch(Exception e){return "{}";}}
 void check()throws IOException{if(cancelled||host.dead||Thread.currentThread().isInterrupted())throw new IOException("중단했어요");}
 void progress(String ticket,String message,int percent){host.js("neuralProgress("+JSONObject.quote(ticket)+","+JSONObject.quote(message)+","+percent+")");}
 void result(String ticket,JSONObject value,String error){host.js("neuralResult("+JSONObject.quote(ticket)+","+(value==null?"null":value.toString())+","+JSONObject.quote(error)+")");}
 boolean accept(String ticket,String v){if(ticket==null||!ticket.matches("[0-9]{1,16}"))return false;if(!validVoice(v)){result(ticket,null,"목소리 설정 오류");return false;}if(active||host.busy||host.bundleBusy||host.nightmare.busy()||host.autoMedia.busy()){result(ticket,null,"다른 작업 처리 중");return false;}active=true;cancelled=false;host.runOnUiThread(()->host.web.setKeepScreenOn(true));return true;}
 void finish(String ticket,JSONObject o,String error){active=false;connection=null;host.runOnUiThread(()->host.web.setKeepScreenOn(false));result(ticket,o,error);}
 static boolean allowedHost(URL u){String h=u.getHost().toLowerCase(Locale.ROOT);return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.endsWith(".hf.co"));}
 static String hex(byte[] a){StringBuilder s=new StringBuilder();for(byte b:a)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
 void download(String path,String ticket,int at,int total)throws Exception{
  File dest=file(path);if(dest.isFile()&&dest.length()>100)return;dest.getParentFile().mkdirs();File tmp=new File(dest.getPath()+".part");tmp.delete();
  long max=path.endsWith(".onnx")?MAX_MODEL:20L*1024*1024;
  URL u=new URL(ROOT+path);String sha="";long expected=-1;boolean ok=false;long deadline=SystemClock.elapsedRealtime()+20*60*1000L;
  try{
   for(int redirect=0;redirect<8;redirect++){
    check();if(!allowedHost(u))throw new IOException("모델 다운로드 주소 검증 실패");
    HttpURLConnection c=(HttpURLConnection)u.openConnection();connection=c;c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(25000);c.setRequestProperty("User-Agent","JSPYT-Supertonic/4.2");c.setRequestProperty("Accept-Encoding","identity");
    try{
     int code=c.getResponseCode();String tag=c.getHeaderField("X-Linked-Etag");if(tag!=null){tag=tag.replace("\"","");if(tag.matches("[0-9a-fA-F]{64}"))sha=tag.toLowerCase(Locale.ROOT);}
     String linked=c.getHeaderField("X-Linked-Size");if(linked!=null)try{expected=Long.parseLong(linked);}catch(Exception ignored){}
     if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("모델 리디렉션 오류");u=new URL(u,loc);continue;}
     if(code!=200)throw new IOException("모델 다운로드 HTTP "+code);long size=c.getContentLengthLong();if(expected<0)expected=size;if(expected>max||size>max)throw new IOException("모델 파일 용량 초과");
     MessageDigest md=MessageDigest.getInstance("SHA-256");long bytes=0,last=0;
     try(InputStream in=c.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp))){byte[] buf=new byte[65536];int k;while((k=in.read(buf))!=-1){check();if(SystemClock.elapsedRealtime()>deadline)throw new IOException("모델 다운로드 시간 초과");bytes+=k;if(bytes>max)throw new IOException("모델 파일 용량 초과");out.write(buf,0,k);md.update(buf,0,k);long now=SystemClock.elapsedRealtime();if(now-last>350){last=now;int pct=expected>0?(int)Math.min(99,100*bytes/expected):0;progress(ticket,"모델 "+(at+1)+"/"+total+" · "+path.substring(path.lastIndexOf('/')+1)+" · "+bytes/1048576+"MB",Math.min(99,(at*100+pct)/total));}}}
     if(bytes<100||expected>=0&&bytes!=expected||!sha.isEmpty()&&!hex(md.digest()).equals(sha))throw new IOException("모델 파일 무결성 오류");
     check();if(!tmp.renameTo(dest))throw new IOException("모델 저장 실패");ok=true;return;
    }finally{c.disconnect();connection=null;}
   }throw new IOException("모델 리디렉션 한도 초과");
  }finally{if(!ok)tmp.delete();}
 }
 synchronized void prepare(String ticket,String v){if(!accept(ticket,v))return;worker.execute(()->{JSONObject o=null;String err="";try{if(!ready(v)&&host.getFilesDir().getUsableSpace()<650L*1024*1024)throw new IOException("모델 설치에 여유 공간 650MB 이상이 필요해요");for(int i=0;i<CORE.length;i++)download(CORE[i],ticket,i,CORE.length+1);download("voice_styles/"+v+".json",ticket,CORE.length,CORE.length+1);check();if(!ready(v))throw new IOException("모델 파일 누락");o=new JSONObject().put("prepared",true);}catch(Exception e){err=message(e);}finally{finish(ticket,o,err);}});}
 synchronized void generate(String ticket,String text,String voice,float speed,int quality,float gap,boolean demo){
  if(!accept(ticket,voice))return;
  worker.execute(()->{JSONObject o=null;String err="";File out=null;boolean ok=false;
   try{
    if(!ready(voice))throw new IOException("먼저 모델을 설치하세요");
    if(text==null||text.trim().isEmpty()||text.length()>1600||!Float.isFinite(speed)||!Float.isFinite(gap))throw new IOException("더빙 문장 또는 설정 오류");
    check();progress(ticket,"음성 모델 준비 중",0);if(engine==null)engine=new Engine(root(),this);
    String id=UUID.randomUUID().toString();out=demo?new File(host.getCacheDir(),"supertonic-demo.wav"):host.audioFile(id);
    double seconds=engine.synthesize(text,voice,Math.max(.7f,Math.min(1.3f,speed)),quality==4||quality==12?quality:8,Math.max(0,Math.min(1,gap)),out,ticket);
    check();o=new JSONObject().put("id",demo?"":id).put("seconds",seconds).put("ticks",Math.max(1,(int)Math.ceil(seconds*5-1e-7))).put("demo",demo);ok=true;
   }catch(Throwable e){err=message(e);releaseNow();}
   finally{if(!ok&&out!=null)out.delete();finish(ticket,o,err);}
  });
 }
 static String message(Throwable e){String s=e.getMessage();if(s==null||s.isEmpty())s=e.getClass().getSimpleName();return s.length()>350?s.substring(0,350):s;}
 void cancel(){cancelled=true;HttpURLConnection c=connection;if(c!=null)new Thread(c::disconnect,"model-cancel").start();}
 void releaseNow(){if(engine!=null){engine.close();engine=null;}}
 void release(){if(!active&&!worker.isShutdown())worker.execute(this::releaseNow);}
 void close(){cancel();try{worker.execute(this::releaseNow);}catch(Exception ignored){}worker.shutdown();}
 static String read(File f)throws Exception{if(f.length()>20L*1024*1024)throw new IOException("모델 설정 용량 초과");try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
 static List<String> chunks(String text){List<String> out=new ArrayList<>();String rest=text.trim().replaceAll("\\s+"," ");while(rest.length()>120){int cut=-1;for(int i=119;i>=45;i--)if(".!?。！？,， ".indexOf(rest.charAt(i))>=0){cut=i+1;break;}if(cut<1)cut=120;if(Character.isHighSurrogate(rest.charAt(cut-1)))cut--;out.add(rest.substring(0,cut).trim());rest=rest.substring(cut).trim();}if(!rest.isEmpty())out.add(rest);return out;}
 static final class Engine {
  final OrtEnvironment env=OrtEnvironment.getEnvironment(); final File folder;final NeuralVoice job;
  OrtSession dp,enc,vec,voc;int rate,chunk,dim;long[] index;Random random=new Random();
  Engine(File folder,NeuralVoice j)throws Exception{this.folder=folder;job=j;boolean ok=false;
   try{JSONObject cfg=new JSONObject(read(new File(folder,"onnx/tts.json")));JSONObject ae=cfg.getJSONObject("ae"),ttl=cfg.getJSONObject("ttl");rate=ae.getInt("sample_rate");chunk=ae.getInt("base_chunk_size")*ttl.getInt("chunk_compress_factor");dim=ttl.getInt("latent_dim")*ttl.getInt("chunk_compress_factor");if(rate<8000||rate>48000||chunk<1||chunk>100000||dim<1||dim>2048)throw new IOException("모델 설정 오류");
    JSONArray arr=new JSONArray(read(new File(folder,"onnx/unicode_indexer.json")));index=new long[arr.length()];for(int i=0;i<index.length;i++)index[i]=arr.getLong(i);
    try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){opts.setIntraOpNumThreads(3);opts.setInterOpNumThreads(1);dp=env.createSession(new File(folder,CORE[2]).getPath(),opts);job.check();enc=env.createSession(new File(folder,CORE[3]).getPath(),opts);job.check();vec=env.createSession(new File(folder,CORE[4]).getPath(),opts);job.check();voc=env.createSession(new File(folder,CORE[5]).getPath(),opts);}ok=true;
   }finally{if(!ok)close();}
  }
  void close(){for(OrtSession s:new OrtSession[]{dp,enc,vec,voc})if(s!=null)try{s.close();}catch(Exception ignored){}}
  OnnxTensor style(JSONObject root,String name)throws Exception{JSONObject x=root.getJSONObject(name);JSONArray dims=x.getJSONArray("dims"),data=x.getJSONArray("data").getJSONArray(0);int rows=dims.getInt(1),cols=dims.getInt(2);if(rows<1||cols<1||rows*cols>1000000)throw new IOException("음성 스타일 오류");float[][][] val=new float[1][rows][cols];for(int i=0;i<rows;i++)for(int k=0;k<cols;k++)val[0][i][k]=(float)data.getJSONArray(i).getDouble(k);return OnnxTensor.createTensor(env,val);}
  long[][] ids(String raw)throws Exception{String text=Normalizer.normalize(raw,Normalizer.Form.NFKD).replace('–','-').replace('—','-').replace('‑','-').replace('“','"').replace('”','"').replace('‘','\'').replace('’','\'').replaceAll("[_\\[\\]|/#→←]"," ").replaceAll("[♥☆♡©\\\\]","").replace("@"," at ").replaceAll("\\s+"," ").trim();if(!text.matches(".*[.!?;:,'\"…。」』】)]$"))text+=".";text="<ko>"+text+"</ko>";int[] cps=text.codePoints().filter(cp->!(cp>=0x1f000&&cp<=0x1faff)).toArray();long[][] ids=new long[1][cps.length];for(int i=0;i<cps.length;i++){int cp=cps[i];if(cp>=index.length||index[cp]<0){int sp=' ';ids[0][i]=sp<index.length?Math.max(0,index[sp]):0;}else ids[0][i]=index[cp];}return ids;}
  static Map<String,OnnxTensor> map(Object... args){Map<String,OnnxTensor> m=new HashMap<>();for(int i=0;i<args.length;i+=2)m.put((String)args[i],(OnnxTensor)args[i+1]);return m;}
  float[] infer(String text,OnnxTensor st,OnnxTensor sd,int steps,float speed)throws Exception{
   long[][] id=ids(text);float[][][] mask=new float[1][1][id[0].length];Arrays.fill(mask[0][0],1);
   try(OnnxTensor ti=OnnxTensor.createTensor(env,id);OnnxTensor tm=OnnxTensor.createTensor(env,mask);OrtSession.Result dr=dp.run(map("text_ids",ti,"style_dp",sd,"text_mask",tm))){
    Object d=dr.get(0).getValue();float duration=(d instanceof float[][]?((float[][])d)[0][0]:((float[])d)[0])/speed;
    if(!Float.isFinite(duration)||duration<=0||duration>80)throw new IOException("음성 길이 예측 오류");
    int count=Math.max(1,(int)(duration*rate)),len=(count+chunk-1)/chunk;float[][][] xt=new float[1][dim][len],lm=new float[1][1][len];Arrays.fill(lm[0][0],1);for(int i=0;i<dim;i++)for(int k=0;k<len;k++)xt[0][i][k]=(float)random.nextGaussian();
    job.check();try(OrtSession.Result er=enc.run(map("text_ids",ti,"style_ttl",st,"text_mask",tm));OnnxTensor maskLatent=OnnxTensor.createTensor(env,lm);OnnxTensor total=OnnxTensor.createTensor(env,new float[]{steps})){
     OnnxTensor emb=(OnnxTensor)er.get(0);
     for(int i=0;i<steps;i++){job.check();try(OnnxTensor z=OnnxTensor.createTensor(env,xt);OnnxTensor step=OnnxTensor.createTensor(env,new float[]{i});OrtSession.Result rr=vec.run(map("noisy_latent",z,"text_emb",emb,"style_ttl",st,"latent_mask",maskLatent,"text_mask",tm,"current_step",step,"total_step",total))){xt=(float[][][])rr.get(0).getValue();}}
     job.check();try(OnnxTensor z=OnnxTensor.createTensor(env,xt);OrtSession.Result wr=voc.run(map("latent",z))){float[][] wave=(float[][])wr.get(0).getValue();return Arrays.copyOf(wave[0],Math.min(count,wave[0].length));}
    }
   }
  }
  double synthesize(String text,String voice,float speed,int steps,float gap,File dest,String ticket)throws Exception{
   List<String> parts=chunks(text);JSONObject style=new JSONObject(read(new File(folder,"voice_styles/"+voice+".json")));long count=0;File tmp=new File(dest.getPath()+".tmp");boolean ok=false;try{
    try(OnnxTensor st=style(style,"style_ttl");OnnxTensor sd=style(style,"style_dp");RandomAccessFile out=new RandomAccessFile(tmp,"rw")){
     out.setLength(0);out.write(new byte[44]);for(int i=0;i<parts.size();i++){job.check();job.progress(ticket,"문장 "+(i+1)+"/"+parts.size()+" · 음성 합성",(int)(100.0*i/parts.size()));float[] samples=infer(parts.get(i),st,sd,steps,speed);if(samples.length==0)throw new IOException("음성이 생성되지 않았어요");int pause=(int)(rate*(i==parts.size()-1?gap:.18));if(count+samples.length+pause>120L*rate)throw new IOException("장면 음성이 120초를 초과했어요");
      byte[] pcm=new byte[samples.length*2];java.nio.ByteBuffer buf=java.nio.ByteBuffer.wrap(pcm).order(java.nio.ByteOrder.LITTLE_ENDIAN);for(float v:samples){if(!Float.isFinite(v))throw new IOException("음성 모델 출력 오류");buf.putShort((short)Math.max(-32768,Math.min(32767,v*32767)));}out.write(pcm);out.write(new byte[pause*2]);count+=samples.length+pause;}
     ByteArrayOutputStream bytes=new ByteArrayOutputStream(44);VoiceBatch.header(new DataOutputStream(bytes),rate,1,(int)(count*2));out.seek(0);out.write(bytes.toByteArray());}
    job.check();if(!tmp.renameTo(dest))throw new IOException("음성 저장 실패");ok=true;return count/(double)rate;
   }finally{if(!ok)tmp.delete();}
  }
 }
}
