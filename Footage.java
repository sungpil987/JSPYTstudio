package kr.jspyt.studio;
import android.content.*;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.util.Base64;
import java.io.*;
import org.json.*;

final class Footage implements AutoCloseable {
 final MediaMetadataRetriever media=new MediaMetadataRetriever();
 final long duration;
 static String link(Context c,String id)throws IOException{
  if(!id.matches("[a-f0-9-]{36}"))throw new IOException("영상을 다시 연결하세요");
  String s=c.getSharedPreferences("clips",0).getString(id,null);
  if(s==null)throw new IOException("원본 영상을 다시 연결하세요");
  return s;
 }
 Footage(Context c,String id)throws Exception{
  try{
   Uri u=Uri.parse(link(c,id));if("file".equals(u.getScheme()))media.setDataSource(u.getPath());else media.setDataSource(c,u);
   duration=Long.parseLong(media.extractMetadata(9))*1000L;
   if(duration<=0)throw new IOException("영상 길이 오류");
  }catch(Exception e){close();throw new IOException("배경 영상을 열 수 없어요. 원본을 다시 선택하세요");}
 }
 static long sourceTime(long duration,long start,long elapsed,long clipLength,boolean repeat){
  start=Math.min(Math.max(0,start),Math.max(0,duration-1));long segment=Math.min(Math.max(1,clipLength),Math.max(1,duration-start));long offset=repeat?Math.max(0,elapsed)%segment:Math.min(Math.max(0,elapsed),Math.max(0,segment-50000));return start+offset;
 }
 Bitmap get(long start,long elapsed,long clipLength,boolean repeat,int w,int h)throws IOException{
  long time=sourceTime(duration,start,elapsed,clipLength,repeat);
  Bitmap b=media.getScaledFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST,w,h);
  if(b==null)b=media.getScaledFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,w,h);
  if(b==null)throw new IOException("이 영상은 읽지 못했어요. H.264 MP4를 선택하세요");
  return b;
 }
 String preview(long start,long elapsed,long clipLength,boolean repeat,int edge)throws IOException{
  int cap=Math.max(360,Math.min(1920,edge));Bitmap b=get(start,elapsed,clipLength,repeat,cap,cap);
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  b.compress(Bitmap.CompressFormat.JPEG,85,out);b.recycle();
  return "data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
 }
 public void close(){try{media.release();}catch(Exception ignored){}}

 static class Layer implements AutoCloseable{
  Footage footage;StreamFrames stream;
  Bitmap overlay,screen,still;boolean repeat;String motion;float amount;
  Canvas canvas;
  Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  long start,clipLength,sourceOffset;
  float x,y,zoom;
  final RectF dest=new RectF();
  Layer(Context c,JSONObject spec,File path,int w,int h)throws Exception{
   start=(long)(spec.optDouble("start",0)*1000000);
   clipLength=(long)(spec.optDouble("clipLength",6)*1000000);
   sourceOffset=(long)(Math.max(0,spec.optDouble("sourceOffset",0))*1000000);
   x=(float)spec.optDouble("x",.5);y=(float)spec.optDouble("y",.5);zoom=(float)spec.optDouble("zoom",1);
   overlay=BitmapFactory.decodeFile(path.getPath());screen=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   canvas=new Canvas(screen);repeat=spec.optBoolean("repeat");motion=spec.optString("motion");amount=(float)Math.max(.03,Math.min(.35,spec.optDouble("motionAmount",.10)));if(spec.optBoolean("photo")){still=BitmapFactory.decodeFile(path.getPath().replace(".jpg",".photo"));if(still==null)throw new IOException("사진 읽기 실패");}else {
    String id=spec.getString("clip");footage=new Footage(c,id);
    try{String rot=footage.media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
     stream=new StreamFrames(c,id,rot==null?0:Integer.parseInt(rot));
    }catch(Exception ignored){stream=null;}
   }
  }
  Bitmap composite(long elapsed,long length)throws Exception{
   int w=screen.getWidth(),h=screen.getHeight();
   boolean owned=false;Bitmap picture=still;
   if(picture==null){
    if(stream!=null)try{picture=stream.frame(sourceTime(footage.duration,start,elapsed+sourceOffset,clipLength,repeat),w,h);}catch(Exception e){stream.close();stream=null;}
    if(picture==null){picture=footage.get(start,elapsed+sourceOffset,clipLength,repeat,w,h);owned=true;}
   }
   float z=zoom,px=x;float t=Math.min(1f,(float)elapsed/Math.max(1,length));if(still!=null){if(motion.equals("in"))z*=1+amount*t;else if(motion.equals("out"))z*=1+amount*(1-t);else if(motion.equals("left")||motion.equals("right")){z*=1+amount;px=motion.equals("left")?t:1-t;}}z=Math.min(3.5f,z);
   float r=Math.max((float)w/picture.getWidth(),(float)h/picture.getHeight())*z;
   float a=r*picture.getWidth(),b=r*picture.getHeight(),left=(w-a)*px,top=(h-b)*y;
   dest.set(left,top,left+a,top+b);
   canvas.drawColor(Color.BLACK);canvas.drawBitmap(picture,null,dest,paint);if(owned)picture.recycle();
   canvas.drawBitmap(overlay,0,0,paint);return screen;
  }
  public void close(){if(stream!=null)stream.close();if(footage!=null)footage.close();if(still!=null)still.recycle();if(overlay!=null)overlay.recycle();if(screen!=null)screen.recycle();}
 }
}
