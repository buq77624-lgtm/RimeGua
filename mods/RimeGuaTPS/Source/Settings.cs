using System;
using UnityEngine;
using Verse;

namespace RimeGuaTPS
{
    public sealed partial class MobileTPS
    {
        static readonly Color panel = new Color(.13f,.17f,.20f);
        static readonly Color chosen = new Color(.12f,.32f,.36f);
        static readonly Color accent = new Color(.39f,.86f,.80f);
        static readonly Color muted = new Color(.36f,.43f,.47f);
        static readonly Color off = new Color(.22f,.26f,.29f);
        static readonly string[] pages = {"日常","战斗","测速","更多"};
        static readonly string[] modes = {"自动","少干预","大基地"};
        static readonly string[] shortcutStyles = {"自动","图标","文字"};
        static readonly string[] densities = {"较少","适中"};
        static readonly string[] hints = {
            "适合大多数存档。小人反复找工作时，减少重复检查。",
            "如果开了反而卡，试试这个。等工作安排稳定后再优化。",
            "适合很多小人同时干活的存档。只在工作记录足够多时启用。"
        };
        Vector2 scroll;
        int page;
        float height, w, y;
        bool advanced, details, methods;
        string review;
        static int Mode => prefs.conservative ? 1 : prefs.large ? 2 : 0;
        static bool Effective => ready && prefs.enabled && CountActive()>0;

        public override string SettingsCategory() => "RimeGua TPS+";
        public override void DoSettingsWindowContents(Rect rect)
        {
            Trial.CheckSession();
            const float gap=4;
            float tw=(rect.width-gap*3)/pages.Length;
            for(int i=0;i<pages.Length;i++) {
                if (Button(new Rect(rect.x+i*(tw+gap),rect.y,tw,46),pages[i],page==i) && page!=i) {
                    page=i; scroll=Vector2.zero; height=0;
                }
            }
            var outer=new Rect(rect.x,rect.y+54,rect.width,Math.Max(1,rect.height-54));
            w=Math.Max(1,outer.width-21);
            y=0;
            Widgets.BeginScrollView(outer,ref scroll,new Rect(0,0,w,Math.Max(outer.height,height)));
            try {
                switch(page) {
                    case 0: Everyday(); break;
                    case 1: CombatSettings(); break;
                    case 2: Stats(); break;
                    default: More(); break;
                }
                height=y+6;
                scroll.y=Math.Min(scroll.y,Math.Max(0,height-outer.height));
            } finally { Widgets.EndScrollView(); }
        }

        static bool Button(Rect r,string label,bool selected)
        {
            Widgets.DrawBoxSolid(r,selected ? chosen : off);
            if(selected) Widgets.DrawBoxSolid(new Rect(r.x,r.yMax-3,r.width,3),accent);
            return Widgets.ButtonText(r,label,drawBackground:false,overrideTextAnchor:TextAnchor.MiddleCenter);
        }

        void Note(string text,bool card=false,bool highlight=false)
        {
            float pad=card?12:4;
            float width=Math.Max(1,w-pad*2);
            float h=Math.Max(26,Text.CalcHeight(text,width)+4);
            if(card) {
                Widgets.DrawBoxSolid(new Rect(0,y,w,h+16),panel);
                Widgets.DrawBoxSolid(new Rect(0,y,4,h+16),highlight?accent:muted);
                y+=8;
            }
            Widgets.Label(new Rect(pad,y,width,h),text);
            y+=h+(card?16:7);
        }

        bool ActionButton(string label,bool primary=false)
        {
            float h=Math.Max(48,Text.CalcHeight(label,Math.Max(1,w-22))+14);
            bool clicked=Button(new Rect(0,y,w,h),label,primary);
            y+=h+8;
            return clicked;
        }

        // Whole rows respond to taps, including the label. Keep a textual state for color-blind players.
        bool Toggle(string label,ref bool value,bool stopTest=true)
        {
            float width=Math.Max(1,w-96);
            float textHeight=Text.CalcHeight(label,width)+4;
            float h=Math.Max(54,textHeight+16);
            var row=new Rect(0,y,w,h);
            Widgets.DrawBoxSolid(row,panel);
            Widgets.Label(new Rect(12,y+(h-textHeight)/2,width,textHeight),label);
            var stateRect=new Rect(w-76,y+(h-36)/2,66,36);
            Widgets.DrawBoxSolid(stateRect,value?chosen:off);
            Widgets.DrawBoxSolid(new Rect(value?w-14:w-76,stateRect.y,4,36),value?accent:muted);
            var anchor=Text.Anchor;
            try {
                Text.Anchor=TextAnchor.MiddleCenter;
                Widgets.Label(stateRect,value?"已开":"已关");
            } finally { Text.Anchor=anchor; }
            y+=h+7;
            if(!Widgets.ButtonInvisible(row)) return false;
            value=!value;
            if(stopTest) Trial.Cancel();
            return true;
        }

        int Choose(string[] labels,int selected)
        {
            bool stack=w<labels.Length*78;
            float width=stack?w:(w-(labels.Length-1)*6)/labels.Length;
            int next=selected;
            for(int i=0;i<labels.Length;i++) {
                var r=new Rect(stack?0:i*(width+6),y+(stack?i*54:0),width,48);
                if(Button(r,labels[i],selected==i)) next=i;
            }
            y+=stack?54*labels.Length:58;
            return next;
        }

        void Everyday()
        {
            if(Toggle("加快小人找工作",ref prefs.enabled)) Apply();
            if(!prefs.enabled) Note("已用回游戏原来的方式。战斗选项可以单独使用。",true);
            else if(!ready || CountActive()==0) Note(!ready?state:"其他模组已接管相关功能。",true);
            else {
                int next=Choose(modes,Mode);
                if(next!=Mode) SelectMode(next);
                Note(hints[Mode]);
                if(Trial.Comparing) Note("正在交替开关工作优化。完成后自动恢复。",true,true);
                else if(lastSize<Index.Threshold)
                    Note(lastSize==0?"等待小人找工作。":"最近同时进行的工作较少，暂时沿用游戏的检查方式。",true);
                else Note(Mode==0?AutoStatus():"工作优化已开启。",true,true);
            }
            if(quickReady) {
                Toggle("显示 TPS+ 快捷入口",ref prefs.shortcut,false);
                if(prefs.shortcut) {
                    prefs.shortcutStyle=Choose(shortcutStyles,prefs.shortcutStyle);
                    Note(UseIcon(prefs.shortcutStyle,iconGrid)
                        ? "在地图控制栏点统计图标。控制栏收起时请先展开。"
                        : "在地图控制栏点 TPS+。按钮重叠时可切换为图标。");
                }
            }
            if(ActionButton("去测速")) { page=2; scroll=Vector2.zero; height=0; }
            if(ActionButton(advanced?"收起细调":"手动细调")) advanced=!advanced;
            if(advanced) {
                if(Toggle("把检查分几次做",ref prefs.sliced)) Apply();
                Note("分开做能减少单次等待。关闭后一次做完，大基地可能短暂卡顿。");
                if(prefs.sliced) {
                    if(Toggle("游戏忙时少做一点",ref prefs.adaptive)) Apply();
                    Note("游戏变慢时先减量。自动和大基地模式下，反复找同一批工作会逐步补完。");
                    if(Toggle("多人同时找工作时分得更细",ref prefs.burst)) Apply();
                }
            }
            if(ActionButton("恢复日常推荐设置")) {
                prefs.adaptive=prefs.burst=prefs.enabled=prefs.sliced=true;
                prefs.large=prefs.conservative=false;
                Apply();
            }
        }

        void CombatSettings()
        {
            Toggle("战斗保持倍速",ref prefs.keepSpeed);
            if(!speedReady) Note(speedNote,true);
            else if(prefs.keepSpeed) Note("遇敌时继续用你选的速度。手动暂停和降速照常可用。高速下记得留意伤员。",true,true);
            else Note("按原版规则，遇袭时可能自动降到一倍速。");
            Note("以下两项默认关闭，首次开启后请重启游戏。");
            Toggle("减少尘土和火花",ref prefs.effects);
            if(prefs.effects) {
                int next=Choose(densities,prefs.lightFx?0:1);
                if((next==0)!=prefs.lightFx){prefs.lightFx=next==0;Trial.Cancel();}
                Note(fxStatus+"    ·    已减少 "+dropped.ToString("N0")+" 个特效",true,fxReady);
            }
            Note("枪战时画面卡顿可以试试。只减少四种特效，不会隐藏小人。");
            Toggle("减少敌人重复估价",ref prefs.valuation);
            if(prefs.valuation) Note(valueStatus+"    ·    已少算 "+reused.ToString("N0")+" 次",true,valueReady);
            Note("敌人决定抢什么时，同一件物品只算一次价格。装了动态物价模组请保持关闭。");
            Note("联机时建议关闭战斗页的所有选项。请勿与 MP+ 同开。",true);
        }

        static string Profile()
        {
            string name=Effective?modes[Mode]:"工作优化关";
            if(prefs.effects && fxReady) name+=prefs.lightFx?" · 特效少":" · 特效中";
            if(prefs.valuation && valueReady) name+=" · 估价开";
            return name;
        }

        void Stats()
        {
            if(Trial.Running) {
                Note("正在测速    "+Trial.sample.Duration/1000+" / "+(Trial.Comparing?60:30)+" 秒",true,true);
                if(ActionButton("停止测速")) Trial.Cancel();
            } else if(Current.ProgramState!=ProgramState.Playing) {
                Note("先读档，再从游戏内打开这里测速。",true);
            } else {
                if(Effective) {
                    if(ActionButton("自动对比开和关    ·    60 秒",true)) Trial.Start(Profile(),true);
                } else Note("要对比开关效果，先在「日常」开启工作优化。");
                if(ActionButton("只测当前速度    ·    30 秒")) Trial.Start(Profile());
            }
            Note(Trial.Notice);
            Trial.Unread=false;
            if(Trial.Summary!=null) Note("最近对比    "+Trial.Summary,true,true);
            if(Trial.Last!=null) Note("最近单测    "+Trial.Last,true);
            if(Trial.Previous!=null) Note("上次单测    "+Trial.Previous,true);
            Note("TPS 是游戏每秒推进的步数，越接近目标越好。对比只切换工作优化，战斗设置保持不变。");
            if(ActionButton(details?"收起统计":"查看详细统计")) details=!details;
            if(!details) return;
            Note("本次运行累计    ·    切换存档后继续计数\n少查 "+shortcuts.ToString("N0")+" 次    /    共检查 "+checks.ToString("N0")+" 次\n工作少，沿用原方式 "+small.ToString("N0")+" 次");
            Note("整理完成 "+Index.Builds+" 次    ·    中途失效 "+Index.Interrupted+" 次\n忙时等待 "+MobileBudget.waits+" 次    ·    追加处理 "+MobileBudget.resumed+" 次\n分小批 "+MobileBudget.bursts+" 次    ·    抽查 "+verified+" 次");
            Note("分批查询提前排除 "+Index.PartialSkips+" 次    ·    少查 "+Index.PrefixEntriesSkipped+" 条预约记录");
            Note("自适应整理耗时 "+(MobileBudget.buildTicks*1000.0/System.Diagnostics.Stopwatch.Frequency).ToString("F1")+" 毫秒    ·    超时让步 "+MobileBudget.timedOut+" 次    ·    自动缩小批次 "+MobileBudget.shortened+" 次");
            if(!Trial.Running && ActionButton("清空工作和战斗统计")) {
                MobileBudget.shortened=MobileBudget.timedOut=MobileBudget.buildTicks=0;
                dropped=reused=0;
                MobileBudget.waits=MobileBudget.bursts=MobileBudget.resumed=0;
                checks=shortcuts=small=verified=0;
                Index.Builds=Index.Deferred=Index.Interrupted=Index.Indexed=0;
                Index.PartialSkips=Index.PrefixEntriesSkipped=0;
                Array.Clear(hits,0,hits.Length);
            }
        }

        void More()
        {
            if(Toggle("加快另外三种工作检查",ref prefs.extended)) Apply();
            Note(prefs.extended && !loadedExtended?"重启游戏后生效。":"包括查找占用者、小人互相避让和工作类型。遇到工作异常请先关闭。");
            if(Toggle("预约末轮检查加速（实验）",ref prefs.tail)) Apply();
            Note(!prefs.tail?"默认关闭。只在确认目标没有预约时跳过末轮扫描。":
                reason[Tail]??(tailInstalled?"已接入，关闭可立即停用。":"重启游戏后尝试接入。"));
            if(Toggle("核对工作检查结果",ref prefs.verify)) Apply();
            Note("偶尔用原来的列表核对结果。发现不一致就停用工作优化，本次游戏内有效。");
            if(ActionButton("检查模组冲突")) {
                Review();
                review="检查完成。工作优化可用 "+(ready?CountActive():0)+" 项。";
                methods=true;
            }
            if(review!=null) Note(review,true);
            if(ActionButton(methods?"收起检查结果":"查看各项状态")) methods=!methods;
            if(!methods) return;
            for(int i=0;i<titles.Length;i++) {
                bool on=active[i] && Effective && Selected(i);
                string text=reason[i] ?? (on?"使用中":(i==Tail?prefs.tail && !tailInstalled:i>=CoreCount && prefs.extended && !loadedExtended)?"重启后生效":"未启用");
                Note(titles[i]+"    ·    "+text+"    /    少查 "+hits[i].ToString("N0")+" 次",true,on);
            }
            Note("战斗保持倍速    ·    "+(!speedReady?speedNote:!prefs.keepSpeed?"已关":raidReady?"使用中":"检测到危险后生效"),true,prefs.keepSpeed && speedReady);
            if(prefs.effects) Note("尘土和火花    ·    "+fxStatus,true,fxReady);
            if(prefs.valuation) Note("敌人估价    ·    "+valueStatus,true,valueReady);
        }
    }
}
