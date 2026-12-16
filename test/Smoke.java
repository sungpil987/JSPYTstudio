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
  for(int i=0;i<100;i++){if("true".equals(eval(code)))return;Thread.sleep(400);}
  throw new Exception(code+" failed: "+eval("document.body.innerText.slice(-450)"));
 }
 public void onStart(){
  Bundle b=new Bundle();
  try{
   Activity act=startActivitySync(new Intent().setClassName("kr.jspyt.studio","kr.jspyt.studio.Studio").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->page=(WebView)((ViewGroup)act.findViewById(android.R.id.content)).getChildAt(0));
   waitFor("typeof demo==='function' && !!window.Phone");
   eval("demo(0);p.audio=false;queue=null;output();begin(false)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("landscape",eval("desc.textContent"));
   eval("renderBox.close();goHome();demo(1);p.audio=false;tab=3;refresh();output();begin(true)");
   waitFor("!running && desc.textContent.startsWith('Movies/')");
   b.putString("vertical",eval("desc.textContent"));b.putString("verification","PASS");finish(-1,b);
  }catch(Throwable e){b.putString("error",android.util.Log.getStackTraceString(e));finish(0,b);}
 }
}
