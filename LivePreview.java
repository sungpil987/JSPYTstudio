package kr.jspyt.studio;

import android.graphics.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Base64;
import org.json.JSONObject;

// Hardware-backed video playback, with a static transparent caption overlay.
final class LivePreview implements TextureView.SurfaceTextureListener {
 final Studio host;
 final FrameLayout container;
 final TextureView video;
 final ImageView captions;
 final Handler handler=new Handler(Looper.getMainLooper());
 MediaPlayer player;Surface surface;JSONObject spec;Bitmap overlay;
 long opened,lastCorrection;double timelineOffset;int videoW=0,videoH=0,token=0;volatile int renderEdge=0;boolean seeking,ready,ended;volatile boolean isPlaying;volatile int loops=0;
 final Runnable guard=new Runnable(){public void run(){checkSegment();}};
 LivePreview(Studio h,FrameLayout root){
  host=h;container=new FrameLayout(h);container.setBackgroundColor(Color.BLACK);container.setClipChildren(true);
  video=new TextureView(h);video.setSurfaceTextureListener(this);container.addView(video,new FrameLayout.LayoutParams(-1,-1));
  captions=new ImageView(h);captions.setScaleType(ImageView.ScaleType.FIT_XY);container.addView(captions,new FrameLayout.LayoutParams(-1,-1));
  container.setClickable(false);container.setFocusable(false);container.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  root.addView(container,new FrameLayout.LayoutParams(1,1));container.setVisibility(View.GONE);
  container.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{layoutSurface();transform();});
 }
 void start(String json,String png){
  try{
   JSONObject next=new JSONObject(json);
   boolean reuse=spec!=null&&player!=null&&ready&&!ended&&next.optString("id").equals(spec.optString("id"));
   token=next.optInt("token");if(!reuse){closePlayer();loops=0;}
   spec=next;opened=SystemClock.elapsedRealtime();timelineOffset=next.optDouble("offset",0);lastCorrection=opened;
   byte[] bytes=Base64.decode(png,Base64.DEFAULT);Bitmap bm=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bm==null)throw new Exception("overlay");
   captions.setImageBitmap(bm);if(overlay!=null)overlay.recycle();overlay=bm;
   bounds(json);layoutSurface();transform();
   if(reuse){player.setLooping(fullLoop());handler.removeCallbacks(guard);int target=targetPosition();int pos=player.getCurrentPosition();if(Math.abs(pos-target)>180||!player.isPlaying())seek(target);else handler.post(guard);}
   else if(video.isAvailable())prepare(video.getSurfaceTexture());
  }catch(Exception e){fail();}
 }
 void bounds(String json){
  if(spec==null)return;
  try{
   JSONObject b=new JSONObject(json);int w=Math.max(1,b.optInt("width")),h=Math.max(1,b.optInt("height"));
   FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)container.getLayoutParams();
   int left=b.optInt("left")+host.web.getPaddingLeft(),top=b.optInt("top")+host.web.getPaddingTop();
   if(lp.width!=w||lp.height!=h||lp.leftMargin!=left||lp.topMargin!=top){lp.width=w;lp.height=h;lp.leftMargin=left;lp.topMargin=top;container.setLayoutParams(lp);}
   boolean visible=b.optBoolean("visible",true);
   // INVISIBLE maintains the surface on most devices. Reprepare on surface recreation if required.
   container.setVisibility(visible?View.VISIBLE:View.INVISIBLE);
  }catch(Exception ignored){}
 }
 void layoutSurface(){if(spec==null)return;int w=container.getWidth(),h=container.getHeight();if(w<=0||h<=0)return;int cap=Math.max(360,Math.min(1920,spec.optInt("edge",960)));float scale=Math.min(1f,cap/(float)Math.max(w,h));int rw=Math.max(1,Math.round(w*scale)),rh=Math.max(1,Math.round(h*scale));renderEdge=Math.max(rw,rh);FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)video.getLayoutParams();if(lp.width!=rw||lp.height!=rh){lp.width=rw;lp.height=rh;video.setLayoutParams(lp);}video.setPivotX(0);video.setPivotY(0);video.setScaleX(w/(float)rw);video.setScaleY(h/(float)rh);}
 void transform(){
  int w=video.getWidth(),h=video.getHeight();if(spec==null||w<=0||h<=0||videoW<=0||videoH<=0)return;
  float z=(float)Math.max(1,Math.min(3,spec.optDouble("zoom",1))),x=(float)spec.optDouble("x",.5),y=(float)spec.optDouble("y",.5);
  float scale=Math.max(w/(float)videoW,h/(float)videoH)*z,sw=videoW*scale,sh=videoH*scale;
  Matrix matrix=new Matrix();matrix.setScale(sw/w,sh/h);matrix.postTranslate((w-sw)*x,(h-sh)*y);video.setTransform(matrix);
 }
 void prepare(SurfaceTexture texture){
  if(spec==null||player!=null||texture==null)return;
  try{
   MediaPlayer mp=new MediaPlayer();player=mp;surface=new Surface(texture);mp.setSurface(surface);mp.setVolume(0,0);
   Uri uri=Uri.parse(Footage.link(host,spec.getString("id")));if("file".equals(uri.getScheme()))mp.setDataSource(uri.getPath());else mp.setDataSource(host,uri);
   mp.setOnVideoSizeChangedListener((v,w,h)->{if(player==v){videoW=w;videoH=h;transform();}});
   mp.setOnPreparedListener(v->{if(player!=v||spec==null)return;ready=true;videoW=v.getVideoWidth();videoH=v.getVideoHeight();transform();try{v.setLooping(fullLoop());seek(targetPosition());}catch(Exception e){fail();}});
   mp.setOnSeekCompleteListener(v->{if(player!=v||spec==null)return;seeking=false;try{if(ended){v.pause();isPlaying=false;return;}v.start();isPlaying=true;handler.removeCallbacks(guard);handler.post(guard);}catch(Exception e){fail();}});
   mp.setOnCompletionListener(v->{if(player!=v||spec==null)return;try{if(spec.optBoolean("repeat")){loops++;seek(startMs());}else{ended=true;isPlaying=false;handler.removeCallbacks(guard);}}catch(Exception e){fail();}});
   mp.setOnErrorListener((v,a,b)->{if(player==v)fail();return true;});
   mp.prepareAsync();
  }catch(Exception e){fail();}
 }
 int startMs(){return (int)Math.max(0,Math.min(player.getDuration()-1,spec.optDouble("start",0)*1000));}
 int lengthMs(){return Math.max(1,Math.min(player.getDuration()-startMs(),(int)Math.round(spec.optDouble("length",6)*1000)));}
 boolean fullLoop(){return spec.optBoolean("repeat")&&startMs()<=5&&lengthMs()>=player.getDuration()-5;}
 int targetPosition(){int start=startMs(),len=lengthMs();long elapsed=Math.max(0,Math.round(timelineOffset*1000)+SystemClock.elapsedRealtime()-opened);return start+(int)(spec.optBoolean("repeat")?elapsed%len:Math.min(elapsed,Math.max(0,len-25)));}
 void sync(int requestToken,float offset){if(spec==null||requestToken!=token||!Float.isFinite(offset))return;timelineOffset=Math.max(0,offset);opened=SystemClock.elapsedRealtime();if(!ready||seeking||ended||player==null)return;try{int expected=targetPosition(),actual=player.getCurrentPosition(),len=lengthMs();if(len<750)return;int delta=Math.abs(expected-actual);if(spec.optBoolean("repeat"))delta=Math.min(delta,Math.abs(len-delta));if(delta>450&&opened-lastCorrection>850&&expected<startMs()+len-120){lastCorrection=opened;seek(expected);}}catch(Exception e){fail();}}
 void seek(int ms){seeking=true;isPlaying=false;if(player.isPlaying())player.pause();player.seekTo(ms,MediaPlayer.SEEK_CLOSEST);}
 void checkSegment(){
  if(player==null||spec==null||!ready||seeking||ended)return;
  try{
   int end=startMs()+lengthMs(),now=player.getCurrentPosition();
   if(!fullLoop()&&now>=end-12){if(spec.optBoolean("repeat")){loops++;seek(startMs());return;}else{player.pause();ended=true;isPlaying=false;return;}}
   handler.postDelayed(guard,20);
  }catch(Exception e){fail();}
 }
 void fail(){int failed=token;stop();host.js("nativeLiveError("+failed+")");}
 void closePlayer(){handler.removeCallbacks(guard);ready=false;seeking=false;ended=false;isPlaying=false;videoW=videoH=0;if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}if(surface!=null){surface.release();surface=null;}}
 void stop(){spec=null;renderEdge=0;closePlayer();container.setVisibility(View.GONE);captions.setImageDrawable(null);if(overlay!=null){overlay.recycle();overlay=null;}}
 public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){prepare(s);}
 public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){transform();}
 public boolean onSurfaceTextureDestroyed(SurfaceTexture s){closePlayer();return true;}
 public void onSurfaceTextureUpdated(SurfaceTexture s){}
}

