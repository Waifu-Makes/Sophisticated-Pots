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
SOURCES = {
    "upgraded hopper pot": (HOPPER, pot_data(STORE, [("minecraft:coal", 32)])),
    "upgraded normal pot": (NORMAL, pot_data(STORE, [("minecraft:coal", 32)])),
    "plain hopper pot": (HOPPER, 'Inventory:{Items:[{Slot:2b,id:"minecraft:coal",Count:32b}]}'),
    "upgraded Tiers pot": ("botanypotstiers:elite_terracotta_hopper_botany_pot",
                           pot_data(STORE, [("minecraft:coal", 32)])),
}
send("gamerule doMobSpawning false")
send("forceload add 0 0 15 40")
for number, (name, (block, data)) in enumerate(SOURCES.items()):
    z = number * 3 + 1
    # Source above the first pipe, the pipes running sideways into the smelting pot's west side.
    send(f"setblock 1 11 {z} {block}{{{data}}}")
    send(f"setblock 3 10 {z} {HOPPER}{{{SMELTER}}}")
    send(f"setblock 1 10 {z} pipez:item_pipe[up=true,east=true,has_data=true]"
         "{ExtractingSides:[0b,1b,0b,0b,0b,0b],DisconnectedSides:[0b,0b,0b,0b,0b,0b]}")
    send(f"setblock 2 10 {z} pipez:item_pipe[west=true,east=true]")
send('setblock 1 11 13 minecraft:chest{Items:[{Slot:0b,id:"minecraft:coal",Count:32b}]}')
send("setblock 3 10 13 minecraft:chest")
send("setblock 2 10 13 pipez:item_pipe[west=true,east=true]")
send("setblock 1 10 13 pipez:item_pipe[up=true,east=true,has_data=true]"
     "{ExtractingSides:[0b,1b,0b,0b,0b,0b],DisconnectedSides:[0b,0b,0b,0b,0b,0b]}")
send("time query gametime")
time.sleep(30)
send("time query gametime")
for z in (1, 13):
    send(f"execute if block 1 10 {z} pipez:item_pipe[up=true,east=true,has_data=true]")
    send(f"execute if block 2 10 {z} pipez:item_pipe[west=true,east=true]")
for x, y in ((1, 11), (3, 10)):
    send(f"data get block {x} {y} 13")
    line = wait_for(rf"{x}, {y}, 13 has the following block data", 30)
    print(f"\n=== control chest at {x} {y}\n{line.split('block data: ', 1)[-1]}")
print("=== checks")
print("\n".join(l for l in log if re.search("The time is|Test passed|Test failed", l)))
for number, name in enumerate(SOURCES):
    z = number * 3 + 1
    for label, x, y in (("source", 1, 11), ("pipe", 1, 10), ("smelter", 3, 10)):
        send(f"data get block {x} {y} {z}")
        line = wait_for(rf"{x}, {y}, {z} has the following block data", 30)
        print(f"\n=== {name}: {label}\n{line.split('block data: ', 1)[-1]}")
send("stop")
server.wait(120)
print("\n=== warnings mentioning the mods")
print("\n".join(l for l in log if re.search(r"(?i)(sophisticatedpots|mixin).*(error|exception|fail)", l)) or "none")
