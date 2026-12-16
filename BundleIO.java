package kr.jspyt.studio;
import android.content.*;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

// A portable, bounded archive. All restored file IDs are newly generated.
final class BundleIO {
 static final long TOTAL=2L*1024*1024*1024,VIDEO=1024L*1024*1024,JSON=64L*1024*1024,AUDIO=20L*1024*1024;
 static final String ID="[a-f0-9-]{36}";
 static JSONObject parse(String s)throws Exception {
  JSONObject p=new JSONObject(s);JSONArray scenes=p.getJSONArray("scenes");
  if(scenes.length()<1||scenes.length()>400)throw new IOException("장면 개수 오류");
  for(int i=0;i<scenes.length();i++)scenes.getJSONObject(i);
  return p;
 }
 static void add(Set<String> ids,String id)throws IOException{if(id.isEmpty())return;if(!id.matches(ID))throw new IOException("잘못된 원본 ID");ids.add(id);}
 static Set<String> audioIds(JSONObject p)throws Exception{Set<String> a=new LinkedHashSet<>();add(a,p.optString("musicId"));JSONArray s=p.getJSONArray("scenes");for(int i=0;i<s.length();i++){JSONObject x=s.getJSONObject(i);for(String k:new String[]{"audioId","bgId","fxId"})add(a,x.optString(k));}return a;}
 static Set<String> videoIds(JSONObject p)throws Exception{Set<String> a=new LinkedHashSet<>();JSONArray s=p.getJSONArray("scenes");for(int i=0;i<s.length();i++)add(a,s.getJSONObject(i).optString("clip"));return a;}
 static long copy(InputStream in,OutputStream out,long max,long remaining)throws IOException{
  if(in==null||out==null)throw new IOException("파일 열기 실패");byte[] buf=new byte[65536];long count=0;int n;
  while((n=in.read(buf))!=-1){count+=n;if(count>max||count>remaining)throw new IOException("ZIP 용량 한도 초과");out.write(buf,0,n);}
  return count;
 }
 static void write(Studio c,String data,OutputStream output)throws Exception{
  if(data==null||data.length()>60000000)throw new IOException("프로젝트 크기 오류");
  JSONObject p=parse(data);Set<String> as=audioIds(p),vs=videoIds(p);
  for(String id:as)if(!c.audioFile(id).isFile())throw new IOException("연결이 끊긴 음성이 있어요");
  for(String id:vs){Uri u=Uri.parse(Footage.link(c,id));try(InputStream in=c.getContentResolver().openInputStream(u)){if(in==null)throw new IOException("연결이 끊긴 영상이 있어요");}}
  long total=0;try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(output))){zip.setLevel(1);
   byte[] json=data.getBytes("UTF-8");zip.putNextEntry(new ZipEntry("project.json"));zip.write(json);zip.closeEntry();total+=json.length;
   for(String id:as){zip.putNextEntry(new ZipEntry("audio/"+id+".wav"));try(InputStream in=new FileInputStream(c.audioFile(id))){total+=copy(in,zip,AUDIO,TOTAL-total);}zip.closeEntry();}
   for(String id:vs){zip.putNextEntry(new ZipEntry("video/"+id+".mp4"));try(InputStream in=c.getContentResolver().openInputStream(Uri.parse(Footage.link(c,id)))){total+=copy(in,zip,VIDEO,TOTAL-total);}zip.closeEntry();}
   zip.finish();
  }
 }
 static void remap(JSONObject obj,String key,Map<String,String> ids)throws Exception{String old=obj.optString(key);if(old.isEmpty())return;String id=ids.get(old);if(id==null)throw new IOException("ZIP에 원본이 빠져 있어요: "+key);obj.put(key,id);}
 static String restore(Studio c,InputStream input)throws Exception{
  if(input==null)throw new IOException("ZIP 파일 열기 실패");Map<String,String> as=new HashMap<>(),vs=new HashMap<>();Map<String,File> videoFiles=new HashMap<>();List<File> created=new ArrayList<>();String json=null;long total=0;boolean ok=false;
  File videoDir=new File(c.getFilesDir(),"videos");videoDir.mkdirs();
  try{
   try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))){ZipEntry e;Set<String> names=new HashSet<>();while((e=zip.getNextEntry())!=null){
    String name=e.getName();if(e.isDirectory()||!names.add(name)||names.size()>1602)throw new IOException("잘못된 ZIP 구성");
    if(name.equals("project.json")){ByteArrayOutputStream out=new ByteArrayOutputStream();total+=copy(zip,out,JSON,TOTAL-total);json=out.toString("UTF-8");}
    else if(name.matches("audio/"+ID+"\\.wav")||name.matches("video/"+ID+"\\.mp4")){
     boolean audio=name.startsWith("audio/");String old=name.substring(6,name.length()-4),id=UUID.randomUUID().toString();
     File dest=audio?c.audioFile(id):new File(videoDir,id+".mp4");created.add(dest);
     try(OutputStream out=new FileOutputStream(dest)){total+=copy(zip,out,audio?AUDIO:VIDEO,TOTAL-total);}
     if(audio){try(RandomAccessFile wav=new RandomAccessFile(dest,"r")){if(wav.length()<44||wav.readInt()!=0x52494646)throw new IOException("오디오 원본 오류");wav.seek(8);if(wav.readInt()!=0x57415645)throw new IOException("오디오 원본 오류");}as.put(old,id);}else{vs.put(old,id);videoFiles.put(id,dest);}
    }else throw new IOException("JSPYT 프로젝트 ZIP 형식이 아니에요");
    zip.closeEntry();
   }}
   if(json==null)throw new IOException("project.json이 없어요");JSONObject p=parse(json);
   if(!as.keySet().equals(audioIds(p))||!vs.keySet().equals(videoIds(p)))throw new IOException("ZIP 원본 목록이 일치하지 않아요");
   remap(p,"musicId",as);JSONArray s=p.getJSONArray("scenes");for(int i=0;i<s.length();i++){JSONObject x=s.getJSONObject(i);for(String k:new String[]{"audioId","bgId","fxId"})remap(x,k,as);remap(x,"clip",vs);}
   String key=Long.toString(System.currentTimeMillis());while(c.project(key).exists())key=Long.toString(Long.parseLong(key)+1);
   AtomicFile af=new AtomicFile(c.project(key));FileOutputStream out=null;
   try{out=af.startWrite();out.write(p.toString().getBytes("UTF-8"));af.finishWrite(out);}catch(Exception e){af.failWrite(out);throw e;}
   android.content.SharedPreferences.Editor links=c.getSharedPreferences("clips",0).edit();for(Map.Entry<String,File> x:videoFiles.entrySet())links.putString(x.getKey(),Uri.fromFile(x.getValue()).toString());if(!links.commit()){af.delete();throw new IOException("영상 연결 저장 실패");}
   ok=true;return key;
  }finally{if(!ok)for(File x:created)x.delete();}
 }
}
