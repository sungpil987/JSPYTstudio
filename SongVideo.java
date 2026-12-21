package kr.jspyt.studio;

import android.graphics.*;
import android.media.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.json.*;

final class SongVideo {
 static final class Cue {
  double start,end;String en,ko;
  Cue(JSONObject o){start=o.optDouble("start",0);end=o.optDouble("end",0);en=o.optString("en","");ko=o.optString("ko","");}
 }
 static final class Style {
  final ArrayList<Cue> cues=new ArrayList<>();final String mode,videoMode;final int color,fps;final float size,margin,opacity;final boolean italic,english,korean;final double offset;
  final Typeface englishFace,koreanFace;
  Style(JSONObject o)throws Exception{this(o,null);}
  Style(JSONObject o,Typeface custom)throws Exception{
   mode=o.optString("mode","soft");videoMode=o.optString("videoMode","crop");fps=o.optInt("fps",15);int c=0xffffd632;try{c=Color.parseColor(o.optString("color","#FFD632"));}catch(Exception ignored){}color=c;
   size=(float)Math.max(.018,Math.min(.075,o.optDouble("size",.038)));
   margin=(float)Math.max(.025,Math.min(.45,o.optDouble("margin",.055)));
   opacity=(float)Math.max(0,Math.min(1,o.optDouble("opacity",.5)));
   italic=o.optBoolean("italic",true);english=o.optBoolean("english",true);korean=o.optBoolean("korean",true);
   englishFace=custom==null?Typeface.create("sans-serif-medium",italic?Typeface.ITALIC:Typeface.NORMAL):Typeface.create(custom,italic?Typeface.ITALIC:Typeface.NORMAL);
   koreanFace=custom==null?Typeface.create("sans-serif",Typeface.BOLD):custom;
   offset=Math.max(-30,Math.min(30,o.optDouble("offset",0)));
   JSONArray a=o.optJSONArray("cues");if(a==null||a.length()>1000)throw new IOException("자막 개수 오류");
   double prev=-1;
   for(int i=0;i<a.length();i++){Cue cue=new Cue(a.getJSONObject(i));
    if(!Double.isFinite(cue.start)||!Double.isFinite(cue.end)||cue.start<0||cue.end<=cue.start||cue.start<prev||cue.en.length()>1000||cue.ko.length()>1000)throw new IOException("자막 시간 또는 길이 오류");
    prev=cue.start;cues.add(cue);
   }
  }
  int at(double time){double t=time-offset+1e-9;int lo=0,hi=cues.size()-1,found=-1;while(lo<=hi){int m=(lo+hi)>>>1;if(cues.get(m).start<=t){found=m;lo=m+1;}else hi=m-1;}return found>=0&&t<cues.get(found).end?found:-1;}
 }
 static long frameUs(long frame,int fps){return frame*1000000L/fps;}
 static long frameMs(long frame,int fps){return frame*1000L/fps;}
 static RectF crop(Bitmap b,float w,float h){
  float scale=Math.max(w/b.getWidth(),h/b.getHeight()),cw=w/scale,ch=h/scale;
  return new RectF((b.getWidth()-cw)/2,(b.getHeight()-ch)/2,(b.getWidth()+cw)/2,(b.getHeight()+ch)/2);
 }
 static void drawCrop(Canvas c,Bitmap b,int w,int h,Paint p){
  float scale=Math.max(w/(float)b.getWidth(),h/(float)b.getHeight());
  float bw=b.getWidth()*scale,bh=b.getHeight()*scale;
  c.drawBitmap(b,null,new RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),p);
 }
 static final class CoverPainter implements AutoCloseable {
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  Bitmap small;int[] pix,tmp;
  void draw(Canvas canvas,Bitmap cover,int w,int h,String mode){
   canvas.drawColor(0xff151a22);if(cover==null)return;
   if("crop".equals(mode)){
    drawCrop(canvas,cover,w,h,paint);return;
   }
   if(!"fit".equals(mode)){
    int sw=64,sh=36;
    if(small==null){small=Bitmap.createBitmap(sw,sh,Bitmap.Config.ARGB_8888);pix=new int[sw*sh];tmp=new int[pix.length];}
    Canvas sc=new Canvas(small);sc.drawColor(0xff151a22);drawCrop(sc,cover,sw,sh,paint);
    small.getPixels(pix,0,sw,0,0,sw,sh);
    for(int pass=0;pass<3;pass++){
     for(int y=0;y<sh;y++)for(int x=0;x<sw;x++){int rr=0,gg=0,bb=0,n=0;
      for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++){int c=pix[Math.max(0,Math.min(sh-1,y+dy))*sw+Math.max(0,Math.min(sw-1,x+dx))];rr+=(c>>16)&255;gg+=(c>>8)&255;bb+=c&255;n++;}
      tmp[y*sw+x]=0xff000000|((rr/n)<<16)|((gg/n)<<8)|(bb/n);
     }int[] swap=pix;pix=tmp;tmp=swap;
    }
    small.setPixels(pix,0,sw,0,0,sw,sh);canvas.drawBitmap(small,null,new Rect(0,0,w,h),paint);
   }
   float scale=Math.min(w/(float)cover.getWidth(),h/(float)cover.getHeight()),cw=cover.getWidth()*scale,ch=cover.getHeight()*scale;
   float l=(w-cw)/2,t=(h-ch)/2;RectF dst=new RectF(l,t,l+cw,t+ch);
   boolean feather=!"fit".equals(mode)&&cw<w*.98f;
   if(feather){
    int save=canvas.saveLayer(dst,null);canvas.drawBitmap(cover,null,dst,paint);
    Paint mask=new Paint(Paint.ANTI_ALIAS_FLAG);mask.setShader(new LinearGradient(l,0,l+cw,0,new int[]{0x00ffffff,0xffffffff,0xffffffff,0x00ffffff},new float[]{0,.10f,.90f,1},Shader.TileMode.CLAMP));
    mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));canvas.drawRect(dst,mask);canvas.restoreToCount(save);
   }else canvas.drawBitmap(cover,null,dst,paint);
  }
  public void close(){if(small!=null){small.recycle();small=null;}}
 }
 static Bitmap background(Bitmap cover,int w,int h,String mode){
  Bitmap result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  try(CoverPainter painter=new CoverPainter()){painter.draw(new Canvas(result),cover,w,h,mode);}
  return result;
 }
 static ArrayList<String> wrap(String text,Paint p,float max){
  ArrayList<String> out=new ArrayList<>();
  if(text==null||text.trim().isEmpty())return out;
  for(String para:text.trim().split("\\n")){
   String s=para.trim();
   while(!s.isEmpty()){
    int n=p.breakText(s,true,max,null);if(n<=0)n=Character.charCount(s.codePointAt(0));
    if(n<s.length()){
     if(n>0&&Character.isHighSurrogate(s.charAt(n-1)))n--;
     int space=s.lastIndexOf(' ',n);if(space>=n*.60)n=space;
    }
    if(n<=0)n=1;out.add(s.substring(0,n).trim());s=s.substring(n).trim();
   }
  }return out;
 }
 static void draw(Canvas c,Bitmap base,int w,int h,Style style,int index){
  if(base!=null)c.drawBitmap(base,0,0,null);if(index<0)return;
  Cue cue=style.cues.get(index);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  ArrayList<String> lines=new ArrayList<>();ArrayList<Boolean> en=new ArrayList<>();
  float size=h*style.size,marginX=w*.055f;
  for(int attempt=0;attempt<30;attempt++){
   lines.clear();en.clear();
   p.setTextSize(size);
   if(style.english){p.setTypeface(style.englishFace);for(String s:wrap(cue.en,p,w-2*marginX)){lines.add(s);en.add(true);}}
   if(style.korean){p.setTypeface(style.koreanFace);for(String s:wrap(cue.ko,p,w-2*marginX)){lines.add(s);en.add(false);}}
   if(lines.size()*size*1.27f<=h*.37f&&lines.size()<=8||size<=h*.012f)break;size*=.93f;
  }
  if(lines.isEmpty())return;
  p.setTextSize(size);float max=0;
  for(int i=0;i<lines.size();i++){p.setTypeface(en.get(i)?style.englishFace:style.koreanFace);max=Math.max(max,p.measureText(lines.get(i)));}
  float step=size*1.22f,pad=size*.24f,bottom=h*(1-style.margin),top=bottom-lines.size()*step-2*pad;
  if(style.opacity>0){Paint bg=new Paint();bg.setColor(((int)(style.opacity*255)<<24));c.drawRect(Math.max(0,(w-max)/2-pad),top,Math.min(w,(w+max)/2+pad),bottom,bg);}
  p.setTextAlign(Paint.Align.CENTER);p.setColor(style.color);
  for(int i=0;i<lines.size();i++){
   p.setTypeface(en.get(i)?style.englishFace:style.koreanFace);
   float y=top+pad+size+i*step;
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,size*.09f));p.setStrokeJoin(Paint.Join.ROUND);p.setColor(0xb0000000);c.drawText(lines.get(i),w/2f,y,p);
   p.setStyle(Paint.Style.FILL);p.setColor(style.color);c.drawText(lines.get(i),w/2f,y,p);
  }
 }
 static void render(File audio,Bitmap cover,JSONObject spec,File work,SongAudio.Check check,Movie.Progress progress)throws Exception{
  render(audio,cover,spec,work,check,progress,null);
 }
 static void render(File audio,Bitmap cover,JSONObject spec,File work,SongAudio.Check check,Movie.Progress progress,Typeface font)throws Exception{
  render(audio,cover,null,null,spec,work,check,progress,font);
 }
 static void render(File audio,Bitmap cover,File video,JSONObject spec,File work,SongAudio.Check check,Movie.Progress progress,Typeface font)throws Exception{
  render(audio,cover,video,null,spec,work,check,progress,font);
 }
 static void render(File audio,Bitmap cover,File video,File gif,JSONObject spec,File work,SongAudio.Check check,Movie.Progress progress,Typeface font)throws Exception{
  Style style=new Style(spec,font);int w=spec.optInt("width",1280),h=spec.optInt("height",720),fps=spec.optInt("fps",15);
  if(!((w==1280&&h==720)||(w==1920&&h==1080))||!(fps==15||fps==24||fps==30))throw new IOException("출력 설정 오류");
  progress.check(1);SongAudio.Pcm pcm=SongAudio.timeline(audio,new File(work,"song.pcm"),check);
  check.run();progress.check(10);
  MediaFormat vf=MediaFormat.createVideoFormat("video/avc",w,h);
  vf.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
  vf.setInteger(MediaFormat.KEY_BIT_RATE,w>1280?9000000:4500000);vf.setInteger(MediaFormat.KEY_FRAME_RATE,fps);vf.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,4);
  MediaFormat af=MediaFormat.createAudioFormat("audio/mp4a-latm",pcm.rate,pcm.channels);
  af.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);af.setInteger(MediaFormat.KEY_BIT_RATE,pcm.channels==2?192000:96000);
  AacTimeline.Result sync=AacTimeline.measure(af,pcm.rate,pcm.channels,check);
  Bitmap base=video==null&&gif==null?background(cover,w,h,style.mode):null,frameBitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  SongBackdrop.Reader moving=null;SongGif gifReader=null;long lastStamp=Long.MIN_VALUE;
  MediaMuxer mux=null;Movie.Track v=null,a=null;
  try(InputStream in=pcm.open()){
   if(video!=null)moving=new SongBackdrop.Reader(video);
   if(gif!=null)gifReader=new SongGif(gif);
   mux=new MediaMuxer(new File(work,"out.mp4").getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
   v=new Movie.Track(vf);a=new Movie.Track(af,sync.codec);
   int total=(int)Math.ceil(pcm.seconds()*fps),frame=0,lastCue=Integer.MIN_VALUE,lastPct=-1;
   byte[][] yuv=null;int[] rgb=new int[w*h];long bytes=0,activity=android.os.SystemClock.elapsedRealtime();boolean started=false;byte[] buf=new byte[8192];Canvas canvas=new Canvas(frameBitmap);
   while(!v.done||!a.done){
    check.run();int pct=10+(int)(89L*frame/Math.max(1,total));if(pct!=lastPct){progress.check(pct);lastPct=pct;}
    boolean moved=v.drain(mux,started);moved|=a.drain(mux,started);
    if(!started&&v.id>=0&&a.id>=0){mux.start();started=true;}
    int slot;
    if(!v.inputDone&&(frame/(double)fps<bytes/(double)(pcm.rate*pcm.channels*2)+1||a.inputDone)&&(slot=v.c.dequeueInputBuffer(1000))>=0){
     moved=true;v.inputDone=frame>=total;
     if(!v.inputDone){
      int cue=style.at(frame/(double)fps);
      if(gifReader!=null){
       int index=gifReader.seek(frameMs(frame,fps));
       if(cue!=lastCue||index!=lastStamp){
        gifReader.draw(canvas,w,h,style.mode);draw(canvas,null,w,h,style,cue);
        yuv=Movie.yuv(frameBitmap,w,h,yuv,rgb);lastCue=cue;lastStamp=index;
       }
      }else if(moving!=null){
       Bitmap picture=moving.frame(frameUs(frame,fps),w,h);
       if(cue!=lastCue||moving.stamp!=lastStamp){
        SongBackdrop.drawVideo(canvas,picture,w,h,style.videoMode);
        draw(canvas,null,w,h,style,cue);yuv=Movie.yuv(frameBitmap,w,h,yuv,rgb);lastCue=cue;lastStamp=moving.stamp;
       }
      }else if(cue!=lastCue){draw(canvas,base,w,h,style,cue);yuv=Movie.yuv(frameBitmap,w,h,yuv,rgb);lastCue=cue;}
      Movie.fill(v.c.getInputImage(slot),yuv,w,h);
     }
     v.c.queueInputBuffer(slot,0,v.inputDone?0:w*h*3/2,frameUs(frame,fps),v.inputDone?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
     if(!v.inputDone)frame++;
    }
    if(!a.inputDone&&(bytes/(double)(pcm.rate*pcm.channels*2)<frame/(double)fps+1||v.inputDone)&&(slot=a.c.dequeueInputBuffer(1000))>=0){
     moved=true;ByteBuffer b=a.c.getInputBuffer(slot);if(b==null)throw new IOException("오디오 인코더 오류");
     int stride=pcm.channels*2,nmax=Math.min(buf.length,b.remaining());nmax-=nmax%stride;
     if(nmax<=0)throw new IOException("오디오 버퍼 오류");
     int n=in.read(buf,0,nmax);if(n>0){if(n%stride!=0)throw new IOException("오디오 프레임 오류");b.put(buf,0,n);}
     a.inputDone=n<0;a.c.queueInputBuffer(slot,0,Math.max(0,n),bytes*1000000L/(pcm.rate*stride),a.inputDone?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
     if(n>0)bytes+=n;
    }
    if(moved)activity=android.os.SystemClock.elapsedRealtime();else if(android.os.SystemClock.elapsedRealtime()-activity>30000)throw new IOException("인코더 응답 지연 · 720p로 다시 시도하세요");
   }
   mux.stop();
  }finally{
   if(a!=null)a.c.release();if(v!=null)v.c.release();if(mux!=null)mux.release();if(moving!=null)moving.close();if(gifReader!=null)gifReader.close();if(base!=null)base.recycle();frameBitmap.recycle();
  }
  Mp4AudioEdit.apply(new File(work,"out.mp4"),sync.delay,pcm.rate,pcm.frames,check);progress.check(99);
 }
}
