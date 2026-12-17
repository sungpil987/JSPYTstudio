package kr.jspyt.studio;
import android.media.*;
import java.io.*;
import android.util.Base64;

final class Narrator {
 private final Studio host;
 private volatile boolean active;
 private Thread thread;
 private MediaPlayer player;
 Narrator(Studio a){host=a;}
 static void le(DataOutputStream d,int n)throws IOException{d.writeInt(Integer.reverseBytes(n));}
 static byte[] wav(byte[] raw)throws IOException{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  DataOutputStream d=new DataOutputStream(bytes);
  d.writeBytes("RIFF");le(d,36+raw.length);d.writeBytes("WAVEfmt ");le(d,16);
  le(d,65537);le(d,16000);le(d,32000);le(d,16*65536+2);
  d.writeBytes("data");le(d,raw.length);d.write(raw);return bytes.toByteArray();
 }
 synchronized void start(){
  if(thread!=null&&thread.isAlive())return;
  stopPlayer();active=true;
  thread=new Thread(()->{
   AudioRecord rec=null;
   try{
    int channel=AudioFormat.CHANNEL_IN_MONO,format=AudioFormat.ENCODING_PCM_16BIT;
    int size=Math.max(4096,AudioRecord.getMinBufferSize(16000,channel,format)*2);
    rec=new AudioRecord(MediaRecorder.AudioSource.MIC,16000,channel,format,size);
    rec.startRecording();
    if(rec.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
    host.js("micStarted()");
    ByteArrayOutputStream raw=new ByteArrayOutputStream();byte[] block=new byte[1600];
    while(active&&raw.size()<32000*120){
     int n=rec.read(block,0,block.length);if(n<=0)throw new IOException();raw.write(block,0,n);
    }
    rec.stop();if(raw.size()<8000){host.js("micEnd('','녹음이 너무 짧아요')");return;}
    String audio=Base64.encodeToString(wav(raw.toByteArray()),Base64.NO_WRAP);
    host.js("micEnd('"+audio+"','')");
   }catch(Exception e){host.js("micEnd('','마이크를 사용할 수 없어요. 권한과 다른 녹음 앱을 확인하세요.')");}
   finally{active=false;if(rec!=null)rec.release();}
  },"Narration");thread.start();
 }
 void finish(){active=false;}
 synchronized void stopPlayer(){if(player!=null){player.release();player=null;}}
 static void write(File f,String data)throws IOException{
  byte[] bytes=Base64.decode(data,Base64.DEFAULT);
  if(bytes.length<44||bytes.length>3840044||bytes[0]!='R'||bytes[1]!='I'||bytes[8]!='W')throw new IOException("녹음 파일 오류");
  try(FileOutputStream out=new FileOutputStream(f)){out.write(bytes);}
 }
 synchronized void playFile(File f)throws Exception{stopPlayer();try{player=new MediaPlayer();player.setDataSource(f.getPath());player.prepare();player.start();}catch(Exception e){stopPlayer();throw e;}}
 synchronized void playPart(File f,float start,float end,float gain)throws Exception{playFile(f);MediaPlayer active=player;active.setVolume(Math.min(1,Math.max(0,gain)),Math.min(1,Math.max(0,gain)));int at=(int)(Math.max(0,start)*1000);active.seekTo(Math.min(at,Math.max(0,active.getDuration()-1)));if(end>start)new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{synchronized(Narrator.this){if(player==active)stopPlayer();}},(long)((end-start)*1000));}
 synchronized void play(String data){playAt(data,0);}
 synchronized void playAt(String data,float offset){
  stopPlayer();
  try{
   File f=new File(host.getCacheDir(),"listen.wav");write(f,data);
   player=new MediaPlayer();player.setDataSource(f.getPath());player.prepare();if(offset>0)player.seekTo(Math.min((int)(offset*1000),Math.max(0,player.getDuration()-1)));player.start();f.delete();
  }catch(Exception e){stopPlayer();host.js("toast('녹음을 재생할 수 없어요')");}
 }
}

