package com.gornyalex.climate;

import android.content.*;
import android.os.*;
import java.lang.reflect.*;
import static com.gornyalex.climate.Climate.*;

/** Only typed OEM interfaces. No raw transaction numbers or CAN writes. See legal/. */
final class Vehicle {
    private final Context context;
    Vehicle(Context c){context=c;}

    static final class Api {
        final String name, type;
        IBinder binder;
        Object proxy;
        Class<?> iface;
        Api(String n,String t){name=n;type=t;}
        Object call(String method,int... values) throws Exception {
            if(proxy==null || !binder.isBinderAlive()){
                proxy=null;
                binder=(IBinder)Class.forName("android.os.ServiceManager")
                        .getMethod("getService",String.class).invoke(null,name);
                if(binder==null)throw new IllegalStateException(name+" unavailable");
                ClassLoader loader=Vehicle.class.getClassLoader();
                try{iface=Class.forName(type,false,loader);}
                catch(ClassNotFoundException e){
                    if(!name.equals("tm_hscan_service"))throw e;
                    loader=new dalvik.system.PathClassLoader("/system/framework/com.hkmc.ext.hcan.jar",loader);
                    iface=Class.forName(type,false,loader);
                }
                proxy=Class.forName(type+"$Stub",true,loader).getMethod("asInterface",IBinder.class).invoke(null,binder);
            }
            Class<?>[] types=new Class<?>[values.length];
            Object[] args=new Object[values.length];
            for(int i=0;i<values.length;i++){types[i]=int.class;args[i]=values[i];}
            return iface.getMethod(method,types).invoke(proxy,args);
        }
        int read(String method,int... args){
            try{
                Object n=call(method,args);
                if(n instanceof Boolean)return (Boolean)n?1:0;
                return ((Number)n).intValue();
            }catch(Exception e){return -1;}
        }
    }
    final Api datc=new Api("com.hkmc.micom.datc","com.hkmc.datc.IDATCService");
    final Api sys=new Api("com.hkmc.micom.system","com.hkmc.micom.ISystemService");
    final Api hev=new Api("com.hkmc.micom.hev","com.hkmc.hev.IHEVService");
    final Api profile=new Api("com.hkmc.userprofile","com.hkmc.userprofile.IUserProfileService");
    final Api hscan=new Api("tm_hscan_service","com.hkmc.telematics.hscan.tm_interface.ITM_HSCANService");
    final Api bcm=new Api("com.hkmc.micom.bcm","com.hkmc.bcm.IBCMService");
    int rawHev=-1,rawHscan=-1,ignition=-1;
    boolean power(){
        ready();
        ignition=-1;
        if(fallbackNeeded(rawHev)){
            try{ignition=bcm.read("getIGNStatus");}
            catch(LinkageError unavailable){ignition=-1;}
        }
        return cabinPowered(rawHev,rawHscan,ignition);
    }
    String readyTrace(){
        return "HEV "+rawHev+"   HSCAN "+(fallbackNeeded(rawHev)?String.valueOf(rawHscan):"—");
    }
    int readyFlag=44;
    boolean resolved;
    int ready(){
        if(!resolved){
            try{readyFlag=Class.forName("com.hkmc.hev.HEVManager$HEVFlag").getField("EV_RDY").getInt(null);}
            catch(Exception ignored){}
            resolved=true;
        }
        rawHev=hev.read("getHEVStatus",readyFlag);
        rawHscan=-1;
        if(fallbackNeeded(rawHev)){
            try{rawHscan=hscan.read("getEvRdy");}
            catch(LinkageError unavailable){rawHscan=-1;}
        }
        return readiness(rawHev,rawHscan);
    }
    int park(){return sys.read("getGearPStatus");}
    boolean awake(){return ((PowerManager)context.getSystemService(Context.POWER_SERVICE)).isScreenOn();}
    boolean safe(){return allowControl(awake(),park(),power());}
    private float status(int id){
        try{
            float f=((Number)datc.call("getVRClimateStatus",id)).floatValue();
            if(f>=0 && f<255)return f;
        }catch(Exception ignored){}
        return -1;
    }
    private int flag(int id){
        float f=status(id);
        return f==1?1:f==0||f==2?0:-1;
    }
    Climate sample(){
        Climate s=new Climate();
        int[] a=s.v;
        a[PROFILE]=profile.read("getUserId");
        if(a[PROFILE]==255)a[PROFILE]=-1;
        a[UNIT]=(int)status(13);
        float power=status(12);
        a[ON]=power==1?1:power==0||power==2?0:-1;
        a[DEFOG]=flag(10);
        a[AUTO]=(int)status(8);
        a[AC]=flag(9);
        a[SYNC]=flag(22);
        a[SOLO]=datc.read("getDriverOnlyValue");
        a[VENT]=(int)status(6);
        int fan=(int)status(5);
        a[FAN]=fan>=2&&fan<=9?fan-1:fan==0||fan==1?0:-1;
        float driver=status(2);
        a[DRIVER]=Math.round(driver*(a[UNIT]==1?2:1));
        if(a[SYNC]==1)a[PASS]=a[DRIVER];
        else if(a[SOLO]!=1){
            int p=(int)status(a[UNIT]==1?29:31);
            if(a[UNIT]==1 && p>=6 && p<=36)a[PASS]=p+28;
            if(a[UNIT]==2)a[PASS]=p>=6&&p<=34?p+56:p;
        }
        return s;
    }
    // Adapted from Jacob Pantuso's ccNC GeneralStock / GeneralSection (MIT).
    private Class<?> units;
    private int stockUnit() throws Exception {
        if(units==null){
            final String pkg="com.android.generalsettings";
            final Context base=context.createPackageContext(pkg,Context.CONTEXT_INCLUDE_CODE|Context.CONTEXT_IGNORE_SECURITY);
            if((base.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM)==0)
                throw new SecurityException("Not system settings");
            ClassLoader loader=base.getClassLoader();
            Class<?> app=loader.loadClass(pkg+".GeneralSettingsApp");
            Field singleton=app.getDeclaredField("dx");
            singleton.setAccessible(true);
            if(singleton.get(null)==null){
                Object instance=app.newInstance();
                Method attach=ContextWrapper.class.getDeclaredMethod("attachBaseContext",Context.class);
                attach.setAccessible(true);
                attach.invoke(instance,new ContextWrapper(base){
                    @Override public Context getApplicationContext(){return base;}
                });
                singleton.set(null,instance);
            }
            units=loader.loadClass(pkg+".util.i");
        }
        Method gd=units.getDeclaredMethod("gd"), get=units.getDeclaredMethod("getTemperatureUnit");
        gd.setAccessible(true); get.setAccessible(true);
        return ((Number)get.invoke(null)).intValue()+(((Number)gd.invoke(null)).intValue()>0?1:0);
    }
    void changeUnit(int target) throws Exception{
        if((target!=1 && target!=2) || stockUnit()!=3-target || status(13)!=3-target || !safe())
            throw new Exception("Unit readings disagree or unavailable");
        Method set=units.getDeclaredMethod("setTemperatureUnit",int.class);
        set.setAccessible(true);
        set.invoke(null,target);
    }
    void write(int field,int value,int unit) throws Exception {
        if(!safe())throw new Exception("Need climate power and Park");
        if(field==UNIT){changeUnit(value);return;}
        int id,raw=value;
        switch(field){
            case ON: id=5;raw=2;break; // Wake with minimum blower, never command OFF.
            case AUTO:id=8;raw=value==0?0:1;break;
            case DRIVER:case PASS:
                id=(unit==1?28:30)+(field==PASS?1:0);
                raw=value-(unit==1?28:56);break;
            case SYNC:id=22;raw=value==1?2:1;break;
            case AC:id=9;break;
            case FAN:id=5;raw=value+1;break;
            case VENT:id=6;break;
            case SOLO:id=24;break;
            default:throw new IllegalArgumentException();
        }
        Object result=datc.call("setFrontClimateControl",id,raw);
        if(Boolean.FALSE.equals(result))throw new Exception("Control refused");
    }
}
