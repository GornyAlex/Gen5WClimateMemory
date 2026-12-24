package com.gornyalex.climate;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static com.gornyalex.climate.Climate.*;

public final class Panel extends Activity {
    static final int BG=0xff101418, CARD=0xff20272e, TEXT=0xfff6f3ea, MUTED=0xffb2bec7,
            GOLD=0xfff0ba83, DARK=0xff31251e, GREEN=0xff9cdac4;
    private float scale;
    private SharedPreferences data;
    private TextView live,saved,pinned,signals,feedback,status,history,heading,units;
    private final TextView[] modes=new TextView[MODES.length];
    private final HashMap<TextView,String> buttons=new HashMap<TextView,String>();
    private final Handler handler=new Handler();
    private LinearLayout body;
    private ScrollView journal;
    private int px(int a){return Math.round(scale*a);}
    private GradientDrawable surface(int color){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(px(14));return bg;
    }
    private LinearLayout row(LinearLayout parent,boolean horizontal,int height){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(horizontal?0:1);
        parent.addView(panel,-1,px(height));return panel;
    }
    private TextView label(LinearLayout parent,String s,int size,int color,int height){
        TextView t=new TextView(this);
        t.setText(s);t.setTextSize(0,px(size));t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(false);
        if(parent.getOrientation()==0)parent.addView(t,new LinearLayout.LayoutParams(0,-1,1));
        else parent.addView(t,-1,px(height));
        return t;
    }
    private TextView button(LinearLayout parent, String title,final String cmd){
        TextView b=label(parent,title,22,TEXT,64);
        b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(surface(CARD));
        LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)b.getLayoutParams();
        params.setMargins(px(5),px(4),px(5),px(4));
        b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            if(cmd.equals("close")){finish();return;}
            if(cmd.equals("history")){
                boolean show=journal.getVisibility()!=View.VISIBLE;
                journal.setVisibility(show?View.VISIBLE:View.GONE);body.setVisibility(show?View.GONE:View.VISIBLE);
                ((TextView)v).setText(show?"Controls":"History");return;
            }
            if(cmd.equals("restore")||cmd.equals("undo")||cmd.equals("celsius")||cmd.equals("pin")||cmd.equals("save")
                || (cmd.startsWith("mode")&&!cmd.equals("mode0"))){
                new AlertDialog.Builder(Panel.this).setTitle(((TextView)v).getText())
                    .setMessage(cmd.startsWith("mode")?"Save for the next startup? The car must be in Park with climate power. This selection does not change the current settings.":
                    cmd.equals("undo")?"Swap the two latest snapshots? The car will not change.":
                    cmd.equals("celsius")?"Switch the vehicle to Celsius?":
                    cmd.equals("restore")?"Apply the saved settings now? Check the climate panel after each change.":
                    "Replace the saved values with the current climate settings?")
                    .setPositiveButton("Confirm",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){send(cmd);}})
                    .setNegativeButton("Cancel",null).show();
            }else send(cmd);
        }});
        if(!cmd.equals("history")&&!cmd.equals("close"))buttons.put(b,cmd);
        return b;
    }
    private void send(String cmd){
        startService(new Intent(this,MemoryService.class).putExtra("command",cmd));
    }
    private LinearLayout card(LinearLayout p){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1);
        params.setMargins(px(5),0,px(5),0);
        box.setPadding(px(22),px(8),px(16),px(8));box.setBackground(surface(CARD));p.addView(box,params);return box;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        data=getSharedPreferences(MemoryService.PREF,0);
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        scale=Math.min(dm.widthPixels/1536f,dm.heightPixels/720f);
        LinearLayout root=new LinearLayout(this);
        root.setBackgroundColor(BG);root.setOrientation(1);
        root.setPadding(px(36),px(12),px(36),px(8));
        LinearLayout top=row(root,true,70);
        label(top,"Climate Memory",31,GOLD,0).setTypeface(Typeface.DEFAULT_BOLD);
        status=label(top,"",20,GREEN,0);
        button(top,"History","history");button(top,"Close","close");
        journal=new ScrollView(this);journal.setVisibility(View.GONE);root.addView(journal,-1,px(530));
        history=new TextView(this);history.setTextSize(0,px(24));history.setTextColor(TEXT);history.setLineSpacing(px(9),1);
        journal.addView(history);
        body=row(root,false,532);
        LinearLayout cards=row(body,true,128);
        LinearLayout a=card(cards),c=card(cards);
        label(a,"CURRENT HVAC",18,GOLD,40);live=label(a,"",29,TEXT,64);
        heading=label(c,"SAVED",18,GOLD,35);saved=label(c,"",27,TEXT,43);
        pinned=label(c,"",18,MUTED,32);
        signals=label(body,"",19,MUTED,45);
        LinearLayout tools=row(body,true,74);
        button(tools,"Save snapshot","save");button(tools,"Restore","restore");
        button(tools,"Previous","undo");button(tools,"Set Celsius","celsius");button(tools,"Save preset","pin");
        label(body,"STARTUP BEHAVIOR     /     Active climate and front defrost are protected",18,GOLD,52);
        LinearLayout options=row(body,true,74);
        for(int i=0;i<modes.length;i++)modes[i]=button(options,MODES[i],"mode"+i);
        units=button(options,"Prefer °C","units");
        feedback=label(body,"",23,GREEN,63);
        label(body,"0.1.2 beta    •    Park before use. Monitor never writes automatically. Use History for diagnostics.",19,MUTED,42);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);scroll.addView(root);setContentView(scroll);
        startService(new Intent(this,MemoryService.class));
    }
    private void highlight(TextView t,boolean selected){
        int color=selected?GOLD:CARD;
        if(!Integer.valueOf(color).equals(t.getTag())){
            t.setTag(color);t.setBackground(surface(color));t.setTextColor(selected?DARK:TEXT);
        }
    }
    private String summary(String slot){
        Climate s=Climate.decode(data.getString(slot,""));
        return s==null?"None":s.summary();
    }
    private final Runnable update=new Runnable(){public void run(){
        String slot=data.getString("slot","");int m=data.getInt(slot+"mode",0);
        if(m<0 || m>=MODES.length)m=MONITOR;
        boolean ok=MemoryService.canEdit && !MemoryService.busy &&
                SystemClock.elapsedRealtime()-MemoryService.heartbeat<6500;
        for(TextView b:buttons.keySet()){
            boolean enable=ok && (MemoryService.canControl || !needsPower(buttons.get(b)));
            b.setEnabled(enable);b.setAlpha(enable?1f:.44f);
        }
        status.setText(MemoryService.state);live.setText(MemoryService.live);
        signals.setText(MemoryService.detail);
        heading.setText(m==FIXED?"FIXED PRESET":"LAST SNAPSHOT");
        saved.setText(summary(slot+(m==FIXED?"fixed":"last")));
        pinned.setText(m==FIXED?"Last: "+summary(slot+"last"):"Preset: "+summary(slot+"fixed"));
        for(int i=0;i<modes.length;i++)highlight(modes[i],m==i);
        boolean prefer=data.getBoolean(slot+"units",false);
        units.setText(prefer?"Prefer °C  •  On":"Prefer °C  •  Off");highlight(units,prefer);
        String log=data.getString("history","No events recorded");
        if(!log.equals(history.getText().toString()))history.setText(log);
        feedback.setText(MemoryService.busy?"Checking vehicle response…":!ok?"Waiting for Park signal. Check P above.":
                !MemoryService.canControl?MODES[m]+"  •  "+(MemoryService.lastAction.isEmpty()?"Settings available. Restore needs ignition or READY.":MemoryService.lastAction):
                MemoryService.lastAction.isEmpty()?"Start with Save snapshot, then test Restore before enabling automation.":MemoryService.lastAction);
        handler.postDelayed(this,800);
    }};
    @Override protected void onResume(){super.onResume();MemoryService.panelOpen=true;handler.post(update);}
    @Override protected void onPause(){MemoryService.panelOpen=false;handler.removeCallbacks(update);super.onPause();}
}
