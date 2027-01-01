# Commands Omarchy-Tab can run

This file lists the app's own commands and the shell commands in the bundled
BusyBox build. The app is 100% local. Nothing here needs a server.

## App commands

### Keyboard shortcuts (defaults; rebind with `KEYS` or hub → Rebind keyboard shortcuts)

| Shortcut | Command |
|---|---|
| `Ctrl+Space` | Open or close the Command Hub |
| `Ctrl+1` | Deck view |
| `Ctrl+2` | Focus shell |
| `Ctrl+3` | Inspector |
| `Ctrl+4` | Subroutine deck |
| `Ctrl+L` | Clear the active terminal |
| `Ctrl+T` | Toggle legibility mode |
| `Ctrl+Shift+T` | Cycle theme |
| `Esc` | Close the hub, or leave a subroutine/game |

### Command Hub actions

Open the hub with `Ctrl+Space`. Type to filter. Enter runs the first match, or
injects the typed text into the active PTY.

| Category | Action |
|---|---|
| VIEW | Deck view, Focus shell, Inspector, Subroutine deck |
| VAULT | Launch each unlocked subroutine (appears after unlock) |
| NETWORK | Run Wi-Fi ping test |
| SYSTEM | Battery and storage check |
| GIT | Inspect Git status |
| INPUT | Rebind keyboard shortcuts |
| DISPLAY | Toggle legibility mode |
| THEME | Cycle theme; apply each theme (Cyan, Amber, Crimson, loaded packs); Reload theme packs; Export theme JSON |
| TERMINAL | Clear terminal, Restart shell |
| FOLDER | Open folder `<name>` (up to 8 workspace folders) |
| SCRIPT | Run `deck-info.sh` and each `*.sh` in `/data/data/com.tabdeck.omarchy/files/.deck/scripts/` |
| PTY | RUN IN TERMINAL: `<typed text>` |

### Focus Shell touch key bar

`ESC`, `TAB`, `BKSP` (Backspace), `CTRL+C`, `CTRL+D`, `CTRL+L`, `CTRL+Z`,
`←`, `↑`, `↓`, `→`, `|`, `~`, `/`, `-`.

### Inspector

- Files: open folder, create file/folder, rename, delete, SAF import, SAF export,
  preview text and images.
- Git: init, status, stage, unstage, commit, diff, log, pull, push (HTTPS + token).

### Subroutines

- HASH TOOL: pick a subroutine, enter a phrase, generate and save its SHA-256 hash.
- Games: SSH Trainer, ICE-Breaker, Orbital Vector, Block Stack. Unlock by typing
  the phrase in the hub, or launch from hub `VAULT`.

### Scripts

Every `*.sh` file in `/data/data/com.tabdeck.omarchy/files/.deck/scripts/` runs
in the PTY as `sh '<path>'`. The app creates `deck-info.sh` on first run.

### Shell

The terminal runs bundled BusyBox `ash` from the app's native library folder, or
`/system/bin/sh` if BusyBox is missing or blocked (exit 159). BusyBox `ash` runs
applets in standalone mode, so no executable links in writable storage are
needed.

On the system-shell fallback, only Android's own `/system/bin` tools (toybox)
are available, not the BusyBox applets below.

## BusyBox applets enabled in the bundled build

BusyBox 1.36.1, built by `scripts/build-busybox.sh` from
`scripts/busybox-android.config`. 350 applets:

```
[ [[ acpid add-shell arch arp arping ascii ash awk base32 base64 basename bc
beep blkdiscard blkid blockdev bootchartd brctl bunzip2 busybox bzcat bzip2
cal cat chat chattr chgrp chmod chown chpst chroot chrt cksum clear cmp comm
cp cpio crc32 cryptpw cttyhack cut date dc dd depmod devmem df dhcprelay diff
dirname dmesg dnsd dnsdomainname dos2unix dpkg dpkg-deb du dumpleases echo ed
egrep eject env envdir envuidgid expand expr factor fakeidentd fallocate false
fatattr fdflush fdformat fdisk fgrep find findfs flock fold free freeramdisk
fsck fsfreeze fstrim fsync ftpd ftpget ftpput fuser getopt grep groups gunzip
gzip hd hdparm head hexdump hexedit hostname httpd hwclock i2cdetect i2cdump
i2cget i2cset i2ctransfer id ifdown ifenslave ifplugd ifup inetd init insmod
install ionice iostat ip ipaddr ipcalc iplink ipneigh iproute iprule iptunnel
kbd_mode kill killall killall5 klogd less link linux32 linux64 linuxrc ln
logger logread losetup lpd lpq lpr ls lsattr lsmod lsof lspci lsscsi lsusb
lzcat lzma lzop makedevs makemime man md5sum mdev microcom mim mkdir mkdosfs
mke2fs mkfifo mkfs.ext2 mkfs.vfat mknod mkpasswd mkswap mktemp modinfo modprobe
more mountpoint mpstat mt mv nameif nanddump nandwrite nbd-client nc netstat
nice nl nmeter nohup nologin nproc nsenter nslookup ntpd od partprobe paste
patch pgrep pidof ping ping6 pipe_progress pivot_root pkill pmap popmaildir
powertop printenv printf ps pscan pstree pwd pwdx raidautorun rdate rdev
readahead readlink readprofile realpath reformime remove-shell renice reset
resize resume rev rm rmdir rmmod route rpm rpm2cpio rtcwake run-init run-parts
runsv runsvdir rx script scriptreplay sed sendmail seq setarch setfattr
setlogcons setpriv setserial setsid setuidgid sh sha1sum sha256sum sha3sum
sha512sum shred shuf slattach sleep smemcap softlimit sort split ssl_client
start-stop-daemon stat strings stty sum sv svc svlogd svok switch_root sysctl
syslogd tac tail tar taskset tcpsvd tee telnet telnetd test tftp tftpd time
timeout top touch tr traceroute traceroute6 tree true truncate ts tsort tty
ttysize tunctl ubiattach ubidetach ubimkvol ubirename ubirmvol ubirsvol
ubiupdatevol udhcpc udhcpc6 udhcpd udpsvd uevent umount uname unexpand uniq
unix2dos unlink unlzma unshare unxz unzip uptime usleep uudecode uuencode
vconfig vi volname watch watchdog wc wget which whoami whois xargs xxd xz xzcat
yes zcat zcip
```

### BusyBox limits in the app sandbox

- `mount` is not enabled in the config.
- BusyBox SUID support is disabled on purpose. Applets that need `setuid()` or
  `setgid()` (for example `su`, `login`, `passwd`, `chpasswd`, `setpriv`) do not
  work inside the app sandbox. Android's seccomp filter may kill them.
- Privileged applets (raw sockets, kernel interfaces, device nodes, filesystem
  tools, daemons binding ports) can fail with a permission error. The app
  targets unprivileged app-sandbox use.
- Use full paths under `/data/data/com.tabdeck.omarchy/files/workspace` in the
  shell. The `.deck` folder is a sibling of `workspace`, not inside it.
