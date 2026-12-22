package com.gornyalex.climate;

import static com.gornyalex.climate.Climate.*;

/** Single bounded pass. Verify each control on the vehicle before proceeding. */
final class Restore {
    interface Port {
        Climate read() throws Exception;
        void send(int field,int value,int unit) throws Exception;
        void waitForReply() throws Exception;
    }
    private final Port port;
    private Climate current;
    private final Climate original;
    Restore(Port p,Climate live){port=p; current=original=live;}
    private void guard(Climate s) throws Exception {
        if(!s.clear() || !s.sameProfile(original))throw new Exception("Defrost, profile or signal changed");
    }
    private void apply(int field,int target) throws Exception {
        if(current.v[field]==target)return;
        if(current.v[field]<0 && field!=ON)throw new Exception(FIELDS[field]+" unavailable");
        Climate check=port.read();
        guard(check);
        if(!current.key().equals(check.key()))throw new Exception("Panel changed. Stopped");
        port.send(field,target,current.v[UNIT]);
        for(int i=0;i<(field==UNIT?15:8);i++){
            port.waitForReply();
            Climate next=port.read();
            guard(next);
            if(field!=UNIT && next.v[UNIT]!=current.v[UNIT])throw new Exception("Unit changed");
            if(field!=ON && next.v[ON]!=current.v[ON])throw new Exception("Power changed");
            if(next.v[field]==target || (field==AUTO && target>0 && next.v[AUTO]>0
                    && next.v[AUTO]<=3 && next.v[AUTO]!=current.v[AUTO])){
                current=next;return;
            }
        }
        throw new Exception(FIELDS[field]+" not confirmed");
    }
    void celsius() throws Exception {guard(current);apply(UNIT,1);}
    void run(Climate target) throws Exception{
        guard(current);
        if(!target.valid() || !current.valid() || !current.sameProfile(target))throw new Exception("Check profile or signals");
        if(target.v[ON]==0 && current.v[ON]==1)throw new Exception("Active HVAC protected");
        apply(UNIT,target.v[UNIT]);
        if(target.v[ON]==0)return;
        apply(ON,1);
        if(target.v[AUTO]==0 && current.v[AUTO]>0)apply(AUTO,0);
        if(target.v[SOLO]==0 && current.v[SOLO]==1)apply(SOLO,0);
        if(target.v[SYNC]==0 && current.v[SYNC]==1)apply(SYNC,0);
        apply(DRIVER,target.v[DRIVER]);
        if(target.v[SYNC]==0 && target.v[SOLO]!=1)apply(PASS,target.v[PASS]);
        if(target.v[SYNC]==1)apply(SYNC,1);
        if(target.v[SOLO]==1)apply(SOLO,1);
        if(target.v[AUTO]>0){
            for(int i=0;i<3 && current.v[AUTO]!=target.v[AUTO];i++)apply(AUTO,target.v[AUTO]);
        }else{
            apply(FAN,target.v[FAN]);
            apply(VENT,target.v[VENT]);
            if(target.v[AC]==1)apply(AC,1); // Keep active dehumidification when uncertain.
        }
        port.waitForReply();
        Climate result=port.read();
        guard(result);
        for(int field:new int[]{UNIT,ON,DRIVER,PASS,AUTO,FAN,VENT,AC,SYNC,SOLO}){
            if(target.v[field]<0 || (target.v[AUTO]>0 && (field==FAN||field==VENT||field==AC))
                    || (field==PASS && (target.v[SYNC]==1 || target.v[SOLO]==1)))continue;
            if(field==AC && target.v[field]==0 && result.v[field]==1)throw new Exception("A/C kept on for visibility");
            if(result.v[field]!=target.v[field])throw new Exception(FIELDS[field]+" differs after restore");
        }
    }
}
