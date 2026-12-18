package kr.jspyt.studio;

import android.media.*;
import java.io.*;
import java.nio.*;
import java.util.Locale;

final class SongAudio {
 static final class Pcm {
  final File file; final int rate,channels; final long frames,offset;
  Pcm(File f,int r,int c){this(f,r,c,0,f.length());}
  Pcm(File f,int r,int c,long start,long bytes){file=f;rate=r;channels=c;offset=start;frames=bytes/(2L*c);}
  double seconds(){return frames/(double)rate;}
  InputStream open()throws IOException{
   FileInputStream in=new FileInputStream(file);try{in.getChannel().position(offset);return new BufferedInputStream(in,65536);}
   catch(IOException e){in.close();throw e;}
  }
 }
 interface Check {void run() throws Exception;}
 // The app stores a single PCM timeline for both playback and export.
 static Pcm canonical(File f){
  if(!f.isFile()||f.length()<44)return null;
  try(RandomAccessFile in=new RandomAccessFile(f,"r")){
   if(in.readInt()!=0x52494646)return null;
   long riff=Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));
   if(in.readInt()!=0x57415645||in.readInt()!=0x666d7420||Integer.reverseBytes(in.readInt())!=16)return null;
   int format=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   int ch=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   int rate=Integer.reverseBytes(in.readInt()),bytesPerSec=Integer.reverseBytes(in.readInt());
   int stride=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   int bits=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   if(in.readInt()!=0x64617461)return null;
   long bytes=Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));
   format(rate,ch);
   if(format!=1||bits!=16||stride!=2*ch||bytesPerSec!=rate*stride||bytes<=0||bytes%stride!=0
      ||riff!=bytes+36||f.length()!=bytes+44||bytes/(double)(rate*stride)>1200.01)return null;
   return new Pcm(f,rate,ch,44,bytes);
  }catch(Exception e){return null;}
 }
 static void header(DataOutput out,int rate,int ch,long bytes)throws IOException{
  out.writeBytes("RIFF");AudioImport.le32(out,36+bytes);out.writeBytes("WAVEfmt ");AudioImport.le32(out,16);
  AudioImport.le16(out,1);AudioImport.le16(out,ch);AudioImport.le32(out,rate);AudioImport.le32(out,rate*ch*2);
  AudioImport.le16(out,ch*2);AudioImport.le16(out,16);out.writeBytes("data");AudioImport.le32(out,bytes);
 }
 static Pcm timeline(File input,File raw,Check check)throws Exception{
  Pcm ready=canonical(input);return ready!=null?ready:decode(input,raw,check);
 }
 static Pcm prepare(File input,File dest,File raw,Check check)throws Exception{
  try{
   Pcm pcm=timeline(input,raw,check);long left=pcm.frames*pcm.channels*2;
   if(pcm.seconds()>1200.01)throw new IOException("20분 이하의 오디오를 선택하세요");
   try(InputStream in=pcm.open();DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dest),65536))){
    header(out,pcm.rate,pcm.channels,left);byte[] buf=new byte[65536];
    while(left>0){check.run();int n=in.read(buf,0,(int)Math.min(left,buf.length));if(n<0)throw new EOFException("오디오 데이터 오류");out.write(buf,0,n);left-=n;}
   }
   Pcm result=canonical(dest);if(result==null)throw new IOException("음원 타임라인 저장 실패");return result;
  }finally{raw.delete();}
 }
 static long duration(File f)throws Exception{
  MediaMetadataRetriever r=new MediaMetadataRetriever();
  try{r.setDataSource(f.getPath());String v=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
   long ms=Long.parseLong(v==null?"0":v);if(ms<=0||ms>1200000)throw new IOException("20분 이하의 오디오를 선택하세요");return ms;
  }finally{r.release();}
 }
 static void format(int rate,int channels)throws IOException{
  if(rate<8000||rate>48000||channels<1||channels>2)throw new IOException("48kHz 이하 모노·스테레오 음원이 필요해요");
 }
 static void write(ByteBuffer b,int enc,OutputStream out)throws Exception{
  b.order(ByteOrder.LITTLE_ENDIAN);
  if(enc==AudioFormat.ENCODING_PCM_16BIT){
   if((b.remaining()&1)!=0)throw new IOException("PCM 크기 오류");
   byte[] tmp=new byte[32768];while(b.hasRemaining()){int n=Math.min(tmp.length,b.remaining());b.get(tmp,0,n);out.write(tmp,0,n);}return;
  }
  byte[] tmp=new byte[32768];int n=0;
  while(b.hasRemaining()){
   double v=AudioImport.readSample(b,enc);int s=(int)Math.max(-32768,Math.min(32767,Math.round(v*32768)));
   tmp[n++]=(byte)s;tmp[n++]=(byte)(s>>8);if(n==tmp.length){out.write(tmp);n=0;}
  }if(n>0)out.write(tmp,0,n);
 }
 static Pcm decode(File input,File output,Check check)throws Exception{
  MediaExtractor ex=new MediaExtractor();MediaCodec dec=null;int rate=0,ch=0,enc=AudioFormat.ENCODING_PCM_16BIT;
  try{
   ex.setDataSource(input.getPath());MediaFormat f=null;int track=-1;
   for(int i=0;i<ex.getTrackCount();i++){MediaFormat x=ex.getTrackFormat(i);String m=x.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){f=x;track=i;break;}}
   if(f==null)throw new IOException("오디오 트랙을 찾지 못했어요");ex.selectTrack(track);
   String mime=f.getString(MediaFormat.KEY_MIME);boolean raw="audio/raw".equals(mime);
   try(OutputStream out=new BufferedOutputStream(new FileOutputStream(output),65536)){
    if(raw){
     rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);ch=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);format(rate,ch);
     if(f.containsKey(MediaFormat.KEY_PCM_ENCODING))enc=f.getInteger(MediaFormat.KEY_PCM_ENCODING);
     ByteBuffer b=ByteBuffer.allocate(4*1024*1024);
     while(ex.getSampleTime()>=0){check.run();long size=ex.getSampleSize();if(size>b.capacity())throw new IOException("오디오 샘플이 너무 커요");
      b.clear();int n=ex.readSampleData(b,0);if(n<0)break;b.position(0);b.limit(n);write(b,enc,out);ex.advance();}
    }else{
     dec=MediaCodec.createDecoderByType(mime);dec.configure(f,null,null,0);dec.start();
     MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean inDone=false,outDone=false;long last=android.os.SystemClock.elapsedRealtime();
     while(!outDone){
      check.run();boolean moved=false;
      if(!inDone){int i=dec.dequeueInputBuffer(1000);if(i>=0){ByteBuffer b=dec.getInputBuffer(i);if(b==null)throw new IOException("디코더 입력 오류");
       int n=ex.readSampleData(b,0);if(n<0){dec.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inDone=true;}
       else{dec.queueInputBuffer(i,0,n,Math.max(0,ex.getSampleTime()),0);ex.advance();}moved=true;}}
      int i=dec.dequeueOutputBuffer(info,1000);
      if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
       MediaFormat o=dec.getOutputFormat();int r=o.getInteger(MediaFormat.KEY_SAMPLE_RATE),c=o.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
       format(r,c);if(rate!=0&&(rate!=r||ch!=c))throw new IOException("음원 형식이 중간에 변경됐어요");
       rate=r;ch=c;enc=o.containsKey(MediaFormat.KEY_PCM_ENCODING)?o.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;moved=true;
      }else if(i>=0){try{
       if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
        if(rate==0||ch==0)throw new IOException("PCM 형식 오류");
        ByteBuffer b=dec.getOutputBuffer(i);if(b==null)throw new IOException("디코더 출력 오류");
        b=b.duplicate();b.position(info.offset);b.limit(info.offset+info.size);write(b,enc,out);
       }outDone=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;moved=true;
      }finally{dec.releaseOutputBuffer(i,false);}}
      if(moved)last=android.os.SystemClock.elapsedRealtime();else if(android.os.SystemClock.elapsedRealtime()-last>30000)throw new IOException("오디오 디코더 응답 지연");
     }
    }
   }
   if(rate==0||ch==0||output.length()==0||output.length()%(ch*2)!=0)throw new IOException("오디오 데이터 오류");
   return new Pcm(output,rate,ch);
  }finally{if(dec!=null){try{dec.stop();}catch(Exception ignored){}dec.release();}ex.release();}
 }
}
