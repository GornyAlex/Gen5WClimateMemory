package com.gornyalex.climate;

import java.util.Arrays;

/** Pure policy, independent of Android. Unknown OEM signals are -1. */
final class Climate {
    // HEV_EV_RDY may be 0xff on DN8. Only explicit valid values are authoritative.
    static boolean fallbackNeeded(int hev){return hev==255 || hev==-1;}
    static int readiness(int hev,int hscan){
        int signal=fallbackNeeded(hev)?hscan:hev;
        return signal==0 || signal==1?signal:-1;
    }
    static boolean parked(boolean awake,int park){return awake && park==1;}
    static boolean allowControl(boolean awake,int park,boolean power){
        return parked(awake,park) && power;
    }
    // Selecting a mode only updates preferences. Only direct actions need powered HVAC.
    static boolean needsPower(String cmd){
        return !("save".equals(cmd)||"pin".equals(cmd)||"undo".equals(cmd)||"units".equals(cmd)
                ||"mode0".equals(cmd)||"mode1".equals(cmd)||"mode2".equals(cmd)||"mode3".equals(cmd));
    }
    // DN8 may not expose EV_RDY. An explicit BCM ignition signal can power the climate
    // panel without proving that the drivetrain is READY. Neither ACC nor P implies IGN.
    static boolean cabinPowered(int hev,int hscan,int ignition){
        return readiness(hev,hscan)==1 || (fallbackNeeded(hev) && ignition==1);
    }
    static final int MONITOR=0, SMART=1, LAST=2, FIXED=3;
    static final String[] MODES={"Monitor","Smart restore","Last settings","Fixed preset"};
    static final int UNIT=0, ON=1, DRIVER=2, PASS=3, AUTO=4, FAN=5, VENT=6,
            AC=7, SYNC=8, SOLO=9, DEFOG=10, PROFILE=11, COUNT=12;
    static final String[] FIELDS={"Units","Power","Driver","Passenger","AUTO","Fan","Airflow",
            "A/C","SYNC","Driver only","Defrost","Profile"};
    final int[] v = new int[COUNT];
    Climate() { Arrays.fill(v,-1); }
    int get(int key){return v[key];}
    String encode() {return Arrays.toString(v);}
    static Climate decode(String value){
        try {
            String[] p=value.substring(1,value.length()-1).split(", ");
            if(p.length!=COUNT)return null;
            Climate s=new Climate();
            for(int i=0;i<COUNT;i++)s.v[i]=Integer.parseInt(p[i]);
            return s.valid()?s:null;
        }catch(RuntimeException e){return null;}
    }

    // Temperatures are in half degrees C or whole degrees F.
    boolean temp(int n){return v[UNIT]==1 ? n>=34&&n<=64 : v[UNIT]==2&&n>=62&&n<=90;}
    boolean valid(){
        if(!temp(v[DRIVER]) || (v[ON]!=0 && v[ON]!=1) || !clear())return false;
        if(v[ON]==0)return true;
        if(v[SYNC]<0 || v[SYNC]>1 || v[SOLO]>1)return false;
        if(v[AUTO]<0 || v[AUTO]>3)return false;
        if(v[AUTO]==0 && (v[FAN]<1 || v[FAN]>8 || v[VENT]<1 || v[VENT]>4))return false;
        return v[SYNC]!=0 || v[SOLO]==1 || temp(v[PASS]);
    }
    boolean clear(){return v[DEFOG]==0 && v[VENT]!=5 && v[VENT]!=10;}
    boolean reset(){return v[ON]==0 && v[UNIT]==2 && v[DRIVER]==72;}
    boolean sameProfile(Climate b){return b!=null && v[PROFILE]==b.v[PROFILE];}
    boolean suspect(Climate old){
        return old!=null && ((reset() && !old.reset()) || (old.v[UNIT]==1 && v[UNIT]==2));
    }
    static boolean shouldRestore(int mode, Climate saved, Climate now){
        if(mode<SMART || mode>FIXED || saved==null || !saved.valid() || !now.valid()
                || !now.sameProfile(saved) || now.v[ON]!=0)return false;
        if(mode==SMART && !(now.reset() && now.suspect(saved)))return false;
        return saved.v[ON]==1 || saved.v[UNIT]!=now.v[UNIT];
    }
    String temperature(int key){
        int n=v[key];
        if(!temp(n))return "—";
        return v[UNIT]==1 ? (n/2)+(n%2==0?"":".5")+"°C" : n+"°F";
    }
    String summary(){
        return (v[ON]==1?"ON":v[ON]==0?"OFF":"?")+"    "+temperature(DRIVER)
            +(v[ON]==1 ? (v[SYNC]==1?"   SYNC":v[SOLO]==1?"   Driver only":"   /   "+temperature(PASS))
            +(v[AUTO]>0?"    AUTO "+v[AUTO]:"    Fan "+v[FAN]) : "");
    }
    String details(){
        return "Airflow "+v[VENT]+"    A/C "+v[AC]+"    Defrost "+v[DEFOG]+"    Profile "+v[PROFILE];
    }
    // Ignore blower, A/C and vent changes made by AUTO. Never store an OFF edge during shutdown.
    String key(){
        int[] a=v.clone();
        if(a[AUTO]>0 || a[ON]==0)a[FAN]=a[AC]=a[VENT]=-1;
        return Arrays.toString(a);
    }
    static final class Session {
        long start=-1, stable=-1, last=-1;
        boolean done, blocked, changed;
        String key="";
        void end(){start=stable=last=-1; done=blocked=changed=false; key="";}
        void accept(long t, Climate state, boolean parked){
            if(last>=0 && t-last>15000)end();
            if(start<0)start=t;
            last=t;
            if(!parked || state.v[DEFOG]==1 || state.v[VENT]==5 || state.v[VENT]==10 || t-start>45000)done=true;
            // During boot the climate service may be up before the profile and DATC.
            // Do not take missing data as an operator change or count it as stable time.
            if(!state.valid() || state.v[PROFILE]<0){
                stable=-1;key="";return;
            }
            String k=state.key();
            if(!key.equals(k)){
                if(stable>=0 && t-stable>=3000 && !done){done=true;changed=true;}
                stable=t; key=k;
            }
        }
        boolean settled(long t){return start>=0 && stable>=0 && t-start>=6000 && t-stable>=3000;}
        boolean learn(long t,Climate now,Climate saved){
            return done && !blocked && settled(t) && t-stable >= (now.v[ON]==0?10000:4500)
                    && now.valid() && !now.suspect(saved) && (saved==null || !now.key().equals(saved.key()));
        }
    }
}
