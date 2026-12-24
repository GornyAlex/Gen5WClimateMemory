"""Host integration test: compile the actual panel, worker and OEM adapters
against synchronous Android test doubles. No production classes are rewritten."""
import subprocess, tempfile, pathlib
from pathlib import Path
import sys
root = Path(__file__).resolve().parent.parent
temp = tempfile.TemporaryDirectory()
base = Path(temp.name)
def stub(name, body):
    package, cls = name.rsplit('.', 1)
    p = base / (name.replace('.', '/')+'.java')
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text('package '+package+';\nimport android.content.*; import android.os.*; import android.view.*; import android.widget.*;\npublic '+body+'\n')

stub('android.os.Bundle','class Bundle {}')
stub('android.os.IBinder','class IBinder {public boolean isBinderAlive(){return true;}}')
stub('android.os.ServiceManager','class ServiceManager {public static IBinder getService(String n){return new IBinder();}}')
stub('android.os.PowerManager','class PowerManager {public boolean isScreenOn(){return mock.Car.screen;}}')
stub('android.os.Process','class Process { public static int THREAD_PRIORITY_BACKGROUND=0; }')
stub('android.os.SystemClock','class SystemClock {public static long t=10000;public static long elapsedRealtime(){return t;}}')
stub('android.os.HandlerThread','class HandlerThread {public HandlerThread(String n,int p){} public void start(){} public HandlerThread getLooper(){return this;} public void quit(){} }')
stub('android.os.Handler','''class Handler {
 public Handler(){} public Handler(HandlerThread t){}
 public static java.util.HashSet<Runnable> queue=new java.util.LinkedHashSet<>();
 public static void tick(){SystemClock.t+=1500;for(Runnable r:new java.util.ArrayList<Runnable>(queue))r.run();}
 public void post(Runnable r){r.run();} public void postDelayed(Runnable r,long t){queue.add(r);}
 public void removeCallbacks(Runnable r){queue.remove(r);} public void removeCallbacksAndMessages(Object o){queue.clear();}
 public HandlerThread getLooper(){return new HandlerThread("",0);}
}''')
stub('android.content.SharedPreferences','''class SharedPreferences {
 java.util.Map<String,Object> m=new java.util.HashMap<>();
 public String getString(String k,String d){return m.containsKey(k)?(String)m.get(k):d;}
 public boolean getBoolean(String k,boolean d){return m.containsKey(k)?(Boolean)m.get(k):d;}
 public int getInt(String k,int d){return m.containsKey(k)?(Integer)m.get(k):d;}
 public Editor edit(){return new Editor();}
 public class Editor {
 public Editor putString(String k,String v){m.put(k,v);return this;}
 public Editor putInt(String k,int v){m.put(k,v);return this;}
 public Editor putBoolean(String k,boolean v){m.put(k,v);return this;}
 public boolean commit(){return true;}
 }
}''')
stub('android.content.Intent','class Intent { String value;public Intent(Context c,Class<?> t){} public Intent putExtra(String k,String v){value=v;return this;} public String getStringExtra(String k){return value;} }')
stub('android.content.pm.ApplicationInfo','class ApplicationInfo {public static final int FLAG_SYSTEM=1;public int flags=1;}')
stub('android.util.DisplayMetrics','class DisplayMetrics {public int widthPixels=1920,heightPixels=720;}')
stub('android.content.Context','''class Context {
 public static final int CONTEXT_INCLUDE_CODE=1,CONTEXT_IGNORE_SECURITY=2;
 public static final String POWER_SERVICE="power";
 public static SharedPreferences prefs=new SharedPreferences();
 public static android.app.Service service;
 public void startService(Intent i){service.onStartCommand(i,0,1);}
 public Object getSystemService(String name){return new PowerManager();}
 public SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
 public Context createPackageContext(String name,int flags){return this;}
 public Context getApplicationContext(){return this;}
 public Context getResources(){return this;}
 public android.util.DisplayMetrics getDisplayMetrics(){return new android.util.DisplayMetrics();}
 public ClassLoader getClassLoader(){return getClass().getClassLoader();}
 public android.content.pm.ApplicationInfo getApplicationInfo(){return new android.content.pm.ApplicationInfo();}
}''')
stub('android.content.ContextWrapper','class ContextWrapper extends Context {public ContextWrapper(Context c){} protected void attachBaseContext(Context b){} }')
stub('android.app.Service','class Service extends Context {public static final int START_STICKY=1;public void onCreate(){} public void onDestroy(){} public IBinder onBind(Intent i){return null;} public int onStartCommand(Intent i,int f,int d){return 1;} }')
stub('android.app.Activity','class Activity extends Context { public void onCreate(Bundle b){} protected void onPause(){} protected void onResume(){} public void finish(){} public void setContentView(View v){} }')
stub('android.content.DialogInterface','interface DialogInterface {interface OnClickListener {void onClick(DialogInterface d,int w);} }')
stub('android.app.AlertDialog','''class AlertDialog {
 public static DialogInterface.OnClickListener pending;
 public static class Builder {public Builder(Context c){} public Builder setTitle(CharSequence t){return this;}
 public Builder setMessage(String t){return this;} public Builder setPositiveButton(String s,DialogInterface.OnClickListener f){pending=f;return this;}
 public Builder setNegativeButton(String s,DialogInterface.OnClickListener f){return this;} public void show(){} }
}''')
stub('android.view.Gravity','class Gravity {public static int CENTER=1,CENTER_VERTICAL=2;}')
stub('android.graphics.Typeface','class Typeface {public static Object DEFAULT_BOLD;}')
stub('android.graphics.drawable.GradientDrawable','class GradientDrawable {public void setColor(int n){} public void setCornerRadius(float n){} }')
stub('android.view.View','''class View {
 public static final int GONE=8,VISIBLE=0; int vis; Object tag; public boolean enabled=true;
 public interface OnClickListener{void onClick(View v);} public OnClickListener listener;
 public void setOnClickListener(OnClickListener l){listener=l;} public void setEnabled(boolean v){enabled=v;}
 public void setAlpha(float x){} public void setVisibility(int v){vis=v;} public int getVisibility(){return vis;}
 public void setBackground(Object o){} public void setBackgroundColor(int c){} public Object getTag(){return tag;}
 public void setTag(Object x){tag=x;}public Object getLayoutParams(){return new LinearLayout.LayoutParams(0,0,0);}
 public void setPadding(int a,int b,int c,int d){} public void addView(View v,int w,int h){} public void addView(View v,Object...args){}
}''')
stub('android.widget.LinearLayout','''class LinearLayout extends View {int orientation;public LinearLayout(Context c){} public void setOrientation(int n){orientation=n;} public int getOrientation(){return orientation;}
 public static class LayoutParams {public LayoutParams(int a,int b,float c){} public void setMargins(int a,int b,int c,int d){} } }''')
stub('android.widget.ScrollView','class ScrollView extends View {public ScrollView(Context c){} }')
stub('android.widget.TextView','''class TextView extends View {public String label="";
 public static java.util.List<TextView> views=new java.util.ArrayList<>();
 public TextView(Context c){views.add(this);} public void setText(CharSequence s){label=s.toString();}
 public CharSequence getText(){return label;} public void setTextSize(int a,float b){} public void setTextColor(int a){}
 public void setGravity(int n){} public void setIncludeFontPadding(boolean v){} public void setTypeface(Object o){} public void setLineSpacing(float n,float m){}
}''')
stub('dalvik.system.PathClassLoader','class PathClassLoader extends ClassLoader {public PathClassLoader(String s,ClassLoader c){super(c);} }')
stub('com.android.generalsettings.GeneralSettingsApp','class GeneralSettingsApp extends ContextWrapper {public GeneralSettingsApp(){super(null);} public static Object dx;}')
stub('com.android.generalsettings.util.i','''class i {
 public static int gd(){return 1;}public static int getTemperatureUnit(){return mock.Car.u-1;}
 public static void setTemperatureUnit(int u){mock.Car.write(13,u);mock.Car.u=u;mock.Car.driver=22;}
}''')
for name in ('com.hkmc.micom.ISystemService','com.hkmc.datc.IDATCService','com.hkmc.hev.IHEVService','com.hkmc.bcm.IBCMService','com.hkmc.userprofile.IUserProfileService','com.hkmc.telematics.hscan.tm_interface.ITM_HSCANService'):
    cls=name.split('.')[-1]
    stub(name,'class '+cls+' extends mock.Car {public static class Stub {public static Object asInterface(IBinder b){return new '+cls+'();}}}')
stub('mock.Car','''class Car {
 public static int p=1,hev=255,hscan=0,ign=0,u=1,on=1,solo=1,auto=1,fan=2,vent=3,defog=0,sync=2,profile=1;
 public static boolean screen=true;
 public static float driver=20.5f;
 public static java.util.List<String> writes=new java.util.ArrayList<>();
 public static void write(int id,int value){writes.add(id+"="+value);}
 public int getGearPStatus(){return p;}public int getHEVStatus(int x){return hev;} public int getEvRdy(){return hscan;}
 public boolean getIGNStatus(){return ign==1;} public int getUserId(){return profile;}
 public int getDriverOnlyValue(){return solo;}
 public float getVRClimateStatus(int k){switch(k){
 case 13:return u;case 12:return on;case 10:return defog;case 8:return auto;case 9:return 0;
 case 22:return sync;case 6:return vent;case 5:return fan;case 2:return driver;case 31:return 72;case 29:return 16;
 default:return -1;}}
 public boolean setFrontClimateControl(int id,int v){
 write(id,v);switch(id){case 5:on=1;fan=v;break;case 28:driver=14+v/2f;break;case 22:sync=v==2?1:2;break;
 case 24:solo=v;break;case 8:auto=v;break;default:throw new AssertionError("Unexpected command "+id);}
 return true;}
}''')
src = Path(sys.argv[1]) if len(sys.argv)>1 else root/'src'
sources=list(src.glob('*.java'))+list(base.rglob('*.java'))+[root/'tests/host/Scenario.java']
subprocess.run(['javac','--release','8','-encoding','UTF-8','-d',str(base),*map(str,sources)],check=True)
subprocess.run(['java','-ea','-cp',str(base),'com.gornyalex.climate.Scenario'],check=True)
