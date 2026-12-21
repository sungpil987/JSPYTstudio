package kr.jspyt.studio;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

// Optional OpenSubtitles integration. Keys are supplied for the current session only.
final class SubtitleFinder {
 static final String ROOT="https://api.opensubtitles.com/api/v1/";
 static JSONObject request(String key,String path,JSONObject body)throws Exception{
  if(key==null||!key.matches("[A-Za-z0-9_-]{8,200}"))throw new IOException("OpenSubtitles API 키를 확인하세요");
  HttpURLConnection c=(HttpURLConnection)new URL(ROOT+path).openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(7000);c.setReadTimeout(10000);
  c.setRequestProperty("User-Agent","JSPYTStudio v4.9.13");c.setRequestProperty("Api-Key",key);
  c.setRequestProperty("Accept","application/json");
  try{
   if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
   int code=c.getResponseCode();if(code!=200)throw new IOException("OpenSubtitles HTTP "+code);
   return new JSONObject(new String(SongLookup.read(c.getInputStream(),4*1024*1024),StandardCharsets.UTF_8));
  }finally{c.disconnect();}
 }
 static JSONArray search(String key,String query)throws Exception{
  JSONArray out=new JSONArray();String q=SongLookup.enc(query);
  for(int page=1;page<=3;page++){
   if(page>1)Thread.sleep(1100);
   JSONObject res=request(key,"subtitles?query="+q+"&languages=en,ko&page="+page,null);
   JSONArray data=res.optJSONArray("data");if(data==null)break;
   for(int i=0;i<data.length()&&out.length()<60;i++){
    JSONObject item=data.optJSONObject(i),a=item==null?null:item.optJSONObject("attributes");if(a==null)continue;
    JSONArray files=a.optJSONArray("files");if(files==null)continue;
    for(int j=0;j<files.length()&&out.length()<60;j++){
     JSONObject f=files.optJSONObject(j);if(f==null||f.optInt("file_id",0)<=0)continue;
     out.put(new JSONObject().put("id",f.optInt("file_id")).put("name",f.optString("file_name",a.optString("release","")))
      .put("language",a.optString("language","")).put("downloads",a.optInt("download_count",0)));
    }
   }
   if(page>=res.optInt("total_pages",1)||out.length()>=60)break;
  }return out;
 }
 static String download(String key,int id)throws Exception{
  if(id<=0)throw new IOException("파일 번호 오류");
  JSONObject response=request(key,"download",new JSONObject().put("file_id",id).put("sub_format","srt"));
  String link=response.optString("link","");
  // Download requests contain no API key. Every redirect is checked by SongLookup.
  byte[] b=SongLookup.get(link,2*1024*1024,7000,10000);
  String text=new String(b,StandardCharsets.UTF_8);
  if(!text.contains("-->"))throw new IOException("SRT 형식이 아니에요");
  return text;
 }
}
