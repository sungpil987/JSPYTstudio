package kr.jspyt.studio;

import java.io.*;

// Bounded, seekable PCM reader for music. Supports legacy 16-bit mono/stereo WAVs.
final class WavPcm implements Closeable {
 final RandomAccessFile file; final int rate,channels;final long data,frames;
 private final byte[] buffer=new byte[65536];
 private long block=-1;private int valid;
 static int u16(RandomAccessFile f)throws IOException{return Short.reverseBytes(f.readShort())&65535;}
 static long u32(RandomAccessFile f)throws IOException{return Integer.toUnsignedLong(Integer.reverseBytes(f.readInt()));}
 WavPcm(File source)throws IOException{
  file=new RandomAccessFile(source,"r");boolean ok=false;
  int r=0,ch=0,fmt=0,bits=0;long off=0,len=0;
  try{
   if(file.readInt()!=0x52494646)throw new IOException("WAV 형식 오류");
   file.skipBytes(4);if(file.readInt()!=0x57415645)throw new IOException("WAV 형식 오류");
   while(file.getFilePointer()+8<=file.length()){
    int type=file.readInt();long size=u32(file),pos=file.getFilePointer();
    if(size>file.length()-pos)throw new IOException("WAV 길이 오류");
    if(type==0x666d7420&&size>=16){fmt=u16(file);ch=u16(file);r=(int)u32(file);file.skipBytes(6);bits=u16(file);}
    if(type==0x64617461&&fmt==1){off=pos;len=size;break;}
    file.seek(pos+size+(size&1));
   }
   if(fmt!=1||bits!=16||ch<1||ch>2||r<8000||r>96000||off==0||len<ch*2)throw new IOException("지원하지 않는 WAV 형식");
   rate=r;channels=ch;data=off;frames=len/(ch*2);ok=true;
  }finally{if(!ok)file.close();}
 }
 int frame(long n)throws IOException{
  n=Math.max(0,Math.min(frames-1,n));int stride=channels*2;
  int capacity=buffer.length/stride;long b=n/capacity*capacity;
  if(b!=block){file.seek(data+b*stride);valid=(int)Math.min(capacity,frames-b)*stride;file.readFully(buffer,0,valid);block=b;}
  int at=(int)(n-block)*stride,sum=0;
  for(int c=0;c<channels;c++){int k=at+c*2;sum+=(short)((buffer[k]&255)|(buffer[k+1]<<8));}
  return sum/channels;
 }
 int sample(long outputFrame,int outputRate,boolean loop)throws IOException{
  long numerator=outputFrame*rate,base=numerator/outputRate;int rem=(int)(numerator%outputRate);
  if(base>=frames){if(!loop)return 0;base%=frames;}
  int a=frame(base),z=frame(base+1<frames?base+1:loop?0:base);
  return a+(int)((long)(z-a)*rem/outputRate);
 }
 public void close()throws IOException{file.close();}
}
