package kr.jspyt.studio;
import android.graphics.*;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

// Only explicit HTTPS media CDN hosts are accepted. WebView remains offline.
final class AutoMedia {
 static final long IMAGE_LIMIT=15L*1024*1024,VIDEO_LIMIT=100L*1024*1024;
 static final Set<String> HOSTS=new HashSet<>(Arrays.asList("upload.wikimedia.org","images.pexels.com","videos.pexels.com","cdn.pixabay.com","images.pixabay.com","media1.giphy.com","images-assets.nasa.gov","svs.gsfc.nasa.gov","science.nasa.gov","www.nasa.gov","assets.science.nasa.gov","www.jpl.nasa.gov","photojournal.jpl.nasa.gov","www.publicdomainpictures.net","media.githubusercontent.com","raw.githubusercontent.com","live.staticflickr.com","staticflickr.com","cdn.pexels.com","images.openverse.org"));
 final Studio host;final ExecutorService worker=Executors.newSingleThreadExecutor();volatile HttpURLConnection connection;volatile boolean cancelled,active;
 AutoMedia(Studio h){host=h;}
 boolean busy(){return active;}
 static boolean mediaHost(String h){h=h.toLowerCase(Locale.ROOT);return HOSTS.contains(h)||h.matches("farm[0-9]+[.]staticflickr[.]com");}
 static URL allowed(String value)throws Exception{
  if(value==null||value.length()>3000)throw new IOException("주소 길이 오류");
  URI u=new URI(value);String h=u.getHost();
  if(!"https".equalsIgnoreCase(u.getScheme())||h==null||!mediaHost(h)||u.getUserInfo()!=null||u.getFragment()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("지원하는 HTTPS 자료 CDN 주소가 아니에요");
  return u.toURL();
 }
 synchronized void fetch(String ticket,String url,String kind){
  if(ticket==null||!ticket.matches("[0-9]{1,16}"))return;
  if(active||host.busy||host.bundleBusy||host.nightmare.busy()){reply(ticket,null,"다른 작업 처리 중");return;}
  if(!"photo".equals(kind)&&!"video".equals(kind)){reply(ticket,null,"자료 형식 오류");return;}
  active=true;cancelled=false;
  worker.execute(()->{File tmp=null;JSONObject out=null;String error="";
   try{tmp=File.createTempFile("auto-",".part",host.getCacheDir());long n=download(url,tmp,kind.equals("photo")?IMAGE_LIMIT:VIDEO_LIMIT);
    check();out=kind.equals("photo")?photo(tmp):video(tmp);out.put("bytes",n);
   }catch(Exception e){error=cancelled?"수집 중단":String.valueOf(e.getMessage());if(error.length()>240)error=error.substring(0,240);}
   finally{if(tmp!=null)tmp.delete();active=false;connection=null;reply(ticket,out,error);}
  });
 }
 synchronized void search(String ticket,String query,String prefer,boolean space){if(ticket==null||!ticket.matches("[0-9]{1,16}"))return;if(active||host.busy||host.bundleBusy||host.nightmare.busy()){searchReply(ticket,new JSONArray(),"다른 작업 처리 중");return;}active=true;cancelled=false;worker.execute(()->{JSONArray results=new JSONArray();String error="";try{results=new MediaSearch(this).find(query,prefer,space);}catch(Exception e){error=cancelled?"수집 중단":"검색 실패 · "+String.valueOf(e.getMessage());}finally{active=false;connection=null;searchReply(ticket,results,error);}});}
 void searchReply(String ticket,JSONArray results,String error){host.js("autoSearchResult("+JSONObject.quote(ticket)+","+results.toString()+","+JSONObject.quote(error)+")");}
 void reply(String ticket,JSONObject out,String err){host.js("autoMediaResult("+JSONObject.quote(ticket)+","+(out==null?"null":out.toString())+","+JSONObject.quote(err)+")");}
 void check()throws IOException{if(cancelled||host.dead||Thread.currentThread().isInterrupted())throw new IOException("수집 중단");}
 long download(String url,File dest,long max)throws Exception{
  URL u=allowed(url);long deadline=android.os.SystemClock.elapsedRealtime()+90000;
  for(int redirect=0;redirect<5;redirect++){
   check();HttpURLConnection c=(HttpURLConnection)u.openConnection();connection=c;
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);
   c.setRequestProperty("User-Agent","JSPYT-Documentary/4.0 (user initiated media collection)");
   c.setRequestProperty("Accept","image/*,video/mp4,application/octet-stream");
   try{
    int code=c.getResponseCode();
    if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("리디렉션 오류");u=allowed(new URL(u,loc).toString());continue;}
    if(code!=200)throw new IOException("다운로드 HTTP "+code);
    long size=c.getContentLengthLong();if(size>max)throw new IOException("자료 용량 한도 초과");
    String ct=c.getContentType();if(ct!=null&&(ct.startsWith("text/")||ct.contains("json")||ct.contains("html")))throw new IOException("파일 주소가 아니라 웹페이지 주소예요");
    try(InputStream in=c.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(dest))){
     long total=0;byte[] b=new byte[65536];int n;
     while((n=in.read(b))!=-1){check();if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("다운로드 시간 초과");total+=n;if(total>max)throw new IOException("자료 용량 한도 초과");out.write(b,0,n);}
     if(total==0)throw new IOException("빈 파일");return total;
    }
   }finally{c.disconnect();connection=null;}
  }throw new IOException("리디렉션 한도 초과");
 }
 static JSONObject photo(File file)throws Exception{
  BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getPath(),bounds);
  if(bounds.outWidth<32||bounds.outHeight<32||bounds.outWidth>20000||bounds.outHeight>20000)throw new IOException("지원하지 않는 이미지");
  BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;
  while(Math.max(bounds.outWidth,bounds.outHeight)/opt.inSampleSize>3200)opt.inSampleSize*=2;
  Bitmap b=BitmapFactory.decodeFile(file.getPath(),opt);if(b==null)throw new IOException("이미지 디코딩 실패");
  try{float scale=Math.min(1f,1600f/Math.max(b.getWidth(),b.getHeight()));if(scale<1){Bitmap z=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);if(z!=b){b.recycle();b=z;}}
   ByteArrayOutputStream out=new ByteArrayOutputStream();if(!b.compress(Bitmap.CompressFormat.JPEG,82,out))throw new IOException("이미지 변환 실패");
   JSONObject o=new JSONObject();o.put("kind","photo");o.put("image","data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP));return o;
  }finally{b.recycle();}
 }
 JSONObject video(File file)throws Exception{
  // Only MP4 containers are stored as MP4; ensure an actual decodable video stream.
  try(RandomAccessFile in=new RandomAccessFile(file,"r")){if(in.length()<16)throw new IOException("짧은 영상 파일");in.seek(4);if(in.readInt()!=0x66747970)throw new IOException("MP4 원본이 필요해요");}
  MediaMetadataRetriever m=new MediaMetadataRetriever();double duration;
  try{m.setDataSource(file.getPath());duration=Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION))/1000.0;Bitmap b=m.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,160,160);if(b==null||duration<=0||!Double.isFinite(duration))throw new IOException("읽을 수 없는 영상");b.recycle();}finally{m.release();}
  check();String id=UUID.randomUUID().toString();File dir=new File(host.getFilesDir(),"videos");dir.mkdirs();File dest=new File(dir,id+".mp4");
  boolean ok=false;try{try(InputStream in=new FileInputStream(file);OutputStream out=new FileOutputStream(dest)){BundleIO.copy(in,out,VIDEO_LIMIT,VIDEO_LIMIT);}check();if(!host.getSharedPreferences("clips",0).edit().putString(id,Uri.fromFile(dest).toString()).commit())throw new IOException("영상 저장 실패");
   JSONObject o=new JSONObject();o.put("kind","video");o.put("id",id);o.put("duration",duration);ok=true;return o;
  }finally{if(!ok)dest.delete();}
 }
 void cancel(){cancelled=true;HttpURLConnection c=connection;if(c!=null)new Thread(()->c.disconnect(),"cancel-download").start();}
 void close(){cancel();worker.shutdownNow();}
}

