package kr.jspyt.studio;

import android.content.Context;
import android.database.Cursor;
import android.media.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.*;

// Decode document-provider audio in bounded buffers. Stored audio is mono 24 kHz PCM.
final class AudioImport {
 static final int RATE=24000;
 static final long MAX_DATA=0xffffffffL-36;
 static void le16(DataOutput out,int v)throws IOException{out.writeShort(Short.reverseBytes((short)v));}
 static void le32(DataOutput out,long v)throws IOException{out.writeInt(Integer.reverseBytes((int)v));}
 static void header(DataOutput out,long bytes)throws IOException{
  out.writeBytes("RIFF");le32(out,36+bytes);out.writeBytes("WAVEfmt ");le32(out,16);
  le16(out,1);le16(out,1);le32(out,RATE);le32(out,RATE*2);le16(out,2);le16(out,16);
  out.writeBytes("data");le32(out,bytes);
 }
 static String name(Context c,Uri u){
  try(Cursor q=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(q!=null&&q.moveToFirst()&&q.getString(0)!=null)return q.getString(0);
  }catch(Exception ignored){}return "음악";
 }
 static final class Resample {
  final DataOutputStream out; int rate; long index=0,next=0,bytes=0; double previous;
  Resample(DataOutputStream o){out=o;}
  void sample(double value,int r)throws IOException{
   if(rate==0)rate=r;else if(rate!=r)throw new IOException("오디오 샘플레이트가 중간에 변경됐어요");
   long end=index*RATE;
   while(next<=end){
    double v=index==0?value:previous+(value-previous)*((next-(end-RATE))/(double)RATE);
    if(bytes+2>MAX_DATA)throw new IOException("WAV 파일 크기 한도를 초과했어요");
    le16(out,(int)Math.max(-32768,Math.min(32767,Math.round(v*32768))));bytes+=2;next+=rate;
   }
   previous=value;index++;
  }
 }
 static double readSample(ByteBuffer b,int encoding)throws IOException{
  switch(encoding){
   case AudioFormat.ENCODING_PCM_16BIT:return b.getShort()/32768.0;
   case AudioFormat.ENCODING_PCM_FLOAT:return b.getFloat();
   case AudioFormat.ENCODING_PCM_8BIT:return ((b.get()&255)-128)/128.0;
   case 21:{int v=(b.get()&255)|((b.get()&255)<<8)|((b.get()&255)<<16);return (v<<8>>8)/8388608.0;}
   case 22:return b.getInt()/2147483648.0;
   default:throw new IOException("지원하지 않는 PCM 형식 · "+encoding);
  }
 }
 static int sampleBytes(int e)throws IOException{
  switch(e){case AudioFormat.ENCODING_PCM_8BIT:return 1;case AudioFormat.ENCODING_PCM_16BIT:return 2;case 21:return 3;case 22:case AudioFormat.ENCODING_PCM_FLOAT:return 4;default:throw new IOException("지원하지 않는 PCM 형식");}
 }
 static void consume(ByteBuffer b,Resample res,int rate,int channels,int encoding)throws Exception{
  int frameBytes=channels*sampleBytes(encoding);
  if(rate<8000||rate>384000||channels<1||channels>32||b.remaining()%frameBytes!=0)throw new IOException("오디오 프레임 오류");
  while(b.remaining()>=frameBytes){double sum=0;for(int ch=0;ch<channels;ch++)sum+=readSample(b,encoding);res.sample(sum/channels,rate);}
 }
 static void raw(MediaExtractor ex,MediaFormat format,Resample res)throws Exception{
  int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
  int encoding=format.containsKey(MediaFormat.KEY_PCM_ENCODING)?format.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
  ByteBuffer b=ByteBuffer.allocate(65536).order(ByteOrder.LITTLE_ENDIAN);
  while(ex.getSampleTime()>=0){
   long size=ex.getSampleSize();if(size>16*1024*1024)throw new IOException("오디오 샘플 크기 오류");
   if(size>b.capacity())b=ByteBuffer.allocate((int)size).order(ByteOrder.LITTLE_ENDIAN);
   b.clear();int n=ex.readSampleData(b,0);if(n<0)break;b.position(0);b.limit(n);consume(b,res,rate,channels,encoding);ex.advance();
  }
 }
 static double decode(Context c,Uri uri,File dest)throws Exception{
  MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;
  File temp=new File(dest.getPath()+".part");boolean ok=false;
  try{
   ex.setDataSource(c,uri,null);int track=-1;MediaFormat input=null;
   for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){track=i;input=f;break;}}
   if(track<0)throw new IOException("오디오 트랙이 없어요");
   ex.selectTrack(track);String mime=input.getString(MediaFormat.KEY_MIME);
   boolean direct="audio/raw".equals(mime);
   if(!direct){codec=MediaCodec.createDecoderByType(mime);codec.configure(input,null,null,0);codec.start();}
   try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp),65536))){
    header(out,0);Resample res=new Resample(out);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
    boolean inDone=false,outDone=false;int rate=0,channels=0,encoding=AudioFormat.ENCODING_PCM_16BIT;
    long activity=android.os.SystemClock.elapsedRealtime();
    if(direct){raw(ex,input,res);outDone=true;}
    while(!outDone){
     boolean moved=false;
     if(!inDone){int slot=codec.dequeueInputBuffer(1000);if(slot>=0){
      ByteBuffer b=codec.getInputBuffer(slot);if(b==null)throw new IOException("오디오 디코더 입력 오류");
      int n=ex.readSampleData(b,0);if(n<0){codec.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inDone=true;}
      else{codec.queueInputBuffer(slot,0,n,Math.max(0,ex.getSampleTime()),0);ex.advance();}moved=true;
     }}
     int outSlot=codec.dequeueOutputBuffer(info,1000);
     if(outSlot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
      MediaFormat f=codec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
      encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
      if(rate<8000||rate>384000||channels<1||channels>32)throw new IOException("오디오 형식 오류");sampleBytes(encoding);moved=true;
     }else if(outSlot>=0){
      if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
       if(rate==0||channels==0)throw new IOException("오디오 형식 확인 실패");
       ByteBuffer b=codec.getOutputBuffer(outSlot);if(b==null)throw new IOException("오디오 데이터 오류");
       b=b.duplicate().order(ByteOrder.LITTLE_ENDIAN);b.position(info.offset);b.limit(info.offset+info.size);
       consume(b,res,rate,channels,encoding);
      }
      outDone=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(outSlot,false);moved=true;
     }
     if(moved)activity=android.os.SystemClock.elapsedRealtime();
     else if(android.os.SystemClock.elapsedRealtime()-activity>30000)throw new IOException("오디오 디코더 응답 지연");
    }
    if(res.bytes==0)throw new IOException("비어 있는 오디오");out.flush();
    try(RandomAccessFile patch=new RandomAccessFile(temp,"rw")){header(patch,res.bytes);}
    if(!temp.renameTo(dest))throw new IOException("오디오 저장 실패 · 저장 공간을 확인하세요");
    ok=true;return res.bytes/(RATE*2.0);
   }
  }finally{
   if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}
   ex.release();if(!ok){temp.delete();dest.delete();}
  }
 }
}
