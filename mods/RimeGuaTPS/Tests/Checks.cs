// Compile alongside Source/*.cs as a console program. Pass game and Harmony directories.
using System;
using System.Collections.Generic;
using System.Reflection;
using System.Runtime.Loader;
using System.Runtime.CompilerServices;
using Verse;
using R = Verse.AI.ReservationManager.Reservation;
using Index = RimeGuaTPS.Index;
using RimeGuaTPS;

class Checks
{
    static void Main(string[] args)
    {
        AssemblyLoadContext.Default.Resolving += (ctx,n) => {
            foreach (string dir in args) {
                string path=System.IO.Path.GetFullPath(System.IO.Path.Combine(dir,n.Name+".dll"));
                if (System.IO.File.Exists(path)) return ctx.LoadFromAssemblyPath(path);
            }
            return null;
        };
        Timing();
        CompareSpeeds();
        Speed();
        Maps();
        UiCompatibility();
        TailCompatibility();
        Automatic();
        PartialQueries();
        foreach (bool arm in new[]{true,false})
            foreach (bool sliced in new[]{true,false})
                for(int mode=0;mode<3;mode++) Check(arm,sliced,mode);
        Signatures();
        Budget();
        Combat();
    }
    static void Speed() {
        var opts=new Options();
        Require(!opts.keepSpeed && !opts.valuation && !opts.effects,"stock slowdown, optional combat features off");
        var getter=typeof(TimeSlower).GetProperty("ForcedNormalSpeed").GetMethod;
        Require(getter!=null && getter.ReturnType==typeof(bool),"slowdown getter");
        var raid=typeof(RimWorld.IncidentWorker_RaidEnemy).GetMethod("TryExecuteWorker",
            BindingFlags.Instance|BindingFlags.NonPublic|BindingFlags.DeclaredOnly,null,new[]{typeof(RimWorld.IncidentParms)},null);
        Require(raid!=null && raid.ReturnType==typeof(bool),"raid signature");
        var w=new MobileTPS.SpeedWindow();
        var a=new TimeSlower();
        var b=new TimeSlower();
        Require(!w.Cached(a,110,out bool danger),"first read");
        w.Record(110,false);
        Require(w.Cached(a,110,out danger) && !danger,"noncombat retains vanilla");
        w.Raid(a,110);
        Require(w.Cached(a,110,out danger) && danger,"raid overrides old rating");
        Require(w.Cached(a,349,out danger) && danger,"raid window");
        Require(!w.Cached(a,350,out danger),"raid expiry");
        w.Record(350,true);
        Require(w.Cached(a,350,out danger) && danger,"ongoing threat");
        w.Raid(a,351);
        Require(!w.Cached(b,351,out danger) && !danger,"new save");
        Console.WriteLine("PASS speed window, settings defaults, raid and slowdown signatures");
    }
    static void CompareSpeeds() {
        var run=new Trial.Pair();
        run.Reset();
        for(int i=0;i<60;i++) {
            bool off=i<15 || i>=45;
            Require(run.Off==off,"compare order");
            Require(!run.Add(0,0),"pause compare");
            Require(run.Add(1000,off?110:130)==(i==59),"duration");
        }
        Require(run.OffRate==110 && run.OnRate==130 && !run.Off,"compare results");
        Require(run.Describe(180,0,0,false).Contains("无法判断"),"no claim with zero useful hits");
        Require(run.Describe(180,42,5,true).Contains("建索引") &&
            !run.Describe(180,42,5,false).Contains("建索引"),"only report measured time");
        run.Reset();
        Require(run.Off && run.OnRate==0 && run.OffRate==0,"comparison reset");
        for(int t=0;t<60;t++) {
            for(int j=0;j<20;j++) run.Add(50,5);
        }
        Require(run.Describe(180,45,2,true).Contains("开 600 次 / 关 600 次"),"count slow updates per leg");
        run.Reset();
        Require(run.Describe(180,45,2,true).Contains("开 0 次 / 关 0 次"),"no leakage between trials");
        var flags=typeof(Trial).GetField("bypass", BindingFlags.Static|BindingFlags.NonPublic);
        var source=typeof(Trial).GetField("source",BindingFlags.Static|BindingFlags.NonPublic);
        for(int i=0;i<2;i++){
            flags.SetValue(null,true);
            source.SetValue(null,new System.WeakReference<TickManager>(null));
            if(i==0) Trial.Cancel(); else Trial.CheckSession();
            Require(!Trial.Running && !Trial.Bypass,"restore after cancellation or changing game");
        }
        Console.WriteLine("PASS 60s comparison, pause, cancel, inactive session");
    }
    static void TailCompatibility() {
        Require(!new Options().tail,"new tail off");
        var original=HarmonyLib.PatchProcessor.GetOriginalInstructions(MobileTPS.CanReserveMethod());
        Require(MobileTPS.MatchesTail(original),"CanReserve final loop");
        var result=new List<HarmonyLib.CodeInstruction>(MobileTPS.GuardTail(original));
        Require(result.Count==original.Count+4 && result[156]==original[156] &&
            result[161]==original[157] && result[245]==original[241] &&
            result[160].operand.Equals(original[61].operand),"preserve prior checks and success label");
        original[173]=new HarmonyLib.CodeInstruction(System.Reflection.Emit.OpCodes.Nop);
        Require(!MobileTPS.MatchesTail(original) &&
            new List<HarmonyLib.CodeInstruction>(MobileTPS.GuardTail(original)).Count==original.Count,"foreign IL");
        Console.WriteLine("PASS optional CanReserve guard, default off, preserved original and conflict fallback");
    }
    static void UiAfterUpdate() {}
    static void UiAfterUpdateWithGame(Game __instance) {}
    static bool Replacement() => false;
    static void UiCompatibility() {
        const string bar="LazyFridayStudio.UIRethemed.MainBar";
        Require(MobileTPS.UsesGrid(bar) && MobileTPS.UsesGrid(bar.ToLowerInvariant()+"_steam"),"LFS grid");
        Require(!MobileTPS.UsesGrid(null) && !MobileTPS.UsesGrid("LazyFridayStudio.UIRethemed.Core") &&
            !MobileTPS.UsesGrid(bar+".Chinese"),"no false grid");
        Require(new Options().shortcutStyle==0 && MobileTPS.UseIcon(0,true) && !MobileTPS.UseIcon(0,false) &&
            MobileTPS.UseIcon(1,false) && !MobileTPS.UseIcon(2,true),"auto and manual shortcut");
        var icon=typeof(WidgetRow).GetMethod("ButtonIcon",new[]{typeof(UnityEngine.Texture2D),typeof(string),
            typeof(UnityEngine.Color?),typeof(UnityEngine.Color?),typeof(UnityEngine.Color?),typeof(bool),typeof(float)});
        Require(icon!=null && icon.ReturnType==typeof(bool) && typeof(TexButton).GetField("OpenStatsReport")!=null,"grid button");
        HarmonyLib.Patch Callback(string name,string owner) {
            var m=typeof(Checks).GetMethod(name,BindingFlags.Static|BindingFlags.NonPublic);
            return new HarmonyLib.Patch(new HarmonyLib.HarmonyMethod(m),0,owner);
        }
        var architect=Callback(nameof(UiAfterUpdate),"architect");
        var saves=Callback(nameof(UiAfterUpdate),"saves");
        var none=Array.Empty<HarmonyLib.Patch>();
        var both=new[]{architect,saves};
        var replacement=new[]{Callback(nameof(Replacement),"other")};
        var withArg=new[]{Callback(nameof(UiAfterUpdateWithGame),"other")};
        Require(Trial.CanObserve(null) &&
            Trial.CanObserve(new HarmonyLib.Patches(none,both,none,none,none,none,none)),"two UI postfixes");
        Require(!Trial.CanObserve(new HarmonyLib.Patches(replacement,both,none,none,none,none,none)) &&
            !Trial.CanObserve(new HarmonyLib.Patches(none,both,replacement,none,none,none,none)) &&
            !Trial.CanObserve(new HarmonyLib.Patches(none,both,none,both,none,none,none)) &&
            !Trial.CanObserve(new HarmonyLib.Patches(none,both,none,none,none,both,none)) &&
            !Trial.CanObserve(new HarmonyLib.Patches(none,withArg,none,none,none,none,none)) &&
            !Trial.CanObserve(new HarmonyLib.Patches(none,replacement,none,none,none,none,none)),"other hooks guarded");
        Console.WriteLine("PASS Main Bar icon routing, stock text, UI postfix coexistence and update guards");
    }
    static void PartialQueries() {
        var options = new Options();
        Index.Configure(options,true);
        MobileBudget.Reset(options);
        LocalTargetInfo Cell(int x) => new LocalTargetInfo(new IntVec3(x,0,1));
        R Entry(int x) => new R(null,null,1,1,Cell(x),null);
        var list = new List<R>();
        for (int i=0;i<384;i++) list.Add(Entry(i));
        void Probe(int wanted, bool expect) {
            var index = new Index();
            long before=Index.PartialSkips, saved=Index.PrefixEntriesSkipped;
            for (int q=0;q<Index.Delay+1;q++)
                Require(!index.Absent(list,1,Cell(wanted)),"early partial shortcut");
            bool skip=index.Absent(list,1,Cell(wanted));
            Require(skip==expect && Index.PartialSkips==before+(expect?1:0),"partial decision "+wanted);
            Require(Index.PrefixEntriesSkipped==saved+(expect?288:0),"partial skip accounting");
            if (skip) {
                var previous=list[0];
                list[0]=Entry(wanted);
                Require(!index.Absent(list,2,Cell(wanted)),"mutation invalidates partial prefix");
                list[0]=previous;
            }
        }
        Probe(0,false);
        Probe(383,false);
        Probe(2000,true);
        list.Add(Entry(388));
        Probe(2000,false);
        list.RemoveAt(384);
        list[383]=null;
        Probe(2000,false);
        Console.WriteLine("PASS partial prefix, exact tail, null, cap, version change: 288/384 bypassed on negative lookup");
    }
    static void Automatic() {
        var o=new Options();
        Require(o.shortcut && o.enabled && !o.conservative && !o.large,"default quick mode");
        var render=typeof(RimWorld.PlaySettings).GetMethod("DoPlaySettingsGlobalControls",new[]{typeof(WidgetRow),typeof(bool)});
        Require(render!=null && render.ReturnType==typeof(void),"map shortcut");
        Index.Configure(o,true);
        Require(Index.Capacity(191)==64 && Index.Capacity(192)==128 && Index.Capacity(383)==128 &&
            Index.Capacity(384)==256 && Index.Capacity(767)==256 && Index.Capacity(768)==512 &&
            Index.Capacity(100000)==512,"ARM automatic capacity");
        foreach(var manual in new[]{new Options{large=true},new Options{conservative=true}}) {
            Index.Configure(manual,true);
            Require(Index.Capacity(9999)==Index.Words,"manual capacity");
        }
        Index.Configure(o,true);
        var idx=new Index();
        var list=new List<R>();
        LocalTargetInfo cell=new LocalTargetInfo(new IntVec3(1,0,1));
        for(int n=0;n<64;n++)list.Add(new R(null,null,1,1,cell,null));
        for(int stamp=1;stamp<=3;stamp++) {
            for(int i=0;i<40;i++) Require(!idx.Absent(list,stamp,cell),"existing");
        }
        idx.Absent(list,4,cell);
        Require(idx.Resting,"avoid repeated wasted rebuilds");
        long old=Index.Indexed;
        for(int stamp=5;stamp<100;stamp++)idx.Absent(list,stamp,cell);
        Require(Index.Indexed==old && idx.Resting,"churn");
        for(int i=0;i<70;i++)idx.Absent(list,100,cell);
        Require(!idx.Resting && Index.Indexed>old && !idx.Expanded,"stable recovery");
        while(list.Count<384)list.Add(list[0]);
        for(int i=0;i<60;i++)Require(!idx.Absent(list,101,cell),"larger map");
        Require(idx.Expanded,"automatic expansion");
        Require(!new Index().Resting,"independent map");
        Console.WriteLine("PASS map shortcut entry, default, backoff, recovery and expansion");
    }
    static void Maps(){
        Index.Configure(new Options(),true);
        var a=new List<R>(); var b=new List<R>();
        var first=MobileTPS.ForList(a);
        Require(MobileTPS.ForList(a)==first && MobileTPS.ForList(b)!=first && MobileTPS.ForList(a)==first,"map switch");
        Console.WriteLine("PASS isolated per-map lookup");
    }
    static void Combat() {
        for(int i=0;i<100;i++) Require(MobileTPS.AllowParticle(1,32)==(i<32),"limit");
        Require(MobileTPS.AllowParticle(2,32),"reset");
        Require(typeof(RimWorld.StealAIUtility).GetMethod("GetValue",new[]{typeof(Thing)})!=null,"value");
        Require(typeof(RimWorld.StealAIUtility).GetMethod("TotalMarketValueAround",new[]{typeof(List<Pawn>)})!=null,"scan");
        Require(typeof(FleckManager).GetMethod("CreateFleck",new[]{typeof(FleckCreationData)})!=null,"fx");
        Console.WriteLine("PASS particle cap and 3 methods");
    }
    static void Budget() {
        Index.Configure(new Options(),true);
        MobileBudget.Reset(new Options());
        MobileBudget.Begin(1,1,16);
        Require(MobileBudget.limit==384 && MobileBudget.Charge(96)==96 && MobileBudget.Charge(96)==48,"burst");
        MobileBudget.Begin(2,11,16);
        Require(MobileBudget.limit==192 && MobileBudget.used==0,"medium");
        MobileBudget.Begin(3,15,16);
        Require(MobileBudget.Charge(90)==90 && MobileBudget.Charge(96)==6 && MobileBudget.Charge(1)==0,"cap");
        for(int i=0;i<100;i++) MobileBudget.Charge(96);
        Require(MobileBudget.used==96 && MobileBudget.limit==96,"strict ceiling under load");
        MobileBudget.Begin(4,1,16);
        for(int i=0;i<100;i++) MobileBudget.Charge(96);
        Require(MobileBudget.used==960 && MobileBudget.limit==960,"bounded extra work while idle");
        MobileBudget.Begin(5,1,16);
        MobileBudget.FinishBatch(System.Diagnostics.Stopwatch.GetTimestamp()-System.Diagnostics.Stopwatch.Frequency);
        Require(MobileBudget.Charge(96)==0,"elapsed deadline");
        MobileBudget.Begin(6,1,16);
        Require(MobileBudget.Charge(96)==96,"deadline resets per tick");
        MobileBudget.FinishBatch(System.Diagnostics.Stopwatch.GetTimestamp()-System.Diagnostics.Stopwatch.Frequency);
        MobileBudget.Begin(7,1,16);
        Require(MobileBudget.Charge(96)==48,"shrink after an expensive slice");
        MobileBudget.Reset(new Options());
        MobileBudget.Begin(8,1,16);
        Require(MobileBudget.Charge(96)==96,"reset restores full slice");
        var quiet=new Options{conservative=true};
        Index.Configure(quiet,true);
        MobileBudget.Reset(quiet);
        MobileBudget.Begin(4,16,16);
        for(int i=0;i<100;i++) MobileBudget.Charge(48);
        Require(MobileBudget.used==48,"conservative ceiling");
        MobileBudget.Reset(new Options{adaptive=false,burst=false});
        Require(MobileBudget.Take(96)==96,"off");
        Console.WriteLine("PASS mobile budget");
    }
    static void Require(bool ok,string msg) { if(!ok) throw new Exception(msg); }
    static void Timing()
    {
        var s = new Trial.Sample();
        s.Reset();
        s.Add(0,12,0,true,0);
        s.Add(500,12,1,false,60);
        for(int i=1;i<=15;i++) Require(s.Add(500+i*1000,12+60*i,1,false,60),"sample");
        s.Add(16500,912,0,true,0);
        s.Add(200000,912,1,false,60);
        for(int i=1;i<=15;i++) Require(s.Add(200000+i*1000,912+60*i,1,false,60),"resume");
        Require(s.Duration==30000 && s.Ticks==1800,"paused sample");
        Require(!s.Add(216000,1840,2,false,60),"speed change");
        Require(!s.Add(216000,1840,1,false,180),"target changed");
        Require(!s.Add(220000,1840,1,false,60),"long suspension");
        Require(!s.Add(215100,12,1,false,60),"rewind");
        Console.WriteLine("PASS 30s, pause, speed change, suspension, rewind");
    }
    static void Check(bool arm,bool sliced,int mode)
    {
        var settings=new Options{conservative=mode==1,large=mode==2,sliced=sliced};
        Index.Configure(settings,arm);
        Require(Index.Words==(mode==2?256:arm?64:128),"bitset size");
        var v=typeof(List<R>).GetField("_version",BindingFlags.Instance|BindingFlags.NonPublic);
        var l=new List<R>();
        var idx=new Index();
        var rnd=new Random(42);
        var targets=new LocalTargetInfo[1200];
        for(int i=0;i<targets.Length;i++)
            targets[i]=i%2==0 ? new LocalTargetInfo(new IntVec3(i,0,3*i))
                : new LocalTargetInfo((Thing)RuntimeHelpers.GetUninitializedObject(typeof(Thing)));
        R Make(int n)=>new R(null,null,1,1,targets[n],null);
        for(int i=0;i<384;i++) l.Add(Make(i));
        int skipped=0;
        for(int i=0;i<50000;i++){
            if(i==Index.Delay || i%113==0) l[0]=Make(rnd.Next(750));
            if(i%333==0){l.RemoveAt(0);l.Add(Make(rnd.Next(750)));}
            if(i%191==0) l[rnd.Next(l.Count)]=Make(rnd.Next(750));
            var target= i%7==0 ? l[0].Target : targets[rnd.Next(targets.Length)];
            long start=Index.Indexed;
            bool skip=idx.Absent(l,(int)v.GetValue(l),target);
            Require(Index.Indexed-start<=Index.Batch,"batch limit");
            if(!skip) continue;
            for(int j=0;j<l.Count;j++) Require(l[j].Target!=target,"skipped a present target");
            skipped++;
        }
        Require(skipped>0,"no skips");
        l.Add(null);
        for(int i=0;i<70;i++) Require(!idx.Absent(l,(int)v.GetValue(l),targets[999]),"null reservation");
        Console.WriteLine($"PASS arm={arm} batch={Index.Batch} mode={mode} skips={skipped}/50000");
    }
    static void Signatures()
    {
        Type manager=typeof(Verse.AI.ReservationManager);
        Type t=typeof(LocalTargetInfo),p=typeof(Pawn),l=typeof(Verse.ReservationLayerDef),f=typeof(RimWorld.Faction);
        void Match(string name,Type result,params Type[] args)
        {
            var m=manager.GetMethod(name, BindingFlags.Instance|BindingFlags.Public|BindingFlags.NonPublic|BindingFlags.DeclaredOnly,null,args,null);
            Require(m!=null && !m.IsGenericMethod && m.ReturnType==result,name);
            if(name=="TryGetReserver") Require(m.GetParameters()[2].IsOut,"out pawn");
        }
        Match("IsReserved",typeof(bool),t);
        Match("IsAlreadyReserved",typeof(bool),p,t,l,typeof(int));
        Match("ReservedBy",typeof(bool),t,p,typeof(Verse.AI.Job));
        Match("IsReservedAndRespected",typeof(bool),t,f);
        Match("TryGetReserver",typeof(bool),t,f,p.MakeByRefType());
        Match("FirstRespectedReserver",p,t,p,l);
        Match("OnlyReservationsForJobDef",typeof(bool),t,typeof(JobDef),typeof(bool));
        Require(typeof(Game).GetMethod("UpdatePlay",Type.EmptyTypes)!=null,"Game.UpdatePlay");
        Console.WriteLine("PASS 7 reservation signatures and sampler entry");
    }
}
