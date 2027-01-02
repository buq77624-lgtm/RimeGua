using System;
using System.IO;
using PortMobile;

static class AtlasDirectionTest
{
    static void Check(bool test) { if (!test) throw new Exception("atlas verification"); }
    public static void Main()
    {
        // BurningPowerCell: 5x5 alpha samples from the 1.7.5041 Misc page, Adreno 825.
        const uint cell = 0b11110_11111_11111_11111_00100;
        int hit = AtlasDirection.Score(cell,cell), miss = AtlasDirection.Score(cell,0);
        Check(hit == 25 && miss == 0);
        Check(cell == 0x1efffe4 && AtlasDirection.Score(cell, 0x4ffffe) == 25);
        Check(AtlasDirection.Score(cell, 3) == 0);
        Check(AtlasDirection.Choose(1,1,miss,hit)==1);
        Check(AtlasDirection.Choose(1,1,hit,miss)==0);
        Check(AtlasDirection.Choose(1,1,0,0)==-1);
        Check(AtlasDirection.Choose(1,2,0,0)==0 && AtlasDirection.Choose(3,2,0,0)==1);
        Check(AtlasDirection.Score(1,1)==0 && AtlasDirection.Score(cell,cell ^ 1)==24);
        string dir = Directory.CreateDirectory("atlas-test").FullName;
        Check(AtlasDirection.RequestOnce(dir,"misc","missing"));
        File.Delete(Path.Combine(dir,"atlas-rebuild.txt"));
        Check(!AtlasDirection.RequestOnce(dir,"misc","missing"));
        Check(!File.Exists(Path.Combine(dir,"atlas-rebuild.txt")));
        AtlasDirection.Healthy(dir,"misc");
        Check(AtlasDirection.RequestOnce(dir,"misc","missing"));
        int drops=0;
        Check(AtlasDirection.RequestOnce(dir,"astc","test",()=>++drops==1));
        Check(!AtlasDirection.RequestOnce(dir,"astc","test",()=>++drops==2) && drops==1);
        Console.WriteLine("PASS atlas direction, uncertain orientation, contrast and bounded rebuild");
    }
}
