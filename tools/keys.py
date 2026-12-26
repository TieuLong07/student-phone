"""Reorganises the Zaku modpack's key bindings. Run with the game closed: python tools/keys.py <instance folder>"""
import json, shutil, sys
from pathlib import Path

K = "key.keyboard."
NONE = K + "unknown"
BINDS = {
    # Zaku: combat keys around WASD
    "key.zaku.infantry_reload": "r", "key.zaku.jet_dismount": "y", "key.zaku.nt_ability": "g",
    "key.zaku.moonlight": "v", "key.zaku.startup": "u", "key.zaku.hatch": "h", "key.zaku.jet": "left.shift",
    "key.zaku.cockpit_free_look": "left.alt", "key.zaku.orbit_camera": "f6", "key.zaku.headset_display": "f7",
    "key.zaku.orbit_closer": "minus", "key.zaku.orbit_farther": "equal",
    # Menus
    "key.curios.open.desc": "c", "gui.xaero_open_map": "m",
    # Pandora
    "key.avatarmod.reload": "r", "key.avatarmod.pack": "b", "key.avatarmod.bond": "x", "key.avatarmod.call_banshee": "z",
    "key.avatarmod.skills": "j", "key.avatarmod.journal": "k", "key.avatarmod.queue": "n", "key.avatarmod.guide": "i",
    "key.avatarmod.vehicle_camera": "f8", "key.avatarmod.link": "semicolon", "key.avatarmod.unlink": "apostrophe",
    "key.avatarmod.appearance": "comma", "key.avatarmod.mask_hud": "period",
}
UNBIND = ["key.saveToolbarActivator", "key.loadToolbarActivator", "key.socialInteractions"]


def backup(path):
    copy = path.with_name(path.name + ".before-keys")
    if path.exists() and not copy.exists():
        shutil.copy2(path, copy)


def main(instance):
    options = instance / "options.txt"
    backup(options)
    lines = options.read_text(encoding="utf-8").splitlines()
    done = set()
    for n, line in enumerate(lines):
        name, _, value = line.partition(":")
        if not name.startswith("key_"):
            continue
        key = name[4:]
        # A NeoForge line may end in ":MODIFIER"; a plain key drops it.
        if key in BINDS:
            lines[n] = f"{name}:{K}{BINDS[key]}"
        elif key in UNBIND or key.startswith("key.replaymod."):
            lines[n] = f"{name}:{NONE}"
        done.add(key)
    options.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print("not found:", sorted(set(BINDS) - done))

    # The schematic mod keeps its own hotkeys, all starting with M, which opens the world map.
    path = instance / "config" / "litematica.json"
    backup(path)
    config = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    keys = {"addSelectionBox": "M,A", "layerModeNext": "M,PAGE_UP", "layerModePrevious": "M,PAGE_DOWN",
            "openGuiMainMenu": "M", "openGuiMaterialList": "M,L", "openGuiSchematicPlacements": "M,P",
            "openGuiSchematicVerifier": "M,V", "openGuiSelectionManager": "M,S", "openGuiSettings": "M,C",
            "pickBlockToggle": "M,BUTTON_3", "rerenderSchematic": "F3,M", "selectionModeCycle": "LEFT_CONTROL,M",
            "toggleAllRendering": "M,R", "toggleSchematicRendering": "M,G", "toolEnabledToggle": "M,T"}
    hotkeys = config.setdefault("Hotkeys", {})
    for name, default in keys.items():
        hotkeys.setdefault(name, {})["keys"] = ",".join("BACKSLASH" if k == "M" else k for k in default.split(","))
    path.write_text(json.dumps(config, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
