package com.gornyalex.climate;

import android.app.Service;
import android.content.*;
import android.os.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static com.gornyalex.climate.Climate.*;

public final class MemoryService extends Service implements Restore.Port {
    static final String PREF="memory";
    static volatile String live="Waiting for climate signals", detail="", state="Starting service";
    static volatile String lastAction="";
    static volatile boolean canEdit, canControl, busy, panelOpen;
    static volatile long heartbeat;
    private final Session trip=new Session();
    private SharedPreferences data;
    private Handler worker;
    private Vehicle car;
    private String slot="";
    private volatile boolean stopping;
    private long lastOff;
    private boolean observed;
    private boolean active;
    private final Runnable poll=new Runnable(){public void run(){
        try{tick();}catch(Throwable error){canEdit=false; state="Signal error: "+error.getClass().getSimpleName();}
        heartbeat=SystemClock.elapsedRealtime();
        if(!stopping)worker.postDelayed(this,active || panelOpen?1500:4000);
    }};
    @Override public void onCreate(){
        super.onCreate();
        data=getSharedPreferences(PREF,0);
        car=new Vehicle(this);
        HandlerThread thread=new HandlerThread("climate-memory",android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        worker=new Handler(thread.getLooper());
        worker.post(poll);
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        final String cmd=i==null?null:i.getStringExtra("command");
        if(cmd!=null && !busy){
            busy=true;
            worker.post(new Runnable(){public void run(){
                try{manual(cmd);}catch(Throwable e){note(reason(e));}finally{busy=false;}
            }});
        }
        return START_STICKY;
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onDestroy(){
        stopping=true;canEdit=false;
        worker.removeCallbacksAndMessages(null);worker.getLooper().quit();
        super.onDestroy();
    }
    private void note(String text){
        String stamp=new SimpleDateFormat("MM/dd HH:mm:ss",Locale.US).format(new Date());
        String log=stamp+"   "+text+"\n"+data.getString("history","");
        String[] lines=log.split("\n");
        StringBuilder out=new StringBuilder();
        for(int i=0;i<Math.min(40,lines.length);i++)out.append(lines[i]).append('\n');
        data.edit().putString("history",out.toString()).commit();
        lastAction=text;
    }
    private String reason(Throwable t){
        return t.getClass()==Exception.class ? t.getMessage() : "Unavailable: "+t.getClass().getSimpleName();
    }
    private void select(Climate now){
        slot="p"+now.v[PROFILE]+".";
        if(!slot.equals(data.getString("slot","")))data.edit().putString("slot",slot).commit();
    }
    private Climate load(String name){return Climate.decode(data.getString(slot+name,""));}
    private int mode(){return data.getInt(slot+"mode",MONITOR);}
    private boolean store(Climate now){
        String old=data.getString(slot+"last","");
        SharedPreferences.Editor edit=data.edit().putString(slot+"last",now.encode());
        if(!old.isEmpty() && !old.equals(now.encode()))edit.putString(slot+"previous",old);
        return edit.commit();
    }
    private void manual(String cmd) throws Exception {
        if(stopping || !parked(car.awake(),car.park()))throw new Exception("Park not confirmed");
        final Climate now=needsPower(cmd)?read():car.sample();
        if(!slot.equals("p"+now.v[PROFILE]+"."))throw new Exception("Wait for profile");
        // A preference set in ACC must not consume the next ignition cycle.
        if(active)trip.done=true;
        if("save".equals(cmd) || "pin".equals(cmd)){
            if(!now.valid())throw new Exception("Incomplete signals or front defrost");
            boolean pin="pin".equals(cmd);
            if(!(pin?data.edit().putString(slot+"fixed",now.encode()).commit():store(now)))
                throw new Exception("Save failed");
            trip.blocked=false;
            note((pin?"Preset saved: ":"Saved: ")+now.summary());
        }else if("undo".equals(cmd)){
            Climate previous=load("previous");
            if(previous==null)throw new Exception("No previous snapshot");
            if(!store(previous))throw new Exception("Save failed");
            trip.blocked=true;
            note("Previous snapshot selected. Tap Restore to apply");
        }else if("restore".equals(cmd) || "celsius".equals(cmd)){
            Climate goal=load(mode()==FIXED?"fixed":"last");
            boolean c="celsius".equals(cmd);
            if(!c && goal==null)throw new Exception("No saved snapshot");
            perform(now,goal,c);
        }else if(cmd.startsWith("mode")){
            int n=Integer.parseInt(cmd.substring(4));
            if(n<0||n>=MODES.length)return;
            if(n!=MONITOR && load(n==FIXED?"fixed":"last")==null)
                throw new Exception(n==FIXED?"Save a preset first":"Save a snapshot first");
            if(n!=MONITOR && now.v[PROFILE]<0)throw new Exception("Profile unavailable. Manual mode only");
            if(!data.edit().putInt(slot+"mode",n).commit())throw new Exception("Mode not saved");
            note(MODES[n]+(n==MONITOR?" selected":" saved for next startup"));
        }else if("units".equals(cmd)){
            // Saving a preference does not send a vehicle command.
            boolean on=!data.getBoolean(slot+"units",false);
            data.edit().putBoolean(slot+"units",on).commit();
            note("Prefer Celsius "+(on?"on":"off")+(on && mode()==MONITOR?" • Monitor is read-only":""));
        }
    }
    private void tick(){
        long t=SystemClock.elapsedRealtime();
        boolean screen=car.awake();
        active=screen && car.power();
        int ready=screen?readiness(car.rawHev,car.rawHscan):-1;
        if(!active){
            canControl=false;
            canEdit=false;
            if(!screen || ready==0 || car.ignition==0){
                if(lastOff==0)lastOff=t;
                if(t-lastOff>=3000){trip.end();observed=false;}
            }
            if(!screen || !panelOpen){
                state=screen?"Waiting for ignition":"Screen off";
                live="Paused";detail="";return;
            }
        }else lastOff=0;
        int gear=car.park();
        Climate now=car.sample();
        live=now.summary();
        detail="P "+gear+"    "+car.readyTrace()+"   READY "+ready+"   IGN "+car.ignition+"   DATC "+now.encode();
        select(now);
        canEdit=parked(screen,gear);
        canControl=allowControl(screen,gear,active);
        if(!active){
            state=MODES[mode()]+" • Standby";
            return;
        }
        if(trip.last>=0 && t-trip.last>15000)observed=false;
        trip.accept(t,now,gear==1);

        if(now.v[PROFILE]<0){
            state="Waiting for profile";return;
        }
        if(!now.valid()){
            state=now.clear()?"Incomplete DATC data":"Defrost or missing signal";
            return;
        }
        int mode=mode();
        Climate saved=load(mode==FIXED?"fixed":"last");
        if(!observed && trip.settled(t)){
            observed=true;
            note((now.suspect(saved)?"Possible reset: ":"Start: ")+now.summary()+
                    (trip.changed?" • changed during startup":gear!=1?" • not parked":""));
        }
        if(!trip.done && trip.settled(t)){
            trip.done=true;

            boolean auto=mode!=MONITOR && now.v[PROFILE]>=0;
            boolean preferC=auto && data.getBoolean(slot+"units",false);
            if(auto && shouldRestore(mode,saved,now)){
                if(preferC && saved.v[UNIT]!=1){
                    trip.blocked=true;note("Save a Celsius snapshot first");return;
                }
                perform(now,saved,false);return;
            }
            if(preferC && now.v[UNIT]==2 && now.v[ON]==0){
                perform(now,null,true);return;
            }
        }
        if(mode==SMART || mode==LAST){
            if(trip.learn(t,now,saved) && car.awake() && car.power())store(now);
        }
        state=!trip.done?"Checking startup":trip.blocked?"Memory protected":MODES[mode];
    }
    private void perform(Climate now,Climate goal,boolean onlyC){
        busy=true;trip.done=true;trip.blocked=true;
        state="Checking controls";
        try{
            Restore restore=new Restore(this,now);
            if(onlyC)restore.celsius();else restore.run(goal);
            note(onlyC?"Celsius confirmed":"Verified: "+goal.summary());
            trip.stable=SystemClock.elapsedRealtime();
            trip.blocked=false;
        }catch(Throwable error){
            note("Stopped: "+reason(error));
        }finally{busy=false;}
    }
    @Override public Climate read() throws Exception{
        if(stopping || !car.safe())throw new Exception("Requires climate power and Park");
        return car.sample();
    }
    @Override public void send(int field,int value,int unit) throws Exception{
        if(stopping)throw new Exception("Service stopped");
        state="Restoring "+FIELDS[field];
        car.write(field,value,unit);
    }
    @Override public void waitForReply() throws Exception{Thread.sleep(300);}
}
