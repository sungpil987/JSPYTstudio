package kr.jspyt.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import android.view.*;
import java.util.concurrent.*;
public class Smoke extends Instrumentation {
 WebView page;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 String eval(String code)throws Exception{
  ArrayBlockingQueue<String> q=new ArrayBlockingQueue<>(1);
  runOnMainSync(()->page.evaluateJavascript(code,r->q.offer(String.valueOf(r))));
  String v=q.poll(10,TimeUnit.SECONDS);if(v==null)throw new Exception("WebView timeout");return v;
 }
 void waitFor(String code)throws Exception{
  for(int i=0;i<225;i++){if("true".equals(eval(code)))return;Thread.sleep(400);}
  throw new Exception(code+" failed: "+eval("document.body.innerText.slice(-450)"));
 }
 public void onStart(){
  Bundle b=new Bundle();
  try{
   Activity act=startActivitySync(new Intent().setClassName("kr.jspyt.studio.doc20","kr.jspyt.studio.Studio").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->page=(WebView)((ViewGroup)act.findViewById(android.R.id.content)).getChildAt(0));
   waitFor("typeof mijigakDemo==='function' && !!window.Phone");
   eval("mijigakDemo()");waitFor("p.scenes.length===11 && p.brand==='미지각'");eval("goHome()");
   eval("demo(0);p.audio=false;queue=null;output();begin(false)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("landscape",eval("desc.textContent"));waitFor("renderTimes.length===queue.length && srtText(true).includes(' --> ')");
   eval("renderBox.close();goHome();demo(1);p.audio=false;tab=3;refresh();output();begin(true)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("vertical",eval("desc.textContent"));Context app=act.getApplicationContext();
   String id="00000000-0000-0000-0000-000000000001";
   android.net.Uri collection=android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
   try(android.database.Cursor cr=app.getContentResolver().query(collection,new String[]{"_id"},"width=1280",null,null)){
    if(!cr.moveToFirst())throw new Exception("No exported clip");
    app.getSharedPreferences("clips",0).edit().putString(id,ContentUris.withAppendedId(collection,cr.getLong(0)).toString()).commit();
   }
   eval("renderBox.close();goHome();filmDemo();p.audio=false;tab=2;refresh();recordNow()");
   waitFor("!endMic.disabled");Thread.sleep(1150);eval("phone.endRecord()");
   waitFor("!micItem && scene().audioId.length>0");
   eval("scene().clip='"+id+"';scene().seconds=2;scene().start=3.1;scene().duration=12;p.scenes[1].image='';p.scenes[1].seconds=1;window.confirm=()=>true;fillBackground();refresh()");
   waitFor("p.scenes[1].follow");waitFor("cacheImg.length>1000");
   eval("output();begin(false)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("recorded",eval("desc.textContent"));b.putString("verification","PASS");finish(-1,b);
  }catch(Throwable e){b.putString("error",android.util.Log.getStackTraceString(e));finish(0,b);}
 }
}
