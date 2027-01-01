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
open("server/user_jvm_args.txt", "w").write("-Xmx2G\n")

# A mineral crop shaped like Botany Pots Ore Planting's, but quick to grow.
pack = "server/world/datapacks/minerals"
os.makedirs(pack + "/data/potstest/recipes", exist_ok=True)
json.dump({"pack": {"pack_format": 9, "description": "test minerals"}}, open(pack + "/pack.mcmeta", "w"))
json.dump({"type": "botanypots:soil", "input": {"item": "minecraft:iron_block"},
           "display": {"block": "minecraft:iron_block"}, "categories": ["potstest_iron"], "growthModifier": 1},
          open(pack + "/data/potstest/recipes/soil.json", "w"))
json.dump({"type": "botanypots:crop", "seed": {"item": "minecraft:iron_ingot"}, "categories": ["potstest_iron"],
           "growthTicks": 200, "display": {"block": "minecraft:iron_ore"},
           "drops": [{"chance": 1.0, "output": {"item": "minecraft:raw_iron"}, "minRolls": 1, "maxRolls": 2}]},
          open(pack + "/data/potstest/recipes/crop.json", "w"))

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
# Iron growing in botany pots: without anything, and with each of our tier upgrades.
PLANTED = 'Inventory:{Items:[{Slot:0b,id:"minecraft:iron_block",Count:1b},{Slot:1b,id:"minecraft:iron_ingot",Count:1b}]}'
GROWING = {}
for row, block in enumerate((NORMAL, HOPPER)):
    for tier in range(6):
        x, z = 1 + tier * 2, 31 + row * 3
        GROWING[f"{block.split(':')[1]} tier {tier}"] = (x, z)
        caps = f',ForgeCaps:{{"sophisticatedpots:data":{{tier:{tier}}}}}' if tier else ""
        send(f"setblock {x} 10 {z} {block}{{{PLANTED}{caps}}}")
time.sleep(30)
print("=== minerals")
for name, (x, z) in GROWING.items():
    send(f"data get block {x} 10 {z}")
    data = wait_for(rf"{x}, 10, {z} has the following block data", 30).split("block data: ", 1)[-1]
    grown = re.search(r"GrowthTime: (-?\d+)", data)
    print(f"{name}: raw iron {'harvested' if 'minecraft:raw_iron' in data else 'not harvested'}, "
          f"growth {grown.group(1) if grown else '?'}\n    {data[:700]}")

def read(x, y, z):
    send(f"data get block {x} {y} {z}")
    data = wait_for(rf"{x}, {y}, {z} has the following block data", 30).split("block data: ", 1)[-1]
    found = re.findall(r"(?<![a-zA-Z])[Ii]nventory: \{(?:Size: \d+, )?Items: \[[^\]]*\]|(?<![a-zA-Z])Items: \[[^\]]*\]"
                       r"|cookingInventory: \{.*?\]\}", data)
    return "; ".join(f for f in found if "Items: []" not in f) or "empty"

# Normal pots never push or pull, whatever their upgrades; every other line has to deliver.
STAYS = {"upgraded normal pot to smelting pot"}
failed = []
for number, name in enumerate(LINES):
    z = number * 3 + 1
    source, target = read(1, 11, z), read(3, 10, z)
    arrived = '"minecraft:coal"' in target
    if arrived == (name in STAYS):
        failed.append(name)
    print(f"=== {name}: {'coal arrived' if arrived else 'no coal'}\n    source: {source}\n    target: {target}")
send("stop")
server.wait(120)
print("=== mixins applied")
for line in open("server/logs/debug.log", errors="replace"):
    if re.search(r"(ContainerCapabilityMixin|PotExportMixin|sophisticatedpots\.mixins)", line):
        print(line.rstrip()[:220])
print("=== Jade plugin")
for line in open("server/logs/debug.log", errors="replace"):
    if re.search(r"PotJadePlugin|(?i:jade.*(error|exception|fail))", line):
        print(line.rstrip()[:220])
print("=== warnings mentioning the mods")
print("\n".join(l for l in log if re.search(r"(?i)(sophisticatedpots|mixin).*(error|exception|fail)", l)) or "none")
if failed:
    sys.exit("Wrong result for: " + ", ".join(failed))
print("All pipe lines behaved")
