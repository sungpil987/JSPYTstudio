package kr.jspyt.studio;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Add an audio edit list while preserving the AAC preroll packets.
final class Mp4AudioEdit {
 static int integer(byte[] b,int p){return ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN).getInt(p);}
 static long uint(byte[] b,int p){return Integer.toUnsignedLong(integer(b,p));}
 static void put32(byte[] b,int p,long v)throws IOException{
  if(v<0||v>0xffffffffL)throw new IOException("MP4 시간 범위 오류");
  ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN).putInt(p,(int)v);
 }
 static void put64(byte[] b,int p,long v){ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN).putLong(p,v);}
 static String type(byte[] b,int p){return new String(b,p,4,StandardCharsets.US_ASCII);}
 static final class Box {
  final String type;byte[] data;
  Box(String t,byte[] d){type=t;data=d;}
  byte[] bytes()throws IOException{
   ByteArrayOutputStream b=new ByteArrayOutputStream(data.length+8);
   DataOutputStream out=new DataOutputStream(b);out.writeInt(data.length+8);out.write(type.getBytes(StandardCharsets.US_ASCII));out.write(data);return b.toByteArray();
  }
 }
 static List<Box> boxes(byte[] data)throws IOException{
  ArrayList<Box> out=new ArrayList<>();int p=0;
  while(p<data.length){
   if(data.length-p<8)throw new IOException("MP4 박스 오류");
   long n=uint(data,p);if(n<8||n>data.length-p)throw new IOException("MP4 박스 길이 오류");
   out.add(new Box(type(data,p+4),Arrays.copyOfRange(data,p+8,p+(int)n)));p+=(int)n;
  }return out;
 }
 static byte[] join(List<Box> boxes)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();for(Box b:boxes)out.write(b.bytes());return out.toByteArray();
 }
 static Box find(List<Box> boxes,String type)throws IOException{
  for(Box b:boxes)if(b.type.equals(type))return b;throw new IOException("MP4 "+type+" 없음");
 }
 static int scale(Box b)throws IOException{
  int off=(b.data[0]&255)==1?20:12;
  long v=uint(b.data,off);if(v<=0||v>Integer.MAX_VALUE)throw new IOException("MP4 시간 단위 오류");return (int)v;
 }
 static long trackDuration(Box tkhd){
  return (tkhd.data[0]&255)==1?ByteBuffer.wrap(tkhd.data).getLong(28):uint(tkhd.data,20);
 }
 static void setTrackDuration(Box tkhd,long v)throws IOException{
  if((tkhd.data[0]&255)==1)put64(tkhd.data,28,v);else put32(tkhd.data,20,v);
 }
 static Box edit(long duration,long mediaTime)throws IOException{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
  out.writeInt(0);out.writeInt(1);out.writeInt((int)duration);out.writeInt((int)mediaTime);out.writeShort(1);out.writeShort(0);
  return new Box("edts",new Box("elst",bytes.toByteArray()).bytes());
 }
 static byte[] patchMoov(byte[] data,int delay,int rate,long frames)throws Exception{
  List<Box> moov=boxes(data);Box mvhd=find(moov,"mvhd");int movieScale=scale(mvhd);
  long max=0;boolean found=false;
  for(Box track:moov)if(track.type.equals("trak")){
   List<Box> parts=boxes(track.data);Box tkhd=find(parts,"tkhd"),mdia=find(parts,"mdia");
   List<Box> media=boxes(mdia.data);Box handler=find(media,"hdlr");
   if("soun".equals(type(handler.data,8))){
    found=true;int mediaScale=scale(find(media,"mdhd"));
    long duration=(frames*movieScale+rate/2)/rate,offset=(delay*(long)mediaScale+rate/2)/rate;
    if(duration>Integer.MAX_VALUE||offset>Integer.MAX_VALUE)throw new IOException("MP4 편집 시간 오류");
    setTrackDuration(tkhd,duration);
    parts.removeIf(b->b.type.equals("edts"));parts.add(parts.indexOf(tkhd)+1,edit(duration,offset));
    // Box payloads are immutable, so replace this track in the parent list.
    int index=moov.indexOf(track);moov.set(index,new Box("trak",join(parts)));
   }
   max=Math.max(max,trackDuration(tkhd));
  }
  if(!found)throw new IOException("MP4 오디오 트랙 없음");
  if((mvhd.data[0]&255)==1)put64(mvhd.data,24,max);else put32(mvhd.data,16,max);
  return join(moov);
 }
 static void adjustOffsets(List<Box> boxes,long boundary,long delta)throws Exception{
  for(Box b:boxes){
   if(b.type.equals("stco")||b.type.equals("co64")){
    int count=(int)uint(b.data,4),stride=b.type.equals("stco")?4:8;
    if(count<0||8L+count*(long)stride>b.data.length)throw new IOException("MP4 청크 인덱스 오류");
    for(int i=0;i<count;i++){
     int off=8+i*stride;long value=stride==4?uint(b.data,off):ByteBuffer.wrap(b.data).getLong(off);
     if(value>=boundary){if(stride==4)put32(b.data,off,value+delta);else put64(b.data,off,value+delta);}
    }
   }else if(b.type.equals("trak")||b.type.equals("mdia")||b.type.equals("minf")||b.type.equals("stbl")){
    List<Box> children=boxes(b.data);adjustOffsets(children,boundary,delta);b.data=join(children);
   }
  }
 }
 static void copy(RandomAccessFile in,OutputStream out,long start,long end,SongAudio.Check check)throws Exception{
  in.seek(start);byte[] b=new byte[65536];while(start<end){check.run();int n=in.read(b,0,(int)Math.min(b.length,end-start));if(n<0)throw new EOFException();out.write(b,0,n);start+=n;}
 }
 static void apply(File file,int delay,int rate,long frames,SongAudio.Check check)throws Exception{
  File temp=new File(file.getParentFile(),file.getName()+".sync");boolean success=false;
  try{
   try(RandomAccessFile in=new RandomAccessFile(file,"r")){
    long pos=0,moov=-1,moovEnd=-1,lastMdat=-1;byte[] data=null;
    while(pos<in.length()){
     in.seek(pos);long size=Integer.toUnsignedLong(in.readInt());byte[] tag=new byte[4];in.readFully(tag);
     String type=new String(tag,StandardCharsets.US_ASCII);int header=8;
     if(size==1){size=in.readLong();header=16;}else if(size==0)size=in.length()-pos;
     if(size<header||size>in.length()-pos)throw new IOException("MP4 구조 오류");
     if(type.equals("mdat"))lastMdat=pos;
     if(type.equals("moov")){
      if(size-header>64*1024*1024)throw new IOException("MP4 인덱스가 너무 커요");
      moov=pos;moovEnd=pos+size;data=new byte[(int)size-header];in.readFully(data);
     }
     pos+=size;
    }
    if(data==null||lastMdat<0)throw new IOException("MP4 인덱스 위치 오류");
    byte[] patched=patchMoov(data,delay,rate,frames);
    if(lastMdat>moov){
     List<Box> children=boxes(patched);
     adjustOffsets(children,moovEnd,patched.length+8-(moovEnd-moov));patched=join(children);
    }
    try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp),65536))){
     copy(in,out,0,moov,check);out.writeInt(patched.length+8);out.writeBytes("moov");out.write(patched);
     copy(in,out,moovEnd,in.length(),check);
    }
   }
   Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);success=true;
  }finally{if(!success)temp.delete();}
 }
}
