/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */


package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.apd.query.*;
import com.shatteredpixel.shatteredpixeldungeon.apd.query.research.*;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.UimsdScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.*;
import com.watabou.noosa.Game;
import java.io.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Native front end for four read-only research capabilities and their common evidence browser. */
public final class WndUimsdResearch {
    private WndUimsdResearch(){}
    private static final Map<Catalog,ResearchPins> sessionPins=Collections.synchronizedMap(new WeakHashMap<>());
    private static void tell(String title,String message){ShatteredPixelDungeon.scene().addToFront(new WndUimsdText(title,message,false));}
    private static void menu(UimsdModel m,String title,String note,List<WndUimsdList.Entry> entries,List<Runnable> actions,Runnable restore){
        Catalog catalog=m.catalog();Query query=m.query();
        Runnable checkedRestore=()->{if(m.catalog()==catalog && m.query().equals(query))restore.run();else tell(title,"The query or history changed. Open Research lab again for current results.");};
        ShatteredPixelDungeon.scene().addToFront(WndUimsdList.menu(catalog.synthetic ? "Demo data: "+title:title,note,entries,(i,checked)->{
            if(m.catalog()==catalog && m.query().equals(query))actions.get(i).run();else tell(title,"The query or history changed. Open Research lab again.");
        }).restoreWith(checkedRestore));
    }
    private static void add(List<WndUimsdList.Entry> entries,List<Runnable> actions,String label,String detail,Runnable action){entries.add(WndUimsdList.Entry.item(label,detail));actions.add(action);}
    public static void show(UimsdModel m){
        if(m.catalog()==null){tell("Research lab","History isn't ready yet.");return;}
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        add(entries,actions,"Run DNA","Combat, healing, equipment and exploration rates, and two runs side by side.",()->runs(m,r->chooseRun(m,r,"Run DNA",row->document(m,ResearchDocument.dna(r,RunDna.build(r,row))))));
        add(entries,actions,"Compare Run DNA","Pick run A and run B. You can open both runs behind every difference.",()->runs(m,r->chooseRun(m,r,"Run A",a->chooseRun(m,r,"Run B",b->document(m,ResearchDocument.dnaComparison(r,RunDna.build(r,a),RunDna.build(r,b)))))));
        add(entries,actions,ComparableProgressEntry.TITLE,"Use group A as your earlier runs and B as your recent ones, pick a number, and see exactly which runs count.",()->progressMenu(m));
        add(entries,actions,"Luck laboratory","Compare the loot and enemies a run got with your other finished random-seed runs. It doesn't change scores.",()->runs(m,r->chooseRun(m,r,"Luck laboratory",row->presentLuck(m,r,row))));
        add(entries,actions,"Automatic discoveries","Finds win-rate differences that have enough matching runs, then shows the runs behind them.",()->runs(m,r->work(m,"Automatic discoveries",()->ResearchDocument.discoveries(Discoveries.build(r)),d->document(m,d))));
        add(entries,actions,"Statistical investigation lab","Save two filtered groups, A and B, pick a number, and compare them with the runs behind it.",()->studyMenu(m));
        add(entries,actions,"Saved experiments","Saved questions and groups. Results recalculate from your latest history.",()->savedExperiments(m));
        add(entries,actions,"Damage after equipping","Pick a time you equipped something and how many turns after, then see the damage dealt and where it came from.",()->equipmentWindows(m));
        add(entries,actions,"Healing after damage","Pick a hit you took and see exactly how much HP you healed in the turns after.",()->damageRecoveryWindows(m));
        menu(m,"Research lab","These tools read recorded history. Unknowns stay unknown. Demo results are made up and always labeled as demo data.",entries,actions,()->show(m));
    }
    //the Home front door's "Was I unlucky?" and "Am I getting better?"
    public static void luckLab(UimsdModel m){if(m.catalog()==null){tell("Luck laboratory","History isn't ready yet.");return;}runs(m,r->chooseRun(m,r,"Luck laboratory",row->presentLuck(m,r,row)));}
    public static void progress(UimsdModel m){if(m.catalog()==null){tell(ComparableProgressEntry.TITLE,"History isn't ready yet.");return;}progressMenu(m);}
    public static boolean canEquipmentWindow(QueryResult r){return r!=null && !r.isGrouped() && EventDatasets.EQUIPMENT.equals(r.def.id);}
    public static void equipmentWindows(UimsdModel m){
        if(!EventDatasets.EQUIPMENT.equals(m.query().dataset)){
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            add(entries,actions,"Open Equipment","Set your equipment and run filters there, then pick Damage after equipping. Filters from other tables don't carry over.",()->UimsdScene.showResearchEvidence(m,Query.of(EventDatasets.EQUIPMENT).withScope(m.query().scope).withShowInternal(m.query().showInternal)));
            menu(m,"Damage after equipping","This starts with one time you equipped something.",entries,actions,()->equipmentWindows(m));return;
        }
        Catalog cat=m.catalog();Query query=m.query();String rules=m.currentRuleset();
        work(m,"Recorded equipment",()->ResearchData.select(cat,query,rules),r->{
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            int n=0;for(Row row:ResearchData.distinct(r)){
                if(n++>=80)break;
                add(entries,actions,ResearchData.label(r,row,"equip.item")+" / turn "+ResearchData.label(r,row,"equip.start"),"Occurrence "+row.id,()->equipmentWindow(m,r,row));
            }
            if(entries.isEmpty())entries.add(WndUimsdList.Entry.warning("No recorded equipment matches. Older runs may not have recorded equipping."));
            menu(m,"Choose when you equipped it","The first 80 matches, in the current sort order. Narrow the table filters to find another. Only real equips are listed.",entries,actions,()->equipmentWindows(m));
        });
    }
    public static void equipmentWindow(UimsdModel m,QueryResult anchors,Row anchor){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        for(int turns:new int[]{1,5,10,20,50})add(entries,actions,"Next "+turns+(turns==1?" turn":" turns"),"From the turn after you equip it, through "+turns+(turns==1?" turn":" turns")+" later. Includes damage your shields absorbed.",()->{
            Catalog cat=m.catalog();String rules=m.currentRuleset();work(m,"Damage after equipping",()->EquipmentWindow.answer(cat,anchors,anchor,turns,rules),d->document(m,d));
        });
        menu(m,"Damage after equipping","Choose the time window. This shows damage after you equipped it, not whether the gear caused it.",entries,actions,()->equipmentWindow(m,anchors,anchor));
    }
    public static boolean canDamageRecoveryWindow(QueryResult r,Row row){
        return r!=null && row!=null && !r.isGrouped() && EventDatasets.DAMAGE.equals(r.def.id)
                && ResearchData.exact(r,row,"damage.targetKind")
                && Objects.equals(ResearchData.number(r,row,"damage.targetKind"),(long)com.shatteredpixel.shatteredpixeldungeon.apd.stats.CombatEvents.KIND_HERO);
    }
    public static void damageRecoveryWindows(UimsdModel m){
        if(!EventDatasets.DAMAGE.equals(m.query().dataset)){
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            add(entries,actions,"Open Damage","Set your damage and run filters there, then pick Healing after damage. Filters from other tables don't carry over.",()->UimsdScene.showResearchEvidence(m,Query.of(EventDatasets.DAMAGE).withScope(m.query().scope).withShowInternal(m.query().showInternal)));
            menu(m,"Healing after damage","This starts with one hit you took.",entries,actions,()->damageRecoveryWindows(m));return;
        }
        Catalog cat=m.catalog();Query query=m.query();String rules=m.currentRuleset();
        Query heroQuery=query.addFilter(Filter.num("damage.targetKind",Op.EQ,com.shatteredpixel.shatteredpixeldungeon.apd.stats.CombatEvents.KIND_HERO));
        work(m,"Recorded hero damage",()->ResearchData.select(cat,heroQuery,rules),r->{
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            int n=0;for(Row row:ResearchData.distinct(r)){
                if(n++>=80)break;
                add(entries,actions,ResearchData.label(r,row,"damage.source")+" / turn "+ResearchData.label(r,row,"damage.turn"),"Occurrence "+row.id,()->damageRecoveryWindow(m,r,row));
            }
            if(entries.isEmpty())entries.add(WndUimsdList.Entry.warning("No recorded hits on you match. Older runs may not have recorded damage."));
            menu(m,"Choose a hit you took","The first 80 matches, in the current sort order. Narrow the Damage filters to find another. Only real hits are listed.",entries,actions,()->damageRecoveryWindows(m));
        });
    }
    public static void damageRecoveryWindow(UimsdModel m,QueryResult anchors,Row anchor){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        for(int turns:new int[]{1,5,10,20,50})add(entries,actions,"Next "+turns+(turns==1?" turn":" turns"),"From the turn after the hit, through "+turns+(turns==1?" turn":" turns")+" later. Counts HP healed, not shielding.",()->{
            Catalog cat=m.catalog();String rules=m.currentRuleset();work(m,"Healing after damage",()->DamageRecoveryWindow.answer(cat,anchors,anchor,turns,rules),d->document(m,d));
        });
        menu(m,"Healing after damage","Pick the time window. This shows healing after the damage, not that the damage caused it.",entries,actions,()->damageRecoveryWindow(m,anchors,anchor));
    }

    private static final class Loading extends Window {
        private final Runnable restore;
        Loading(String title,Runnable restore){this.restore=restore;RenderedTextBlock t=PixelScene.renderTextBlock(title+"\nAnalyzing recorded history... Close to cancel.",7);int w=WndUimsdList.windowWidth();t.maxWidth(w-8);t.setPos(4,4);add(t);resize(w,(int)t.bottom()+4);}
        @Override public Runnable restoreOnSceneReset(){return restore;}
    }
    private static <T> void work(UimsdModel m,String title,Callable<T> compute,Consumer<T> done){
        workSnapshot(m,title,compute,done,m.catalog(),m.query());
    }
    private static <T> void workSnapshot(UimsdModel m,String title,Callable<T> compute,Consumer<T> done,Catalog catalog,Query query){
        if(m.catalog()!=catalog || !m.query().equals(query)){tell(title,"The query or history changed. Reopen the analysis.");return;}
        Loading loading=new Loading(title,()->workSnapshot(m,title,compute,done,catalog,query));ShatteredPixelDungeon.scene().addToFront(loading);
        Thread worker=new Thread(()->{T value=null;Throwable failure=null;try{value=compute.call();}catch(Throwable e){failure=e;}
            final T result=value;final Throwable error=failure;
            Game.runOnRenderThread(()->{if(!loading.alive)return;loading.hide();
                if(m.catalog()!=catalog || !m.query().equals(query)){tell(title,"History or the selected query changed. Open the lab again to use the current data.");return;}
                if(error!=null || result==null){tell(title,error==null ? "This analysis can't use the current filters.":"The analysis couldn't finish: "+error.getMessage());return;}
                done.accept(result);
            });},"UIMSD-research");worker.setDaemon(true);worker.start();
    }
    private static void runs(UimsdModel m,Consumer<QueryResult> done){
        if(!Datasets.RUNS.equals(m.query().dataset)){
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            add(entries,actions,"Open Runs","Set your run filters there, then open Research lab.",()->UimsdScene.showResearchEvidence(m,Query.of(Datasets.RUNS).withScope(m.query().scope).withShowInternal(m.query().showInternal)));
            menu(m,"Run analyses","Run DNA, luck and discoveries use the Runs table. Group comparisons can use other tables too.",entries,actions,()->runs(m,done));return;
        }
        Catalog cat=m.catalog();Query q=m.query();String rules=m.currentRuleset();work(m,"Preparing run analysis",()->ResearchData.select(cat,q,rules),done);
    }
    public static void dnaRun(UimsdModel m,Row row){runs(m,r->{RunDna.Profile p=RunDna.build(r,row);if(p==null)tell("Run DNA","This run isn't in the current results anymore.");else document(m,ResearchDocument.dna(r,p));});}
    public static void luckRun(UimsdModel m,Row row){runs(m,r->presentLuck(m,r,row));}
    private static void presentLuck(UimsdModel m,QueryResult r,Row row){
        RunLuck.Result l=RunLuck.build(r,row);
        if(l==null){tell("Luck laboratory","This run isn't in the current results anymore.");return;}
        if(!r.query.showInternal && row.finished){
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            add(entries,actions,"Show generation details for finished runs","Shows hidden information for these results, finished runs only. Your saves and history don't change.",()->{
                UimsdScene.showResearchEvidence(m,r.query.withShowInternal(true).withScope(r.query.scope.withFinishedOnly(true)));luckRun(m,row);
            });
            menu(m,"Luck laboratory","Dungeon generation details are hidden. You can turn them on for finished runs. Runs still going stay hidden.",entries,actions,()->presentLuck(m,r,row));return;
        }
        document(m,ResearchDocument.luck(r,l));
    }
    private static void chooseRun(UimsdModel m,QueryResult r,String title,Consumer<Row> picked){chooseRows(m,title,new ResearchDocument.Evidence("Matching runs",r,ResearchData.distinct(r)),0,picked);}
    private static void chooseRows(UimsdModel m,String title,ResearchDocument.Evidence evidence,int page,Consumer<Row> picked){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();int start=page*80,end=Math.min(start+80,evidence.rows.size());
        for(int i=start;i<end;i++){final Row row=evidence.rows.get(i);String label=Datasets.RUNS.equals(evidence.source.def.id) ? ResearchData.label(evidence.source,row,"run.heroClass")+" / "+ResearchData.label(evidence.source,row,"result.outcome")+" / floor "+ResearchData.label(evidence.source,row,"result.deepest"):evidence.source.def.title;
            add(entries,actions,label,"Record "+row.id,()->picked.accept(row));}
        if(page>0)add(entries,actions,"Previous records","",()->chooseRows(m,title,evidence,page-1,picked));
        if(end<evidence.rows.size())add(entries,actions,"Next records","",()->chooseRows(m,title,evidence,page+1,picked));
        menu(m,title,evidence.rows.size()+(evidence.rows.size()==1?" source record. Showing ":" source records. Showing ")+(evidence.rows.isEmpty()?0:start+1)+"-"+end+". "+(m.catalog().synthetic?"DEMO DATA: made up.":"Recorded history."),entries,actions,()->chooseRows(m,title,evidence,page,picked));
    }
    private static void document(UimsdModel m,ResearchDocument d){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        if(d.cards.isEmpty())entries.add(WndUimsdList.Entry.warning(d.notes.isEmpty() ? "No result for this query.":d.notes.get(d.notes.size()-1)));
        for(ResearchDocument.Card c:d.cards)add(entries,actions,c.label,c.value,()->inspect(m,d,c));
        add(entries,actions,"Export this analysis","Text, Markdown, HTML or CSV. Includes definitions, what was left out and a short list of the records behind it.",()->export(m,d));
        menu(m,d.title,(m.catalog().synthetic?"DEMO DATA (made up).\n":"")+String.join("\n\n",d.notes),entries,actions,()->document(m,d));
    }
    private static void export(UimsdModel m,ResearchDocument d){
        Catalog catalog=m.catalog();Query query=m.query();boolean synthetic=catalog.synthetic;
        WndUimsdReport.show(m,d.title,()->{
            if(m.catalog()!=catalog || !m.query().equals(query))throw new IllegalStateException("The query or history changed. Reopen the analysis before exporting.");
            return d.report(System.currentTimeMillis(),Game.version,synthetic);
        });
    }
    private static void inspect(UimsdModel m,ResearchDocument d,ResearchDocument.Card c){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        for(ResearchDocument.Evidence evidence:c.evidence)add(entries,actions,evidence.label,"Look at the "+evidence.rows.size()+" records behind this.",()->chooseRows(m,evidence.label,evidence,0,row->openRow(m,evidence,row)));
        if(!c.evidence.isEmpty()){
            ResearchDocument.Evidence e=c.evidence.get(0);
            if(e.rows.size()==1 && Datasets.RUNS.equals(e.source.def.id)){
                Row row=e.rows.get(0);
                for(String id:new String[]{EventDatasets.ATTACKS,EventDatasets.DAMAGE,EventDatasets.HEALS,EventDatasets.FLOORS,EventDatasets.EQUIPMENT}){
                    Dataset dataset=m.catalog().dataset(id);if(dataset==null || m.catalog().view(id)==null || row.runId.isEmpty())continue;
                    String key=EventDatasets.prefixOf(id)+".run";if(dataset.def.column(key)==null)continue;
                    add(entries,actions,"Recorded "+dataset.def.title,"Browse what happened in this run around this number. Some rows may cover more than the number counts.",()->
                            UimsdScene.showResearchEvidence(m,Query.of(id).withScope(e.source.query.scope).withShowInternal(e.source.query.showInternal).addFilter(Filter.text(key,Op.GROUP_TEXT,row.runId))));
                }
            }
        }
        add(entries,actions,"Back to analysis","",()->document(m,d));
        menu(m,c.label,c.value+"\n\n"+c.detail,entries,actions,()->inspect(m,d,c));
    }
    private static void openRow(UimsdModel m,ResearchDocument.Evidence evidence,Row row){
        UimsdScene.showResearchEvidence(m,evidence.source.query);
        QueryResult result=m.result();if(result==null || result.isGrouped())return;
        int index=result.rows.indexOf(row);
        if(index<0){tell("Evidence","This record changed or isn't in the current results. Reopen the analysis.");return;}
        ResultTable table=ResultTable.build(result,index/50,50);WndUimsdRow.show(m,table.lines.get(index%50));
    }
    private static ResearchPins pins(UimsdModel m)throws IOException{
        if(m.root()!=null)return ResearchPins.load(ResearchPins.file(m.root()));
        ResearchPins pins=sessionPins.get(m.catalog());return pins==null ? new ResearchPins(null,null):pins;
    }
    private static void pin(UimsdModel m,boolean first){
        try{ResearchPins p=pins(m).with(first,m.query(),m.currentRuleset());
            if(m.root()!=null)p.store(ResearchPins.file(m.root()));else sessionPins.put(m.catalog(),p);
            tell("Population "+(first?"A":"B"),"Saved the matching rows before grouping, with your current filters, rules and hidden-information setting. "+(m.root()==null?"This session has no history folder, so this pin only lasts until you close the game.":"The query is saved. Its numbers are worked out again from your history when you compare."));
        }catch(Exception e){tell("Couldn't save the group",e.getMessage());}
    }
    public static void studyMenu(UimsdModel m){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        add(entries,actions,"Save these results as group A","Saves this table, its filters, rules and hidden-information setting, before any grouping or pages.",()->pin(m,true));
        add(entries,actions,"Save these results as group B","Change the table filters first to set up the second group.",()->pin(m,false));
        add(entries,actions,"Compare groups A and B","Pick a number or the win rate. Missing and uncertain values are left out.",()->pickMeasure(m));
        add(entries,actions,"Save named experiment","Save a question, both groups and a number. New runs that match get added when history reloads.",()->pickMeasure(m,true));
        add(entries,actions,"Saved experiments","Reopen results, look at the groups, rename or delete one.",()->savedExperiments(m));
        add(entries,actions,"Open group A","Reopen the exact results you saved.",()->openPin(m,true));
        add(entries,actions,"Open group B","Reopen the exact results you saved.",()->openPin(m,false));
        menu(m,"Statistical investigation lab","Save group A, change your table filters, then save group B. These are separate from saved views and never change your run history.",entries,actions,()->studyMenu(m));
    }
    private static void progressMenu(UimsdModel m){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        add(entries,actions,"Save this as the earlier group (A)","Saves these filters, rules and hidden-information setting as group A.",()->pin(m,true));
        add(entries,actions,"Save this as the recent group (B)","Saves these filters, rules and hidden-information setting as group B.",()->pin(m,false));
        add(entries,actions,"Compare earlier A with recent B","Pick a number to compare. Results are recent minus earlier, and show nothing unless the rules and dates can be compared.",()->pickProgressMeasure(m));
        add(entries,actions,"Open earlier group A","Reopen the exact results you saved.",()->openPin(m,true));
        add(entries,actions,"Open recent group B","Reopen the exact results you saved.",()->openPin(m,false));
        menu(m,ComparableProgressEntry.TITLE,"This uses the same groups A and B as the investigation lab. Saving here replaces that group, never your run history. A difference doesn't prove one thing causes the other.",entries,actions,()->progressMenu(m));
    }
    private static void pickProgressMeasure(UimsdModel m){
        try{
            ResearchPins p=pins(m);
            if(p.a==null || p.b==null){tell(ComparableProgressEntry.TITLE,"Save both earlier A and recent B first.");return;}
            if(!Datasets.RUNS.equals(p.a.dataset) || !Datasets.RUNS.equals(p.b.dataset)){tell(ComparableProgressEntry.TITLE,"Both saved groups must come from the Runs table. No conditions from other tables were ignored.");return;}
            Dataset data=m.catalog().dataset(Datasets.RUNS);
            if(data==null){tell(ComparableProgressEntry.TITLE,"The Runs table isn't available in this version.");return;}
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            add(entries,actions,"Win rate (%)","Finished runs with exact outcomes. Ascensions count as wins.",()->progress(m,p,PopulationStudy.WIN_RATE));
            for(ColumnDef column:data.def.columns())if(column.type==ColumnDef.Type.NUM && (!column.isInternal() || p.a.showInternal && p.b.showInternal && m.query().showInternal))
                add(entries,actions,column.label,column.description,()->progress(m,p,column.id));
            menu(m,"Number to compare","Recent B minus earlier A. Only exact values count. Unknown or uncertain rows still show up so you can check them, and they never count as zero.",entries,actions,()->pickProgressMeasure(m));
        }catch(IOException e){tell(ComparableProgressEntry.TITLE,e.getMessage());}
    }
    private static void progress(UimsdModel m,ResearchPins p,String measure){
        Catalog cat=m.catalog();String rules=m.currentRuleset();boolean hidden=m.query().showInternal;
        work(m,ComparableProgressEntry.TITLE,()->ComparableProgressEntry.open(cat,p,rules,hidden,measure).document(),d->document(m,d));
    }

    private static void openPin(UimsdModel m,boolean first){try{ResearchPins p=pins(m);Query q=first?p.a:p.b;if(q==null)tell("Population","Save this group first.");else UimsdScene.showResearchEvidence(m,q);}catch(IOException e){tell("Population",e.getMessage());}}
    private static void pickMeasure(UimsdModel m){
        pickMeasure(m,false);
    }
    private static void pickMeasure(UimsdModel m,boolean saving){
        try{ResearchPins p=pins(m);if(p.a==null || p.b==null || !p.a.dataset.equals(p.b.dataset)){tell("Compare groups","Save both groups from the same table first.");return;}
            Dataset data=m.catalog().dataset(p.a.dataset);if(data==null){tell("Compare groups","The table they came from isn't available anymore.");return;}
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            if(Datasets.RUNS.equals(data.def.id))add(entries,actions,"Win rate (%)","Finished runs with exactly recorded outcomes. Ascensions count as wins.",()->{if(saving)saveExperiment(m,p,PopulationStudy.WIN_RATE);else compare(m,p,PopulationStudy.WIN_RATE);});
            for(ColumnDef column:data.def.columns())if(column.type==ColumnDef.Type.NUM && (!column.isInternal() || p.a.showInternal && p.b.showInternal))add(entries,actions,column.label,column.description,()->{if(saving)saveExperiment(m,p,column.id);else compare(m,p,column.id);});
            menu(m,"Number to compare","Only exact recorded values count. Check both lists of counted rows and what was left out.",entries,actions,()->pickMeasure(m,saving));
        }catch(IOException e){tell("Compare groups",e.getMessage());}
    }
    private static void compare(UimsdModel m,ResearchPins p,String measure){
        Catalog cat=m.catalog();String rules=m.currentRuleset();work(m,"Comparing groups",()->{
            QueryResult a=ResearchData.select(cat,p.a,rules),b=ResearchData.select(cat,p.b,rules);
            PopulationStudy.Comparison c=PopulationStudy.compare(PopulationStudy.sample(a,measure),PopulationStudy.sample(b,measure));
            return c==null ? null:ResearchDocument.study(a,b,c);
        },d->document(m,d));
    }

    private static File experimentFile(UimsdModel m)throws IOException{
        if(m.root()==null)throw new IOException("No local history folder is available. Open your recorded history before saving experiments. A temporary session isn't saved.");
        return SavedExperiments.file(m.root());
    }
    private static void saveExperiment(UimsdModel m,ResearchPins p,String measure){
        try{experimentFile(m);}catch(IOException e){tell("Saved experiments",e.getMessage());return;}
        Catalog cat=m.catalog();Query query=m.query();
        ShatteredPixelDungeon.scene().addToFront(new WndUimsdTextInput("Experiment question","Use a short question as its name (up to 60 characters). Both groups and this number are saved. Results are worked out again when you open it.","",SavedViews.MAX_NAME,false,"Save","Cancel",(positive,text)->{
            if(!positive)return;
            if(m.catalog()!=cat || !m.query().equals(query)){tell("Saved experiments","Your history or hidden-information setting changed. Reopen the lab before saving.");return;}
            try{SavedExperiments.Experiment e=SavedExperiments.create(experimentFile(m),text,text,p.a,p.b,measure,m.currentRuleset(),System.currentTimeMillis());experimentMenu(m,e.id);}
            catch(IOException error){tell("Saved experiments",error.getMessage());}
        }));
    }
    public static void savedExperiments(UimsdModel m){
        try{
            List<SavedExperiments.Experiment> saved=SavedExperiments.load(experimentFile(m));
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            for(SavedExperiments.Experiment e:saved)add(entries,actions,e.name,e.a.dataset+" / "+e.measure,()->experimentMenu(m,e.id));
            if(saved.isEmpty())entries.add(WndUimsdList.Entry.warning("No saved experiments yet. Save groups A and B in Statistical investigation lab, then choose Save named experiment."));
            menu(m,"Saved experiments","These are saved apart from your table views and history. Results recalculate each time, including new runs. Demo questions stay with the demo history.",entries,actions,()->savedExperiments(m));
        }catch(IOException e){tell("Saved experiments",e.getMessage());}
    }
    private static SavedExperiments.Experiment experiment(UimsdModel m,String id)throws IOException{
        for(SavedExperiments.Experiment e:SavedExperiments.load(experimentFile(m)))if(e.id.equals(id))return e;
        throw new IOException("This experiment no longer exists. Reopen Saved experiments.");
    }
    private static void experimentMenu(UimsdModel m,String id){
        try{
            SavedExperiments.Experiment e=experiment(m,id);
            List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
            add(entries,actions,"View current results","Work out both groups again from your current history: sizes, what's left out, rule differences and uncertainty.",()->{
                Catalog cat=m.catalog();String rules=m.currentRuleset();boolean hidden=m.query().showInternal;
                work(m,e.name,()->ExperimentReport.build(e,e.evaluate(cat,rules,hidden)),d->document(m,d));
            });
            add(entries,actions,"Open group A","All of its saved filters.",()->openExperimentPopulation(m,e.a));
            add(entries,actions,"Open group B","All of its saved filters.",()->openExperimentPopulation(m,e.b));
            add(entries,actions,"Rename experiment","Changes the name only.",()->renameExperiment(m,e));
            add(entries,actions,"Delete experiment","Asks first. Only this experiment is removed.",()->deleteExperiment(m,e));
            menu(m,e.name,"Question: "+e.question+"\nMetric: "+e.measure+"\nCreated: "+new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date(e.createdAtMillis))+"\nNew matching runs join when history reloads. Results show a link, not a proven cause.",entries,actions,()->experimentMenu(m,id));
        }catch(IOException e){tell("Saved experiments",e.getMessage());}
    }
    private static void openExperimentPopulation(UimsdModel m,Query q){
        if(q.showInternal&&!m.query().showInternal){tell("Population","This group uses hidden information. Turn that on in table Options first.");return;}
        if(ResearchData.select(m.catalog(),q,m.currentRuleset())==null){tell("Population","This version can't open the saved group.");return;}
        UimsdScene.showResearchEvidence(m,q);
    }
    private static void renameExperiment(UimsdModel m,SavedExperiments.Experiment e){
        Catalog cat=m.catalog();Query q=m.query();
        ShatteredPixelDungeon.scene().addToFront(new WndUimsdTextInput("Rename experiment","The original question and both groups are kept.",e.name,SavedViews.MAX_NAME,false,"Rename","Cancel",(positive,text)->{
            if(!positive)return;if(m.catalog()!=cat || !m.query().equals(q)){tell("Saved experiments","Your history or hidden-information setting changed. Reopen the lab.");return;}
            try{SavedExperiments.rename(experimentFile(m),e.id,text);experimentMenu(m,e.id);}catch(IOException error){tell("Saved experiments",error.getMessage());}
        }));
    }
    private static void deleteExperiment(UimsdModel m,SavedExperiments.Experiment e){
        List<WndUimsdList.Entry> entries=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        add(entries,actions,"Delete this experiment","Your run history, saved views and other experiments stay.",()->{try{SavedExperiments.delete(experimentFile(m),e.id);savedExperiments(m);}catch(IOException error){tell("Saved experiments",error.getMessage());}});
        add(entries,actions,"Keep experiment","",()->experimentMenu(m,e.id));
        menu(m,"Delete "+e.name+"?","Only this saved experiment will be deleted.",entries,actions,()->deleteExperiment(m,e));
    }
}
