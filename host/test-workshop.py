"""Compile the launcher and run offline Java and Workshop regression suites."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile
import shutil

root = Path(__file__).resolve().parents[1]
build = root / "build"
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("android", type=Path, help="Android SDK platform android.jar")
parser.add_argument("--providers", type=Path)
parser.add_argument("--android-json", type=Path, default=build / "android-json.jar")
parser.add_argument("--roslyn", type=Path, default=root / "downloads/roslyn/pkg")
parser.add_argument("--cecil", type=Path, help="directory containing Mono.Cecil.dll for ModPrep regression")
args = parser.parse_args()
compiler = args.roslyn.resolve() / "tasks/netcore/bincore/csc.dll"
for dep in (args.android, args.android_json, compiler):
    if not dep.is_file():
        parser.error(f"Missing dependency {dep}")
build.mkdir(exist_ok=True)
classpath = os.pathsep.join(map(str, (args.android_json.resolve(), args.android.resolve())))
launcher = sorted((root / "host/java/com/local/waylith/port").glob("*.java"))
tests = sorted((root / "host/tests").glob("*Test.java")) + [root / f"tests/RG{n}Checks.java" for n in (106, 108, 1011)]
if (build / "kxml2.jar").is_file():
    classpath = str(build / "kxml2.jar") + os.pathsep + classpath
    tests.append(root / "tests/RimArchoChecks.java")
else:
    print("Skipping XML parser checks (place kxml2-2.3.0.jar at build/kxml2.jar to enable).")
suites = {
    "AtlasDirection": ("ATLAS_DIRECTION_TEST", ["../mobile/AtlasDirection"]),
    "SteamPolicy": ("STEAM_POLICY_TEST", ["SteamPolicy"]),
    "CloudCommands": ("CLOUD_IPC_TEST", ["CloudSaves", "CloudSync", "CloudCommands"]),
    "CloudSaves": ("CLOUD_TEST", ["CloudSaves", "CloudSync"]),
    "WorkshopQueue": ("QUEUE_TEST", ["WorkshopQueue"]),
    "DepotResume": ("RESUME_TEST", ["DepotResume"]),
    "UpdateTarget": ("UPDATE_TEST", ["UpdateTarget", "HeadlessHost"]),
}


def run(*cmd):
    subprocess.run(cmd, check=True, cwd=work)


def runtime_refs():
    installed = subprocess.check_output(["dotnet", "--list-runtimes"], text=True)
    matches = re.findall(r"^Microsoft\.NETCore\.App (8\.\d+\.\d+) \[(.+)\]", installed, re.M)
    if not matches:
        raise SystemExit("Install Microsoft.NETCore.App 8 to run Workshop tests.")
    version, folder = max(matches, key=lambda match: tuple(map(int, match[0].split("."))))
    return ["-r:" + str(path) for path in (Path(folder)/version).glob("System.*.dll")
            if "Native" not in path.name] + ["-r:" + str(Path(folder)/version/"netstandard.dll")]


with tempfile.TemporaryDirectory(dir=build, prefix="regression-") as work:
    run("javac", "-encoding", "UTF-8", "--release", "8", "-classpath", str(args.android.resolve()), "-d", work, *launcher, *tests)
    for test in tests:
        extra = []
        if test.stem == "ModSourcesTest":
            extra.append(args.providers.resolve() if args.providers else root / "docs/Harmony-providers.json")
        if test.stem == "WorkshopCatalogTest" and (build / "browse.html").is_file():
            extra.append(build / "browse.html")
        run("java", "-Dfile.encoding=UTF-8", "-classpath", work + os.pathsep + classpath,
            "com.local.waylith.port." + test.stem, *extra)

    refs = runtime_refs()
    if args.cecil:
        shutil.copy2(args.cecil / "Mono.Cecil.dll", work)
        run("dotnet",compiler,"-nologo","-target:exe","-out:PrepTest.dll","-nostdlib+",
            *refs,"-r:Mono.Cecil.dll",root/"patch/ModPrep.cs",root/"tests/ModPrepSelectionTest.cs")
        run("dotnet","exec","--runtimeconfig",compiler.with_suffix(".runtimeconfig.json"),"PrepTest.dll")
    for name, (symbol, modules) in suites.items():
        dll = f"{name}Test.dll"
        run("dotnet", compiler, "-nologo", "-target:exe", "-out:" + dll, "-nostdlib+",
            "-define:" + symbol + ",HEADLESS_WORKSHOP", *refs,
            *(root / f"workshop/{module}.cs" for module in modules), root / f"tests/{name}Test.cs")
        # Expected rejection cases log stack traces. Preserve all output on failure.
        result = subprocess.run(["dotnet", "exec", "--runtimeconfig",
                                 compiler.with_suffix(".runtimeconfig.json"), dll],
                                cwd=work, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        output = result.stdout.decode("utf-8", errors="replace").strip()
        print(output if result.returncode else output.splitlines()[-1])
        result.check_returncode()
    print(f"Passed {len(tests)} Java and {len(suites)+int(bool(args.cecil))} C# suites.")
