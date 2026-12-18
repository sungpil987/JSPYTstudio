package kr.jspyt.studio;

import android.media.*;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.*;

// Measure the selected AAC encoder's priming, then retain its preroll in an MP4 edit list.
final class AacTimeline {
 static final class Result {
  final String codec;final int delay;
  Result(String c,int d){codec=c;delay=d;}
 }
 static final Map<String,Result> cache=new HashMap<>();
 static void progress(long last)throws IOException{
  if(SystemClock.elapsedRealtime()-last>30000)throw new IOException("AAC 싱크 측정 응답 지연");
 }
 static void stop(MediaCodec c){
  if(c!=null){try{c.stop();}catch(Exception ignored){}c.release();}
 }
 static synchronized Result measure(MediaFormat format,int rate,int channels,SongAudio.Check check)throws Exception{
  String name=new MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(format);
  if(name==null){
   MediaCodec tmp=MediaCodec.createEncoderByType("audio/mp4a-latm");
   try{name=tmp.getName();}finally{tmp.release();}
  }
  String key=name+":"+rate+":"+channels+":"+format.getInteger(MediaFormat.KEY_BIT_RATE);
  if(cache.containsKey(key))return cache.get(key);
  int start=rate/10, length=2048, total=start+length+rate/4;
  short[] marker=new short[length];int seed=0x1234567;double low=0;
  for(int i=0;i<length;i++){
   seed^=seed<<13;seed^=seed>>>17;seed^=seed<<5;
   double noise=((seed>>>8)/(double)(1<<24))*2-1;
   low=.60*low+.40*noise;marker[i]=(short)(low*26000);
  }
  ArrayList<byte[]> packets=new ArrayList<>();ArrayList<Long> stamps=new ArrayList<>();
  MediaFormat encoded=null;MediaCodec enc=null,dec=null;
  try{
   enc=MediaCodec.createByCodecName(name);enc.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);enc.start();
   boolean sent=false,done=false;int cursor=0;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long last=SystemClock.elapsedRealtime();
   while(!done){
    check.run();boolean moved=false;
    if(!sent){int slot=enc.dequeueInputBuffer(1000);if(slot>=0){
     ByteBuffer b=enc.getInputBuffer(slot);if(b==null)throw new IOException("AAC 입력 오류");
     b.order(ByteOrder.LITTLE_ENDIAN);int n=Math.min(total-cursor,b.remaining()/(2*channels));
     for(int i=0;i<n;i++){int k=cursor+i-start;short v=k>=0&&k<length?marker[k]:0;for(int c=0;c<channels;c++)b.putShort(v);}
     enc.queueInputBuffer(slot,0,n*2*channels,cursor*1000000L/rate,n==0?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
     cursor+=n;if(n==0)sent=true;moved=true;
    }}
    int out=enc.dequeueOutputBuffer(info,1000);
    if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){encoded=enc.getOutputFormat();moved=true;}
    else if(out>=0){
     if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
      ByteBuffer b=enc.getOutputBuffer(out);if(b==null)throw new IOException("AAC 출력 오류");
      b.position(info.offset);b.limit(info.offset+info.size);byte[] p=new byte[info.size];b.get(p);packets.add(p);stamps.add(info.presentationTimeUs);
     }
     done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;enc.releaseOutputBuffer(out,false);moved=true;
    }
    if(moved)last=SystemClock.elapsedRealtime();else progress(last);
   }
   if(encoded==null||packets.isEmpty())throw new IOException("AAC 측정 데이터 오류");
   encoded.removeKey(MediaFormat.KEY_ENCODER_DELAY);encoded.removeKey(MediaFormat.KEY_ENCODER_PADDING);
   dec=MediaCodec.createDecoderByType("audio/mp4a-latm");dec.configure(encoded,null,null,0);dec.start();
   ByteArrayOutputStream pcm=new ByteArrayOutputStream();int next=0,encoding=AudioFormat.ENCODING_PCM_16BIT;
   boolean sentEnd=false;done=false;long firstPts=-1;last=SystemClock.elapsedRealtime();
   while(!done){
    check.run();boolean moved=false;
    if(!sentEnd){int slot=dec.dequeueInputBuffer(1000);if(slot>=0){
     ByteBuffer b=dec.getInputBuffer(slot);if(b==null)throw new IOException("AAC 디코더 입력 오류");
     if(next<packets.size()){
      byte[] p=packets.get(next);b.put(p);dec.queueInputBuffer(slot,0,p.length,stamps.get(next),0);next++;
     }else{dec.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);sentEnd=true;}
     moved=true;
    }}
    int out=dec.dequeueOutputBuffer(info,1000);
    if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
     MediaFormat f=dec.getOutputFormat();encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;moved=true;
    }else if(out>=0){
     if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
      if(firstPts<0)firstPts=Math.max(0,info.presentationTimeUs);
      ByteBuffer b=dec.getOutputBuffer(out);if(b==null)throw new IOException("AAC 디코더 출력 오류");
      b=b.duplicate();b.position(info.offset);b.limit(info.offset+info.size);SongAudio.write(b,encoding,pcm);
     }
     done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;dec.releaseOutputBuffer(out,false);moved=true;
    }
    if(moved)last=SystemClock.elapsedRealtime();else progress(last);
   }
   ByteBuffer samples=ByteBuffer.wrap(pcm.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
   int count=samples.remaining()/(2*channels);short[] mono=new short[count];
   for(int i=0;i<count;i++){mono[i]=samples.getShort();for(int c=1;c<channels;c++)samples.getShort();}
   // Correlate a known broadband marker with decoded audio. AAC is lossy.
   int best=-1;double score=-1;int limit=Math.min(8192,count-start-length);
   for(int lag=0;lag<=limit;lag++){
    double dot=0,aa=0,bb=0;
    for(int i=128;i<length-128;i++){
     double a=marker[i],b=mono[start+lag+i];dot+=a*b;aa+=a*a;bb+=b*b;
    }
    double corr=bb>0?dot/Math.sqrt(aa*bb):0;if(corr>score){score=corr;best=lag;}
   }
   if(best<0||score<.55)throw new IOException("AAC 싱크 지연을 측정하지 못했어요");
   int delay=best+(int)Math.round(Math.max(0,firstPts)*rate/1000000.0);
   android.util.Log.i("JogicSync","AAC "+name+" delay="+delay+" frames, correlation="+score);
   Result result=new Result(name,delay);cache.put(key,result);return result;
  }finally{stop(dec);stop(enc);}
 }
}
