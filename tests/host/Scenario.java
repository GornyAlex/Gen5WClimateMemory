package com.gornyalex.climate;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.TextView;
import android.os.Handler;
import static mock.Car.*;

/** Exercises production UI callbacks, persistence, power gating and restore with simulated OEM services. */
public final class Scenario {
    static Panel panel;
    static MemoryService service;
    static int checks;
    static void expect(boolean ok,String desc){
        if(!ok)throw new AssertionError(desc+" | "+MemoryService.detail+" | "+MemoryService.lastAction+" | "+writes);
        checks++;
    }
    static void tick(int n){for(int i=0;i<n;i++)Handler.tick();}
    static TextView button(String name){
        for(TextView v:TextView.views)if(v.listener!=null && v.label.equals(name))return v;
        throw new AssertionError("Button missing: "+name);
    }
    static void tap(String name){
        TextView b=button(name);
        expect(b.enabled,name+" disabled");
        b.listener.onClick(b);
        if(AlertDialog.pending!=null){
            AlertDialog.pending.onClick(null,1);AlertDialog.pending=null;
        }
        tick(1);
    }
    static void start(){
        service=new MemoryService();Context.service=service;service.onCreate();
        TextView.views.clear();
        panel=new Panel();panel.onCreate(null);panel.onResume();tick(2);
    }
    static void end(){
        panel.onPause();service.onDestroy();MemoryService.lastAction="";
    }
    static void reset(){
        u=2;driver=72;on=0;auto=0;solo=0;sync=1;fan=0;vent=0;
    }
    static void powerDown(){
        ign=hscan=0;screen=false;tick(5);
    }
    static int mode(){return Context.prefs.getInt("p1.mode",0);}
    public static void main(String[] args){
        start();
        String captured="[1, 1, 41, -1, 1, 1, 3, 0, 0, 1, 0, 1]";
        expect(MemoryService.detail.contains(captured),"Photo DATC mismatch");
        tap("Save snapshot");tap("Save preset");tap("Prefer °C  •  Off");
        expect(captured.equals(Context.prefs.getString("p1.last","")),"Snapshot persisted");
        expect(Context.prefs.getBoolean("p1.units",false),"Celsius preference");
        expect(!button("Restore").enabled && !button("Set Celsius").enabled,"No power, no writes");
        tap("Smart restore");
        expect(mode()==1,"Smart persisted");
        tap("Last settings");expect(mode()==2,"Last settings persisted");
        tap("Fixed preset");expect(mode()==3,"Fixed preset persisted");
        tap("Monitor");tap("Smart restore");
        expect(writes.isEmpty(),"Saving a mode must not change climate");
        end();start();
        expect(mode()==1,"Mode survived restart");
        expect(button("Smart restore").getTag().equals(Panel.GOLD),"Selected mode visible");
        p=0;tick(1);expect(!button("Smart restore").enabled,"Not in Park");
        p=1;tick(1);panel.onPause();
        reset();tick(9);expect(writes.isEmpty(),"Accessory only");
        ign=1;profile=-1;defog=-1;tick(6);
        expect(writes.isEmpty(),"No commands with incomplete startup data");
        profile=1;defog=0;tick(1);
        expect(writes.isEmpty(),"Wait for stable signals");
        tick(9);
        expect(driver==20.5f && u==1 && on==1 && auto==1 && solo==1,"Background recovery from 72F");
        expect(MemoryService.lastAction.startsWith("Verified"),"Final readback confirmed");
        System.out.println("Simulated 72F OFF to 20.5C Driver only AUTO 1: "+writes);
        int count=writes.size();
        tick(10);expect(count==writes.size(),"Repeated restore");
        powerDown();reset();p=0;screen=true;ign=1;tick(10);p=1;tick(8);
        expect(count==writes.size(),"No action after leaving P");
        powerDown();reset();defog=1;screen=true;ign=1;tick(9);
        expect(count==writes.size(),"Defrost protected");
        powerDown();defog=0;reset();on=1;auto=1;screen=true;ign=1;tick(9);
        expect(count==writes.size(),"Active HVAC protected");
        powerDown();reset();profile=2;screen=true;ign=1;tick(9);
        expect(count==writes.size(),"Other driver protected");
        powerDown();reset();profile=1;screen=true;hscan=1;tick(9);
        expect(count<writes.size() && driver==20.5f,"Standard READY recovery");
        powerDown();screen=true;ign=1;tick(7);
        expect(MemoryService.canControl,"BCM ignition enables controls in P");
        int unchanged=writes.size();
        powerDown();screen=true;ign=0;tick(7);
        expect(!MemoryService.canControl && writes.size()==unchanged,"ACC is not ignition");
        end();
        System.out.println("Production code with Android and vehicle doubles: "+checks+" passed");
    }
}
