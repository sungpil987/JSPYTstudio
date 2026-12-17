package kr.jspyt.studio;

import android.graphics.Typeface;
import java.io.*;
import java.util.UUID;

final class SongFont {
 static final long MAX_BYTES=64L*1024*1024;
 static final class Result {
  final File file; final Typeface face;
  Result(File file,Typeface face){this.file=file;this.face=face;}
 }
 static Result copy(InputStream in,File folder)throws IOException {
  if(in==null)throw new IOException("폰트 파일을 열 수 없어요");
  File file=new File(folder,"font-"+UUID.randomUUID()+".ttf");
  boolean ok=false;
  try {
   long total=0;
   try(OutputStream out=new FileOutputStream(file)){
    byte[] buf=new byte[65536];int n;
    while((n=in.read(buf))!=-1){total+=n;if(total>MAX_BYTES)throw new IOException("폰트는 64MB까지 지원해요");out.write(buf,0,n);}
   }
   try(DataInputStream data=new DataInputStream(new FileInputStream(file))){
    int tag=data.readInt();
    if(tag!=0x00010000&&tag!=0x74727565&&tag!=0x4f54544f)throw new IOException("TTF 또는 OTF 폰트를 선택하세요");
   }
   Typeface face;
   try{face=Typeface.createFromFile(file);}catch(RuntimeException e){throw new IOException("이 폰트를 읽을 수 없어요",e);}
   if(face==null)throw new IOException("이 폰트를 읽을 수 없어요");
   ok=true;return new Result(file,face);
  }finally{if(!ok)file.delete();}
 }
 static File saved(File folder,String name){
  return name!=null&&name.matches("font-[0-9a-f-]{36}\\.ttf")?new File(folder,name):null;
 }
}
