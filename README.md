# Root 助手

面向领克 CS11 车机（i.MX6 / Android 4.4.3 / API 19 / 32 位 ARMv7）的 **system-mode SuperSU 离线安装、开机自启与 ADB 管理工具**，内置简易 Shell 终端。

> **版本线说明**：CS11 有 **C50 / C55** 两条软件版本线，硬件平台均为 CS11。本项目当前仅在 **C50 版本** 实测；**C55 尚未验证**。应用内提供只读的“启动脚本探测”，用于在实际设备上查看 `/init*.rc` 中真实的 root 脚本入口。

> **操作前请阅读[免责声明](#免责声明)**。仅在已获授权、车辆安全停放、供电稳定且有恢复手段时操作。行驶中禁止操作。
>
> **无线调试风险**：配置开机自启后，若没有禁用标记，车机启动时会尝试开启无线 ADB（TCP 5555）。同一网络中的其他设备可能访问车机。请隔离网络，并在重启后核实关闭状态。

> - 本项目**只适用于 CS11**（Android 4.4.3、`armeabi-v7a`、`/system/bin/busybox`，以及 `iflytek.sh` / `init.carspeed.sh` / `start_usbmuxd.sh` 之一作为开机入口）。
> - 本应用**不包含内核提权代码**。首次安装必须已有可用的 `su`（例如之前通过 KingRoot / 卓大师临时取得的 root）。它不能给一台全新、未 Root 的机器提权，也不是通用“一键 Root”工具。
> - 安装会修改 `/system`，并清理旧 KingRoot / 卓大师文件。请先确认风险，操作前做好备份。

---

## 主界面预览

![Root 助手主界面预览](docs/images/cs11-main.png)

---

## 适配范围

- 仅适配 **领克 CS11**（硬件平台 i.MX6 / 32 位 ARMv7 / Android 4.4.x / API 19）。
- 软件版本线：**C50 已实测；C55 未验证**。
- 安装时必须有可用的 `su`、`/system/bin/busybox`，以及 `iflytek.sh` / `init.carspeed.sh` / `start_usbmuxd.sh` 之一作为 root 开机脚本。
- 代码里的机型判断：
  - `isCs11Device()` 采用 CS11 判据：`Build.VERSION.SDK_INT == 19 && "Freescale".equals(Build.BRAND) && "CS11".equals(Build.MODEL)`；
  - 完整安装还会检查 `Build.CPU_ABI == armeabi-v7a`（内置 SuperSU 是 ARMv7 二进制）；
  - 安装、仅配置钩子、清理残留、还原钩子、有线/无线 ADB 开关、SuperSU Pro / 图标开关前都会先做机型检查。
- 不支持其他机型或其他 Android 版本。x86 模拟器仅用于 UI 和偏好逻辑验证，完整安装会被 ABI 检查拦截。

## 项目地址

仓库地址：

`https://github.com/tubimasky/cs11-perm-root`

该地址同时显示在应用顶部的「适配 / 免责」弹窗中。

## 功能

- **离线安装 SuperSU v2.82-SR5（ARMv7）**：将官方 SuperSU 安装到 `/system`，替换 KingRoot / 卓大师；完成后首页安装按钮自动隐藏（仍可在「高级维护」中重新安装）
- **自动配置开机自启钩子**：按 `iflytek.sh` → `init.carspeed.sh` → `start_usbmuxd.sh` 顺序选择可用脚本写入钩子，每次开机自动拉起 `daemonsu`
- **有线 USB ADB 与无线 ADB (5555) 管理**：状态面板分别显示有线与无线 ADB 状态，支持开启/关闭无线 ADB、开启/重启有线 USB ADB 以及完全停止 `adbd`
- **内置简易 Shell 终端**：右侧日志区底部内置命令输入栏，支持 `# su` / `$ sh` 切换、回车执行（20 秒超时保护）、`clear` 清屏、常用快捷命令与历史记录
- **SuperSU 快捷管理**：打开 SuperSU、显示 / 隐藏 SuperSU 启动器图标（**默认显示**）、启用 / 关闭 SuperSU Pro（写 `freeload` 偏好）
- **一键还原开机钩子与残留清理**：支持移除本应用写入的开机钩子（不删除 SuperSU 本体），以及清理卓大师 / KingRoot 残留
- **启动脚本探测（只读）**：解析 `/init*.rc`，列出 root 脚本 service、触发条件和属性当前值
- **首次启动声明与安全完整退出**：首次打开弹出「适配说明与免责声明」，同意后开始探测；本应用**不自启动**、无后台常驻服务，点击顶部「退出」或返回键可在空闲时彻底结束进程（执行写入任务时自动拦截退出，避免半写状态）
- **状态面板与开机日志**：顶部 4 枚实时状态胶囊（Root / 引擎 / 钩子 / ADB）+ 详细状态 readout + 开机日志 `/data/local/cs11_root.log`

---

## 设备前提（C50 实测；C55 未验证）

| 项目 | C50 实测 |
| --- | --- |
| 机型 | 领克 CS11，`product: cs11_19a_h` |
| SoC | NXP i.MX6，32 位 ARMv7 |
| 系统 | Android 4.4.3（API 19） |
| 内核 | Linux 3.10.53+ |
| SELinux | `Disabled`（完全关闭） |
| 启动校验 | 无 dm-verity / AVB；i.MX6 HAB 未启用，U-Boot 不校验 boot 镜像 |
| `/system` | ext4，启动时 `ro`，可 `remount,rw`；非 `nosuid` |
| `/data` | ext4，`nosuid` |
| 开机脚本 | `/init.freescale.rc` 以 **root** 执行 `/system/etc/iflytek.sh`；`init.fslcommon.rc` 在 `dev.bootcomplete=1` 执行 `/system/etc/init.carspeed.sh`；`init.ec.rc` 在 `service.adbusbmuxd.enable=1` 执行 `/system/bin/start_usbmuxd.sh` |
| BusyBox | `/system/bin/busybox`（需要 `setsid`、`chattr`、`df`、`awk`、`mktemp`、`sed` 等） |
| 安装时已有 Root | 必须有（通过 KingRoot / 卓大师等临时取得，或已经装好的 SuperSU） |

> 本应用不修改 boot / U-Boot，也不直接读写 eMMC 裸设备。它只通过现有 `su` 修改 `/system` 下的文件。

---

## 原理

### 1. 为什么用 KingRoot / 卓大师取得的临时 Root 重启后会丢

**CS11 出厂时并没有 Root**，也没有 `su`。KingRoot / 卓大师是利用老旧内核漏洞临时提权的第三方工具，不是原厂组件。以 KingRoot 为例，它取得 root 后会放置：

- `/system/xbin/ku.sud`：**setuid root** 二进制，`su -> ku.sud` 软链指向它；
- `/data` 是 `nosuid`，所以 setuid 的 `su` 不能放在 `/data`，必须放在 `/system`；
- 正常应由 `/system/etc/install-recovery.sh` 开机拉起 `ku.sud -d`，但本机 `init.rc` 里没有 `flash_recovery` 服务，这个脚本从不执行；
- 结果：重启后 `su` 报 `Connection to ui timed out`，需要手动打开一次 Kinguser 才能恢复 Root。

### 2. 核心思路：借一次已有 Root，换成可跨重启的 SuperSU

本应用不自己提权，而是复用安装时已经存在的 `su`：

1. `mount -o remount,rw /system`；
2. 把官方 SuperSU v2.82-SR5 的 `su` / `daemonsu` / `supolicy` / `libsupol.so` / `Superuser.apk` 装进 `/system`；
3. 从当前设备的 `/init*.rc` 中选择可用入口（优先 `/system/etc/iflytek.sh`，其次 `/system/etc/init.carspeed.sh`，再其次 `/system/bin/start_usbmuxd.sh`），在脚本中追加/插入一行钩子；
4. 重启后，`init` 以 root 执行该脚本，钩子在后台启动 `/system/xbin/cs11-perm-root.sh`，由它拉起 `daemonsu`；
5. `daemonsu` 常驻后，任意应用的 `su` 请求由 SuperSU 授权并执行。

之所以能这样做，是因为这台机器的组合条件：

- **SELinux 关闭**：`uid=0` 基本没有额外的 MAC 限制；
- **无 dm-verity / AVB**：修改 `/system` 后重启不会被完整性校验拦截；
- **`/system` 非 `nosuid`**：system 分区上的 setuid 二进制/守护进程能正常工作；
- **`iflytek.sh` / `init.carspeed.sh` 由 init 以 root 执行**：它们都是普通的 oneshot 脚本，不是关键服务。修改脚本可能影响原有服务或系统启动。

> 这也是为什么方案不需要改 boot 分区：`/system` 已经能持久化，并且每次开机都会执行一个 root 脚本。

### 3. 安装/运行涉及的文件

#### 写入 `/system` 的文件

| 路径 | 来源 / 作用 |
| --- | --- |
| `/system/xbin/su` | SuperSU `su`，命令行入口（`su` 请求转给 `daemonsu`） |
| `/system/xbin/daemonsu` | 与 `su` 同一二进制，开机钩子拉起它作为守护进程 |
| `/system/bin/.ext/.su` | 同一二进制的备用路径 |
| `/system/xbin/supolicy` | SuperSU 的 SELinux policy 补丁工具（本机 SELinux 关闭，仍按官方布局安装） |
| `/system/lib/libsupol.so` | `supolicy` 依赖库 |
| `/system/app/Superuser.apk` | SuperSU 管理 App，负责授权弹窗和设置（**不要删除**，否则 `su` 请求没有授权界面） |
| `/system/etc/.installed_su_daemon` | SuperSU 安装标记 |
| `/system/bin/.ext/` | 存放 `.ext/.su` 的目录 |
| `/system/xbin/cs11-perm-root.sh` | 开机辅助脚本（0755，root:root） |
| 实际选中的开机脚本（`iflytek.sh` / `init.carspeed.sh` / `start_usbmuxd.sh` 之一） | 原厂脚本 + 本应用追加/插入的钩子 |
| 实际选中脚本的 `.orig` | 原厂脚本备份（仅在不存在时创建） |

> 上表是代码显式写入/修改的 `/system` 文件。安装过程中还会执行 SuperSU 官方的 `/system/xbin/su --install`，其自身逻辑可能按 SuperSU 版本创建少量辅助文件；C50 实测中未发现额外的 `/system/etc/install-recovery.sh`。

#### 写入 `/data/local` 的运行时文件（不在 `/system`）

| 路径 | 作用 |
| --- | --- |
| `/data/local/cs11_root.log` | 开机辅助脚本日志 |
| `/data/local/.cs11_root_boot_id` | 同一个 boot_id 只执行一次的标记 |
| `/data/local/.cs11_no_wifi_adb` | 存在时开机钩子不启用无线 ADB 5555 |
| `/data/local/.cs11_hook_target` | 记录实际挂载的脚本路径 |

#### 安装/清理时会处理的旧工具

`Kinguser.apk`、`ku.sud`、`kugote`、`/system/bin/su`、`/system/bin/.usr` 等属于旧 KingRoot / 卓大师的残留，安装脚本会在 SuperSU 与开机钩子验证通过后删除它们；“清理卓大师 / KingRoot 残留”还会处理 `com.nb.roottool` 和 KingUser 的数据目录。它们不是本应用安装的内容。

### 4. 开机链路

```text
init (/init.freescale.rc, uid=0)
  └─ /system/etc/iflytek.sh                 （原厂语音资源脚本）
       ├─ 原厂逻辑：挂载 /ivres、chmod ...
       └─ 本应用追加的钩子（文件末尾）：
            # CS11_PERM_ROOT_HOOK
            [ -x /system/xbin/cs11-perm-root.sh ] && \
              /system/bin/busybox setsid /system/bin/sh /system/xbin/cs11-perm-root.sh \
              </dev/null >/dev/null 2>&1 &
                 │
                 ▼
       /system/xbin/cs11-perm-root.sh
         ├─ 等待 /data/local 就绪（最多 15 秒）
         ├─ 读取 /proc/sys/kernel/random/boot_id 去重（同一次开机只跑一次）
         ├─ 启动 /system/xbin/daemonsu --auto-daemon
         │     （若没有 daemonsu，则回退启动 /system/xbin/ku.sud -d）
         ├─ 等待 sys.boot_completed=1（最多 120 秒），再确认 daemonsu 仍在
         │     不在则补拉一次
         ├─ 若 /data/local/.cs11_no_wifi_adb 不存在：
         │     setprop persist.adb.tcp.port 5555
         │     setprop service.adb.tcp.port 5555
         │     stop adbd; start adbd
         └─ 日志写入 /data/local/cs11_root.log（保留最近 80 行）
```

`daemonsu` 起来之后，`su` 请求会进入 SuperSU，由 `/system/app/Superuser.apk` 弹出授权框。

如果实际选中的是另外两个入口，钩子的触发时机不同：

- `/system/etc/init.carspeed.sh`：由 `on property:dev.bootcomplete=1` 触发；脚本末尾有 `wait $logcat_carspeed_pid`，所以钩子必须插在 `#!/system/bin/sh` 之后，不能追加在末尾；
- `/system/bin/start_usbmuxd.sh`：由 `on property:service.adbusbmuxd.enable=1` 触发；脚本是 `while true` 循环，同样把钩子插在 shebang 之后。

### 5. 安装步骤与恢复限制

`installSuperSUAndHook()` 会分步替换系统文件。中途失败或断电可能留下部分修改，清理临时文件和恢复单个脚本都无法恢复全部旧文件。

1. **预检 `[0/8]`**
   - 检查 `/system/bin/busybox` 存在；
   - 从 `/init*.rc` 解析出的候选中选择目标：优先 `/system/etc/iflytek.sh`，其次 `/system/etc/init.carspeed.sh`，再其次 `/system/bin/start_usbmuxd.sh`（仅当 `service.adbusbmuxd.enable=1`）；脚本必须存在、不是符号链接、`sh -n` 语法通过；
   - 检查目标脚本的 `.orig` 不是符号链接；
   - 检查 `/system` 剩余空间 ≥ 12 MB；
   - 检查 stage 目录里的 `su` 存在。
2. **`[1/8]`** `mount -o remount,rw /system`。
3. **`[2/8]`** 把 `su`、`supolicy`、`libsupol.so`、`Superuser.apk` 复制为 `/system/.../*.new`，设置权限/属主，并执行 `/system/xbin/su.new -v | grep SUPERSU` 自检；失败直接退出（KingRoot 未动）。
4. **`[3/8]`** 解除旧文件的 `chattr -i -a` 锁，删除旧的 SuperSU 目标文件（`daemonsu`、`.ext/.su`、`supolicy`、`libsupol.so`、`Superuser.apk`）；**此时仍保留 KingRoot 的 `ku.sud` / `Kinguser.apk`**。
5. **`[4/8]`** 用 `mv -f` 将 `.new` 提升为正式文件，并再次用 `su -v` 验证。
6. **`[5/8]`** 创建 `/system/bin/.ext`，复制 `daemonsu` 和 `.ext/.su`，写 `.installed_su_daemon`，统一权限/属主。
7. **`[6/8]`** 执行 `/system/xbin/su --install`；失败则停止，不清理旧 Root。
8. **`[7/8]`** 备份实际目标脚本（仅在 `.orig` 不存在时），写 `/system/xbin/cs11-perm-root.sh`：
   - `iflytek.sh`：在文件末尾追加 `# CS11_PERM_ROOT_HOOK` + 钩子行；
   - `init.carspeed.sh` / `start_usbmuxd.sh`：在 `#!/system/bin/sh` 之后插入同样两行（保留原文件权限和属主）；
   - 对目标脚本做 `sh -n`，失败则用 `.orig` 回滚并退出；成功后把目标路径写入 `/data/local/.cs11_hook_target`。
9. **`[8/8]`** 只有在 SuperSU 与开机钩子都验证通过之后，才删除 `Kinguser.apk`、`ku.sud`、`kugote`、`/system/bin/su`、`/system/bin/.usr` 等旧工具，`sync` 落盘。

其他保护：

- 脚本开头 `trap` 会在退出时清理 `/system/.../*.new` 临时文件；
- 安装脚本整体通过 `su` 的 stdin 执行，输出回显在界面右侧；
- 安装成功后如果 `daemonsu` 还没启动（首次从 KingRoot 切换的典型情况），界面会显示 **“已写入 SuperSU（待重启生效）”**，不会误报“未获取 Root”；重启按钮会提示手动重启；
- 可以在安装确认框选择 **“安装并自动重启”**（脚本末尾 `sleep 2; reboot`），或 **“仅安装（稍后重启）”**。

### 6. 有线 / 无线 ADB 管理

- **状态检测**：同时检测 `service.adb.tcp.port`、`init.svc.adbd` 与 `sys.usb.config`（回退 `sys.usb.state`），在状态面板分别展示 **有线 ADB** 和 **无线 ADB** 状态，顶部胶囊自动切换为 `无线 ADB`、`有线 ADB` 或 `ADB 关闭`。
- **开启无线 ADB (5555)**：删除 `/data/local/.cs11_no_wifi_adb`，设置 `persist.adb.tcp.port=5555` 和 `service.adb.tcp.port=5555`，重启 `adbd`。
- **关闭无线 ADB（切回有线 USB）**：写入 `/data/local/.cs11_no_wifi_adb`，将 TCP 端口属性设为 `-1`，重启 `adbd` 回到 USB 模式。
- **开启有线 USB ADB**：关闭无线 5555 端口，写入 `adb_enabled=1`，确保 `sys.usb.config` / `persist.sys.usb.config` 包含 `adb`，并重启 `adbd`。
- **关闭有线 USB ADB（停止 `adbd`）**：需确认执行；关闭无线与 USB 调试、从 USB 配置中移除 `adb` 并停止 `adbd` 服务。

> 安全提示：无线 ADB 5555 绑定在车机网络接口上，同一局域网内的设备都可能尝试连接 `adbd`。建议仅在可信网络下开启，不用时切回有线或关闭。

### 7. 显示 / 隐藏 SuperSU 图标

SuperSU 2.82 自身就带“Launcher icon”设置，其实现是：

- 在 `eu.chainfire.supersu` 的默认 SharedPreferences 里写 `icon=invisible` 或 `icon=material`；
- 并对 7 个 launcher activity-alias 执行 `PackageManager.setComponentEnabledSetting`：
  `MainActivity-TV`、`MainActivity-Emblem`、`MainActivity-Material`、`MainActivity-SuperAndy`、
  `MainActivity-Original`、`MainActivity-Chip`、`MainActivity-SuperSU`；
- 隐藏时全部禁用；恢复默认时只启用 `MainActivity-Material`。

本应用的「隐藏 / 显示 SuperSU 图标」功能位于「SuperSU 管理 ▾」菜单中（[MainActivity.java](src/com/cs11/permroot/MainActivity.java) 的 `buildSupersuIconScript()`）：

- 先 `am force-stop eu.chainfire.supersu`，避免内存中的 SuperSU 覆盖偏好；
- 修改 `/data/data/eu.chainfire.supersu/shared_prefs/eu.chainfire.supersu_preferences.xml` 中的 `icon` 值，保留其他偏好，恢复原属主并 `chmod 0600`；
- 对上述 7 个 alias 执行对应的 `pm enable` / `pm disable`；
- **默认不隐藏**，应用不会在开机或安装时自动隐藏；
- 「打开 SuperSU」使用显式组件 Intent（`eu.chainfire.supersu/.MainActivity`），即使启动器 alias 被禁用也能打开 SuperSU。

> 只隐藏桌面入口，不删除 `Superuser.apk`，授权弹窗不受影响。

### 8. 启用 / 关闭 SuperSU Pro

SuperSU 2.82 设置里的「Enable Pro」复选框，本质是它默认 SharedPreferences 里的布尔值 `freeload`。本应用的「启用 / 关闭 SuperSU Pro」位于「SuperSU 管理 ▾」菜单中：

- 先 `am force-stop eu.chainfire.supersu`；
- 修改 `/data/data/eu.chainfire.supersu/shared_prefs/eu.chainfire.supersu_preferences.xml` 中的 `<boolean name="freeload" value="true" />` 或 `value="false"`，保留其他偏好，恢复原属主并 `chmod 0600`；
- 不修改 `su` / `daemonsu`，也不安装额外的 Pro 授权包；
- 修改后需重新打开 SuperSU 使设置生效；状态面板显示 `SuperSU Pro: 已启用/未启用`。

### 9. 应用内入口

- **顶部栏**：标题与版本号、`高级维护 ▾`、`适配 / 免责`、`退出`
- **左侧栏**：状态卡片（4 枚状态胶囊 + 固定 10 行状态区）→ 2–3 行主按钮（未完成初始安装时顶部并排显示「安装 SuperSU + 永久自启」与「重启车机验证」，完成后自动隐藏；检测到 SuperSU 时底行自动露出「打开 SuperSU」）→ 操作流程与免责声明卡片
- **右侧栏**：日志标题与运行态指示 → 终端输出 / 开机日志 → 简易 Shell 输入栏（`# su` / `$ sh`、命令框、执行、快捷）→ 单行设备与风险提示

| 入口 / 按钮 | 行为 |
| --- | --- |
| 安装 SuperSU + 永久自启 | 首次安装 SuperSU、写开机钩子、清理旧 KingRoot；就绪后自动隐藏（可在「高级维护 ▾」重新调用） |
| 测试 Root (su) | 执行 `id`、`su -v`、`ps`、文件列表等并回显 |
| 刷新状态 & 日志 | 重新检测状态、探测 `/init*.rc` 并显示 `/data/local/cs11_root.log` |
| ADB 控制 ▾ | 菜单：开启 / 关闭无线 ADB (5555)、开启 / 重启有线 USB ADB、关闭有线与无线 ADB（停止 `adbd`） |
| 重启车机验证 | 执行 `sync; sleep 1; reboot`；若处于“待重启生效”状态则提示手动重启 |
| SuperSU 管理 ▾ | 菜单：打开 SuperSU、隐藏 / 显示 SuperSU 图标、启用 / 关闭 SuperSU Pro |
| 高级维护 ▾ | 菜单：安装 / 重新安装 SuperSU + 永久自启、仅配置开机自启钩子、清理卓大师 / KingRoot 残留、一键还原开机钩子（危险） |
| 适配 / 免责 | 查看适配范围、当前设备、判据、完整免责声明和项目地址 |
| 退出 | 空闲时彻底退出应用进程（执行系统任务时自动拦截） |
| 简易 Shell（`# su` / `$ sh` / 执行 / 快捷） | 在车机上执行 Shell 命令，支持 20 秒超时保护、`clear` 清屏、常用快捷命令与历史记录 |

### 10. 启动脚本探测（只读）

`/init*.rc` 在 CS11 上是 `root:root 0750`，普通 App 读不到，所以探测会借已有的 `su` 执行只读的 `cat`，再由纯 Java 的 `InitRcParser` 解析。整个过程**不写任何文件**。

解析内容：

- `service <name> <command...>` 中命令包含 `/system/.../*.sh` 或 `/sbin/.../*.sh` 的 service；
- `user`（缺省即 root）、`class`、`disabled`、`oneshot`、`seclabel`；
- 触发来源：`on <trigger>` 块里的 `start <service>` 和 `class_start <class>`；
- 属性触发会用 `getprop` 附加当前值，例如 `on property:dev.bootcomplete=1 [dev.bootcomplete=1 匹配]`。

探测结果的分类：

| 标记 | 含义 |
| --- | --- |
| `[boot]` | root service，且 `class main/core` 未 disabled，或 disabled 但由 `dev.bootcomplete=1` / `sys.boot_completed=1` 显式 `start` |
| `[条件]` | disabled，但有 `on property:...` 触发（属性当前是否匹配会显示出来） |
| `[禁用]` | disabled，且没有触发条件 |
| `[非root]` | service 指定了非 root 用户 |
| `[其他]` | 未 disabled 但不是 main/core 的 service |

在 C50 上，探测结果应是：

- `[boot]` `/system/etc/iflytek.sh`（`iflytek_cm`，`class main`，未 disabled）
- `[boot]` `/system/etc/init.carspeed.sh`（`logcat_carspeed`，`class main`，disabled，由 `dev.bootcomplete=1` 触发）
- `[条件]` `/system/bin/start_usbmuxd.sh`、`/system/etc/init.logcat.sh`、`init.logbugreport.sh`、`delete_ethroute.sh` 等
- `[禁用]` `/system/etc/init.logcopy.sh`、`setup_DVR_iptables.sh`、`enforce_arp_announce.sh`

探测结果同时用于安装时的目标选择：按 `iflytek.sh` → `init.carspeed.sh` → `start_usbmuxd.sh` 的顺序，选择第一个满足“init rc 中存在对应 root 服务、会在开机阶段启动、脚本文件存在且不是符号链接”的入口（`start_usbmuxd.sh` 还要求当前 `service.adbusbmuxd.enable=1`）。如果三个都不可用，安装会在预检阶段中止，不会修改 `/system`。

目前**还没有**通用的“任意脚本自动适配”：C55 或其它固件如果出现新的脚本名，需要先看探测结果，再决定是否把它加入受限候选。

---

## 公开前检查

本地仓库检查会列出四个第三方文件，这是预期的发布拦截。请在不含原仓库 `.git` 目录的独立源码副本中复查。

在项目根目录使用 Python 3 运行 `python3 check_public_files.py`。脚本只读取 Git 索引及未忽略的文件清单，检查是否存在发布清单以外的路径。没有 Git 仓库时使用临时索引模拟首次提交。检查不会上传文件或修改当前索引。

- 人工复核待发布的源码内容、提交历史、截图和日志，移除个人信息、内网主机名、真实 IP 与签名材料。文件名检查不能检测文件内容或历史泄漏。
- 核实启动图标和品牌元素的使用权限，详见[第三方声明](THIRD_PARTY_NOTICES.md)。本项目不代表车厂。
- 源码与安装包需分别检查。当前构建脚本仅用于本地调试。

## 构建

> 发布前请逐项核对文件清单。Git 忽略规则无法排除已跟踪文件，也不影响直接压缩目录或 APK 打包。构建脚本会把本地 `assets` 内容打进 APK。未经授权，请勿分发包含第三方组件的安装包。请勿公开签名密钥、设备日志或未脱敏的截图。

### 依赖

- JDK 9+（推荐 JDK 17；脚本使用 `javac --release 8`）
- Android SDK：
  - `platforms;android-33`（`android.jar`）
  - `build-tools;34.0.0`（`aapt2`、`d8`、`zipalign`、`apksigner`）
- `zip` 命令
- macOS / Linux（Windows 可用 WSL）

### 命令

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"   # 或 ANDROID_SDK_ROOT
./build.sh
```

产物：`CS11PermRoot.apk`（仅 v1 JAR 签名，兼容 Android 4.4.3）。

可选环境变量：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `ANDROID_HOME` / `ANDROID_SDK_ROOT` | `$HOME/Library/Android/sdk` | Android SDK 根目录 |
| `BUILD_TOOLS` | `$SDK/build-tools/34.0.0` | build-tools 目录 |
| `ANDROID_JAR` | `$SDK/platforms/android-33/android.jar` | 编译用 `android.jar` |
| `KEYSTORE` | `$DIR/debug.keystore` | 签名 keystore；不存在时自动生成调试密钥 |
| `KEYSTORE_PASS` | `android` | keystore 口令 |
| `KEY_ALIAS` | `cs11debug` | 签名 key 别名 |
| `KEY_PASS` | 同 `KEYSTORE_PASS` | key 口令 |
| `OUT_APK` | `$DIR/CS11PermRoot.apk` | 输出 APK 路径 |

说明：

- 项目不使用 Gradle / AndroidX，只有 `javac + aapt2 + d8 + zipalign + apksigner`，保持对 API 19 的兼容和极小体积；
- `debug.keystore` 只是本地调试签名，**不要提交到 Git**。未配置签名密钥时，脚本会自动生成临时调试密钥；签名变化会导致无法覆盖安装；
- APK 使用 v1 签名：Android 4.4.3 不认识 v2/v3 签名；
- `AndroidManifest.xml` 里 `minSdkVersion` / `targetSdkVersion` 都是 19。`INTERNET` 权限是 Android 4.4 上 `NetworkInterface.getNetworkInterfaces()` 读取本机 IP 所必需的，应用本身不发起网络请求；不申请任何开机自启权限；
- `Build.CPU_ABI` 是 API 21 之前的字段，代码中为了 API 19 兼容仍在使用。

### GitHub Actions 发布

`.github/workflows/release.yml` 会在推送 `v*` 标签或手动触发时构建 APK，并创建 GitHub Release，上传：

- `RootAssistant-v<versionName>.apk`
- `SHA256SUMS.txt`

如需使用固定的正式签名密钥，在仓库 Secrets 中配置：

| Secret | 说明 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | keystore 文件的 base64 |
| `ANDROID_KEYSTORE_PASSWORD` | keystore 口令 |
| `ANDROID_KEY_ALIAS` | key 别名 |
| `ANDROID_KEY_PASSWORD` | key 口令 |

未配置 `ANDROID_KEYSTORE_BASE64` 时，工作流会回退到每次临时生成的调试密钥，并在 Actions 日志中给出 warning。

发布示例：

```bash
git tag v3.9
git push origin v3.9
```

---

## 安装与使用

```bash
# 通过有线 USB ADB，或在同一可信网络下连接无线 ADB 5555
adb connect <DEVICE_IP>:5555
adb install -r CS11PermRoot.apk
adb shell am start -n com.cs11.permroot/.MainActivity
```

首次使用：

1. 确认车机已有可用 Root：`adb shell "su -c id"` 返回 `uid=0(root)`；
2. 打开 **Root 助手**，阅读并同意首次弹出的「适配说明与免责声明」，随后授权 SuperSU / 临时 Root 权限；
3. 点击 **“安装 SuperSU + 永久自启”**，选择自动重启或手动重启；
4. 重启后，重新打开应用，点击 **“测试 Root (su)”** 确认 `SuperSU` 与开机钩子均已就绪；
5. 按需在 **“高级维护 ▾”** 中清理卓大师 / KingRoot 残留，并在 **“ADB 控制 ▾”** 中按需关闭无线 ADB 或切换至有线 USB 模式。

> 如果车机没有 Root，安装按钮会因拿不到 `su` 而失败；本应用无法自行提权。

### 验证

```bash
adb shell "su -c 'id; /system/xbin/su -v'"
# uid=0(root) gid=0(root)
# 2.82:SUPERSU

adb shell "su -c 'ps | grep daemonsu'"
adb shell "su -c 'cat /data/local/cs11_root.log'"
adb shell "su -c 'cat /data/local/.cs11_hook_target'"   # 看实际挂钩的是哪个脚本
adb shell "su -c 'cat /system/etc/iflytek.sh'"           # 如果目标是 iflytek.sh
adb shell "su -c 'ls -l /system/xbin/su /system/xbin/daemonsu /system/app/Superuser.apk'"
```

正常开机日志里应能看到：

```text
[YYYY-MM-DD HH:MM:SS] === boot start uid=0 boot_id=******** ===
[YYYY-MM-DD HH:MM:SS] launched /system/xbin/daemonsu --auto-daemon (su=2.82:SUPERSU)
[YYYY-MM-DD HH:MM:SS] verified daemonsu running
[YYYY-MM-DD HH:MM:SS] wifi adb ready: port=5555 adbd=running
[YYYY-MM-DD HH:MM:SS] === boot done ===
```

### 还原 / 卸载

- **还原开机钩子**：在「高级维护 ▾」中点“一键还原开机钩子”。它会扫描 `/system/etc/*.sh`、`/system/bin/*.sh`，移除实际目标脚本中的钩子行、删除 `/system/xbin/cs11-perm-root.sh` 和目标记录文件，写回前用 `sh -n` 校验，校验失败会保留原文件；不删除 SuperSU 本体。
- **完全移除 SuperSU**：本应用不提供卸载 SuperSU 的功能。如需彻底移除，请先备份并自行处理 `/system` 中的 SuperSU 文件，或刷回原厂系统镜像。
- 卸载本应用（`adb uninstall com.cs11.permroot`）**不会**自动移除开机钩子；请先在应用内还原钩子。

---

## 目录结构

```text
.
├── docs/images/cs11-main.png        # 主界面截图
├── AndroidManifest.xml              # 包名、权限、启动 Activity（不自启动）
├── build.sh                         # 无 Gradle 的构建脚本
├── src/com/cs11/permroot/
│   ├── MainActivity.java            # UI + 简易 Shell + 安装/还原/状态/ADB 逻辑
│   └── InitRcParser.java            # /init*.rc 只读解析（启动脚本探测）
├── res/drawable-*/ic_launcher.png   # 五档应用图标（mdpi ~ xxxhdpi）
├── assets/supersu/                  # 本地构建用，公开导出时排除四个第三方二进制
│   ├── su
│   ├── supolicy
│   ├── libsupol.so
│   ├── Superuser.apk
│   └── README.md                    # 来源与 SHA-256
├── README.md
├── THIRD_PARTY_NOTICES.md
├── LICENSE                          # MIT（项目原创源码及文档）
└── .gitignore
```

---

## 已知限制与安全注意事项

- **不是通用 Root 工具**：仅支持 CS11（ARMv7 / API 19 / BusyBox，以及 `iflytek.sh` / `init.carspeed.sh` / `start_usbmuxd.sh` 候选）；预检无法确认具体车型和固件，不能据此判定兼容性；
- **首次安装必须有 Root**：没有内核 exploit，不能从零提权；
- **依赖 BusyBox**：脚本硬编码 `/system/bin/busybox`，并需要 `setsid`、`chattr`、`df`、`awk`、`mktemp`、`sed` 等 applet；
- **修改 `/system`**：安装/还原会 remount `/system` 为 rw；请确保有备份和恢复手段；
- **A/B 双槽 OTA**：CS11 为 A/B 双槽，OTA 切换槽位可能导致 Root 失效。请遵循厂商的安全更新建议；
- **无线 ADB 风险**：5555 暴露在局域网上，不用时请关闭；
- **SuperSU 2.82-SR5 较老**：仅用于 Android 4.4 老设备；SuperSU 是第三方组件，不在本仓库的 MIT 许可范围内，分发前请确认其许可条款；
- **签名**：默认使用自动生成的调试密钥；仅供本地调试，不能用于正式发布；
- **测试范围**：在一台 **C50** 车机上验证了 SuperSU system-mode 安装、重启自启和 `iflytek.sh` 开机钩子；**C55 未验证**。多候选回退（`init.carspeed.sh` / `start_usbmuxd.sh`）、有线/无线 ADB 开关、SuperSU 图标隐藏、SuperSU Pro 开关、内置简易 Shell、钩子还原等主要经过代码审查、构建验证和本地测试，尚未全部实车验证；不同固件批次可能存在差异；
- **没有自动单元测试 / CI**：验证主要依赖 `build.sh` 编译与真机操作，欢迎提交改进。

---

## 第三方组件与许可

- 本项目原创源码与文档：**MIT License**，见 [LICENSE](LICENSE)。
- `assets/supersu/` 中的 SuperSU v2.82-SR5 二进制来自 Chainfire 的官方刷机包，**不适用 MIT**，版权归 Chainfire 所有。详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和 [assets/supersu/README.md](assets/supersu/README.md)。
- 本项目与 Chainfire / SuperSU 官方、领克 / 吉利 / eCarX 均无关联。

---

## 免责声明

仅限在本人所有或已获得明确授权的设备上依法使用。请遵守当地法规、车辆安全要求和适用的许可协议。请勿在行驶中操作，也不要在依赖车机功能保障安全时安装或重启。

本工具会修改系统文件，可能造成车机无法启动、车辆相关功能异常、数据丢失、网络暴露、更新失败或影响保修。操作前请备份重要数据，并确认有适用于当前固件的恢复方案。还原开机钩子或卸载应用均不能恢复全部系统改动。

本项目按现状提供。在适用法律允许的范围内，作者及贡献者不提供任何明示或暗示的担保，包括适销性、特定用途适用性及不侵权担保，也不承担因使用或无法使用本项目产生的损失或责任。依法不得排除或限制的责任不受影响。具体软件许可条款见 [LICENSE](LICENSE)。第三方组件适用各自的许可条款。

主界面左下角常驻显示操作流程与简短免责声明，右下角显示当前设备与简短风险提示；首次启动及顶部「适配 / 免责」弹窗可查看完整免责声明，并以本节为准。
