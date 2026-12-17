package kr.jspyt.studio;

import java.io.*;
import java.util.*;

// GIF89a/87a reader. Frames are composited lazily, including transparency,
// interlacing and restore-to-background/previous disposal.
final class GifFrames implements Closeable {
 static final long MAX_FILE=50L*1024*1024, MAX_PIXELS=8388608L;
 static final int MAX_FRAMES=2000;
 final RandomAccessFile in;
 final int width,height;
 final long duration;
 final ArrayList<Frame> frames=new ArrayList<>();
 final int background;
 private int[] pixels,previous;
 private int current=-1;
 private final int[] prefix=new int[4096];
 private final byte[] suffix=new byte[4096],stack=new byte[4097];
 static final class Frame {
  int x,y,w,h,delay,disposal,transparent;boolean interlaced;int[] palette;
  long data,end;
 }
 static boolean isGif(byte[] b){return b.length>=6&&b[0]=='G'&&b[1]=='I'&&b[2]=='F'&&b[3]=='8'&&(b[4]=='7'||b[4]=='9')&&b[5]=='a';}
 static int word(RandomAccessFile f)throws IOException{return f.readUnsignedByte()|f.readUnsignedByte()<<8;}
 static int[] palette(RandomAccessFile f,int n)throws IOException{
  int[] p=new int[n];for(int i=0;i<n;i++)p[i]=0xff000000|f.readUnsignedByte()<<16|f.readUnsignedByte()<<8|f.readUnsignedByte();return p;
 }
 static void skipBlocks(RandomAccessFile f)throws IOException{
  int n;while((n=f.readUnsignedByte())!=0){long next=f.getFilePointer()+n;if(next>f.length())throw new EOFException();f.seek(next);}
 }
 GifFrames(File file)throws IOException{
  if(file.length()>MAX_FILE)throw new IOException("50MB 이하 GIF를 선택하세요");
  in=new RandomAccessFile(file,"r");
  try{
   byte[] sig=new byte[6];in.readFully(sig);if(!isGif(sig))throw new IOException("GIF 파일이 아니에요");
   width=word(in);height=word(in);
   if(width<1||height<1||width>4096||height>4096||(long)width*height>MAX_PIXELS)throw new IOException("GIF 화면 크기가 너무 커요");
   int flags=in.readUnsignedByte(),bg=in.readUnsignedByte();in.readUnsignedByte();
   int[] global=(flags&128)!=0?palette(in,1<<((flags&7)+1)):null;
   background=global!=null&&bg<global.length?global[bg]:0;
   int delay=100,disposal=0,transparent=-1;long total=0,area=0;boolean trailer=false;
   while(in.getFilePointer()<in.length()){
    int marker=in.readUnsignedByte();
    if(marker==0x3b){trailer=true;break;}
    if(marker==0x21){
     int label=in.readUnsignedByte();
     if(label==0xf9){
      if(in.readUnsignedByte()!=4)throw new IOException("GIF 제어 블록 오류");
      int packed=in.readUnsignedByte(),cs=word(in),ti=in.readUnsignedByte();
      if(in.readUnsignedByte()!=0)throw new IOException("GIF 제어 블록 오류");
      delay=cs<2?100:cs*10;disposal=(packed>>2)&7;transparent=(packed&1)!=0?ti:-1;
     }else{skipBlocks(in);if(label==0x01){delay=100;disposal=0;transparent=-1;}}
     continue;
    }
    if(marker!=0x2c)throw new IOException("GIF 프레임 형식 오류");
    Frame f=new Frame();f.x=word(in);f.y=word(in);f.w=word(in);f.h=word(in);int packed=in.readUnsignedByte();
    if(f.w<1||f.h<1||f.x+f.w>width||f.y+f.h>height)throw new IOException("GIF 프레임 크기 오류");
    f.palette=(packed&128)!=0?palette(in,1<<((packed&7)+1)):global;
    if(f.palette==null)throw new IOException("GIF 색상표가 없어요");
    f.interlaced=(packed&64)!=0;f.delay=delay;f.disposal=disposal;f.transparent=transparent;
    f.data=in.getFilePointer();int min=in.readUnsignedByte();if(min<2||min>8)throw new IOException("GIF 압축 형식 오류");
    skipBlocks(in);total+=delay;f.end=total;frames.add(f);area+=(long)f.w*f.h;
    if(frames.size()>MAX_FRAMES||area>2000000000L)throw new IOException("GIF 프레임이 너무 많아요");
    delay=100;disposal=0;transparent=-1;
   }
   if(!trailer||frames.isEmpty())throw new IOException("GIF 프레임을 읽지 못했어요");
   duration=total;
  }catch(IOException|RuntimeException e){in.close();throw e;}
 }
 int count(){return frames.size();}
 int index(){return current;}
 int indexAt(long ms){
  long t=duration>0?Math.max(0,ms)%duration:0;int a=0,b=frames.size()-1;
  while(a<b){int m=(a+b)>>>1;if(t<frames.get(m).end)b=m;else a=m+1;}return a;
 }
 void reset(){
  if(pixels==null)pixels=new int[width*height];
  Arrays.fill(pixels,frames.get(0).transparent>=0?0:background);previous=null;current=-1;
 }
 void dispose(Frame f){
  if(f.disposal==2){
   int color=f.transparent>=0?0:background;
   for(int y=f.y;y<f.y+f.h;y++)Arrays.fill(pixels,y*width+f.x,y*width+f.x+f.w,color);
  }else if(f.disposal==3&&previous!=null)pixels=previous;
  previous=null;
 }
 // The returned array is reused. Callers copy it before requesting another frame.
 int[] frameAt(long ms)throws IOException{
  int target=indexAt(ms);
  if(current<0||target<current)reset();
  while(current<target){
   if(current>=0)dispose(frames.get(current));
   Frame f=frames.get(current+1);
   if(f.disposal==3)previous=pixels.clone();
   decode(f);current++;
  }
  return pixels;
 }
 final class Bits {
  int left=0,bits=0,value=0;boolean ended=false;
  int next()throws IOException{
   if(ended)return -1;
   if(left==0){left=in.readUnsignedByte();if(left==0){ended=true;return -1;}}
   left--;return in.readUnsignedByte();
  }
  int code(int size)throws IOException{
   while(bits<size){int b=next();if(b<0)return -1;value|=b<<bits;bits+=8;}
   int c=value&((1<<size)-1);value>>>=size;bits-=size;return c;
  }
 }
 void decode(Frame f)throws IOException{
  in.seek(f.data);int min=in.readUnsignedByte(),clear=1<<min,stop=clear+1;
  for(int i=0;i<clear;i++)suffix[i]=(byte)i;
  Bits bits=new Bits();int size=min+1,next=stop+1,old=-1,first=0,used=0;
  int[] rows=new int[f.h];
  if(f.interlaced){int k=0;int[] starts={0,4,2,1},steps={8,8,4,2};
   for(int p=0;p<4;p++)for(int y=starts[p];y<f.h;y+=steps[p])rows[k++]=y;
  }else for(int y=0;y<f.h;y++)rows[y]=y;
  int total=f.w*f.h;
  while(used<total){
   int code=bits.code(size);
   if(code<0||code==stop)break;
   if(code==clear){size=min+1;next=stop+1;old=-1;continue;}
   int cur=code,top=0;
   if(cur>=next){
    if(cur!=next||old<0)throw new IOException("GIF LZW 코드 오류");
    stack[top++]=(byte)first;cur=old;
   }
   while(cur>=clear){
    if(cur>=next||top>=4096)throw new IOException("GIF LZW 사전 오류");
    stack[top++]=suffix[cur];cur=prefix[cur];
   }
   first=cur;stack[top++]=(byte)cur;
   if(old>=0&&next<4096){
    prefix[next]=old;suffix[next]=(byte)first;next++;
    if(next==(1<<size)&&size<12)size++;
   }
   old=code;
   while(top>0){
    if(used>=total)throw new IOException("GIF 픽셀 수 오류");
    int color=stack[--top]&255,x=used%f.w,y=rows[used/f.w];used++;
    if(color==f.transparent)continue;
    if(color>=f.palette.length)throw new IOException("GIF 색상 오류");
    pixels[(f.y+y)*width+f.x+x]=f.palette[color];
   }
  }
  if(used!=total)throw new IOException("GIF 프레임이 손상됐어요");
 }
 public void close()throws IOException{in.close();pixels=null;previous=null;}
}
