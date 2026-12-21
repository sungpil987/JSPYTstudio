package kr.jspyt.studio;

import java.io.*;
import java.util.Arrays;

public class SongEnvelopeTest {
 public static void main(String[] args)throws Exception{
  int rate=24000,frames=rate*3;
  ByteArrayOutputStream pcm=new ByteArrayOutputStream();
  for(int i=0;i<frames;i++){
   short v=(short)(i>=rate&&i<rate*2?12000*Math.sin(2*Math.PI*220*i/rate):0);
   pcm.write(v&255);pcm.write((v>>8)&255);
   pcm.write((-v)&255);pcm.write(((-v)>>8)&255);
  }
  int[] levels=SongEnvelope.read(new ByteArrayInputStream(pcm.toByteArray()),rate,2,frames,()->{});
  if(levels.length!=30||levels[0]!=0||levels[29]!=0||levels[15]<900)
   throw new AssertionError(Arrays.toString(levels));
  boolean shortRead=false;
  try{SongEnvelope.read(new ByteArrayInputStream(new byte[2]),rate,1,frames,()->{});}
  catch(EOFException e){shortRead=true;}
  if(!shortRead)throw new AssertionError("truncated PCM accepted");
  System.out.println("PCM level guide tests passed");
 }
}
