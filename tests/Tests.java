package com.gornyalex.climate;
import static com.gornyalex.climate.Climate.*;
public final class Tests implements Restore.Port {
    Climate live;
    boolean refuse,drive,drop,interrupt;
    int writes,checks;
    void check(boolean test){if(!test)throw new AssertionError("Check "+checks);checks++;}
    Climate state(String s){return Climate.decode(s);}
    static final String RESET="[2, 0, 72, 72, 0, 0, 0, 0, 1, 0, 0, 1]";
    static final String SNAP="[1, 1, 43, 46, 0, 3, 2, 1, 0, 0, 0, 1]";
    public Climate read()throws Exception{
        if(drive)throw new Exception("park");
        return state(live.encode());
    }
    public void waitForReply(){}
    public void send(int f,int v,int unit){
        writes++;
        if(refuse)return;
        if(f==UNIT){live.v[DRIVER]=live.v[PASS]=44;}
        if(f==ON){live.v[FAN]=1;live.v[VENT]=1;}
        if(f==AUTO && v>0)v=live.v[AUTO]%3+1;
        live.v[f]=v;
        if(interrupt)drive=true;
    }
    void blocked(Climate s){
        boolean stopped=false;
        try{new Restore(this,state(live.encode())).run(s);}catch(Exception e){stopped=true;}
        check(stopped);
    }
    void test()throws Exception{
        check(readiness(255,1)==1);
        check(readiness(255,0)==0);
        check(readiness(255,255)==-1);
        check(readiness(-1,1)==1);
        check(readiness(0,1)==0);
        check(readiness(1,-1)==1);
        check(readiness(2,1)==-1);
        check(parked(true,1) && !parked(true,255));
        check(allowControl(true,1,cabinPowered(255,1,-1)));
        check(!allowControl(true,1,cabinPowered(255,-1,-1)));
        check(!allowControl(true,0,true));
        check(!allowControl(false,1,true));
        check(!needsPower("units") && !needsPower("save") && !needsPower("mode0"));
        check(needsPower("celsius") && needsPower("restore"));
        for(int i=0;i<4;i++)check(!needsPower("mode"+i));
        check(needsPower("other"));
        check(cabinPowered(255,0,1));
        check(!cabinPowered(255,0,0));
        check(!cabinPowered(255,0,-1));
        check(!cabinPowered(0,1,1));
        check(cabinPowered(255,1,-1));
        check(!cabinPowered(255,-1,255));
        Climate saved=state(SNAP), reset=state(RESET);
        check(saved!=null && reset!=null);
        check(state("[,]")==null && state("")==null);
        check(shouldRestore(SMART,saved,reset));
        check(!shouldRestore(MONITOR,saved,reset));
        check(!shouldRestore(SMART,saved,saved));
        Climate off=state(SNAP);off.v[ON]=0;
        check(!shouldRestore(SMART,saved,off));
        check(shouldRestore(FIXED,saved,off));
        check(shouldRestore(LAST,saved,off));
        check(!shouldRestore(LAST,off,saved));
        Climate other=state(RESET);other.v[PROFILE]=2;
        check(!shouldRestore(LAST,saved,other));
        other.v[PROFILE]=1;other.v[DEFOG]=1;
        check(!shouldRestore(LAST,saved,other));
        other.v[DEFOG]=-1;check(!other.valid());
        check(saved.temperature(DRIVER).equals("21.5°C"));
        Session session=new Session();
        session.accept(0,reset,true);session.accept(3000,reset,true);
        check(!session.settled(3000));session.accept(6000,reset,true);
        check(session.settled(6000));session.done=true;
        check(!session.learn(14000,reset,saved));
        session.accept(15000,off,true);
        check(!session.learn(18000,off,saved));check(session.learn(26000,off,saved));
        session.accept(50000,reset,true);check(!session.done);
        session.accept(51000,reset,false);check(session.done);
        live=state(RESET);
        new Restore(this,read()).run(saved);check(live.encode().equals(SNAP));
        int before=writes;
        new Restore(this,read()).run(saved);check(writes==before);
        live=state(RESET);refuse=true;blocked(saved);check(writes==before+1);
        refuse=false;drive=true;before=writes;blocked(saved);check(writes==before);
        drive=false;interrupt=true;blocked(saved);check(writes==before+1);
        drive=false;interrupt=false;
        live=state(RESET);Climate auto=state(SNAP);auto.v[AUTO]=3;
        new Restore(this,read()).run(auto);
        check(live.v[AUTO]==3 && live.v[FAN]==1);
        live=state(SNAP);before=writes;blocked(off);check(writes==before);
        System.out.println("Policy and simulated HVAC checks: "+checks+" passed");
    }
    public static void main(String[] args)throws Exception{new Tests().test();}
}
