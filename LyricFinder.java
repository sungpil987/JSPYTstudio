package kr.jspyt.studio;

import android.text.Html;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;

// Read public timed-lyrics responses. No account cookies or private credentials are supplied.
final class LyricFinder {
 static final String[] SOURCES={"LRCLIB","NetEase","QQ Music","KuGou","Megalobiz","Internet Archive"};
 static final int LIMIT=5;
 static final ThreadLocal<List<JSONObject>> partial=new ThreadLocal<>();
 interface Check {void run()throws Exception;}
 static String enc(String s)throws Exception{return SongLookup.enc(s);}
 static String get(String url)throws Exception{
  if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
  return new String(SongLookup.get(url,4*1024*1024,5000,7000),StandardCharsets.UTF_8);
 }
 static JSONObject object(String s)throws Exception{
  int a=s.indexOf('{'),b=s.lastIndexOf('}');if(a<0||b<a)throw new IOException("응답 형식");
  return new JSONObject(s.substring(a,b+1));
 }
 static String decode(String s){
  if(s==null||s.isEmpty())return "";
  try{return new String(Base64.decode(s,Base64.DEFAULT),StandardCharsets.UTF_8);}catch(Exception e){return "";}
 }
 static String norm(String s){
  return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");
 }
 static String clean(String s){
  return (s==null?"":s).replaceFirst("^\\s*\\d{1,3}\\s*[-._]\\s*","")
   .replaceAll("(?i)\\s*(?:\\[|\\()(?:official (?:audio|video|music video|lyric video)|lyrics?|visualizer|audio|hd|4k)\\s*(?:\\]|\\))", "")
   .replaceAll("(?i)\\s+official (?:audio|video)\\s*$","").trim();
 }
 static double rank(String t,String a,double d,String title,String artist,double duration){
  String x=norm(t),y=norm(title),u=norm(a),v=norm(artist);
  double score=!x.isEmpty()&&x.equals(y)?16:!x.isEmpty()&&!y.isEmpty()&&(x.contains(y)||y.contains(x))?8:0;
  if(!v.isEmpty()&&u.equals(v))score+=5;else if(!v.isEmpty()&&(u.contains(v)||v.contains(u))&&!u.isEmpty())score+=2;
  if(d>0&&duration>0)score-=Math.min(12,Math.abs(d-duration)*.35);
  return score;
 }
 static JSONObject row(String src,String title,String artist,double duration,String text)throws Exception{
  if(text==null||text.length()>300000)return null;
  boolean srt=text.contains("-->")&&Pattern.compile("\\d{1,3}:\\d{2}:\\d{2}[,.]\\d{3}").matcher(text).find();
  if(!srt&&!Pattern.compile("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]").matcher(text).find())return null;
  JSONObject result=new JSONObject().put("source",src).put("format",srt?"SRT":"LRC").put("title",title==null?"":title)
   .put("artist",artist==null?"":artist).put("duration",Math.max(0,duration)).put("lrc",text);
  List<JSONObject> current=partial.get();if(current!=null)current.add(result);
  return result;
 }
 static final class Hit {
  String id="",token="",title="",artist="",url="";double duration;double score;
  Hit(String id,String token,String title,String artist,double duration){
   this.id=id;this.token=token;this.title=title;this.artist=artist;this.duration=duration;
  }
 }
 static void sort(List<Hit> hits,String t,String a,double d){
  for(Hit h:hits)h.score=rank(h.title,h.artist,h.duration,t,a,d);
  hits.sort((x,y)->Double.compare(y.score,x.score));
 }
 static String firstArtist(JSONArray ar){
  JSONObject a=ar==null?null:ar.optJSONObject(0);return a==null?"":a.optString("name","");
 }
 static List<JSONObject> lrcLib(String artist,String title,double duration)throws Exception{
  List<JSONObject> out=new ArrayList<>();LinkedHashMap<String,JSONObject> found=new LinkedHashMap<>();
  String[] q=artist.isEmpty()?new String[]{"q="+enc(title)}:
   new String[]{"artist_name="+enc(artist)+"&track_name="+enc(title),"q="+enc(title)};
  Exception error=null;
  for(String query:q){
   try{
    JSONArray arr=new JSONArray(get("https://lrclib.net/api/search?"+query));
    for(int i=0;i<arr.length();i++){JSONObject x=arr.optJSONObject(i);if(x!=null&&!x.isNull("syncedLyrics")){
      String key=x.optString("id",String.valueOf(i));
      if(!found.containsKey(key)){
       found.put(key,x);
       row("LRCLIB",x.optString("trackName",""),x.optString("artistName",""),x.optDouble("duration",0),x.optString("syncedLyrics",""));
      }
     }}
   }catch(Exception e){error=e;}
  }
  if(found.isEmpty()&&error!=null)throw error;
  if(partial.get()!=null)out.addAll(partial.get());
  return out;
 }
 static List<JSONObject> netEase(String artist,String title,double duration)throws Exception{
  JSONObject root=object(get("https://music.163.com/api/search/pc?type=1&limit=12&offset=0&s="+enc((artist+" "+title).trim())));
  JSONObject result=root.optJSONObject("result");JSONArray arr=result==null?null:result.optJSONArray("songs");
  List<Hit> hits=new ArrayList<>();
  if(arr!=null)for(int i=0;i<arr.length();i++){
   JSONObject x=arr.optJSONObject(i);if(x==null)continue;
   JSONArray ar=x.optJSONArray("artists");if(ar==null)ar=x.optJSONArray("ar");
   hits.add(new Hit(x.optString("id",""),"",x.optString("name",""),firstArtist(ar),x.optDouble("duration",x.optDouble("dt",0))/1000));
  }
  sort(hits,title,artist,duration);List<JSONObject> out=new ArrayList<>();Exception error=null;
  for(int i=0;i<Math.min(LIMIT,hits.size());i++){
   Hit h=hits.get(i);if(!h.id.matches("\\d+"))continue;
   try{JSONObject x=object(get("https://music.163.com/api/song/lyric?id="+h.id+"&lv=1")).optJSONObject("lrc");
    JSONObject r=row("NetEase",h.title,h.artist,h.duration,x==null?"":x.optString("lyric",""));if(r!=null)out.add(r);
   }catch(Exception e){error=e;}
  }
  if(out.isEmpty()&&error!=null)throw error;return out;
 }
 static List<JSONObject> qq(String artist,String title,double duration)throws Exception{
  JSONObject root=object(get("https://c.y.qq.com/soso/fcgi-bin/client_search_cp?format=json&n=12&w="+enc((artist+" "+title).trim())));
  JSONObject data=root.optJSONObject("data"),song=data==null?null:data.optJSONObject("song");
  JSONArray arr=song==null?null:song.optJSONArray("list");List<Hit> hits=new ArrayList<>();
  if(arr!=null)for(int i=0;i<arr.length();i++){
   JSONObject x=arr.optJSONObject(i);if(x!=null)hits.add(new Hit(x.optString("songmid",""),"",x.optString("songname",""),firstArtist(x.optJSONArray("singer")),x.optDouble("interval",0)));
  }
  sort(hits,title,artist,duration);List<JSONObject> out=new ArrayList<>();Exception error=null;
  for(int i=0;i<Math.min(LIMIT,hits.size());i++){
   Hit h=hits.get(i);if(!h.id.matches("[A-Za-z0-9]{5,40}"))continue;
   try{JSONObject x=object(get("https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?format=json&nobase64=1&songmid="+h.id));
    String l=x.optString("lyric","");if(!l.contains("["))l=decode(l);
    JSONObject r=row("QQ Music",h.title,h.artist,h.duration,l);if(r!=null)out.add(r);
   }catch(Exception e){error=e;}
  }
  if(out.isEmpty()&&error!=null)throw error;return out;
 }
 static List<JSONObject> kugou(String artist,String title,double duration)throws Exception{
  String url="https://lyrics.kugou.com/search?ver=1&client=pc&man=yes&keyword="+enc((artist+" "+title).trim())+
   (duration>0?"&duration="+Math.round(duration*1000):"");
  JSONArray arr=object(get(url)).optJSONArray("candidates");List<Hit> hits=new ArrayList<>();
  if(arr!=null)for(int i=0;i<arr.length();i++){
   JSONObject x=arr.optJSONObject(i);if(x!=null)hits.add(new Hit(x.optString("id",""),x.optString("accesskey",""),x.optString("song",""),x.optString("singer",""),x.optDouble("duration",0)/1000));
  }
  sort(hits,title,artist,duration);List<JSONObject> out=new ArrayList<>();Exception error=null;
  for(int i=0;i<Math.min(LIMIT,hits.size());i++){
   Hit h=hits.get(i);if(!h.id.matches("[A-Za-z0-9_-]{1,80}")||!h.token.matches("[A-Za-z0-9_-]{1,200}"))continue;
   try{JSONObject x=object(get("https://lyrics.kugou.com/download?ver=1&client=pc&id="+enc(h.id)+"&accesskey="+enc(h.token)+"&fmt=lrc&charset=utf8"));
    JSONObject r=row("KuGou",h.title,h.artist,h.duration,decode(x.optString("content","")));if(r!=null)out.add(r);
   }catch(Exception e){error=e;}
  }
  if(out.isEmpty()&&error!=null)throw error;return out;
 }
 static String htmlText(String s){
  return Html.fromHtml(s.replaceAll("(?i)<br\\s*/?>","<br>"),Html.FROM_HTML_MODE_LEGACY).toString().trim();
 }
 static List<JSONObject> mega(String artist,String title,double duration)throws Exception{
  String page=get("https://www.megalobiz.com/search/all?qry="+enc((artist+" "+title).trim())+"&searchButton.x=0&searchButton.y=0");
  Pattern links=Pattern.compile("(?is)<a\\b[^>]*href\\s*=\\s*[\"'](/lrc/maker/[^?\"'<>]+?\\.(\\d+))[\"'][^>]*>(.*?)</a>");
  Matcher m=links.matcher(page);List<Hit> hits=new ArrayList<>();Set<String> ids=new HashSet<>();
  while(m.find()&&hits.size()<25){
   String id=m.group(2);if(!ids.add(id))continue;
   String name=htmlText(m.group(3)).replaceAll("\\s+"," ").replaceAll("\\s*\\(\\s*lyrics\\s*\\).*$","").trim();
   Hit h=new Hit(id,"",name,"",0);h.url=m.group(1);hits.add(h);
  }
  sort(hits,title,artist,duration);List<JSONObject> out=new ArrayList<>();Exception error=null;
  for(int i=0;i<Math.min(2,hits.size());i++){
   Hit h=hits.get(i);
   try{
    String detail=get("https://www.megalobiz.com"+h.url);
    Matcher block=Pattern.compile("(?is)<div\\b[^>]*id=[\"']lrc_"+h.id+"_details[\"'][^>]*>(.*?)</div>").matcher(detail);
    if(block.find()){
     String raw=htmlText(block.group(1));JSONObject r=row("Megalobiz",h.title,"",0,raw);if(r!=null)out.add(r);
    }
   }catch(Exception e){error=e;}
  }
  if(out.isEmpty()&&error!=null)throw error;return out;
 }
 static String segment(String s)throws Exception{return enc(s).replace("+","%20");}
 static List<JSONObject> archive(String artist,String title,double duration)throws Exception{
  String phrase=title.replace("\\","\\\\").replace("\"","\\\"");
  JSONObject search=object(get("https://archive.org/advancedsearch.php?output=json&rows=10&fl%5B%5D=identifier&fl%5B%5D=title&q="+enc("title:\""+phrase+"\"")));
  JSONObject response=search.optJSONObject("response");JSONArray docs=response==null?null:response.optJSONArray("docs");
  List<JSONObject> out=new ArrayList<>();if(docs==null)return out;
  Exception error=null;
  for(int i=0;i<docs.length()&&out.size()<LIMIT;i++){
   JSONObject doc=docs.optJSONObject(i);if(doc==null)continue;
   String id=doc.optString("identifier",""),item=doc.optString("title","");
   if(!id.matches("[A-Za-z0-9_.-]{1,150}")||id.equals(".."))continue;
   try{
    JSONObject meta=object(get("https://archive.org/metadata/"+segment(id)));
    if(meta.optBoolean("is_dark",false))continue;
    JSONArray files=meta.optJSONArray("files");if(files==null)continue;
    for(int j=0;j<files.length()&&out.size()<LIMIT;j++){
     JSONObject f=files.optJSONObject(j);if(f==null||f.optBoolean("private",false))continue;
     String name=f.optString("name",""),lower=name.toLowerCase(Locale.ROOT);
     if(!(lower.endsWith(".srt")||lower.endsWith(".lrc"))||name.startsWith("/")||name.contains("\\")||Arrays.asList(name.split("/")).contains(".."))continue;
     String stem=name.substring(0,name.length()-4),needle=norm(title);
     if(needle.isEmpty()||!(norm(stem).contains(needle)||norm(item).equals(needle)))continue;
     String path=segment(name).replace("%2F","/");
     String content=get("https://archive.org/download/"+segment(id)+"/"+path);
     JSONObject r=row("Internet Archive",stem,"",0,content);if(r!=null)out.add(r);
    }
   }catch(Exception e){error=e;}
  }
  if(out.isEmpty()&&error!=null)throw error;return out;
 }
 static List<JSONObject> query(int i,String artist,String title,double d)throws Exception{
  switch(i){case 0:return lrcLib(artist,title,d);case 1:return netEase(artist,title,d);
   case 2:return qq(artist,title,d);case 3:return kugou(artist,title,d);case 4:return mega(artist,title,d);default:return archive(artist,title,d);}
 }
 static boolean ready(List<List<JSONObject>> groups,String artist,String title,double duration){
  for(List<JSONObject> group:groups)synchronized(group){
   for(JSONObject x:group)if(x.optDouble("duration",0)>0&&Math.abs(x.optDouble("duration")-duration)<=3&&
    norm(title).equals(norm(x.optString("title")))&&(artist.isEmpty()||norm(artist).equals(norm(x.optString("artist")))))return true;
  }return false;
 }
 static final class Batch{
  int i;List<JSONObject> rows=new ArrayList<>();boolean failed;
  Batch(int i){this.i=i;}
 }
 static JSONObject find(String artist,String title,double duration,Check check)throws Exception{
  return find(artist,title,duration,check,false);
 }
 static JSONObject find(String artist,String title,double duration,Check check,boolean fast)throws Exception{
  JSONObject out=new JSONObject();JSONArray lyrics=new JSONArray(),states=new JSONArray();
  title=clean(title);artist=clean(artist);if(title.isEmpty())return out.put("lyrics",lyrics).put("providers",states);
  final String a=artist,t=title;
  ExecutorService pool=Executors.newFixedThreadPool(SOURCES.length,r->{Thread th=new Thread(r,"lyric-search");th.setDaemon(true);return th;});
  CompletionService<Batch> service=new ExecutorCompletionService<>(pool);
  String[] status=new String[SOURCES.length];int[] counts=new int[SOURCES.length];Arrays.fill(status,fast?"추가 검색 가능":"시간 초과");
  List<JSONObject> all=new ArrayList<>();
  List<List<JSONObject>> collected=new ArrayList<>();
  for(int i=0;i<SOURCES.length;i++)collected.add(Collections.synchronizedList(new ArrayList<>()));
  try{
   for(int i=0;i<SOURCES.length;i++){final int n=i;service.submit(()->{
    Batch b=new Batch(n);partial.set(collected.get(n));try{
     b.rows=query(n,a,t,duration);
     if(b.rows.isEmpty()&&!a.isEmpty()&&n>=1&&n<=4&&!Thread.currentThread().isInterrupted())b.rows=query(n,"",t,duration);
    }catch(Exception e){b.failed=true;}finally{partial.remove();}return b;
   });}
   long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(fast?4:28);int done=0;
   while(done<SOURCES.length&&System.nanoTime()<deadline){
    check.run();Future<Batch> f=service.poll(200,TimeUnit.MILLISECONDS);if(fast&&ready(collected,a,t,duration))break;
    if(f==null)continue;
    Batch b=f.get();done++;status[b.i]=b.failed?"연결 실패":b.rows.isEmpty()?"결과 없음":"완료";counts[b.i]=b.rows.size();
   }
  }finally{pool.shutdownNow();}
  for(int i=0;i<SOURCES.length;i++){
   List<JSONObject> list=collected.get(i);
   synchronized(list){all.addAll(list);counts[i]=list.size();}
   if(counts[i]>0&&!status[i].equals("완료"))status[i]="일부 결과";
  }
  all.sort((x,y)->Double.compare(rank(y.optString("title"),y.optString("artist"),y.optDouble("duration",0),t,a,duration),
   rank(x.optString("title"),x.optString("artist"),x.optDouble("duration",0),t,a,duration)));
  int chars=0;
  for(JSONObject x:all){int size=x.optString("lrc","").length();if(lyrics.length()>=40||chars+size>1200000)continue;
   lyrics.put(x);chars+=size;}
  for(int i=0;i<SOURCES.length;i++)states.put(new JSONObject().put("name",SOURCES[i]).put("status",status[i]).put("count",counts[i]));
  return out.put("lyrics",lyrics).put("providers",states);
 }
}
