package com.shatteredpixel.shatteredpixeldungeon.apd.qol;

import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import java.util.Locale;

/** Informational only. Never advances actors or samples RNG. */
public final class DotForecast {
    public final String label;
    public final String next;
    public final String remaining;
    public final String duration;
    public final String spent;
    public final String caveat;

    private DotForecast(String name,String next,String remaining,String duration,String spent,String caveat){
        this.label=name;this.next=next;this.remaining=remaining;this.duration=duration;this.spent=spent;this.caveat=caveat;
    }

    public static DotForecast of(Buff buff) {
        if (buff == null || !(buff instanceof Buff.DOTbuff))return null;
        String next="unknown",rem="not predictable",duration="variable";
        String caveat="Other buffs, resistances, immunities and shielding can change how much HP you lose.";
        if (buff instanceof Poison) {
            Poison p=(Poison)buff;
            duration=approx(p.apdRemaining());
            next=p.apdNextInput()+" before target defense";
            rem=p.totalIncomingDMG()+" before target defense (current conditions)";
        } else if (buff instanceof Corrosion) {
            Corrosion c=(Corrosion)buff;
            duration=approx(c.apdRemaining());
            next=c.apdNextRaw()+" before defenses, rising each turn";
            rem=c.totalIncomingDMG()+" before target defense (if unchanged)";
        } else if (buff instanceof Ooze) {
            Ooze o=(Ooze)buff;
            duration=approx(o.apdRemaining());
            next=o.apdNextRaw()+" before defenses (water washes Ooze off)";
            rem=o.totalIncomingDMG()+" before target defense (if unchanged)";
        } else if (buff instanceof Burning) {
            Burning fire=(Burning)buff;
            int max=fire.apdRandomMaximum();
            int ticks=Math.max(0,(int)Math.ceil(fire.apdRemaining()));
            int first=fire.apdNextRaw();
            duration=approx(fire.apdRemaining());
            next=first>0 ? first+" before defenses (already rolled)" : "1-"+max+" before defenses (random)";
            double estimated=(first>0?first:(max+1)/2d)+Math.max(0,ticks-1)*(max+1)/2d;
            rem="~"+Math.round(estimated)+" before defenses expected over "+ticks+(ticks==1?" turn":" turns");
            caveat="Future turns are random, and water or immunity can end it early. This is a guess.";
        } else if (buff instanceof Bleeding) {
            Bleeding bleed=(Bleeding)buff;
            next=bleed.apdNextRaw()+" before defenses (current strength)";
            rem="~"+bleed.totalIncomingDMG()+" before target defense";
            duration="fades by a random amount, with no set end";
            caveat="Bleeding weakens by a random amount each turn, so the total and when it ends are estimates.";
        } else {
            rem="not recorded precisely";
        }
        Char target=buff.target;
        if (target != null && target.isImmune(buff.getClass())) {
            caveat="The target is immune right now. That can change.";
        }
        String spent="So far: "+buff.apdDotRaw()+" damage, "+
                buff.apdDotShield()+" absorbed by shields, "+buff.apdDotHp()+" HP lost";
        float ready=buff.visualcooldown();
        String when="Next damage in: "+(Float.isFinite(ready)?approx(Math.max(0,ready)):"unknown");
        return new DotForecast(buff.name(),next,rem,duration+" | "+when,spent,caveat);
    }

    static String approx(float f){
        if(!Float.isFinite(f)||f<0)return "unknown";
        String v=String.format(Locale.ROOT,"%.1f",f);
        return "~"+v+("1.0".equals(v)?" turn":" turns");
    }
    public String details(){
        return label+"\nNext: "+next+"\nRemaining: "+remaining+"\nDuration: "+duration+
                "\n"+spent+"\n"+caveat;
    }
}
