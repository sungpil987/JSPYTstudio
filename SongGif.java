package kr.jspyt.studio;

import android.graphics.*;
import java.io.*;

final class SongGif implements AutoCloseable {
 final GifFrames frames;
 final Bitmap bitmap;
 final SongVideo.CoverPainter painter=new SongVideo.CoverPainter();
 int last=-1;
 SongGif(File file)throws IOException{
  frames=new GifFrames(file);
  try{bitmap=Bitmap.createBitmap(frames.width,frames.height,Bitmap.Config.ARGB_8888);}
  catch(RuntimeException|OutOfMemoryError e){frames.close();throw e;}
 }
 int seek(long ms)throws IOException{
  int[] p=frames.frameAt(ms);int index=frames.index();
  if(index!=last){bitmap.setPixels(p,0,frames.width,0,0,frames.width,frames.height);last=index;}
  return index;
 }
 void draw(Canvas c,int w,int h,String mode){painter.draw(c,bitmap,w,h,mode);}
 public void close(){painter.close();bitmap.recycle();try{frames.close();}catch(IOException ignored){}}
}
