package kr.jspyt.studio;
import android.media.*;
import android.graphics.*;
import android.content.*;
import android.provider.MediaStore;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.*;

final class Movie {
 static final int RATE=24000;
 interface Progress {void check(int percent) throws Exception;}
 static int le(RandomAccessFile f)throws Exception{return Integer.reverseBytes(f.readInt());}
 static int word(RandomAccessFile f)throws Exception{return Short.reverseBytes(f.readShort())&65535;}
 // Normalize each TTS utterance separately, then pad for reading time.
 static void append(File wav,DataOutputStream out,int ticks)throws Exception{append(wav,out,ticks,0,0,1);}
 static void append(File wav,DataOutputStream out,int ticks,double start,double end,double gain)throws Exception{append(wav,out,ticks,start,end,gain,false);}
 static void append(File wav, DataOutputStream out,int ticks,double start,double end,double gain,boolean continuous)throws Exception{
  appendAligned(wav,out,ticks,start,end,gain,continuous,5,false);
 }
 static void appendAligned(File wav,DataOutputStream out,int ticks,double start,double end,double gain,boolean continuous,int fps,boolean autoDuration)throws Exception{
  int count=0;
  if(wav!=null)try(RandomAccessFile f=new RandomAccessFile(wav,"r")){
   if(f.readInt()!=0x52494646)throw new IOException("WAV 형식이 아닙니다");
   f.seek(12);int sr=0,ch=0;
   while(f.getFilePointer()+8<=f.length()){
    int type=f.readInt(),len=le(f);long pos=f.getFilePointer();
    if(len<0||pos+len>f.length())throw new IOException("음성 데이터 오류");
    if(type==0x666d7420){
     int fmt=word(f);ch=word(f);sr=le(f);f.skipBytes(6);
     if(fmt!=1||word(f)!=16||ch<1||ch>2||sr<8000||sr>96000)throw new IOException("16비트 PCM 한국어 음성을 선택하세요");
    }else if(type==0x64617461&&sr>0){
     byte[] data=new byte[len];f.readFully(data);
     ShortBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
     int samples=b.limit()/ch;
     if(samples==0)break;
     int first=(int)Math.max(0,Math.min(samples-1,Math.round(start*sr))),last=end>0?(int)Math.max(first+1,Math.min(samples,Math.round(end*sr))):samples;count=Math.max(1,(int)((long)(last-first)*RATE/sr));gain=Math.max(0,Math.min(2,gain));
     for(int i=0;i<count;i++){
      double x=Math.min(last-1,first+(double)i*sr/RATE);int j=(int)x;
      int a=b.get(j*ch),z=b.get(Math.min(last-1,j+1)*ch);
      out.writeShort(Short.reverseBytes((short)Math.max(-32768,Math.min(32767,(a+(z-a)*(x-j))*gain))));
     }
     break;
    }
    f.seek(pos+len+(len&1));
   }
   if(count==0)throw new IOException("더빙이 비어 있어요. 다른 음성을 선택하세요");
  }
  int frameSamples=RATE/fps;
  int total=autoDuration&&wav!=null?Math.max(frameSamples,((count+frameSamples-1)/frameSamples)*frameSamples):Math.max(ticks*4800,((count+(continuous?0:6000)+4799)/4800)*4800);
  out.write(new byte[2*(total-count)]);
 }
 static String peaks(File file)throws Exception{org.json.JSONArray a=new org.json.JSONArray();try(RandomAccessFile f=new RandomAccessFile(file,"r")){long samples=(f.length()-44)/2;if(samples<=0)return "[]";for(int i=0;i<96;i++){long start=samples*i/96,end=samples*(i+1)/96;int peak=0;for(long k=start;k<end;k+=Math.max(1,(end-start)/256)){f.seek(44+k*2);peak=Math.max(peak,Math.abs((int)Short.reverseBytes(f.readShort())));}a.put(peak/32768.0);}}return a.toString();}
 interface Check {void run() throws Exception;}
 static void mix(File pcm,File wav,File temp,double volume,boolean loop,Check check)throws Exception{mixRange(pcm,wav,temp,volume,loop,0,pcm.length(),check);}
 static void mixRange(File pcm,File wav,File temp,double volume,boolean loop,long from,long to,Check check)throws Exception{
  volume=Math.max(0,Math.min(1,volume));
  try(WavPcm bg=new WavPcm(wav);RandomAccessFile voice=new RandomAccessFile(pcm,"rw")){
   long pos=Math.max(0,from)&~1L,n=Math.min(to,voice.length())&~1L,origin=pos;
   byte[] a=new byte[65536];
   while(pos<n){check.run();voice.seek(pos);int len=(int)Math.min(a.length,n-pos);voice.readFully(a,0,len);
    if(volume!=0)for(int i=0;i<len;i+=2){
     int v=(short)((a[i]&255)|(a[i+1]<<8));int sample=bg.sample((pos-origin+i)/2,RATE,loop);
     int z=Math.max(-32768,Math.min(32767,(int)(v+sample*volume)));a[i]=(byte)z;a[i+1]=(byte)(z>>8);
    }
    voice.seek(pos);voice.write(a,0,len);pos+=len;
   }
  }
 }
 static byte clamp(int x){return (byte)Math.max(0,Math.min(255,x));}
 static byte[][] yuv(Bitmap bm,int w,int h,byte[][] p,int[] rgb)throws Exception{
  if(bm==null||bm.getWidth()!=w||bm.getHeight()!=h)throw new IOException("장면 크기 오류");
  if(p==null)p=new byte[][]{new byte[w*h],new byte[w*h/4],new byte[w*h/4]};
  bm.getPixels(rgb,0,w,0,0,w,h);
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){
   int c=rgb[y*w+x],r=c>>16&255,g=c>>8&255,b=c&255;
   p[0][y*w+x]=clamp(16+((66*r+129*g+25*b+128)>>8));
   if(((y|x)&1)==0){int k=y/2*w/2+x/2;
    p[1][k]=clamp(128+((-38*r-74*g+112*b+128)>>8));
    p[2][k]=clamp(128+((112*r-94*g-18*b+128)>>8));
   }
  }
  return p;
 }
 static void fill(Image im,byte[][] data,int w,int h)throws Exception{
  if(im==null)throw new IOException("이 기기에서 영상 인코더 입력을 지원하지 않아요");
  byte[] row=null;
  for(int i=0;i<3;i++){
   Image.Plane p=im.getPlanes()[i];ByteBuffer b=p.getBuffer();
   int width=i==0?w:w/2,height=i==0?h:h/2,step=p.getPixelStride(),start=b.position();
   int span=(width-1)*step+1;
   if(step>1&&(row==null||row.length<span))row=new byte[span];
   for(int y=0;y<height;y++){
    int base=start+y*p.getRowStride();
    if(step==1){b.position(base);b.put(data[i],y*width,width);}
    else{
     // Preserve interleaved bytes belonging to the other chroma plane.
     b.position(base);b.get(row,0,span);
     for(int x=0;x<width;x++)row[x*step]=data[i][y*width+x];
     b.position(base);b.put(row,0,span);
    }
   }
  }
 }
 static class Track {
  MediaCodec c; int id=-1; boolean inputDone,done; MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
  Track(MediaFormat fmt)throws Exception{this(fmt,null);}
  Track(MediaFormat fmt,String selected)throws Exception{
   String codec=selected!=null?selected:new MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(fmt);c=codec==null?MediaCodec.createEncoderByType(fmt.getString(MediaFormat.KEY_MIME)):MediaCodec.createByCodecName(codec);
   try{c.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);c.start();}catch(Exception e){c.release();throw e;}
  }
  boolean drain(MediaMuxer mux,boolean ready)throws Exception{
   if(done||(!ready&&id>=0))return false;
   int i=c.dequeueOutputBuffer(info,1000);
   if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){id=mux.addTrack(c.getOutputFormat());return true;}
   if(i<0)return false;
   if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0)mux.writeSampleData(id,c.getOutputBuffer(i),info);
   done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;c.releaseOutputBuffer(i,false);return true;
  }
 }
 static boolean supportsRate(int w,int h,int fps){try{for(MediaCodecInfo info:new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()){if(!info.isEncoder())continue;try{MediaCodecInfo.CodecCapabilities cap=info.getCapabilitiesForType("video/avc");boolean color=false;for(int x:cap.colorFormats)if(x==MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible||x==MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar||x==MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)color=true;if(color&&cap.getVideoCapabilities().areSizeAndRateSupported(w,h,fps))return true;}catch(Exception ignored){}}}catch(Exception ignored){}return false;}
 static void render(Context ctx,List<org.json.JSONObject> clips,File dir,int w,int h,List<Integer> ends,boolean sound,int fps,Progress progress)throws Exception{
  MediaFormat vf=MediaFormat.createVideoFormat("video/avc",w,h);
  vf.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
  vf.setInteger(MediaFormat.KEY_BIT_RATE,fps==60?(w*h>1000000?11000000:6000000):(w*h>1000000?6500000:3500000));vf.setInteger(MediaFormat.KEY_FRAME_RATE,fps);
  vf.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,4);
  MediaFormat af=MediaFormat.createAudioFormat("audio/mp4a-latm",RATE,1);
  af.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);
  af.setInteger(MediaFormat.KEY_BIT_RATE,64000);
  MediaMuxer mux=new MediaMuxer(new File(dir,"out.mp4").getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
  Track v=null,a=null;Footage.Layer layer=null;Bitmap fixed=null,previous=null,lastImage=null,blend=null;Canvas mixCanvas=null;Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  try(BufferedInputStream pcm=new BufferedInputStream(new FileInputStream(new File(dir,"audio")))){
   v=new Track(vf);if(sound)a=new Track(af);
   int frame=0,idx=0,total=ends.get(ends.size()-1),last=-1;
   byte[][] pixels=null;int[] rgb=new int[w*h];long samples=0,activity=System.currentTimeMillis();boolean started=false;
   byte[] buf=new byte[2048];
   while(!v.done||(sound&&!a.done)){
    progress.check(frame*100/total);
    boolean moved=v.drain(mux,started);
    if(sound)moved|=a.drain(mux,started);
    if(!started&&v.id>=0&&(!sound||a.id>=0)){mux.start();started=true;}
    int slot;
    if(!v.inputDone&&(!sound||frame*RATE/(long)fps<samples+24000||a.inputDone)&&(slot=v.c.dequeueInputBuffer(1000))>=0){
     moved=true;v.inputDone=frame==total;
     if(!v.inputDone){
      if(frame>=ends.get(idx))idx++;
      if(last!=idx){
       if(previous!=null)previous.recycle();previous=lastImage;lastImage=null;if(layer!=null){layer.close();layer=null;}if(fixed!=null){fixed.recycle();fixed=null;}
       File path=new File(dir,idx+".jpg");org.json.JSONObject spec=clips.get(idx);
       if(!spec.optString("clip").isEmpty()||spec.optBoolean("photo"))layer=new Footage.Layer(ctx,spec,path,w,h);
       else {fixed=BitmapFactory.decodeFile(path.getPath());if(fixed==null)throw new IOException("장면 이미지 오류");}
       last=idx;
      }
      int first=idx==0?0:ends.get(idx-1),limit=ends.get(idx);long elapsed=(frame-first)*1000000L/fps,length=(limit-first)*1000000L/fps;Bitmap current=layer==null?fixed:layer.composite(elapsed,length);org.json.JSONObject spec=clips.get(idx);String transition=spec.optString("transition");double span=Math.min(length,Math.max(200000,Math.min(2000000,spec.optDouble("transitionSeconds",.6)*1000000)));boolean fading=elapsed<span&&(transition.equals("fade")||transition.equals("dissolve")&&previous!=null);Bitmap use=current;if(fading){if(blend==null){blend=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);mixCanvas=new Canvas(blend);}mixCanvas.drawColor(Color.BLACK);paint.setAlpha(255);if(transition.equals("dissolve")&&previous!=null)mixCanvas.drawBitmap(previous,0,0,paint);paint.setAlpha((int)(255*elapsed/span));mixCanvas.drawBitmap(current,0,0,paint);paint.setAlpha(255);use=blend;}if(frame==first||layer!=null||fading||elapsed-1000000L/fps<span)pixels=yuv(use,w,h,pixels,rgb);if(frame+1==limit){lastImage=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);new Canvas(lastImage).drawBitmap(use,0,0,null);}
      fill(v.c.getInputImage(slot),pixels,w,h);
     }
     v.c.queueInputBuffer(slot,0,v.inputDone?0:w*h*3/2,frame*1000000L/fps,v.inputDone?4:0);
     if(!v.inputDone)frame++;
    }
    if(sound&&!a.inputDone&&(samples<frame*RATE/(long)fps+24000||v.inputDone)&&(slot=a.c.dequeueInputBuffer(1000))>=0){
     moved=true;ByteBuffer b=a.c.getInputBuffer(slot);int n=pcm.read(buf,0,Math.min(b.remaining(),buf.length));a.inputDone=n<0;
     if(n>0)b.put(buf,0,n);
     a.c.queueInputBuffer(slot,0,Math.max(0,n),samples*1000000L/RATE,a.inputDone?4:0);if(n>0)samples+=n/2;
    }
    if(moved)activity=System.currentTimeMillis();
    else if(System.currentTimeMillis()-activity>30000)throw new IOException("인코더 응답 지연. 720p로 다시 시도하세요");
   }
   mux.stop();
  }finally{if(layer!=null)layer.close();if(fixed!=null)fixed.recycle();if(previous!=null)previous.recycle();if(lastImage!=null)lastImage.recycle();if(blend!=null)blend.recycle();if(a!=null)a.c.release();if(v!=null)v.c.release();mux.release();}
 }
 static String publish(Context ctx,File dir)throws Exception{
  String name="JSPYT_"+System.currentTimeMillis()+".mp4";ContentValues cv=new ContentValues();
  cv.put("_display_name",name);cv.put("mime_type","video/mp4");cv.put("relative_path","Movies/JSPYT");cv.put("is_pending",1);
  ContentResolver r=ctx.getContentResolver();Uri u=r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);
  if(u==null)throw new IOException("저장 공간을 확인하세요");
  try{
   try(InputStream in=new FileInputStream(new File(dir,"out.mp4"));OutputStream out=r.openOutputStream(u)){
    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
   }
   cv.clear();cv.put("is_pending",0);if(r.update(u,cv,null,null)==0)throw new IOException("저장 실패");
  }catch(Exception e){r.delete(u,null,null);throw e;}
  return "Movies/JSPYT/"+name;
 }
}
