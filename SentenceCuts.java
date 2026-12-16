package kr.jspyt.studio;
import java.io.*;
import org.json.*;

// Find quiet boundaries near text-weighted positions without deleting any audio.
final class SentenceCuts {
 static JSONObject find(File file,double from,double until,String weights)throws Exception {
  JSONArray w=new JSONArray(weights);int n=w.length();
  if(n<2||n>400)throw new IOException("문장 개수 오류");
  try(RandomAccessFile f=new RandomAccessFile(file,"r")){
   if(f.length()<44||f.readInt()!=0x52494646)throw new IOException("PCM WAV가 필요해요");
   f.seek(12);int rate=0,ch=0;long pos=-1,size=0;
   while(f.getFilePointer()+8<=f.length()){
    int kind=f.readInt(),len=Movie.le(f);long p=f.getFilePointer();
    if(len<0||p+len>f.length())throw new IOException("WAV 데이터 오류");
    if(kind==0x666d7420&&len>=16){
     int fmt=Movie.word(f);ch=Movie.word(f);rate=Movie.le(f);f.skipBytes(6);
     if(fmt!=1||Movie.word(f)!=16||ch<1||ch>2||rate<8000||rate>96000)throw new IOException("16비트 PCM WAV가 필요해요");
    }else if(kind==0x64617461){pos=p;size=len;}
    f.seek(p+len+(len&1));if(pos>=0&&rate>0)break;
   }
   if(pos<0||rate<=0||size<=0)throw new IOException("음성 데이터 없음");
   int unit=ch*2;long frames=size/unit;
   long first=Math.max(0,Math.min(frames,(long)Math.round(from*rate)));
   long last=until>0?Math.min(frames,(long)Math.round(until*rate)):frames;
   if(last-first<rate*n/20L||size>20000000L)throw new IOException("문장별로 나누기 어려운 음성 길이예요");
   int step=Math.max(1,rate/50),bins=(int)((last-first+step-1)/step);
   double[] energy=new double[bins];double peak=0;
   f.seek(pos+first*unit);byte[] block=new byte[step*unit];
   for(int b=0;b<bins;b++){
    int count=(int)Math.min(step,last-first-(long)b*step);double sum=0;
    f.readFully(block,0,count*unit);
    for(int j=0;j<count*unit;j+=2){int v=(short)((block[j]&255)|(block[j+1]<<8));sum+=(double)v*v;}
    energy[b]=Math.sqrt(sum/Math.max(1,count*ch))/32768;peak=Math.max(peak,energy[b]);
   }
   double total=0,acc=0;for(int i=0;i<n;i++)total+=Math.max(1,w.optDouble(i,1));
   long previous=first;JSONArray cuts=new JSONArray();cuts.put(first/(double)rate);boolean uncertain=false;
   for(int i=0;i<n-1;i++){
    acc+=Math.max(1,w.optDouble(i,1));
    long target=first+Math.round((last-first)*acc/total),min=previous+rate/20,max=last-(long)(n-i-1)*rate/20;
    if(min>max)throw new IOException("음성이 너무 짧아요");
    long radius=Math.min((long)(rate*.75),Math.max(step,(max-min)/3));
    int lo=Math.max(0,(int)((Math.max(min,target-radius)-first)/step)),hi=Math.min(bins-1,(int)((Math.min(max,target+radius)-first)/step));
    long best=Math.max(min,Math.min(max,target));double score=Double.POSITIVE_INFINITY,level=peak;
    for(int b=lo;b<=hi;b++){
     long at=first+(long)b*step+step/2;if(at<min||at>max)continue;
     double e=(energy[Math.max(0,b-1)]+energy[b]+energy[Math.min(bins-1,b+1)])/3;
     double distance=(at-target)/(double)Math.max(1,radius);
     double s=e/Math.max(peak,.00001)+.12*distance*distance;
     if(s<score){score=s;best=at;level=e;}
    }
    if(level>Math.max(.012,peak*.25))uncertain=true;
    cuts.put(best/(double)rate);previous=best;
   }
   cuts.put(last/(double)rate);return new JSONObject().put("cuts",cuts).put("uncertain",uncertain).put("seconds",frames/(double)rate);
  }
 }
}
