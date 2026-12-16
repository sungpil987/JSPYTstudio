package kr.jspyt.studio;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;

// Stream a PCM WAV, split into 0.2-second aligned scene files without decoding a long file in WebView.
final class VoiceBatch {
 static void leInt(DataOutputStream o,int v)throws IOException{o.writeInt(Integer.reverseBytes(v));}
 static void leShort(DataOutputStream o,int v)throws IOException{o.writeShort(Short.reverseBytes((short)v));}
 static void header(DataOutputStream o,int rate,int channels,int size)throws IOException{o.writeBytes("RIFF");leInt(o,36+size);o.writeBytes("WAVEfmt ");leInt(o,16);leShort(o,1);leShort(o,channels);leInt(o,rate);leInt(o,rate*channels*2);leShort(o,channels*2);leShort(o,16);o.writeBytes("data");leInt(o,size);}
 static JSONArray split(Studio c,Uri u,String plan)throws Exception {
  File tmp=File.createTempFile("voicebatch",".wav",c.getCacheDir());
  try{try(InputStream in=c.getContentResolver().openInputStream(u);OutputStream out=new FileOutputStream(tmp)){BundleIO.copy(in,out,350L*1024*1024,350L*1024*1024);}return splitFile(c,tmp,plan);}finally{tmp.delete();}
 }
 static JSONArray splitFile(Studio c,File input,String plan)throws Exception{
  JSONObject opt=new JSONObject(plan);JSONArray weights=opt.getJSONArray("weights"),starts=opt.optJSONArray("starts");int n=weights.length();if(n<1||n>400||starts!=null&&starts.length()!=n)throw new IOException("장면 개수 오류");List<File> made=new ArrayList<>();boolean ok=false;
  try(RandomAccessFile f=new RandomAccessFile(input,"r")){
   if(f.length()<44||f.readInt()!=0x52494646)throw new IOException("WAV PCM 파일을 선택하세요");f.seek(8);if(f.readInt()!=0x57415645)throw new IOException("WAV 형식 오류");
   int rate=0,ch=0;long pos=-1,size=0;
   while(f.getFilePointer()+8<=f.length()){int kind=f.readInt(),len=Movie.le(f);long p=f.getFilePointer();if(len<0||p+len>f.length())throw new IOException("WAV 데이터 오류");if(kind==0x666d7420&&len>=16){int format=Movie.word(f);ch=Movie.word(f);rate=Movie.le(f);f.skipBytes(6);int bits=Movie.word(f);if(format!=1||bits!=16||ch<1||ch>2||rate<8000||rate>48000||rate%5!=0)throw new IOException("16bit PCM WAV, 8–48kHz를 사용하세요");}else if(kind==0x64617461){pos=p;size=len;}f.seek(p+len+(len&1));if(pos>=0&&rate>0)break;}
   if(rate==0||pos<0||size<ch*2)throw new IOException("음성 데이터가 없어요");int unit=ch*2,step=rate/5;long frames=size/unit,totalTicks=(frames+step-1)/step;if(totalTicks<n||frames>1800L*rate)throw new IOException("30분 이하이며 장면당 0.2초 이상이어야 해요");
   double sum=0;for(int i=0;i<n;i++)sum+=Math.max(1,weights.optDouble(i,1));double accum=0;long previous=0;JSONArray result=new JSONArray();byte[] buf=new byte[65536];
   for(int i=0;i<n;i++){accum+=Math.max(1,weights.optDouble(i,1));long next=i==n-1?totalTicks:Math.round(starts==null?totalTicks*accum/sum:starts.getDouble(i+1)*5);
    if(starts!=null&&(next<=previous||next>totalTicks-(n-i-1)))throw new IOException("SRT 경계가 음성과 맞지 않아요 (0.2초 단위)");
    next=Math.min(totalTicks-(n-i-1),Math.max(previous+1,next));if(next-previous>600)throw new IOException("장면 "+(i+1)+"이 120초를 초과해요. 대본을 더 나누세요");
    long a=previous*step,b=Math.min(frames,next*step);int bytes=(int)((b-a)*unit);if(bytes<=0||bytes>19000000)throw new IOException("장면 음성 용량 초과 · 모노 16kHz 권장");
    String id=UUID.randomUUID().toString();File dest=c.audioFile(id);made.add(dest);try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dest)))){header(out,rate,ch,bytes);f.seek(pos+a*unit);int left=bytes;while(left>0){int k=Math.min(left,buf.length);f.readFully(buf,0,k);out.write(buf,0,k);left-=k;}}
    result.put(new JSONObject().put("id",id).put("seconds",(b-a)/(double)rate).put("ticks",next-previous));previous=next;
   }
   ok=true;return result;
  }finally{if(!ok)for(File x:made)x.delete();}
 }
}
