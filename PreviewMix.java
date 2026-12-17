package kr.jspyt.studio;

import android.media.MediaPlayer;
import android.os.*;
import org.json.*;

// Independent preview players keep music running while narration changes scenes.
final class PreviewMix {
 final Studio host;final Handler main=new Handler(Looper.getMainLooper());
 Track global,background,effect;int scene=-1;
 PreviewMix(Studio host){this.host=host;}
 final class Track {
  final String id;final boolean loop;final long anchor;MediaPlayer player;boolean closed;float volume;
  Track(String id,float volume,boolean loop,double offset,double delay)throws Exception{
   this.id=id;this.volume=clamp(volume);this.loop=loop;
   anchor=SystemClock.elapsedRealtime()+Math.round((delay-offset)*1000);
   player=new MediaPlayer();player.setDataSource(host.audioFile(id).getPath());player.setLooping(loop);
   player.setOnErrorListener((mp,what,extra)->{close();host.js("toast('미리보기 음악을 재생하지 못했어요')");return true;});
   player.setOnPreparedListener(mp->{if(!closed)startWhenReady(mp);});player.prepareAsync();
  }
  void startWhenReady(MediaPlayer mp){
   if(closed||mp!=player)return;long elapsed=SystemClock.elapsedRealtime()-anchor;
   if(elapsed<0){main.postDelayed(()->startWhenReady(mp),-elapsed);return;}
   int duration=mp.getDuration();if(duration<=0){close();return;}
   if(loop)elapsed%=duration;else if(elapsed>=duration){close();return;}
   try{
    mp.setVolume(volume,volume);
    if(elapsed>30){
     mp.setOnSeekCompleteListener(done->{if(!closed&&done==player)try{done.start();}catch(Exception ignored){}});
     mp.seekTo(elapsed,MediaPlayer.SEEK_CLOSEST);
    }else mp.start();
   }catch(Exception e){close();}
  }
  void volume(float v){volume=clamp(v);if(!closed&&player!=null)try{player.setVolume(volume,volume);}catch(Exception ignored){}}
  void close(){closed=true;if(player!=null){player.release();player=null;}}
 }
 static float clamp(float v){return Math.max(0,Math.min(1,v));}
 Track open(String id,float vol,boolean loop,double at,double delay){
  if(id.isEmpty())return null;
  try{return new Track(id,vol,loop,Math.max(0,at),Math.max(0,delay));}
  catch(Exception e){host.js("toast('미리보기 음악 파일을 다시 연결하세요')");return null;}
 }
 void sync(String json){
  try{
   JSONObject o=new JSONObject(json);String id=o.optString("musicId");boolean loop=o.optBoolean("loop",true);
   float vol=(float)o.optDouble("volume",.12);
   if(global!=null&&(!global.id.equals(id)||global.loop!=loop)){global.close();global=null;}
   if(global==null)global=open(id,vol,loop,o.optDouble("time",0),0);else global.volume(vol);
   int next=o.optInt("scene",-1);
   if(next!=scene){
    if(background!=null)background.close();if(effect!=null)effect.close();background=effect=null;scene=next;
    double offset=o.optDouble("offset",0);
    background=open(o.optString("bgId"),(float)o.optDouble("bgVolume",.12),true,offset,0);
    effect=open(o.optString("fxId"),(float)o.optDouble("fxVolume",.4),false,offset,o.optDouble("fxOffset",0));
   }
  }catch(Exception ignored){}
 }
 void stop(){
  if(global!=null)global.close();if(background!=null)background.close();if(effect!=null)effect.close();
  global=background=effect=null;scene=-1;
 }
}
