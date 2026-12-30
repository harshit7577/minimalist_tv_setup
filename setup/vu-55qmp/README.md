# VU 55QMP setup

What was done to one VU 55QMP (device `huangshan`, Hisense/MediaTek MT9900, Android 10), and how to do or undo it.
Nothing is uninstalled. Other TVs have other packages and inputs: start with [PROMPT.md](../../PROMPT.md) there.

Run everything from the repo's folder, with USB debugging on, and put your TV's address in front:

| I want to | Do this |
|---|---|
| See what gets disabled | Read `debloat.txt`. It is one household's choice: it also turns off Google Assistant, Chromecast and several streaming apps. Take out what you use |
| Disable it, in four small steps | `TV_HOST=<tv ip> tools/disable.sh setup/vu-55qmp/batch1.txt`, then 2, 3 and 4, checking the TV in between |
| Build and install the launcher | `TV_IP=<tv ip> setup/vu-55qmp/build-and-install.sh` |
| Push changed settings only | `THEME_ONLY=1 TV_IP=<tv ip> setup/vu-55qmp/build-and-install.sh` |
| Undo it all | `TV_IP=<tv ip> setup/vu-55qmp/restore.sh`. Its plan was previewed, but it has not been run for real |

`restore.sh` uses the undo records in `~/.cleanyourtv/`, which are kept per address. The scripts here talk to the TV
through `tools/relay.py` (address 127.0.0.1). If you disabled packages straight at the TV's own address, restore them with
`tools/restore.sh` at that same address.

**Never disable** `com.hisense.tv.smartsense`, `com.vt.tv.smartsense.ui` or `com.vt.tv.aiot`: a set with this same firmware
went to Android Recovery with them off.

## Make it yours: `theme/config.json`

- `greeting_name`: your name after "Good evening".
- `dock_apps` and `columns`: the apps in the dock, in order, and how many.
- `launch_actions`: the console tile opens HDMI 4 here (`.../HW5`). Point it at your own port.
- `home_idle_clock_minutes`, `clock_wallpaper_dim`: when the clock takes over, and how dark the picture gets.
- Your own pictures: `python3 -m pip install Pillow`, then `python3 setup/vu-55qmp/add-art.py <picture>`.

## Optional permissions

Each needs one command, and each feature simply stays hidden without it.

| Feature | Turn on | Turn off |
|---|---|---|
| Music player | `cmd notification allow_listener com.gathin.tvhome/.GuardRevival` | `cmd notification disallow_listener com.gathin.tvhome/.GuardRevival` |
| Green dot while the console is on | `pm grant com.gathin.tvhome android.permission.DUMP` | `pm revoke com.gathin.tvhome android.permission.DUMP` |

Run them with `TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py '<command>'`. Android's notification access could
read notifications and DUMP could read any system report; the launcher reads only the playing track and the TV input
report, and it has no internet permission.

The launcher's own clock replaces Google's screensaver only if that one is off:
`settings put secure screensaver_enabled 0`. The TV then sleeps after `screen_off_timeout`, so set that to the idle time you want.

Ads in many apps are also blocked with Android's Private DNS: `settings put global private_dns_specifier dns.adguard-dns.com`,
then `settings put global private_dns_mode hostname`. `restore.sh` sets it back to automatic.

**When you are done, switch USB debugging off on the TV.** Port 5555 is not encrypted.
