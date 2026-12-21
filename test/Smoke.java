package kr.jspyt.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import android.view.*;
import java.util.concurrent.*;
import java.io.*;
public class Smoke extends Instrumentation {
 WebView page;
 void checkSentenceTiming(Activity act)throws Exception{
  int rate=24000,n=rate*2;
  java.nio.ByteBuffer w=java.nio.ByteBuffer.allocate(44+n*2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
  w.put("RIFF".getBytes("US-ASCII")).putInt(36+n*2).put("WAVEfmt ".getBytes("US-ASCII")).putInt(16);
  w.putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16);
  w.put("data".getBytes("US-ASCII")).putInt(n*2);
  for(int i=0;i<n;i++){double t=i/(double)rate;w.putShort((short)(t>.85&&t<1.15?0:10000*Math.sin(2*Math.PI*220*t)));}
  java.io.File f=new java.io.File(act.getCacheDir(),"sentence-test.wav");
  try(java.io.FileOutputStream out=new java.io.FileOutputStream(f)){out.write(w.array());}
  try{
   ClassLoader cl=act.getClassLoader();
   Class<?> cuts=cl.loadClass("kr.jspyt.studio.SentenceCuts");
   java.lang.reflect.Method find=cuts.getDeclaredMethod("find",java.io.File.class,double.class,double.class,String.class);find.setAccessible(true);
   org.json.JSONObject result=(org.json.JSONObject)find.invoke(null,f,0d,0d,"[1,1]");
   double cut=result.getJSONArray("cuts").getDouble(1);
   if(cut<.85||cut>1.15||result.getBoolean("uncertain"))throw new Exception("Quiet boundary failed: "+result);
   Class<?> movie=cl.loadClass("kr.jspyt.studio.Movie");
   java.lang.reflect.Method append=movie.getDeclaredMethod("appendAligned",java.io.File.class,java.io.DataOutputStream.class,int.class,double.class,double.class,double.class,boolean.class,int.class,boolean.class);append.setAccessible(true);
   for(int fps:new int[]{15,20,30,60}){
    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
    append.invoke(null,f,new java.io.DataOutputStream(bytes),100,0d,.57d,1d,false,fps,true);
    int expected=(int)Math.ceil(.57*fps-1e-7)*(rate/fps)*2;
    if(bytes.size()!=expected)throw new Exception("Frame alignment failed "+fps+" "+bytes.size()+" vs "+expected);
   }
  }finally{f.delete();}
 }
 void checkMusic(Activity act)throws Exception{
  ClassLoader cl=act.getClassLoader();Class<?> imp=cl.loadClass("kr.jspyt.studio.AudioImport");
  java.lang.reflect.Method header=imp.getDeclaredMethod("header",java.io.DataOutput.class,long.class);
  header.setAccessible(true);
  java.io.File source=new java.io.File(act.getCacheDir(),"music-fixture.wav");
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(source,"rw")){
   f.setLength(0);header.invoke(null,f,48000L);
   for(int i=0;i<24000;i++)f.writeShort(Short.reverseBytes((short)(8000*Math.sin(i*2*Math.PI*220/24000))));
  }
  String id=java.util.UUID.randomUUID().toString();java.io.File folder=new java.io.File(act.getFilesDir(),"audio");folder.mkdirs();
  java.io.File dest=new java.io.File(folder,id+".wav");
  java.lang.reflect.Method decode=imp.getDeclaredMethod("decode",Context.class,android.net.Uri.class,java.io.File.class);decode.setAccessible(true);
  double seconds=(Double)decode.invoke(null,act,android.net.Uri.fromFile(source),dest);
  if(Math.abs(seconds-1)>.05||!dest.isFile())throw new Exception("Music import failed "+seconds);
  java.io.File longFile=new java.io.File(act.getCacheDir(),"music-long.wav");
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(longFile,"rw")){
   long bytes=301L*48000;f.setLength(0);header.invoke(null,f,bytes);f.setLength(44+bytes);
   f.seek(44+300L*48000);f.writeShort(Short.reverseBytes((short)12345));
  }
  Class<?> wav=cl.loadClass("kr.jspyt.studio.WavPcm");
  java.lang.reflect.Constructor<?> ctor=wav.getDeclaredConstructor(java.io.File.class);ctor.setAccessible(true);
  java.lang.reflect.Method sample=wav.getDeclaredMethod("sample",long.class,int.class,boolean.class);sample.setAccessible(true);
  Object reader=ctor.newInstance(longFile);
  try{
   if((Integer)sample.invoke(reader,300L*24000,24000,false)!=12345)throw new Exception("Long music seek failed");
   if((Integer)sample.invoke(reader,301L*24000,24000,false)!=0)throw new Exception("Music end failed");
  }finally{((java.io.Closeable)reader).close();longFile.delete();source.delete();}
  Class<?> studio=act.getClass();java.lang.reflect.Field mix=studio.getDeclaredField("previewMix");mix.setAccessible(true);
  Object mixObj=mix.get(act);java.lang.reflect.Method sync=mixObj.getClass().getDeclaredMethod("sync",String.class),stop=mixObj.getClass().getDeclaredMethod("stop");
  sync.setAccessible(true);stop.setAccessible(true);
  String spec=new org.json.JSONObject().put("musicId",id).put("volume",.5).put("loop",true).put("time",0).put("scene",0).toString();
  java.util.concurrent.atomic.AtomicReference<Throwable> failure=new java.util.concurrent.atomic.AtomicReference<>();
  runOnMainSync(()->{try{sync.invoke(mixObj,spec);}catch(Throwable e){failure.set(e);}});
  if(failure.get()!=null)throw new Exception("Music sync failed",failure.get());
  java.lang.reflect.Field global=mixObj.getClass().getDeclaredField("global");global.setAccessible(true);
  boolean playing=false;
  for(int i=0;i<50&&!playing;i++){
   final boolean[] state={false};
   runOnMainSync(()->{try{Object track=global.get(mixObj);if(track!=null){java.lang.reflect.Field player=track.getClass().getDeclaredField("player");player.setAccessible(true);android.media.MediaPlayer mp=(android.media.MediaPlayer)player.get(track);state[0]=mp!=null&&mp.isPlaying();}}catch(Exception ignored){}});
   playing=state[0];if(!playing)Thread.sleep(100);
  }
  runOnMainSync(()->{try{stop.invoke(mixObj);}catch(Throwable e){failure.set(e);}});
  if(!playing)throw new Exception("Music preview did not start");
  java.io.File pcm=new java.io.File(act.getCacheDir(),"mix-test.pcm");
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(pcm,"rw")){f.setLength(48000);}
  Class<?> movie=cl.loadClass("kr.jspyt.studio.Movie"),check=cl.loadClass("kr.jspyt.studio.Movie$Check");
  Object noop=java.lang.reflect.Proxy.newProxyInstance(cl,new Class<?>[]{check},(proxy,method,args)->null);
  java.lang.reflect.Method mixRange=movie.getDeclaredMethod("mixRange",java.io.File.class,java.io.File.class,java.io.File.class,double.class,boolean.class,long.class,long.class,check);
  mixRange.setAccessible(true);mixRange.invoke(null,pcm,dest,new java.io.File(act.getCacheDir(),"unused"),.5d,true,0L,48000L,noop);
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(pcm,"r")){boolean nonzero=false;for(int i=0;i<100;i++)if(f.readShort()!=0){nonzero=true;break;}if(!nonzero)throw new Exception("Music mix is silent");}
  pcm.delete();dest.delete();
 }
 void checkSong(Activity act)throws Exception{
  ClassLoader cl=act.getClassLoader();Class<?> video=cl.loadClass("kr.jspyt.studio.SongVideo"),check=cl.loadClass("kr.jspyt.studio.SongAudio$Check"),progress=cl.loadClass("kr.jspyt.studio.Movie$Progress");
  java.io.File dir=new java.io.File(act.getCacheDir(),"song-smoke");dir.mkdirs();
  java.io.File source=new java.io.File(dir,"fixture.wav");Class<?> imp=cl.loadClass("kr.jspyt.studio.AudioImport");
  java.lang.reflect.Method header=imp.getDeclaredMethod("header",java.io.DataOutput.class,long.class);header.setAccessible(true);
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(source,"rw")){
   f.setLength(0);header.invoke(null,f,48000L);
   for(int i=0;i<24000;i++)f.writeShort(Short.reverseBytes((short)(9000*Math.sin(i*2*Math.PI*220/24000))));
  }
  android.graphics.Bitmap cover=android.graphics.Bitmap.createBitmap(80,80,android.graphics.Bitmap.Config.ARGB_8888);cover.eraseColor(0xff56789a);
  org.json.JSONObject spec=new org.json.JSONObject().put("width",1280).put("height",720).put("fps",15).put("mode","soft").put("offset",.1)
   .put("cues",new org.json.JSONArray().put(new org.json.JSONObject().put("start",0).put("end",.8).put("en","Test").put("ko","테스트")));
  Object noop=java.lang.reflect.Proxy.newProxyInstance(cl,new Class<?>[]{check,progress},(proxy,method,args)->null);
  java.lang.reflect.Method render=video.getDeclaredMethod("render",java.io.File.class,android.graphics.Bitmap.class,org.json.JSONObject.class,java.io.File.class,check,progress);render.setAccessible(true);
  try{
   render.invoke(null,source,cover,spec,dir,noop,noop);
   android.media.MediaExtractor ex=new android.media.MediaExtractor();
   try{ex.setDataSource(new java.io.File(dir,"out.mp4").getPath());boolean a=false,v=false;
    for(int i=0;i<ex.getTrackCount();i++){android.media.MediaFormat f=ex.getTrackFormat(i);String m=f.getString("mime");if(m.startsWith("audio/"))a=true;if(m.startsWith("video/"))v=true;}
    if(!a||!v)throw new Exception("Song video missing tracks");
   }finally{ex.release();}
  }finally{cover.recycle();for(java.io.File f:dir.listFiles())f.delete();dir.delete();}
 }
 void checkLyricFont(Activity lyric)throws Exception{
  ClassLoader cl=lyric.getClassLoader();
  Class<?> font=cl.loadClass("kr.jspyt.studio.SongFont");
  java.lang.reflect.Method copy=font.getDeclaredMethod("copy",java.io.InputStream.class,java.io.File.class);copy.setAccessible(true);
  java.io.File dir=new java.io.File(lyric.getCacheDir(),"lyric-font-test");dir.mkdirs();
  try{
   boolean rejected=false;
   try{copy.invoke(null,new java.io.ByteArrayInputStream(new byte[]{1,2,3,4}),dir);}catch(java.lang.reflect.InvocationTargetException e){rejected=e.getCause() instanceof java.io.IOException;}
   if(!rejected)throw new Exception("Invalid font accepted");
   Object result;try(java.io.InputStream in=new java.io.FileInputStream("/system/fonts/Roboto-Regular.ttf")){result=copy.invoke(null,in,dir);}
   java.lang.reflect.Field faceField=result.getClass().getDeclaredField("face");faceField.setAccessible(true);
   android.graphics.Typeface face=(android.graphics.Typeface)faceField.get(result);
   Class<?> style=cl.loadClass("kr.jspyt.studio.SongVideo$Style"),video=cl.loadClass("kr.jspyt.studio.SongVideo");
   java.lang.reflect.Constructor<?> custom=style.getDeclaredConstructor(org.json.JSONObject.class,android.graphics.Typeface.class),normal=style.getDeclaredConstructor(org.json.JSONObject.class);
   custom.setAccessible(true);normal.setAccessible(true);
   org.json.JSONObject spec=new org.json.JSONObject().put("italic",false).put("cues",new org.json.JSONArray().put(new org.json.JSONObject().put("start",0).put("end",1).put("en","Sample lyrics").put("ko","")));
   Object styled=custom.newInstance(spec,face),plain=normal.newInstance(spec);
   java.lang.reflect.Field ko=style.getDeclaredField("koreanFace");ko.setAccessible(true);if(ko.get(styled)!=face)throw new Exception("Custom font not used");
   java.lang.reflect.Method draw=video.getDeclaredMethod("draw",android.graphics.Canvas.class,android.graphics.Bitmap.class,int.class,int.class,style,int.class);draw.setAccessible(true);
   android.graphics.Bitmap base=android.graphics.Bitmap.createBitmap(320,180,android.graphics.Bitmap.Config.ARGB_8888),a=base.copy(android.graphics.Bitmap.Config.ARGB_8888,true),b=base.copy(android.graphics.Bitmap.Config.ARGB_8888,true);
   try{
    draw.invoke(null,new android.graphics.Canvas(a),base,320,180,styled,0);draw.invoke(null,new android.graphics.Canvas(b),base,320,180,plain,0);
    if(a.sameAs(b))throw new Exception("Font does not change rendered text");
   }finally{base.recycle();a.recycle();b.recycle();}
   java.lang.reflect.Method importFont=lyric.getClass().getDeclaredMethod("importFont",android.net.Uri.class),reset=lyric.getClass().getDeclaredMethod("resetFont");
   importFont.setAccessible(true);reset.setAccessible(true);
   importFont.invoke(lyric,android.net.Uri.fromFile(new java.io.File("/system/fonts/Roboto-Regular.ttf")));
   java.lang.reflect.Field selected=lyric.getClass().getDeclaredField("selectedFont");selected.setAccessible(true);
   if(selected.get(lyric)==null)throw new Exception("Font import not retained");
   reset.invoke(lyric);if(selected.get(lyric)!=null)throw new Exception("Font reset failed");
  }finally{java.io.File[] files=dir.listFiles();if(files!=null)for(java.io.File f:files)f.delete();dir.delete();}
 }
 void checkSongBackdrop(Activity lyric)throws Exception{
  ClassLoader cl=lyric.getClassLoader();
  java.io.File dir=new java.io.File(lyric.getCacheDir(),"backdrop-smoke");dir.mkdirs();
  java.io.File fixture=new java.io.File(dir,"fixture.mp4"),source=new java.io.File(dir,"audio.wav");
  try(java.io.InputStream in=getContext().getAssets().open("backdrop.mp4");java.io.OutputStream out=new java.io.FileOutputStream(fixture)){
   byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
  }
  Class<?> imp=cl.loadClass("kr.jspyt.studio.AudioImport");
  java.lang.reflect.Method header=imp.getDeclaredMethod("header",java.io.DataOutput.class,long.class);header.setAccessible(true);
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(source,"rw")){
   f.setLength(0);int count=43200;header.invoke(null,f,count*2L);
   for(int i=0;i<count;i++)f.writeShort(Short.reverseBytes((short)(8000*Math.sin(i*2*Math.PI*220/24000))));
  }
  java.lang.reflect.Method importAudio=lyric.getClass().getDeclaredMethod("importAudio",android.net.Uri.class);
  importAudio.setAccessible(true);importAudio.invoke(lyric,android.net.Uri.fromFile(source));
  waitFor("audioReady && duration>1.7");
  java.lang.reflect.Method play=lyric.getClass().getDeclaredMethod("playAt",int.class);
  java.lang.reflect.Method pause=lyric.getClass().getDeclaredMethod("pausePlayer");
  java.lang.reflect.Method clock=lyric.getClass().getDeclaredMethod("clockPosition");
  java.lang.reflect.Field playing=lyric.getClass().getDeclaredField("playing");
  play.setAccessible(true);pause.setAccessible(true);clock.setAccessible(true);playing.setAccessible(true);
  runOnMainSync(()->{try{play.invoke(lyric,600);}catch(Exception e){throw new RuntimeException(e);}});
  for(int i=0;i<100&&!playing.getBoolean(lyric);i++)Thread.sleep(50);
  if(!playing.getBoolean(lyric))throw new Exception("Playback seek did not start");
   // The emulator's audio clock can start slowly. Wait for real media progress.
  int pos=(Integer)clock.invoke(lyric);
  for(int i=0;i<30&&pos<650&&playing.getBoolean(lyric);i++){
   Thread.sleep(50);pos=(Integer)clock.invoke(lyric);
  }
  if(pos<650||pos>1500)throw new Exception("Playback clock after seek: "+pos);
  runOnMainSync(()->{try{pause.invoke(lyric);}catch(Exception e){throw new RuntimeException(e);}});
  int paused=(Integer)clock.invoke(lyric);Thread.sleep(100);
  if((Integer)clock.invoke(lyric)!=paused)throw new Exception("Paused clock moved");
  java.lang.reflect.Method importVideo=lyric.getClass().getDeclaredMethod("importVideo",android.net.Uri.class);importVideo.setAccessible(true);
  importVideo.invoke(lyric,android.net.Uri.fromFile(fixture));
  waitFor("backdrop==='video' && hasVideo && !document.getElementById('preview').hidden");
  eval("seekSong(.95,false)");
  waitFor("Math.abs(at-.95)<.001");
  java.lang.reflect.Method preview=lyric.getClass().getDeclaredMethod("preview",String.class,int.class);preview.setAccessible(true);
  Class<?> video=cl.loadClass("kr.jspyt.studio.SongVideo"),check=cl.loadClass("kr.jspyt.studio.SongAudio$Check"),progress=cl.loadClass("kr.jspyt.studio.Movie$Progress");
  Object noop=java.lang.reflect.Proxy.newProxyInstance(cl,new Class<?>[]{check,progress},(proxy,method,args)->null);
  java.lang.reflect.Method render=video.getDeclaredMethod("render",java.io.File.class,android.graphics.Bitmap.class,java.io.File.class,org.json.JSONObject.class,java.io.File.class,check,progress,android.graphics.Typeface.class);
  render.setAccessible(true);
  org.json.JSONObject spec=new org.json.JSONObject().put("width",1280).put("height",720).put("fps",15).put("videoMode","crop")
   .put("cues",new org.json.JSONArray().put(new org.json.JSONObject().put("start",0).put("end",1.7).put("en","Test").put("ko","테스트")));
  long[] previewTimes={100,350,399,400,550,950,1350};boolean[] previewRed={true,true,true,false,false,true,false};
  for(int i=0;i<previewTimes.length;i++){
   String jpg=(String)preview.invoke(lyric,spec.toString(),(int)previewTimes[i]);
   byte[] bytes=android.util.Base64.decode(jpg,android.util.Base64.DEFAULT);
   android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length);
   if(b==null)throw new Exception("Missing video preview");
   int c=b.getPixel(b.getWidth()/2,b.getHeight()/4);b.recycle();
   int rr=android.graphics.Color.red(c),bb=android.graphics.Color.blue(c);
   if(previewRed[i]?rr<bb+70:bb<rr+70)throw new Exception("Video preview mismatch at "+previewTimes[i]+": "+c);
  }
  try{
   render.invoke(null,source,null,fixture,spec,dir,noop,noop,null);
   android.media.MediaMetadataRetriever r=new android.media.MediaMetadataRetriever();
   try{
    r.setDataSource(new java.io.File(dir,"out.mp4").getPath());
    long[] times={100000,350000,400000,550000,950000,1350000};boolean[] red={true,true,false,false,true,false};
    for(int i=0;i<times.length;i++){
     android.graphics.Bitmap b=r.getScaledFrameAtTime(times[i],android.media.MediaMetadataRetriever.OPTION_CLOSEST,320,180);
     if(b==null)throw new Exception("Missing video frame");
     int c=b.getPixel(b.getWidth()/2,b.getHeight()/4);b.recycle();
     int rr=android.graphics.Color.red(c),bb=android.graphics.Color.blue(c);
     if(red[i]?rr<bb+70:bb<rr+70)throw new Exception("Video loop color mismatch at "+times[i]+": "+c);
    }
   }finally{r.release();}
  }finally{java.io.File[] files=dir.listFiles();if(files!=null)for(java.io.File f:files)f.delete();dir.delete();}
 }
 void checkSongGif(Activity lyric)throws Exception{
  ClassLoader cl=lyric.getClassLoader();
  java.io.File dir=new java.io.File(lyric.getCacheDir(),"gif-smoke");dir.mkdirs();
  java.io.File fixture=new java.io.File(dir,"fixture.gif"),source=new java.io.File(dir,"audio.wav");
  try(java.io.InputStream in=getContext().getAssets().open("backdrop.gif");java.io.OutputStream out=new java.io.FileOutputStream(fixture)){
   byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
  }
  java.lang.reflect.Method importCover=lyric.getClass().getDeclaredMethod("importCover",android.net.Uri.class);
  importCover.setAccessible(true);importCover.invoke(lyric,android.net.Uri.fromFile(fixture));
  waitFor("backdrop==='gif' && hasGif && gifFrames===3 && gifDuration===400");
  java.lang.reflect.Method preview=lyric.getClass().getDeclaredMethod("preview",String.class,int.class);preview.setAccessible(true);
  org.json.JSONObject spec=new org.json.JSONObject().put("width",1280).put("height",720).put("fps",15).put("mode","crop")
   .put("cues",new org.json.JSONArray().put(new org.json.JSONObject().put("start",0).put("end",1.7).put("en","Test").put("ko","테스트")));
  spec.put("color","#FFFFFF").put("offset",0.1).put("cues",new org.json.JSONArray().put(new org.json.JSONObject().put("start",0.1).put("end",1.1).put("en","SYNC TEST")));
  int[] expected={0,2,1,0,2};
  int[] times={0,150,350,450,550};
  for(int i=0;i<times.length;i++){
   String jpg=(String)preview.invoke(lyric,spec.toString(),times[i]);
   byte[] b=android.util.Base64.decode(jpg,android.util.Base64.DEFAULT);
   android.graphics.Bitmap img=android.graphics.BitmapFactory.decodeByteArray(b,0,b.length);
   if(img==null)throw new Exception("GIF preview missing");
   int c=img.getPixel(img.getWidth()/2,img.getHeight()/4);
   int white=0;
   for(int y=img.getHeight()*2/3;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++){
    int rgb=img.getPixel(x,y);
    if(android.graphics.Color.red(rgb)>190&&android.graphics.Color.green(rgb)>190&&android.graphics.Color.blue(rgb)>190)white++;
   }
   if((white>10)!=(times[i]>=200&&times[i]<1200))throw new Exception("Caption preview mismatch "+times[i]);
   img.recycle();checkGifColor(c,expected[i]);
  }
  try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(source,"rw")){
   Class<?> imp=cl.loadClass("kr.jspyt.studio.AudioImport");
   java.lang.reflect.Method header=imp.getDeclaredMethod("header",java.io.DataOutput.class,long.class);header.setAccessible(true);
   f.setLength(0);int count=43200;header.invoke(null,f,count*2L);
   for(int i=0;i<count;i++){
    int phase=i%12000;boolean pulse=phase>=4800&&phase<6240;
    short value=(short)(pulse?12000*Math.sin(i*2*Math.PI*1000/24000):0);
    f.writeShort(Short.reverseBytes(value));
   }
  }
  Class<?> video=cl.loadClass("kr.jspyt.studio.SongVideo"),check=cl.loadClass("kr.jspyt.studio.SongAudio$Check"),progress=cl.loadClass("kr.jspyt.studio.Movie$Progress");
  Object noop=java.lang.reflect.Proxy.newProxyInstance(cl,new Class<?>[]{check,progress},(proxy,method,args)->null);
  java.lang.reflect.Method render=video.getDeclaredMethod("render",java.io.File.class,android.graphics.Bitmap.class,java.io.File.class,java.io.File.class,org.json.JSONObject.class,java.io.File.class,check,progress,android.graphics.Typeface.class);
  render.setAccessible(true);
  try{
   render.invoke(null,source,null,null,fixture,spec,dir,noop,noop,null);
   java.io.File external=lyric.getExternalFilesDir(null);
   if(external==null)throw new Exception("External test storage unavailable");
   try(java.io.InputStream in=new java.io.FileInputStream(new java.io.File(dir,"out.mp4"));
       java.io.OutputStream out=new java.io.FileOutputStream(new java.io.File(external,"jogic-sync-test.mp4"))){
    byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
   }
   android.media.MediaMetadataRetriever r=new android.media.MediaMetadataRetriever();
   try{
    r.setDataSource(new java.io.File(dir,"out.mp4").getPath());
    long[] us={40000,150000,340000,450000,550000};
    for(int i=0;i<us.length;i++){
     android.graphics.Bitmap b=r.getScaledFrameAtTime(us[i],android.media.MediaMetadataRetriever.OPTION_CLOSEST,320,180);
     if(b==null)throw new Exception("GIF export frame missing");
     int c=b.getPixel(b.getWidth()/2,b.getHeight()/4);b.recycle();checkGifColor(c,expected[i]);
    }
   }finally{r.release();}
  }finally{java.io.File[] files=dir.listFiles();if(files!=null)for(java.io.File f:files)f.delete();dir.delete();}
 }
 void checkGifColor(int c,int channel)throws Exception{
  int[] rgb={android.graphics.Color.red(c),android.graphics.Color.green(c),android.graphics.Color.blue(c)};
  if(rgb[channel]<150||rgb[channel]<rgb[(channel+1)%3]+70||rgb[channel]<rgb[(channel+2)%3]+70)
   throw new Exception("GIF color mismatch "+c+" channel "+channel);
 }
 void checkFinder(Activity lyric)throws Exception{
  Class<?> finder=Class.forName("kr.jspyt.studio.LyricFinder",true,lyric.getClass().getClassLoader());
  java.lang.reflect.Method clean=finder.getDeclaredMethod("clean",String.class);clean.setAccessible(true);
  if(!"Song".equals(clean.invoke(null,"01 - Song (Official Audio)")))throw new Exception("Finder title cleanup");
  java.lang.reflect.Method row=finder.getDeclaredMethod("row",String.class,String.class,String.class,double.class,String.class);row.setAccessible(true);
  String srt="1\n00:00:01,000 --> 00:00:03,000\nGoing fishing\n";
  org.json.JSONObject nativeRow=(org.json.JSONObject)row.invoke(null,"Internet Archive","Song","Artist",10.0,srt);
  if(!"SRT".equals(nativeRow.getString("format"))||row.invoke(null,"test","Song","",0.0,"plain")!=null)
   throw new Exception("Finder format detection");
  waitFor("!busy");
  org.json.JSONArray entries=new org.json.JSONArray();
  entries.put(new org.json.JSONObject().put("source","LRCLIB").put("format","LRC").put("title","Song").put("artist","Artist").put("duration",10)
   .put("lrc","[00:01.00]Going fishing\n[00:05.00]We walk back home"));
  entries.put(nativeRow);
  eval("duration=10;data.offset=0;data.cues=[];document.getElementById('findArtist').value='Artist';document.getElementById('findTitle').value='Song';document.getElementById('findBox').showModal();findPending=true;receiveFound("+new org.json.JSONObject().put("lyrics",entries).toString()+")");
  waitFor("!document.getElementById('findBox').open && data.cues.length===2 && data.cues[0].start===1");
  eval("openFinder(true)");
  waitFor("document.getElementById('findBox').open && document.getElementById('findList').querySelectorAll('button').length===2");
  eval("document.getElementById('findList').querySelectorAll('button')[1].click()");
  waitFor("!document.getElementById('findBox').open && data.cues.length===1 && data.cues[0].en==='Going fishing'");
  eval("document.getElementById('manualUndo').click();document.getElementById('askYes').click()");
  waitFor("data.cues.length===2 && data.cues[1].start===5");
  // Network availability varies. Report provider status without failing the offline UI test.
  try{
   Class<?> check=Class.forName("kr.jspyt.studio.LyricFinder$Check",true,lyric.getClass().getClassLoader());
   Object noop=java.lang.reflect.Proxy.newProxyInstance(check.getClassLoader(),new Class<?>[]{check},(p,m,a)->null);
   java.lang.reflect.Method find=finder.getDeclaredMethod("find",String.class,String.class,double.class,check);find.setAccessible(true);
   org.json.JSONObject result=(org.json.JSONObject)find.invoke(null,"Rick Astley","Never Gonna Give You Up",213.0,noop);
   android.util.Log.i("JogicFinder","provider_status="+result.getJSONArray("providers").toString());
  }catch(Exception e){android.util.Log.w("JogicFinder","Network probe unavailable",e);}
 }
 void checkVoice(Activity lyric)throws Exception{
  eval("duration=20;data.offset=0;data.cues=[];openVoice();voicePending={rows:[{en:'Going fishing in the morning',ko:'아침에 낚시'},{en:'We walk back home',ko:'집으로'}]};voiceActive='sync';receiveVoice([{text:'Going',start:1,end:1.3,p:.9},{text:'fishing',start:1.4,end:1.7,p:.9},{text:'in',start:1.8,end:2,p:.9},{text:'the',start:2.1,end:2.3,p:.9},{text:'morning',start:2.4,end:2.8,p:.9},{text:'We',start:6,end:6.2,p:.9},{text:'walk',start:6.3,end:6.5,p:.9},{text:'back',start:6.6,end:6.8,p:.9},{text:'home',start:6.9,end:7.2,p:.9}])");
  waitFor("!document.getElementById('voiceBox').open && data.cues.length===2 && data.cues[0].start===1 && data.cues[1].start===6 && data.cues[1].ko==='집으로'");
  Class<?> engine=Class.forName("kr.jspyt.studio.WhisperEngine",true,lyric.getClass().getClassLoader());
  java.lang.reflect.Method reset=engine.getDeclaredMethod("nativeReset"),
   open=engine.getDeclaredMethod("nativeOpen",String.class,int.class),
   run=engine.getDeclaredMethod("nativeRun",long.class,float[].class,boolean.class),
   close=engine.getDeclaredMethod("nativeClose",long.class);
  for(java.lang.reflect.Method m:new java.lang.reflect.Method[]{reset,open,run,close})m.setAccessible(true);
  File model=new File(lyric.getFilesDir(),"test-voice-model.bin");
  long handle=0;
  try{
   try(InputStream in=getContext().getAssets().open("voice-model.bin");OutputStream out=new FileOutputStream(model)){
    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
   }
   byte[] pcm;
   try(InputStream in=getContext().getAssets().open("voice.pcm");ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);pcm=out.toByteArray();
   }
   float[] samples=new float[pcm.length/2];
   for(int i=0;i<samples.length;i++)samples[i]=(short)((pcm[2*i]&255)|(pcm[2*i+1]<<8))/32768f;
   reset.invoke(null);handle=(Long)open.invoke(null,model.getPath(),0);
   if(handle==0)throw new Exception("Whisper model failed to open");
   byte[] raw=(byte[])run.invoke(null,handle,samples,false);
   org.json.JSONArray words=new org.json.JSONArray(new String(raw,java.nio.charset.StandardCharsets.UTF_8));
   StringBuilder text=new StringBuilder();
   for(int i=0;i<words.length();i++){
    org.json.JSONObject w=words.getJSONObject(i);double a=w.getDouble("start"),b=w.getDouble("end");
    if(a<0||b<=a||b>8.05)throw new Exception("Whisper timestamp out of range");
    text.append(w.getString("text")).append(' ');
   }
   String recognized=text.toString().toLowerCase(java.util.Locale.ROOT);
   if(!(recognized.contains("americ")||recognized.contains("country")||recognized.contains("ask")))
    throw new Exception("Whisper did not recognize the test recording");
   android.util.Log.i("JogicVoice","native recognition PASS · "+words.length()+" timed words");
  }finally{if(handle!=0)close.invoke(null,handle);model.delete();}
 }
 void checkPlainPaste()throws Exception{
  Activity lyric=startActivitySync(new Intent().setClassName("kr.jspyt.studio.clean4915","kr.jspyt.studio.LyricStudio").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  java.lang.reflect.Field web=lyric.getClass().getDeclaredField("web");web.setAccessible(true);
  runOnMainSync(()->{try{page=(WebView)web.get(lyric);}catch(Exception e){throw new RuntimeException(e);}});
  waitFor("typeof LyricsCore==='object' && typeof LyricsFind==='object' && typeof pasteError==='function' && typeof document.getElementById('paste').onclick==='function'");
  eval("duration=10;data.cues=[{start:0,end:1,en:'Hello',ko:''},{start:1,end:2,en:'(Yeah)',ko:''},{start:2,end:3,en:'Good morning',ko:''}];document.getElementById('paste').click()");
  waitFor("document.getElementById('pasteBox').open");
  eval("document.getElementById('pasteText').value='한 줄';document.getElementById('pasteApply').click()");
  waitFor("document.getElementById('reviewBox').open && data.cues.every(c=>!c.ko)");
  eval("document.getElementById('reviewCancel').click()");
  String value=org.json.JSONObject.quote("Hello\n안녕\n\n(Yeah)\n\nGood morning\n좋은 아침");
  eval("document.getElementById('pasteText').value="+value+";document.getElementById('pasteApply').click()");
  waitFor("!document.getElementById('pasteBox').open && data.cues[0].ko==='안녕' && data.cues[1].ko==='' && data.cues[1].translated && data.cues[2].ko==='좋은 아침'");
  eval("data.cues=[{start:0,end:1,en:'I thought that headache had gone away',ko:''},{start:1,end:2,en:'Going fishing',ko:''},{start:2,end:3,en:'(What are you doing there?)',ko:''},{start:3,end:4,en:'I believe he was fired',ko:''}];document.getElementById('paste').click()");
  String inline=org.json.JSONObject.quote("I thought that headache had gone away 두통이 이제 좀 사라진 줄 알았는데\n\nGoing fishing 낚시나 하러 가야겠어\n\n(What are you doing there?)\n\nI believe he was fired 아마 그 사람은 해고당했을 거야");
  eval("document.getElementById('pasteText').value="+inline+";document.getElementById('pasteApply').click()");
  waitFor("!document.getElementById('pasteBox').open && !document.getElementById('reviewBox').open && data.cues[0].ko==='두통이 이제 좀 사라진 줄 알았는데' && data.cues[1].ko==='낚시나 하러 가야겠어' && data.cues[2].translated && data.cues[3].ko==='아마 그 사람은 해고당했을 거야'");
  eval("document.getElementById('undoPairs').click()");
  waitFor("data.cues.every(c=>!c.ko) && document.getElementById('undoPairs').hidden");
  eval("data.cues=[{start:0,end:1,en:'Opening words',ko:''},{start:1,end:2,en:'I make a fee (hey)',ko:''},{start:2,end:3,en:'My way of life is filled with happiness',ko:'기존 번역'},{start:3,end:4,en:'But if it is all about the Benjamins',ko:''}];document.getElementById('paste').click()");
  String partial=org.json.JSONObject.quote("I make a fee\n돈도 벌어들이지\n\nBenjamins\n100달러짜리 지폐들");
  eval("document.getElementById('pasteText').value="+partial+";document.getElementById('pasteApply').click()");
  waitFor("document.getElementById('pairBox').open && pairProposal.rows[0].index===1 && pairProposal.rows[1].index===3");
  eval("document.getElementById('pairApply').click()");
  waitFor("!document.getElementById('pasteBox').open && !document.getElementById('pairBox').open && data.cues[1].ko==='돈도 벌어들이지' && data.cues[2].ko==='기존 번역' && data.cues[3].ko==='100달러짜리 지폐들'");
  eval("document.getElementById('undoPairs').click()");
  waitFor("data.cues[1].ko==='' && data.cues[2].ko==='기존 번역' && data.cues[3].ko==='' && document.getElementById('undoPairs').hidden");
  eval("data.cues=[{start:0,end:2,en:'Source one',ko:''},{start:2,end:4,en:'Source two',ko:''}];document.getElementById('paste').click()");
  String split=org.json.JSONObject.quote("First line\n첫 줄\n\nSecond line\n둘째 줄\n\nThird line\n셋째 줄");
  eval("document.getElementById('pasteText').value="+split+";document.getElementById('pasteApply').click()");
  waitFor("document.getElementById('pairBox').open && pairProposal.rows.length===3 && !!pairDraft");
  eval("document.getElementById('pairApply').click()");
  waitFor("data.cues.length===3 && data.cues[0].ko==='첫 줄' && data.cues[2].ko==='셋째 줄' && data.cues[2].end===4");
  eval("data.cues=[];document.getElementById('paste').click()");
  eval("document.getElementById('pasteText').value="+split+";document.getElementById('pasteApply').click()");
  waitFor("document.getElementById('pairBox').open && document.getElementById('pairMode').value==='audio'");
  eval("document.getElementById('pairFrom').value='1';document.getElementById('pairTo').value='9';updatePairPreview();document.getElementById('pairApply').click()");
  waitFor("data.cues.length===3 && data.cues[0].start===1 && data.cues[2].end===9");
  eval("document.getElementById('undoPairs').click()");
  waitFor("data.cues.length===0 && document.getElementById('undoPairs').hidden");
  eval("duration=10;data.offset=0;data.cues=[];seekSong(1,false);document.getElementById('manual').click()");
  waitFor("document.getElementById('manualBox').open && +document.getElementById('manualStart').value===1");
  eval("document.getElementById('manualEn').value='Hello';document.getElementById('manualKo').value='안녕';document.getElementById('manualEnd').value='2.5';document.getElementById('manualSave').click()");
  waitFor("!document.getElementById('manualBox').open && data.cues.length===1 && data.cues[0].start===1 && data.cues[0].end===2.5 && data.cues[0].ko==='안녕'");
  eval("edit(0);document.getElementById('editTiming').click()");
  waitFor("document.getElementById('manualBox').open && manualEditing===0");
  eval("document.getElementById('manualStart').value='1.2';document.getElementById('manualEnd').value='2.7';document.getElementById('manualSave').click()");
  waitFor("data.cues[0].start===1.2 && data.cues[0].end===2.7 && !document.getElementById('manualBox').open");
  eval("document.getElementById('manualUndo').click();document.getElementById('askYes').click()");
  waitFor("data.cues[0].start===1 && data.cues[0].end===2.5");
  eval("data.cues=[];document.getElementById('manualBatchOpen').click();document.getElementById('manualRaw').value='Hello | 안녕\\nNext | 다음';document.getElementById('manualPrepare').click()");
  waitFor("manualRecording && manualLines.length===2");
  eval("seekSong(1,false);document.getElementById('manualMark').click();seekSong(2,false);document.getElementById('manualMark').click();seekSong(3,false);document.getElementById('manualMark').click();seekSong(4,false);document.getElementById('manualMark').click();document.getElementById('manualApplyMarks').click()");
  waitFor("!document.getElementById('manualBox').open && data.cues.length===2 && data.cues[0].start===1 && data.cues[1].end===4 && data.cues[1].ko==='다음'");
  eval("edit(1);document.getElementById('editDelete').click();document.getElementById('askYes').click()");
  waitFor("data.cues.length===1 && !document.getElementById('editBox').open");
  eval("duration=10;data.offset=0;data.autoNote='';data.cues=[{start:1,end:3,en:'I thought that headache had gone away',ko:''},{start:5,end:8,en:'Going fishing in the morning',ko:''}]");
  runOnMainSync(()->((android.content.ClipboardManager)lyric.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("test","I thought that headache had gone away\n두통이 사라진 줄 알았어\n\nGoing fishing in the morning 아침에 낚시하러 가")));
  eval("document.getElementById('quickManual').click()");
  waitFor("!document.getElementById('easyBox').open && data.cues.length===2 && data.cues[0].start===1 && data.cues[1].start===5 && data.cues[1].ko==='아침에 낚시하러 가'");
  eval("document.getElementById('manualUndo').click();document.getElementById('askYes').click()");
  waitFor("data.cues[0].ko==='' && data.autoNote===''");
  eval("data.cues=[];data.artist='';data.title='';document.getElementById('easyOpen').click();document.getElementById('easyRaw').value='Hello world | 안녕\\nNext morning | 다음 날 아침';easyHint();document.getElementById('easyAuto').click()");
  waitFor("document.getElementById('voiceBox').open");
  eval("document.getElementById('voiceEstimate').click()");
  waitFor("!document.getElementById('easyBox').open && data.cues.length===2 && data.autoNote.includes('추정') && data.cues[1].ko==='다음 날 아침'");
  eval("data.cues=[];data.autoNote='';document.getElementById('easyOpen').click();autoPending={rows:[{en:'Going fishing in the morning',ko:'아침에 낚시',translated:true},{en:'We walk back home',ko:'집으로 걸어가',translated:true}]};easyWorking(true);finishAutomatic({lyrics:[{title:'Song',artist:'Artist',duration:10,lrc:'[00:01.00]Going fishing in the morning\\n[00:05.00]We walk back home'}],levels:[]})");
  waitFor("!document.getElementById('easyBox').open && data.cues[0].start===1 && data.cues[1].start===5 && data.autoNote.includes('시간 표시')");
  eval("duration=10;data.offset=0;pasteNow('[00:01.00]Hello\\n[00:05.00]Next')");
  waitFor("data.cues.length===2 && data.cues[0].start===1 && data.cues[1].start===5 && !document.getElementById('quickUndo').hidden");
  eval("pasteNow('1\\n00:00:02,000 --> 00:00:03,000\\nTest\\n테스트')");
  waitFor("data.cues.length===1 && data.cues[0].ko==='테스트' && data.cues[0].start===2 && data.cues[0].end===3");
  checkFinder(lyric);
  checkVoice(lyric);
  checkLyricFont(lyric);
  eval("duration=10;data.offset=0;data.cues=[{start:1,end:3,en:'A',ko:'가'},{start:3,end:5,en:'B',ko:'나'},{start:5,end:8,en:'C',ko:'다'}];openTiming(1)");
  waitFor("document.getElementById('timingBox').open && timingIndex===1");
  eval("document.getElementById('timingStart').value='3.2';document.getElementById('timingEnd').value='5.3';timingUpdate();document.getElementById('timingSave').click()");
  waitFor("data.cues[0].end===3.2 && data.cues[1].start===3.2 && data.cues[2].start===5.3 && timingHistory.length===1");
  eval("document.getElementById('timingUndo').click()");
  waitFor("data.cues[0].end===3 && data.cues[1].start===3 && data.cues[2].start===5");
  eval("document.getElementById('timingClose').click();document.querySelector('[data-shift=\"0.1\"]').click()");
  waitFor("!document.getElementById('timingBox').open && data.offset===.1");
  checkSongBackdrop(lyric);
  checkSongGif(lyric);
  runOnMainSync(lyric::finish);
 }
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
   Activity act=startActivitySync(new Intent().setClassName("kr.jspyt.studio.clean4915","kr.jspyt.studio.Studio").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->page=(WebView)((ViewGroup)((ViewGroup)act.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0));
   waitFor("typeof startNeural==='function' && typeof startAuto==='function' && !!window.Phone");
   checkMusic(act);b.putString("music_import_preview_long","PASS");
   eval("start({audio:false,scenes:[{type:6,blank:true,caption:'기존'}]});tab=0;refresh();window.capField=Array.from(panel.querySelectorAll('textarea')).find(t=>t.getAttribute('oninput').includes('.caption'));capField.value='첫 문장입니다.\\n다음 문장입니다.';capField.dispatchEvent(new Event('input'))");
   waitFor("(()=>{let c=document.createElement('canvas'),g=c.getContext('2d'),lines=[];g.strokeText=(t)=>lines.push(t);filmDraw(g,1920,1080,scene(),p,false,null,false);return lines.length===2 && lines[0]==='첫 문장입니다.' && lines[1]==='다음 문장입니다.'})()");
   eval("goHome()");b.putString("subtitle_line_breaks","PASS");
   eval("start({title:'AI visual test',audio:false,scenes:[{type:6,caption:'병원 응급실입니다.',say:'병원 응급실입니다.',visualGroup:1}]});tab=0;refresh()");
   waitFor("typeof phone.aiGenerate==='undefined' && typeof phone.generateNightmareImage==='undefined' && typeof aiSceneUI==='undefined' && typeof localImageSceneUI==='undefined' && hintFor(scene(),0).query.includes('hospital')");
   eval("tab=7;refresh()");waitFor("panel.textContent.includes('전체 빈 장면 자동 검색') && !panel.textContent.includes('AI 영상 생성') && !document.getElementById('nightmareToken')");
   eval("goHome()");b.putString("generation_removed_search_kept","PASS");
   waitFor("clean({scenes:[{}]}).neuralVoice==='M2' && clean({scenes:[{}]}).neuralQuality===8");eval("start({audio:false,scenes:[{type:6,blank:true,caption:'test',seconds:10}]});tab=2;refresh()");waitFor("panel.textContent.includes('SUPERTONIC 3') && typeof JSON.parse(phone.neuralStatus('M2')).ready==='boolean'");eval("applyNeuralResult(scene(),{id:'00000000-0000-0000-0000-000000000099',seconds:2.31,ticks:12},'M2')");waitFor("scene().continuous && scene().seconds===2.4 && scene().audioName==='Supertonic 3 M2' && Math.abs(seconds(scene())-70/30)<.01");eval("goHome()");Class<?> neural=act.getClassLoader().loadClass("kr.jspyt.studio.NeuralVoice");java.lang.reflect.Method chunks=neural.getDeclaredMethod("chunks",String.class);chunks.setAccessible(true);StringBuilder sentence=new StringBuilder();for(int ii=0;ii<90;ii++)sentence.append("안녕하세요. ");java.util.List<?> seg=(java.util.List<?>)chunks.invoke(null,sentence.toString());if(seg.size()<2)throw new Exception("Neural chunking failed");for(Object q:seg)if(q.toString().length()>120)throw new Exception("Neural chunk too long");b.putString("neural_ui_and_timing","PASS");
   waitFor("phone.mediaHostAllowed('https://upload.wikimedia.org/a.jpg') && !phone.mediaHostAllowed('http://upload.wikimedia.org/a.jpg') && !phone.mediaHostAllowed('https://127.0.0.1/a.jpg') && !phone.mediaHostAllowed('https://upload.wikimedia.org.evil.com/a.jpg')");
   eval("window.confirm=()=>true;start({audio:false,remoteAssets:[{group:1,kind:'photo',url:'https://upload.wikimedia.org/a.jpg',page:'https://commons.wikimedia.org/',credit:'test',license:'CC0',label:'fixture'}],scenes:[{type:6,visualGroup:1,caption:'auto scene'},{type:6,visualGroup:1,blank:true}]})");waitFor("autoPlan().length===1 && autoPlan()[0].targets.length===1 && panel.textContent.includes('전체 빈 장면 자동 검색')");
   eval("let fixture=document.createElement('canvas');fixture.width=64;fixture.height=36;window.autoFixture=fixture.toDataURL('image/jpeg');autoJob={project:p,tasks:autoPlan(),at:0,count:0,bytes:0,stop:false,ticket:'1',current:autoPlan()[0],phase:'download',used:new Set()};productionBusy=true;autoMediaResult('1',{kind:'photo',image:window.autoFixture,bytes:100},'')");waitFor("!autoJob && !!p.scenes[0].image && !p.scenes[1].image && p.scenes[0].caption==='auto scene' && mediaCreditText().includes('CC0') && !dirty");eval("autoBox.close();goHome()");b.putString("auto_mapping","PASS");eval("start({title:'EP.001 만약 인류가 한순간에 사라진다면?',scenes:[{type:6,visualGroup:1},{type:6,visualGroup:1},{type:6,visualGroup:36},{type:6,blank:true}]})");waitFor("autoPlan().length===2 && autoPlan()[0].targets.length===2 && autoPlan()[1].hint.space");eval("window.fallbackTest=makeFallback(autoPlan()[0])");waitFor("window.fallbackTest.image.startsWith('data:image/jpeg;base64,')");eval("goHome()");b.putString("discovery_plan","PASS");eval("start({title:'EP.001 만약 인류가 한순간에 사라진다면?',scenes:Array.from({length:40},(_,i)=>({type:6,visualGroup:i+1}))})");waitFor("autoPlan().length===40 && autoPlan().every(x=>x.hint.query.length>0)");eval("goHome()");b.putString("all_40_groups","PASS");
   java.io.File testPhoto=new java.io.File(act.getCacheDir(),"fixture.jpg");android.graphics.Bitmap bmp=android.graphics.Bitmap.createBitmap(64,36,android.graphics.Bitmap.Config.ARGB_8888);try(java.io.FileOutputStream os=new java.io.FileOutputStream(testPhoto)){bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,os);}bmp.recycle();Class<?> am=act.getClassLoader().loadClass("kr.jspyt.studio.AutoMedia");java.lang.reflect.Method convert=am.getDeclaredMethod("photo",java.io.File.class);convert.setAccessible(true);org.json.JSONObject converted=(org.json.JSONObject)convert.invoke(null,testPhoto);if(!converted.getString("image").startsWith("data:image/jpeg;base64,"))throw new Exception("photo conversion failed");testPhoto.delete();b.putString("auto_photo","PASS");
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
   waitFor("p.scenes[1].follow");waitFor("cacheImg.length>1000");eval("p.audio=false;p.autoDuration=false;scene().seconds=12;selectScene(0);togglePlay()");waitFor("liveActive && phone.livePlaying()");waitFor("scenePlaybackOffset()>2 && liveActive && phone.livePlaying()");eval("setPreviewQuality('low')");waitFor("p.previewQuality==='low' && phone.livePlaying() && phone.liveRenderEdge()>0 && phone.liveRenderEdge()<=640");eval("setPreviewQuality('high')");waitFor("p.previewQuality==='high' && phone.livePlaying()");eval("stopPlay();scrubTo(.6);togglePlay()");waitFor("phone.livePlaying() && scenePlaybackOffset()>=.6");eval("stopPlay();preview();p.autoDuration=true;scene().seconds=2;change();refresh()");waitFor("!phone.livePlaying()");b.putString("live_preview","PASS");
   eval("output();begin(false)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("recorded",eval("desc.textContent"));
   eval("renderBox.close();window.removalClip=scene().clip;window.removalAudio=scene().audioId;removeBackground('video')");waitFor("!p.scenes[0].clip && !p.scenes[0].follow && p.scenes[1].clip===window.removalClip && !p.scenes[1].follow && p.scenes[0].audioId===window.removalAudio && !dirty");eval("scene().clip=window.removalClip;scene().duration=2;scene().clipLength=1;scene().start=0;p.scenes[1].follow=true;change();refresh();removeBackground('chain')");waitFor("p.scenes.every(a=>!a.clip) && scene().audioId===window.removalAudio && !dirty");eval("scene().clip=window.removalClip;scene().duration=2;scene().clipLength=1;change();persist();refresh()");b.putString("video_removal","PASS");
   String audio=(String)new org.json.JSONTokener(eval("scene().audioId")).nextValue();Class<?> vb=act.getClassLoader().loadClass("kr.jspyt.studio.VoiceBatch");java.lang.reflect.Method split=vb.getDeclaredMethod("splitFile",act.getClass(),java.io.File.class,String.class);split.setAccessible(true);org.json.JSONArray parts=(org.json.JSONArray)split.invoke(null,act,new java.io.File(app.getFilesDir(),"audio/"+audio+".wav"),"{\"weights\":[1,1]}");if(parts.length()!=2)throw new Exception("Voice split failed");b.putString("voice_split","PASS");
   Class<?> bc=act.getClassLoader().loadClass("kr.jspyt.studio.BundleIO");java.lang.reflect.Method write=bc.getDeclaredMethod("write",act.getClass(),String.class,java.io.OutputStream.class),restore=bc.getDeclaredMethod("restore",act.getClass(),java.io.InputStream.class);write.setAccessible(true);restore.setAccessible(true);String payload=(String)new org.json.JSONTokener(eval("packed()")).nextValue();java.io.ByteArrayOutputStream archive=new java.io.ByteArrayOutputStream();write.invoke(null,act,payload,archive);String imported=(String)restore.invoke(null,act,new java.io.ByteArrayInputStream(archive.toByteArray()));waitFor("JSON.parse(phone.read('"+imported+"')).scenes.length===2");b.putString("backup","PASS");eval("renderBox.close();goHome();start({title:'60fps test',fps:60,audio:false,scenes:[{type:6,blank:true,seconds:1,caption:'60 fps'}]})");waitFor("p.fps===60");if("true".equals(eval("phone.supportsRate(1280,720,60)"))){eval("output();begin(false)");waitFor("!running && desc.textContent.startsWith('Movies/')");b.putString("fps60",eval("desc.textContent"));}else b.putString("fps60","encoder unsupported");checkSentenceTiming(act);b.putString("sentence_timing","PASS");checkSong(act);checkPlainPaste();b.putString("plain_lyric_paste","PASS");b.putString("jogic_video","PASS");b.putString("jogic_gif","PASS");b.putString("jogic_sync","PASS");b.putString("jogic_manual","PASS");b.putString("jogic_auto","PASS");b.putString("verification","PASS");finish(-1,b);
  }catch(Throwable e){b.putString("error",android.util.Log.getStackTraceString(e));finish(0,b);}
 }
}
