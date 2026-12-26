# Copies the newest mod jar into the modpack once the game is closed (a jar in use must not be overwritten).
I="${INSTANCE:-$APPDATA/CamLauncher/instances/Zaku Modpack 1.21.1}"
while powershell -NoProfile -Command "if (Get-Process java,javaw -EA 0 | ? MainWindowTitle -like 'Minecraft*') { exit 0 } else { exit 1 }"; do sleep 3; done
sleep 3
cp "$(dirname "$0")/.."/build/libs/studentphone-1.0.0.jar "$I/mods/" && cmp "$(dirname "$0")/.."/build/libs/studentphone-1.0.0.jar "$I/mods/studentphone-1.0.0.jar" && echo "instance updated"
