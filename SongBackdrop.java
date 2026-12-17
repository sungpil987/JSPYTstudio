package kr.jspyt.studio;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.webkit.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;

final class SongBackdrop {
 static final long LIMIT=1024L*1024*1024;
 static final String ORIGIN="https://jogic.local";
 static final class Info {
  final long durationUs;final int rotation;final String mime;
  Info(File file)throws Exception{
   MediaMetadataRetriever r=new MediaMetadataRetriever();MediaExtractor ex=new MediaExtractor();
   try{
    r.setDataSource(file.getPath());ex.setDataSource(file.getPath());
    String duration=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
    long trackDuration=0;
    String rot=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
    rotation=rot==null?0:((Integer.parseInt(rot)%360)+360)%360;
    boolean video=false;for(int i=0;i<ex.getTrackCount();i++){
     MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("video/")){
      video=true;if(f.containsKey(MediaFormat.KEY_DURATION))trackDuration=f.getLong(MediaFormat.KEY_DURATION);break;}
    }
    durationUs=trackDuration>0?trackDuration:duration==null?0:Long.parseLong(duration)*1000L;
    if(!video||durationUs<=0)throw new IOException("재생 가능한 영상 트랙이 없어요");
    String type=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);
    mime=type!=null&&type.startsWith("video/")?type:"video/mp4";
   }finally{ex.release();r.release();}
  }
 }
 static long loopTime(long elapsed,long duration){return duration<=0?0:Math.max(0,elapsed)%duration;}
 static void drawVideo(Canvas c,Bitmap b,int w,int h,String mode){
  c.drawColor(Color.BLACK);
  float scale="fit".equals(mode)?Math.min(w/(float)b.getWidth(),h/(float)b.getHeight()):Math.max(w/(float)b.getWidth(),h/(float)b.getHeight());
  float bw=b.getWidth()*scale,bh=b.getHeight()*scale;
  c.drawBitmap(b,null,new RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),new Paint(Paint.FILTER_BITMAP_FLAG));
 }
 static final class Reader implements AutoCloseable {
  final File file;final Info info;final MediaMetadataRetriever fallback=new MediaMetadataRetriever();
  StreamFrames stream;Bitmap owned;long stamp=-1;
  Reader(File f)throws Exception{
   file=f;info=new Info(f);
   try{fallback.setDataSource(f.getPath());try{stream=new StreamFrames(f,info.rotation);}catch(Exception ignored){}}
   catch(Exception e){close();throw e;}
  }
  Bitmap frame(long elapsed,int w,int h)throws Exception{
   long t=loopTime(elapsed,info.durationUs);
   if(stream!=null)try{Bitmap b=stream.frame(t,w,h);stamp=stream.lastFrame;return b;}catch(Exception e){stream.close();stream=null;}
   if(owned!=null){owned.recycle();owned=null;}
   owned=fallback.getScaledFrameAtTime(t,MediaMetadataRetriever.OPTION_CLOSEST,Math.max(2,w),Math.max(2,h));
   if(owned==null)owned=fallback.getScaledFrameAtTime(t,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,Math.max(2,w),Math.max(2,h));
   if(owned==null)throw new IOException("영상 프레임을 읽지 못했어요. MP4 영상을 선택하세요");
   stamp=t;return owned;
  }
  public void close(){if(stream!=null){stream.close();stream=null;}if(owned!=null){owned.recycle();owned=null;}try{fallback.release();}catch(Exception ignored){}}
 }
 static final class Preview implements AutoCloseable {
  final MediaMetadataRetriever media=new MediaMetadataRetriever();final Info info;
  Preview(File f)throws Exception{
   info=new Info(f);try{media.setDataSource(f.getPath());}catch(Exception e){close();throw e;}
  }
  Bitmap frame(long ms)throws IOException{
   long t=loopTime(Math.max(0,ms)*1000L,info.durationUs);
   Bitmap b=media.getScaledFrameAtTime(t,MediaMetadataRetriever.OPTION_CLOSEST,720,405);
   if(b==null)b=media.getScaledFrameAtTime(t,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,720,405);
   if(b==null)throw new IOException("영상 미리보기 실패");return b;
  }
  public void close(){try{media.release();}catch(Exception ignored){}}
 }
 static InputStream slice(File f,long start,long count)throws IOException{
  RandomAccessFile in=new RandomAccessFile(f,"r");in.seek(start);
  return new InputStream(){
   long left=count;
   public int read()throws IOException{if(left<=0)return -1;int b=in.read();if(b>=0)left--;return b;}
   public int read(byte[] b,int off,int len)throws IOException{if(len==0)return 0;if(left<=0)return -1;int n=in.read(b,off,(int)Math.min(len,left));if(n>0)left-=n;return n;}
   public void close()throws IOException{in.close();}
  };
 }
 static WebResourceResponse response(Context ctx,WebResourceRequest req,File video,String mime){
  try{
   Uri u=req.getUrl();String path=u.getPath();
   if(!"https".equals(u.getScheme())||!"jogic.local".equals(u.getHost()))return denied();
   if("/backdrop".equals(path)&&video.isFile()){
    long length=video.length(),start=0,end=length-1;boolean partial=false;String range=null;
    for(Map.Entry<String,String> e:req.getRequestHeaders().entrySet())if("range".equalsIgnoreCase(e.getKey()))range=e.getValue();
    if(range!=null){
     Matcher m=Pattern.compile("bytes=(\\d*)-(\\d*)").matcher(range);
     if(!m.matches()||(m.group(1).isEmpty()&&m.group(2).isEmpty()))return denied();
     if(m.group(1).isEmpty())start=Math.max(0,length-Long.parseLong(m.group(2)));
     else{start=Long.parseLong(m.group(1));if(!m.group(2).isEmpty())end=Math.min(end,Long.parseLong(m.group(2)));}
     if(start>end||start>=length)return new WebResourceResponse(mime,null,416,"Range Not Satisfiable",Collections.singletonMap("Content-Range","bytes */"+length),new ByteArrayInputStream(new byte[0]));
     partial=true;
    }
    Map<String,String> headers=new HashMap<>();headers.put("Accept-Ranges","bytes");headers.put("Content-Length",String.valueOf(end-start+1));headers.put("Cache-Control","no-store");
    if(partial)headers.put("Content-Range","bytes "+start+"-"+end+"/"+length);
    return new WebResourceResponse(mime,null,partial?206:200,partial?"Partial Content":"OK",headers,slice(video,start,end-start+1));
   }
   if(path!=null&&path.matches("/(lyrics\\.html|lyrics-core\\.js|lyrics-align\\.js|lyrics-pairs\\.js|lyrics-timing\\.js|lyrics\\.js)")){
    String name=path.substring(1);return new WebResourceResponse(name.endsWith(".html")?"text/html":"application/javascript","UTF-8",ctx.getAssets().open(name));
   }
  }catch(Exception ignored){}
  return denied();
 }
 static WebResourceResponse denied(){return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
}
