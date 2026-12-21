package kr.jspyt.studio;

import java.io.*;

// A compact 100 ms level guide for approximate placement when no timed lyrics exist.
final class SongEnvelope {
 interface Check {void run() throws Exception;}
 static int[] read(InputStream in,int rate,int channels,long frames,Check check)throws Exception{
  if(rate<8000||rate>48000||channels<1||channels>2||frames<=0||frames>rate*1201L)
   throw new IOException("음원 형식 오류");
  int buckets=(int)((frames*10+rate-1)/rate),stride=channels*2,step=Math.max(1,rate/100);
  double[] sums=new double[buckets];int[] counts=new int[buckets];
  byte[] buf=new byte[(65536/stride)*stride];DataInputStream data=new DataInputStream(in);
  long pos=0,next=0;
  while(pos<frames){
   check.run();int count=(int)Math.min(buf.length/stride,frames-pos);
   data.readFully(buf,0,count*stride);
   while(next<pos+count){
    int p=(int)(next-pos)*stride,b=(int)(next*10/rate);
    for(int ch=0;ch<channels;ch++){
     int q=p+ch*2;short sample=(short)((buf[q]&255)|(buf[q+1]<<8));
     sums[b]+=(double)sample*sample;counts[b]++;
    }
    next+=step;
   }
   pos+=count;
  }
  double peak=0;double[] rms=new double[buckets];
  for(int i=0;i<buckets;i++){rms[i]=Math.sqrt(sums[i]/Math.max(1,counts[i]));peak=Math.max(peak,rms[i]);}
  int[] result=new int[buckets];
  if(peak>0)for(int i=0;i<buckets;i++)result[i]=(int)Math.round(rms[i]/peak*1000);
  return result;
 }
}
