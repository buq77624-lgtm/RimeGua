using System;
using System.Collections.Generic;
using System.Reflection;
using System.Runtime.CompilerServices;
using System.Runtime.InteropServices;
using HarmonyLib;
using RimWorld;
using Verse;
using Verse.AI;
using R = Verse.AI.ReservationManager.Reservation;

[assembly: AssemblyVersion("2.0.4.0")]

namespace RimeGuaTPS
{
    public sealed class Options : ModSettings
    {
        // Preserve settings written by 1.0.x.
        public bool shortcut=true, keepSpeed=false, effects, lightFx, valuation;
        public int shortcutStyle;
        public bool tail;
        public bool adaptive = true, burst = true;
        public bool enabled = true, conservative, large, sliced = true, extended, verify;
        public override void ExposeData()
        {
            Scribe_Values.Look(ref shortcut,"showQuickControls",true);
            Scribe_Values.Look(ref tail,"canReserveTail",false);
            Scribe_Values.Look(ref shortcutStyle,"quickControlStyle",0);
            if(shortcutStyle<0 || shortcutStyle>2) shortcutStyle=0;
            Scribe_Values.Look(ref keepSpeed,"keepCombatSpeed",false);
            Scribe_Values.Look(ref effects,"effects",false);
            Scribe_Values.Look(ref lightFx,"lightFx",false);
            Scribe_Values.Look(ref valuation,"valuation",false);
            Scribe_Values.Look(ref adaptive, "adaptive", true);
            Scribe_Values.Look(ref burst, "burst", true);
            Scribe_Values.Look(ref enabled, "enabled", true);
            Scribe_Values.Look(ref conservative, "conservative", false);
            Scribe_Values.Look(ref large, "large", false);
            Scribe_Values.Look(ref sliced, "sliced", true);
            Scribe_Values.Look(ref extended, "extended", false);
            Scribe_Values.Look(ref verify, "verify", false);
        }
    }

    public sealed partial class MobileTPS : Mod
    {
        const string Owner = "rimegua.mobile.tps";
        const int CoreCount = 4;
        static ConditionalWeakTable<List<R>,Index> cache = new ConditionalWeakTable<List<R>,Index>();
        static readonly ConditionalWeakTable<List<R>,Index>.CreateValueCallback factory = Create;
        static AccessTools.FieldRef<List<R>,int> version;
        static int thread;
        static bool ready, loadedExtended;
        static Options prefs;
        static string state = "等待加载";
        static long checks, shortcuts, small, verified;
        static int lastSize;
        internal static long Skips => shortcuts;
        // Cache only a weak reference to the most recently queried list. The
        // associated Index contains numbers only, never pawns or maps.
        static readonly System.WeakReference<List<R>> recent = new System.WeakReference<List<R>>(null);
        static Index recentIndex;
        internal static Index ForList(List<R> list)
        {
            if (recentIndex != null && recent.TryGetTarget(out var previous) && ReferenceEquals(previous,list))
                return recentIndex;
            var next = cache.GetValue(list,factory);
            recent.SetTarget(list);
            return recentIndex=next;
        }
        static readonly string[] titles = {
            "检查物品或地点是否占用", "检查当前任务", "检查指定小人的任务", "检查阵营占用",
            "查找占用者", "小人互相避让", "核对工作类型", "预约末轮检查"
        };
        static readonly MethodInfo[] targets = new MethodInfo[titles.Length];
        static readonly bool[] active = new bool[titles.Length];
        static readonly string[] reason = new string[titles.Length];
        static readonly long[] hits = new long[titles.Length];

        public MobileTPS(ModContentPack content) : base(content)
        {
            current=this;
            prefs = GetSettings<Options>();
            Apply();
            LongEventHandler.ExecuteWhenFinished(Install);
        }

        static void Install()
        {
            try {
                foreach (var mod in LoadedModManager.RunningModsListForReading)
                    if ((mod.Name ?? "").Replace(" ", "").IndexOf("RimTurbo", StringComparison.OrdinalIgnoreCase)>=0 ||
                        (mod.PackageId ?? "").IndexOf("rimturbo", StringComparison.OrdinalIgnoreCase)>=0) {
                        state = "已启用 RimTurbo，TPS+ 不会同时运行。";
                        Log.Message("[RimeGuaTPS] RimTurbo detected, inactive"); return;
                    }
                thread = Environment.CurrentManagedThreadId;
                version = AccessTools.FieldRefAccess<List<R>,int>("_version");
                var probe = new List<R>();
                int before = version(probe);
                probe.Add(null);
                if (before == version(probe)) { state="当前运行时不支持"; return; }
                var h = new Harmony(Owner);
                InstallShortcut(h);
                InstallSpeed(h);
                InstallCombat(h);
                loadedExtended = prefs.extended;
                Type t = typeof(LocalTargetInfo), p = typeof(Pawn), f = typeof(Faction), l = typeof(ReservationLayerDef);
                Hook(h, 0, "IsReserved", nameof(Occupied), typeof(bool), t);
                Hook(h, 1, "IsAlreadyReserved", nameof(Already), typeof(bool), p,t,l,typeof(int));
                Hook(h, 2, "ReservedBy", nameof(ForJob), typeof(bool), t,p,typeof(Job));
                Hook(h, 3, "IsReservedAndRespected", nameof(ForFaction), typeof(bool), t,f);
                if (loadedExtended) {
                    Hook(h, 4, "TryGetReserver", nameof(TryFind), typeof(bool), t,f,p.MakeByRefType());
                    Hook(h, 5, "FirstRespectedReserver", nameof(FirstPawn), p, t,p,l);
                    Hook(h, 6, "OnlyReservationsForJobDef", nameof(OnlyJob), typeof(bool), t,typeof(JobDef),typeof(bool));
                }
                InstallTail(h);
                ready = CountActive() > 0;
                state = ready ? "已接入" : "没有可用的工作优化，请到「更多」检查冲突。";
                Log.Message("[RimeGuaTPS] installed=" + CountActive() + " arch=" + RuntimeInformation.ProcessArchitecture
                    + " threshold=" + Index.Threshold + " version=2.0.4 extended=" + loadedExtended);
            } catch (Exception e) { Disable(e); }
        }

        static void Hook(Harmony h, int id, string name, string prefix, Type result, params Type[] signature)
        {
            try {
                var method = typeof(ReservationManager).GetMethod(name,
                    BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic | BindingFlags.DeclaredOnly,
                    null, signature, null);
                if (method == null || method.IsGenericMethod || method.ReturnType != result ||
                    (id == 4 && !method.GetParameters()[2].IsOut)) {
                    reason[id] = "版本不匹配"; return;
                }
                targets[id] = method;
                if (Harmony.GetPatchInfo(method)?.Owners.Count > 0) {
                    reason[id] = "其他模组已接管";
                    Log.Message("[RimeGuaTPS] skipped patched method " + name); return;
                }
                h.Patch(method, prefix:new HarmonyMethod(typeof(MobileTPS), prefix) { priority = Priority.Last });
                active[id] = true;
            } catch (Exception e) {
                reason[id] = "接入失败";
                Log.Warning("[RimeGuaTPS] skipped " + name + " " + e.Message);
            }
        }

        static int CountActive()
        {
            int count = 0;
            for (int i=0;i<active.Length;i++)
                if (active[i] && Selected(i)) count++;
            return count;
        }

        // Check only on request. Reading Harmony's metadata per query is expensive.
        static void Review()
        {
            if(speedReady && !OwnsOnly(speedGetter)) {speedReady=false; speedNote="其他模组已接管战斗速度";}
            if(raidReady && !OwnsOnly(raidMethod)) {raidReady=false;window.ClearRaid();}
            if(fxReady && !OwnsOnly(extra[0])) {fxReady=false;fxStatus="其他模组已接管";}
            if(valueReady && (!OwnsOnly(extra[1]) || !OwnsOnly(extra[2]))) {valueReady=false;valueStatus="其他模组已接管";}
            for (int i=0;i<active.Length;i++) {
                if (!active[i]) continue;
                try {
                    var owners = Harmony.GetPatchInfo(targets[i])?.Owners;
                    if (owners != null && owners.Count == 1 && owners.Contains(Owner)) continue;
                    reason[i] = "其他模组已接管";
                } catch { reason[i] = "无法核对"; }
                active[i] = false;
            }
            Apply();
        }

        static void Disable(Exception e)
        {
            ready = false;
            state = "检查出错，已恢复游戏原来的方式。";
            Trial.Cancel();
            Log.Warning("[RimeGuaTPS] fallback to original methods: " + e.Message);
        }

        static bool Occupied(ReservationManager __instance, LocalTargetInfo __0, ref bool __result)
            => Negative(__instance,__0,0,ref __result);
        static bool Already(ReservationManager __instance, LocalTargetInfo __1, ref bool __result)
            => Negative(__instance,__1,1,ref __result);
        static bool ForJob(ReservationManager __instance, LocalTargetInfo __0, ref bool __result)
            => Negative(__instance,__0,2,ref __result);
        static bool ForFaction(ReservationManager __instance, LocalTargetInfo __0, ref bool __result)
            => Negative(__instance,__0,3,ref __result);
        static bool Negative(ReservationManager manager, LocalTargetInfo target, int id, ref bool result)
        {
            if (!Skip(manager,target,id)) return true;
            result = false;
            return false;
        }
        static bool TryFind(ReservationManager __instance, LocalTargetInfo __0, ref Pawn __2, ref bool __result)
        {
            if (!Skip(__instance,__0,4)) return true;
            __2 = null;
            __result = false;
            return false;
        }
        static bool FirstPawn(ReservationManager __instance, LocalTargetInfo __0, ref Pawn __result)
        {
            if (!Skip(__instance,__0,5)) return true;
            __result = null;
            return false;
        }
        static bool OnlyJob(ReservationManager __instance, LocalTargetInfo __0, bool __2, ref bool __result)
        {
            if (!Skip(__instance,__0,6)) return true;
            // For a valid target with no reservations the answer depends on requireAtLeastOne.
            __result = !__2;
            return false;
        }

        static Index Create(List<R> _) => new Index();
        static bool Skip(ReservationManager manager, LocalTargetInfo target, int id)
        {
            if (!ready || !prefs.enabled || !active[id] || !Selected(id)
                || Environment.CurrentManagedThreadId != thread || Trial.Bypass) return false;
            try {
                var list = manager.ReservationsReadOnly;
                lastSize = list.Count;
                if (lastSize < Index.Threshold) { small++; return false; }
                if (!target.IsValid || Current.ProgramState != ProgramState.Playing) return false;
                checks++;
                int stamp = version(list);
                if (!ForList(list).Absent(list,stamp,target) || stamp != version(list)) return false;
                if (prefs.verify && ((shortcuts+1) & 255) == 0) {
                    verified++;
                    for (int n=0;n<list.Count;n++)
                        if (list[n] == null || list[n].Target == target) {
                            Disable(new InvalidOperationException("reservation changed without version update"));
                            return false;
                        }
                }
                shortcuts++;
                hits[id]++;
                return true;
            } catch (Exception e) { Disable(e); return false; }
        }

        static void Apply()
        {
            Trial.Cancel();
            Index.Configure(prefs, Index.Arm);
            MobileBudget.Reset(prefs);
            recentIndex=null;
            lastSize=0;
            cache = new ConditionalWeakTable<List<R>,Index>();
        }
    }
}
