# Waits until the modpack game is closed, then applies the key layout and the newest mod jar.
I="${INSTANCE:-$APPDATA/CamLauncher/instances/Zaku Modpack 1.21.1}"
cd "$(dirname "$0")/.."
while powershell -NoProfile -Command "if (Get-Process java,javaw -EA 0 | ? MainWindowTitle -like 'Minecraft*') { exit 0 } else { exit 1 }"; do sleep 3; done
sleep 3
python -X utf8 tools/keys.py "$I" && echo "keys applied"
cp build/libs/studentphone-1.0.0.jar "$I/mods/" && echo "mod updated"
grep -E "^key_key.(zaku.nt_ability|zaku.jet_dismount|sprint):|^key_gui.xaero_open_map:" "$I/options.txt"
