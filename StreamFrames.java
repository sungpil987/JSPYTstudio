package kr.jspyt.studio;

import android.content.Context;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.ByteBuffer;

// Sequential decoding for export. Unsupported decoder layouts fall back to Footage.
final class StreamFrames implements AutoCloseable {
 MediaExtractor extractor;MediaCodec codec;Bitmap bitmap;int[] rgb;byte[][] planesData=new byte[3][];
 long lastRequest=-1,lastFrame=-1,originUs,pendingTime;
 int pending=-1;boolean pendingEnd,inputDone,outputDone;
 int rotation;boolean fullRange,bt709;
 StreamFrames(Context c,String id,int rotation)throws Exception{
  this(c,Uri.parse(Footage.link(c,id)),rotation);
 }
 StreamFrames(File file,int rotation)throws Exception{this(null,Uri.fromFile(file),rotation);}
 private StreamFrames(Context c,Uri u,int rotation)throws Exception{
  this.rotation=((rotation%360)+360)%360;
  try{
   extractor=new MediaExtractor();
   if("file".equals(u.getScheme()))extractor.setDataSource(u.getPath());else extractor.setDataSource(c,u,null);
   MediaFormat f=null;int track=-1;
   for(int i=0;i<extractor.getTrackCount();i++){MediaFormat t=extractor.getTrackFormat(i);String m=t.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("video/")){track=i;f=t;break;}}
   if(f==null)throw new IOException("영상 트랙 없음");
   extractor.selectTrack(track);originUs=Math.max(0,extractor.getSampleTime());String mime=f.getString(MediaFormat.KEY_MIME);
   if(f.containsKey(MediaFormat.KEY_ROTATION))f.removeKey(MediaFormat.KEY_ROTATION);
   f.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
   codec=MediaCodec.createDecoderByType(mime);codec.configure(f,null,null,0);codec.start();
  }catch(Exception e){close();throw e;}
 }
 void seek(long time)throws Exception{
  if(pending>=0){codec.releaseOutputBuffer(pending,false);pending=-1;}
  if(lastRequest>=0)codec.flush();extractor.seekTo(time+originUs,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
  inputDone=outputDone=false;lastFrame=-1;
 }
 static int clip(int n){return Math.max(0,Math.min(255,n));}
 Bitmap convert(Image im,int w,int h)throws Exception{
  Rect crop=im.getCropRect();int sw=crop.width(),sh=crop.height();
  boolean turn=rotation==90||rotation==270;int ow=turn?sh:sw,oh=turn?sw:sh;
  double scale=Math.min(1,Math.max(w/(double)ow,h/(double)oh));scale=Math.min(scale,1920.0/Math.max(ow,oh));
  int uw=Math.max(2,(int)Math.round(sw*scale)),uh=Math.max(2,(int)Math.round(sh*scale));
  int dw=turn?uh:uw,dh=turn?uw:uh;
  if(bitmap==null||bitmap.getWidth()!=dw||bitmap.getHeight()!=dh){if(bitmap!=null)bitmap.recycle();bitmap=Bitmap.createBitmap(dw,dh,Bitmap.Config.ARGB_8888);rgb=new int[dw*dh];}
  Image.Plane[] planes=im.getPlanes();if(planes.length!=3)throw new IOException("YUV 형식 오류");
  ByteBuffer[] b=new ByteBuffer[3];int[] pos=new int[3],row=new int[3],step=new int[3];
  for(int i=0;i<3;i++){
   b[i]=planes[i].getBuffer().duplicate();int n=b[i].remaining();
   if(n>40*1024*1024)throw new IOException("영상 프레임이 너무 커요");
   if(planesData[i]==null||planesData[i].length<n)planesData[i]=new byte[n];
   b[i].get(planesData[i],0,n);pos[i]=0;row[i]=planes[i].getRowStride();step[i]=planes[i].getPixelStride();
  }
  for(int y=0;y<dh;y++)for(int x=0;x<dw;x++){
   int ux=x,uy=y;
   if(rotation==90){ux=y;uy=uh-1-x;}
   else if(rotation==180){ux=uw-1-x;uy=uh-1-y;}
   else if(rotation==270){ux=uw-1-y;uy=x;}
   int sx=crop.left+Math.min(sw-1,ux*sw/uw),sy=crop.top+Math.min(sh-1,uy*sh/uh);
   int l=planesData[0][pos[0]+sy*row[0]+sx*step[0]]&255;
   int u=(planesData[1][pos[1]+(sy/2)*row[1]+(sx/2)*step[1]]&255)-128;
   int v=(planesData[2][pos[2]+(sy/2)*row[2]+(sx/2)*step[2]]&255)-128;
   int c=fullRange?l*256:Math.max(0,l-16)*298;
   int r=clip((c+(bt709?459:409)*v+128)>>8);
   int g=clip((c-(bt709?55:100)*u-(bt709?136:208)*v+128)>>8);
   int blue=clip((c+(bt709?541:516)*u+128)>>8);
   rgb[y*dw+x]=0xff000000|(r<<16)|(g<<8)|blue;
  }
  bitmap.setPixels(rgb,0,dw,0,0,dw,dh);return bitmap;
 }
 // Use the frame whose presentation interval contains the requested time.
 // Keep the next decoded buffer until its timestamp is reached.
 Bitmap frame(long time,int w,int h)throws Exception{
  time=Math.max(0,time);
  if(lastRequest<0||time<lastRequest||time-lastRequest>2000000L)seek(time);
  lastRequest=time;
  MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long activity=android.os.SystemClock.elapsedRealtime();
  while(true){
   if(pending>=0){
    if(pendingTime>time&&bitmap!=null&&lastFrame>=0)return bitmap;
    int slot=pending;pending=-1;
    try{
     Image im=codec.getOutputImage(slot);if(im==null)throw new IOException("YUV 이미지 미지원");
     try{convert(im,w,h);}finally{im.close();}
     lastFrame=pendingTime;if(pendingEnd)outputDone=true;
    }finally{codec.releaseOutputBuffer(slot,false);}
    if(lastFrame>=time)return bitmap;
    continue;
   }
   if(outputDone){if(bitmap!=null&&lastFrame>=0)return bitmap;throw new IOException("영상 프레임 없음");}
   boolean moved=false;
   if(!inputDone){int in=codec.dequeueInputBuffer(1000);if(in>=0){
    ByteBuffer b=codec.getInputBuffer(in);if(b==null)throw new IOException("영상 디코더 입력 오류");
    int n=extractor.readSampleData(b,0);if(n<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}
    else{codec.queueInputBuffer(in,0,n,Math.max(0,extractor.getSampleTime()),0);extractor.advance();}moved=true;
   }}
   int out=codec.dequeueOutputBuffer(info,1000);
   if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
    MediaFormat f=codec.getOutputFormat();
    fullRange=f.containsKey(MediaFormat.KEY_COLOR_RANGE)&&f.getInteger(MediaFormat.KEY_COLOR_RANGE)==MediaFormat.COLOR_RANGE_FULL;
    bt709=f.containsKey(MediaFormat.KEY_COLOR_STANDARD)&&f.getInteger(MediaFormat.KEY_COLOR_STANDARD)==MediaFormat.COLOR_STANDARD_BT709;moved=true;
   }else if(out>=0){
    boolean eos=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
    if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
     pending=out;pendingTime=Math.max(0,info.presentationTimeUs-originUs);pendingEnd=eos;
    }else{codec.releaseOutputBuffer(out,false);if(eos)outputDone=true;}
    moved=true;
   }
   if(moved)activity=android.os.SystemClock.elapsedRealtime();
   else if(android.os.SystemClock.elapsedRealtime()-activity>15000)throw new IOException("영상 디코더 응답 지연");
  }
 }
 public void close(){
  if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();codec=null;}
  if(extractor!=null){extractor.release();extractor=null;}
  if(bitmap!=null){bitmap.recycle();bitmap=null;}rgb=null;
 }
}
