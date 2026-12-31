#!/usr/bin/env python3
"""Starts a real Forge server with the built jar and Pipez, builds pot-to-pot pipe lines and reports
where the items end up. Run from the repository root after `gradle build`."""
import glob, json, os, queue, re, shutil, subprocess, sys, threading, time, urllib.parse, urllib.request

FORGE = "1.18.2-40.3.12"
UA = {"User-Agent": "Waifu-Makes/Sophisticated-Pots"}

def fetch(url, path):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA)) as response, open(path, "wb") as out:
        shutil.copyfileobj(response, out)

os.makedirs("server/mods", exist_ok=True)
fetch(f"https://maven.minecraftforge.net/net/minecraftforge/forge/{FORGE}/forge-{FORGE}-installer.jar",
      "server/installer.jar")
subprocess.run(["java", "-jar", "installer.jar", "--installServer"], cwd="server", check=True,
               stdout=subprocess.DEVNULL)
for jar in glob.glob("libs/*.jar") + glob.glob("build/libs/*.jar"):
    shutil.copy(jar, "server/mods/")
# Built from source by the workflow: there is no scriptable download of a 1.18.2 build.
built = [j for j in glob.glob("/tmp/pipez-src/build/libs/*.jar") if not re.search("sources|javadoc|dev|api", j)]
print("Pipez jar:", built)
shutil.copy(max(built, key=os.path.getsize), "server/mods/pipez.jar")
open("server/eula.txt", "w").write("eula=true\n")
open("server/server.properties", "w").write("level-type=flat\nonline-mode=false\nspawn-protection=0\n")
open("server/user_jvm_args.txt", "w").write("-Xmx2G\n-Dsophisticatedpots.debug=true\n")

server = subprocess.Popen(["bash", "run.sh", "nogui"], cwd="server", stdin=subprocess.PIPE,
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
lines = queue.Queue()
threading.Thread(target=lambda: [lines.put(l.rstrip()) for l in server.stdout], daemon=True).start()
log = []

def wait_for(pattern, seconds):
    end = time.time() + seconds
    while time.time() < end:
        try:
            line = lines.get(timeout=1)
        except queue.Empty:
            if server.poll() is not None:
                break
            continue
        log.append(line)
        if re.search(pattern, line):
            return line
    print("\n".join(log[-150:]))
    sys.exit("Server never printed: " + pattern)

def send(command):
    server.stdin.write(command + "\n")
    server.stdin.flush()

wait_for(r"Done \(", 400)

def items(entries, key="Items"):
    return "[" + ",".join(f'{{Slot:{slot},id:"{item}",Count:{min(count, 64)}b,realCount:{count}}}'
                          for slot, item, count in entries) + "]"

def pot_data(upgrades, stored):
    return ('ForgeCaps:{"sophisticatedpots:data":{contents:{'
            f'upgradeInventory:{{Size:1,Items:{items([(i, u, 1) for i, u in enumerate(upgrades)])}}},'
            f'inventory:{{Items:{items([(i, s, n) for i, (s, n) in enumerate(stored)])}}}'
            "}}}")

HOPPER = "botanypots:terracotta_hopper_botany_pot"
NORMAL = "botanypots:terracotta_botany_pot"
SMELTER = pot_data(["sophisticatedstorage:auto_smelting_upgrade"], [("minecraft:raw_iron", 16)])
STORE = ["sophisticatedstorage:stack_upgrade_tier_1"]
def chest(stored=""):
    return ("minecraft:chest", stored)

COAL = 'Items:[{Slot:0b,id:"minecraft:coal",Count:32b}]'
SMELT = (HOPPER, SMELTER)
PLAIN = (HOPPER, 'Inventory:{Items:[{Slot:2b,id:"minecraft:coal",Count:32b}]}')
UPGRADED = (HOPPER, pot_data(STORE, [("minecraft:coal", 32)]))
LINES = {
    "chest to chest": (chest(COAL), chest()),
    "chest to smelting pot": (chest(COAL), SMELT),
    "plain hopper pot to chest": (PLAIN, chest()),
    "upgraded hopper pot to chest": (UPGRADED, chest()),
    "plain hopper pot to smelting pot": (PLAIN, SMELT),
    "upgraded hopper pot to smelting pot": (UPGRADED, SMELT),
    "upgraded normal pot to smelting pot": ((NORMAL, pot_data(STORE, [("minecraft:coal", 32)])), SMELT),
    "upgraded Tiers pot to smelting pot": (("botanypotstiers:elite_terracotta_hopper_botany_pot",
                                            pot_data(STORE, [("minecraft:coal", 32)])), SMELT),
}
send("gamerule doMobSpawning false")
send("forceload add 0 0 15 40")
for number, (source, target) in enumerate(LINES.values()):
    z = number * 3 + 1
    # Source above the first pipe, the pipes running sideways into the target's west side.
    send(f"setblock 1 11 {z} {source[0]}{{{source[1]}}}")
    send(f"setblock 3 10 {z} {target[0]}{{{target[1]}}}")
    send(f"setblock 2 10 {z} pipez:item_pipe[west=true,east=true]")
    send(f"setblock 1 10 {z} pipez:item_pipe[up=true,east=true,has_data=true]"
         "{ExtractingSides:[0b,1b,0b,0b,0b,0b],DisconnectedSides:[0b,0b,0b,0b,0b,0b]}")
time.sleep(30)

def read(x, y, z):
    send(f"data get block {x} {y} {z}")
    data = wait_for(rf"{x}, {y}, {z} has the following block data", 30).split("block data: ", 1)[-1]
    found = re.findall(r"(?<![a-zA-Z])[Ii]nventory: \{(?:Size: \d+, )?Items: \[[^\]]*\]|(?<![a-zA-Z])Items: \[[^\]]*\]"
                       r"|cookingInventory: \{.*?\]\}", data)
    return "; ".join(f for f in found if "Items: []" not in f) or "empty"

for number, name in enumerate(LINES):
    z = number * 3 + 1
    source, target = read(1, 11, z), read(3, 10, z)
    print(f"=== {name}\n    source: {source}\n    target: {target}")
send("stop")
server.wait(120)
print("=== who answers getCapability")
import zipfile
for jar in glob.glob("libs/bookshelf*.jar") + glob.glob("libs/botanypots*.jar"):
    for name in zipfile.ZipFile(jar).namelist():
        if not name.endswith(".class"):
            continue
        out = subprocess.run(["javap", "-p", "-c", "-cp", jar, name[:-6]], capture_output=True, text=True).stdout
        if "getCapability" in out or "Mixin" in name:
            print(jar, name)
            for l in out.splitlines():
                if re.search(r"class |getCapability\(|createUnSidedHandler|new ", l) and "Mixin" not in name:
                    print("     ", l.strip()[:200])
print("=== trace")
for line in open("server/logs/latest.log", errors="replace"):
    if "SPPIPE" in line or "Exception" in line:
        print(line.rstrip()[-220:])
print("=== mixins applied")
for line in open("server/logs/debug.log", errors="replace"):
    if re.search(r"(ContainerCapabilityMixin|PotExportMixin|sophisticatedpots\.mixins)", line):
        print(line.rstrip()[:220])
print("=== warnings mentioning the mods")
print("\n".join(l for l in log if re.search(r"(?i)(sophisticatedpots|mixin).*(error|exception|fail)", l)) or "none")
