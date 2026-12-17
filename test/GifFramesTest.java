package kr.jspyt.studio;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Base64;

public class GifFramesTest {
 static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static File fixture(String name)throws Exception{
  byte[] b=Base64.getMimeDecoder().decode(Files.readAllBytes(Paths.get("test/"+name)));
  File f=File.createTempFile("gif-test-",".gif");f.deleteOnExit();Files.write(f.toPath(),b);return f;
 }
 static String hash(int[] pixels)throws Exception{
  MessageDigest h=MessageDigest.getInstance("SHA-256");
  for(int c:pixels){if((c>>>24)==0)c=0;h.update((byte)(c>>>24));h.update((byte)(c>>>16));h.update((byte)(c>>>8));h.update((byte)c);}
  StringBuilder out=new StringBuilder();for(byte b:h.digest())out.append(String.format("%02x",b&255));return out.toString();
 }
 public static void main(String[] args)throws Exception{
  try(GifFrames g=new GifFrames(fixture("gif-colors.b64"))){
   require(g.width==32&&g.height==32&&g.count()==3&&g.duration==400,"metadata");
   long[] times={0,99,100,299,300,399,400,500,1200,350,0};
   int[] colors={0xffff0000,0xffff0000,0xff0000ff,0xff0000ff,0xff00ff00,0xff00ff00,0xffff0000,0xff0000ff,0xffff0000,0xff00ff00,0xffff0000};
   for(int i=0;i<times.length;i++)require(g.frameAt(times[i])[0]==colors[i],"color at "+times[i]);
  }
  String[] expected={"9c3170ecbd09167b2e4878714479109eaac3dd2e16163ac243df083081c0f10a","b8ca717f3ad206a3e165a5de31f0417c3a17416320fff153c408769b2b25f1a9","c68d1c500f7e17c929856296cc5986ce41a4042bef5d534a0871befc850c518a","80245b5ae1ab12bea24ac5fe382e57514d6b51e0edce86f74f62b7bd9aaf2017","1cee78f11da5cbc48d12f9600e999429a2cc8717aaa5cdd21e42b67df84e9ab7"};
  try(GifFrames g=new GifFrames(fixture("gif-disposal.b64"))){
   require(g.count()==expected.length,"frame count");
   for(int i=0;i<expected.length;i++){long t=i==0?0:g.frames.get(i-1).end;require(hash(g.frameAt(t)).equals(expected[i]),"disposal frame "+i);}
   for(int i=expected.length-1;i>=0;i--){long t=i==0?0:g.frames.get(i-1).end;require(hash(g.frameAt(t)).equals(expected[i]),"seek frame "+i);}
  }
  System.out.println("GIF decoding, disposal, seek and loop tests passed");
 }
}
