package kr.jspyt.studio;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
import android.text.Html;
import android.os.SystemClock;

// Search only documented public APIs; no arbitrary pages, scraping or redirects with credentials.
final class MediaSearch{
 final AutoMedia io; final ArrayList<JSONObject> results=new ArrayList<>(); final HashSet<String> seen=new HashSet<>();
 final long deadline=SystemClock.elapsedRealtime()+65000;String query;
 MediaSearch(AutoMedia a){io=a;}
 static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 String get(String address,String key)throws Exception{
  io.check();if(SystemClock.elapsedRealtime()>deadline)throw new IOException("검색 시간 한도");
  URL u=new URL(address);String host=u.getHost();
  if(!u.getProtocol().equals("https")||!Arrays.asList("commons.wikimedia.org","api.openverse.org","images-api.nasa.gov","images-assets.nasa.gov","api.pexels.com","pixabay.com").contains(host))throw new IOException("검색 주소 오류");
  HttpURLConnection c=(HttpURLConnection)u.openConnection();io.connection=c;c.setConnectTimeout(8000);c.setReadTimeout(9000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","JSPYT-Documentary/4.1 (interactive stock search)");c.setRequestProperty("Accept","application/json");
  if(host.equals("api.pexels.com")&&!key.isEmpty())c.setRequestProperty("Authorization",key);
  try{if(c.getResponseCode()!=200)throw new IOException("검색 API "+c.getResponseCode());ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){io.check();if(SystemClock.elapsedRealtime()>deadline)throw new IOException("검색 시간 한도");if(out.size()+n>3*1024*1024)throw new IOException("검색 응답 한도");out.write(b,0,n);}}return out.toString("UTF-8");}finally{c.disconnect();io.connection=null;}
 }
 static String plain(String s){String t=Html.fromHtml(s,Html.FROM_HTML_MODE_LEGACY).toString().trim();return t.length()>300?t.substring(0,300):t;}
 static String meta(JSONObject m,String k){JSONObject o=m.optJSONObject(k);return o==null?"":plain(o.optString("value"));}
 static boolean licenseOk(String s){String x=s.toLowerCase(Locale.ROOT);return x.equals("cc0")||x.equals("pdm")||x.equals("by")||x.matches("cc by [1234][.]0")||x.startsWith("cc0 ")||x.equals("public domain")||x.equals("pd");}
 void add(String kind,String url,String page,String credit,String license,String label)throws Exception{
  if(results.size()>=24||!page.startsWith("https://")||credit.trim().isEmpty()||license.isEmpty())return;
  try{AutoMedia.allowed(url);}catch(Exception e){return;}
  if(!seen.add(url))return;JSONObject a=new JSONObject();a.put("kind",kind);a.put("url",url);a.put("page",page);a.put("credit",plain(credit));a.put("license",license);a.put("label",plain(label));results.add(a);
 }
 void commons(String q)throws Exception{
  JSONObject obj=new JSONObject(get("https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrnamespace=6&gsrlimit=12&gsrsearch="+enc(q+" filetype:bitmap")+"&prop=imageinfo&iiprop=url%7Cmime%7Csize%7Cextmetadata&iiurlwidth=1600",""));
  JSONObject root=obj.optJSONObject("query");if(root==null)return;JSONArray pages=root.optJSONArray("pages");if(pages==null)return;ArrayList<JSONObject> sorted=new ArrayList<>();for(int i=0;i<pages.length();i++)sorted.add(pages.getJSONObject(i));sorted.sort(Comparator.comparingInt(x->x.optInt("index",999)));
  int count=0;for(JSONObject p:sorted){JSONArray arr=p.optJSONArray("imageinfo");if(arr==null||arr.length()==0)continue;JSONObject info=arr.getJSONObject(0),meta=info.optJSONObject("extmetadata");if(meta==null)continue;
   String license=meta(meta,"LicenseShortName"),mime=info.optString("mime");if(!licenseOk(license)||!Arrays.asList("image/jpeg","image/png","image/webp").contains(mime)||info.optInt("width")<640||info.optInt("height")<360)continue;
   String credit=meta(meta,"Artist");if(credit.isEmpty())credit=meta(meta,"Credit");if(credit.isEmpty()&&license.toLowerCase(Locale.ROOT).contains("public domain"))credit="Wikimedia Commons";
   int before=results.size();add("photo",info.optString("thumburl",info.optString("url")),info.optString("descriptionurl"),credit,license,p.optString("title").replaceFirst("^File:",""));if(results.size()>before&&++count>=4)break;
  }
 }
 void openverse(String q)throws Exception{
  JSONObject o=new JSONObject(get("https://api.openverse.org/v1/images/?q="+enc(q)+"&license=cc0,pdm,by&page_size=12&mature=false",""));JSONArray a=o.optJSONArray("results");if(a==null)return;int count=0;
  for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);String lic=x.optString("license");if(!licenseOk(lic))continue;String credit=x.optString("creator","");if(credit.isEmpty()&&!lic.equals("by"))credit=x.optString("provider","Openverse");String version=x.optString("license_version");int before=results.size();
   add("photo",x.optString("url"),x.optString("foreign_landing_url"),credit,lic.equals("by")?"CC BY "+version+" (Openverse metadata; verify)":lic.toUpperCase(Locale.ROOT)+" (verify)",x.optString("title"));if(results.size()>before&&++count>=3)break;
  }
 }
 void nasa(String q,boolean video)throws Exception{
  JSONObject o=new JSONObject(get("https://images-api.nasa.gov/search?q="+enc(q)+"&media_type="+(video?"video":"image")+"&page_size=10",""));JSONObject c=o.optJSONObject("collection");if(c==null)return;JSONArray a=c.optJSONArray("items");if(a==null)return;int count=0;
  for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);JSONArray ds=x.optJSONArray("data");if(ds==null||ds.length()==0)continue;JSONObject d=ds.getJSONObject(0);String id=d.optString("nasa_id"),title=d.optString("title"),description=d.optString("description").toLowerCase(Locale.ROOT);if(id.isEmpty()||description.contains("copyright")||description.contains("used with permission")||description.contains("all rights reserved"))continue;
   String url="";if(video){String href=x.optString("href");if(!href.startsWith("https://images-assets.nasa.gov/"))continue;try{JSONArray files=new JSONArray(get(href,""));for(int z=0;z<files.length();z++){String u=files.optString(z);if(u.toLowerCase(Locale.ROOT).endsWith("~medium.mp4")){url=u;break;}if(url.isEmpty()&&u.toLowerCase(Locale.ROOT).endsWith(".mp4")&&!u.contains("~orig"))url=u;}}catch(Exception ex){continue;}}
   else {JSONArray ls=x.optJSONArray("links");if(ls!=null)for(int z=0;z<ls.length();z++){JSONObject l=ls.getJSONObject(z);if(l.optString("rel").equals("preview")){url=l.optString("href");break;}}}
   int before=results.size();add(video?"video":"photo",url,"https://images.nasa.gov/details/"+enc(id),"NASA / "+d.optString("center"),"NASA media guidelines · verify third-party rights",title);if(results.size()>before&&++count>=2)break;
  }
 }
 static String videoLabel(String url,String fallback){
  try{String path=new URI(url).getPath();String[] a=path.split("/");String slug=a[a.length-1].replaceAll("[0-9]+$","").replace('-',' ').trim();return slug.isEmpty()?fallback:slug;}catch(Exception e){return fallback;}
 }
 void pexels(String q,boolean video,String key)throws Exception{
  JSONObject o=new JSONObject(get("https://api.pexels.com/"+(video?"v1/videos/search":"v1/search")+"?query="+enc(q)+"&orientation=landscape&per_page=6",key));JSONArray a=o.optJSONArray(video?"videos":"photos");if(a==null)return;int count=0;
  for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);String url="",credit="",label=q; if(video){JSONObject u=x.optJSONObject("user");credit=u==null?"":u.optString("name");label=videoLabel(x.optString("url"),"Pexels video");JSONArray files=x.optJSONArray("video_files");int best=Integer.MAX_VALUE;if(files!=null)for(int k=0;k<files.length();k++){JSONObject v=files.getJSONObject(k);int w=v.optInt("width");if(w<640||w>1920||!"video/mp4".equals(v.optString("file_type")))continue;int score=Math.abs(w-1280);if(score<best){best=score;url=v.optString("link");}}}else{JSONObject src=x.optJSONObject("src");if(src!=null)url=src.optString("large");credit=x.optString("photographer");label=x.optString("alt",q);}int before=results.size();add(video?"video":"photo",url,x.optString("url"),credit+" / Pexels","Pexels License · verify use",label);if(results.size()>before&&++count>=3)break;}
 }
 void pixabay(String q,boolean video,String key)throws Exception{
  // Pixabay requires caching API responses for 24 hours. Store only successful response JSON locally.
  String sig=(video?"v:":"p:")+q;String cacheId=java.util.UUID.nameUUIDFromBytes(sig.getBytes("UTF-8")).toString();
  android.content.SharedPreferences cache=io.host.getSharedPreferences("pixabay_cache",0);String raw=cache.getString(cacheId,"");
  if(raw.isEmpty()||System.currentTimeMillis()-cache.getLong(cacheId+"_t",0)>86400000L){raw=get("https://pixabay.com/api/"+(video?"videos/":"")+"?key="+enc(key)+"&q="+enc(q)+"&per_page=5&safesearch=true"+(video?"":"&image_type=photo&orientation=horizontal"),"");if(cache.getAll().size()>400)cache.edit().clear().apply();cache.edit().putString(cacheId,raw).putLong(cacheId+"_t",System.currentTimeMillis()).apply();}
  JSONArray a=new JSONObject(raw).optJSONArray("hits");if(a==null)return;int count=0;for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);String url=x.optString("largeImageURL");if(video){JSONObject vs=x.optJSONObject("videos");JSONObject v=vs==null?null:vs.optJSONObject("medium");if(v==null&&vs!=null)v=vs.optJSONObject("small");url=v==null?"":v.optString("url");}int before=results.size();add(video?"video":"photo",url,x.optString("pageURL"),x.optString("user")+" / Pixabay","Pixabay Content License · verify use",x.optString("tags",q));if(results.size()>before&&++count>=3)break;}
 }
 interface Attempt{void run()throws Exception;}
 void attempt(Attempt a)throws Exception{io.check();if(SystemClock.elapsedRealtime()>deadline)return;try{a.run();}catch(Exception e){io.check();}}
 JSONArray find(String raw,String preference,boolean space)throws Exception{
  query=raw==null?"":raw.trim();if(query.length()>160)query=query.substring(0,160);if(query.isEmpty())return new JSONArray();
  final String q=query;boolean video="video".equals(preference);android.content.SharedPreferences keys=io.host.getSharedPreferences("stock",0);String pe=keys.getString("pexels",""),pi=keys.getString("pixabay","");
  if(video){if(!pe.isEmpty())attempt(()->pexels(q,true,pe));if(!pi.isEmpty())attempt(()->pixabay(q,true,pi));if(space)attempt(()->nasa(q,true));}
  if(!pe.isEmpty())attempt(()->pexels(q,false,pe));if(!pi.isEmpty())attempt(()->pixabay(q,false,pi));
  if(space)attempt(()->nasa(q,false));attempt(()->commons(q));attempt(()->openverse(q));
  // Interleave providers and keep video preference. Results have metadata but need user review.
  JSONArray out=new JSONArray();for(JSONObject x:results)out.put(x);return out;
 }
}

