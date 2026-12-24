package com.cs11.permroot;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.method.ScrollingMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Root 助手主界面。系统操作依赖设备已有的 su 权限。
 * 仅 C50 有实车测试记录，C55 尚未验证。
 */
public class MainActivity extends Activity implements View.OnClickListener {

    private static final String HOOK_MARKER = "CS11_PERM_ROOT_HOOK";
    private static final String IFLYTEK_PATH = "/system/etc/iflytek.sh";
    private static final String CARSPEED_PATH = "/system/etc/init.carspeed.sh";
    private static final String USB_MUX_PATH = "/system/bin/start_usbmuxd.sh";
    private static final String[] HOOK_CANDIDATE_PATHS = new String[]{
            IFLYTEK_PATH, CARSPEED_PATH, USB_MUX_PATH
    };
    private static final String HOOK_TARGET_RECORD = "/data/local/.cs11_hook_target";
    private static final String HELPER_PATH = "/system/xbin/cs11-perm-root.sh";
    private static final String HOOK_LINE = "[ -x " + HELPER_PATH
            + " ] && /system/bin/busybox setsid /system/bin/sh " + HELPER_PATH + " </dev/null >/dev/null 2>&1 &";
    private static final String LOG_PATH = "/data/local/cs11_root.log";
    private static final String BOOT_ID_PATH = "/proc/sys/kernel/random/boot_id";
    private static final String PENDING_REBOOT_BOOT_ID = "pendingRebootBootId";
    private static final String DISCLAIMER_ACCEPTED_KEY = "disclaimerAccepted_v1";
    private static final String LAST_INSTALL_READY_KEY = "lastInstallReady";
    private static final String LAST_SUPERSU_INSTALLED_KEY = "lastSupersuInstalled";
    private static final String PENDING_REBOOT_LABEL = "已写入 SuperSU（待重启生效）";
    private static final String REBOOT_BUTTON_LABEL = "重启车机验证";
    private static final String MANUAL_REBOOT_LABEL = "请重启车机系统";
    private static final String MANUAL_REBOOT_HINT = "请通过车机系统支持的方式重启，重启后再打开本应用验证。";

    private static final String[] SUPERSU_ASSETS = new String[]{
            "su", "supolicy", "libsupol.so", "Superuser.apk"
    };
    private static final String SUPERSU_PACKAGE = "eu.chainfire.supersu";
    private static final String SUPERSU_ACTIVITY = "eu.chainfire.supersu.MainActivity";
    private static final String SUPERSU_PREF_FILE =
            "/data/data/eu.chainfire.supersu/shared_prefs/eu.chainfire.supersu_preferences.xml";
    private static final String SUPERSU_ICON_INVISIBLE_XML = "<string name=\"icon\">invisible</string>";
    private static final String SEC_PS = "__CS11_SEC_PS__";
    private static final String SEC_SUV = "__CS11_SEC_SUV__";
    private static final String SEC_PROP = "__CS11_SEC_PROP__";
    private static final String SEC_ID = "__CS11_SEC_ID__";
    private static final String SEC_INITRC = "__CS11_SEC_INITRC__";
    private static final String SEC_SUPREF = "__CS11_SEC_SUPREF__";
    // 仓库地址
    private static final String PROJECT_URL = "https://github.com/tubimasky/cs11-perm-root";

    private static final String HELPER_SCRIPT =
            "#!/system/bin/sh\n" +
            "# CS11 Permanent Root (SuperSU v2.82) & Wireless ADB Boot Helper\n" +
            "BB=/system/bin/busybox\n" +
            "LOG=/data/local/cs11_root.log\n" +
            "MARK=/data/local/.cs11_root_boot_id\n" +
            "\n" +
            "log() {\n" +
            "    TS=$(TZ=CST-8 $BB date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)\n" +
            "    echo \"[$TS] $1\" >> \"$LOG\" 2>/dev/null\n" +
            "    chmod 644 \"$LOG\" 2>/dev/null\n" +
            "}\n" +
            "\n" +
            "i=0\n" +
            "while [ ! -d /data/local ] && [ $i -lt 15 ]; do\n" +
            "    sleep 1\n" +
            "    i=$((i + 1))\n" +
            "done\n" +
            "\n" +
            "BOOTID=$(cat /proc/sys/kernel/random/boot_id 2>/dev/null)\n" +
            "if [ -n \"$BOOTID\" ] && [ -f \"$MARK\" ] && [ \"$(cat \"$MARK\" 2>/dev/null)\" = \"$BOOTID\" ]; then\n" +
            "    exit 0\n" +
            "fi\n" +
            "[ -n \"$BOOTID\" ] && echo \"$BOOTID\" > \"$MARK\" 2>/dev/null\n" +
            "\n" +
            "if [ -f \"$LOG\" ]; then\n" +
            "    $BB tail -n 80 \"$LOG\" > \"${LOG}.tmp\" 2>/dev/null && $BB mv \"${LOG}.tmp\" \"$LOG\" 2>/dev/null\n" +
            "fi\n" +
            "\n" +
            "log \"=== boot start uid=$($BB id -u 2>/dev/null) boot_id=${BOOTID} ===\"\n" +
            "\n" +
            "if [ -x /system/xbin/daemonsu ]; then\n" +
            "    $BB setsid /system/xbin/daemonsu --auto-daemon </dev/null >/dev/null 2>&1 &\n" +
            "    SUV=$(/system/xbin/su -v 2>/dev/null || echo unknown)\n" +
            "    log \"launched /system/xbin/daemonsu --auto-daemon (su=${SUV})\"\n" +
            "elif [ -x /system/xbin/ku.sud ]; then\n" +
            "    $BB setsid /system/xbin/ku.sud -d </dev/null >/dev/null 2>&1 &\n" +
            "    log \"launched /system/xbin/ku.sud -d\"\n" +
            "else\n" +
            "    log \"WARN: neither daemonsu nor ku.sud found\"\n" +
            "fi\n" +
            "\n" +
            "w=0\n" +
            "while [ $w -lt 60 ]; do\n" +
            "    bc=$(getprop sys.boot_completed 2>/dev/null)\n" +
            "    [ \"$bc\" = \"1\" ] && break\n" +
            "    sleep 2\n" +
            "    w=$((w + 1))\n" +
            "done\n" +
            "sleep 3\n" +
            "\n" +
            "if [ -x /system/xbin/daemonsu ]; then\n" +
            "    if ps 2>/dev/null | $BB grep -q \"daemonsu\"; then\n" +
            "        log \"verified daemonsu running\"\n" +
            "    else\n" +
            "        $BB setsid /system/xbin/daemonsu --auto-daemon </dev/null >/dev/null 2>&1 &\n" +
            "        sleep 1\n" +
            "        log \"re-launched daemonsu after boot_completed\"\n" +
            "    fi\n" +
            "elif [ -x /system/xbin/ku.sud ]; then\n" +
            "    if ps 2>/dev/null | $BB grep -q \"ku\\.sud\"; then\n" +
            "        log \"verified ku.sud daemon running\"\n" +
            "    else\n" +
            "        $BB setsid /system/xbin/ku.sud -d </dev/null >/dev/null 2>&1 &\n" +
            "        sleep 1\n" +
            "        log \"re-launched ku.sud -d after boot_completed\"\n" +
            "    fi\n" +
            "fi\n" +
            "\n" +
            "if [ ! -f /data/local/.cs11_no_wifi_adb ]; then\n" +
            "    setprop persist.adb.tcp.port 5555\n" +
            "    setprop service.adb.tcp.port 5555\n" +
            "    stop adbd\n" +
            "    sleep 1\n" +
            "    start adbd\n" +
            "    sleep 1\n" +
            "    log \"wifi adb ready: port=$(getprop service.adb.tcp.port) adbd=$(getprop init.svc.adbd)\"\n" +
            "else\n" +
            "    log \"wifi adb skipped by flag\"\n" +
            "fi\n" +
            "\n" +
            "log \"=== boot done ===\"\n" +
            "exit 0\n";

    // 深色座舱色板（背景/文字 + 5 组语义 Tone）
    private static final int COLOR_BG_CARD = 0xFF151B23;
    private static final int COLOR_BG_TERMINAL = 0xFF0A0E13;
    private static final int COLOR_BORDER = 0xFF26303D;
    private static final int COLOR_TEXT_PRIMARY = 0xFFF8FAFC;
    private static final int COLOR_TEXT_BODY = 0xFFCBD5E1;
    private static final int COLOR_TEXT_MUTED = 0xFF8B9BB0;
    private static final int COLOR_TEXT_SUBTLE = 0xFF64748B;
    private static final int COLOR_INFO_TEXT = 0xFF7DD3FC;

    private static final class Tone {
        final int bg;
        final int pressed;
        final int border;
        final int text;

        Tone(int bg, int pressed, int border, int text) {
            this.bg = bg;
            this.pressed = pressed;
            this.border = border;
            this.text = text;
        }
    }

    private static final Tone TONE_PRIMARY = new Tone(0xFF16A34A, 0xFF15803D, 0xFF22C55E, Color.WHITE);
    private static final Tone TONE_SECONDARY = new Tone(0xFF1E2633, 0xFF2A3547, 0xFF334155, COLOR_TEXT_PRIMARY);
    private static final Tone TONE_OK = new Tone(0xFF0F2922, 0xFF14382E, 0xFF15803D, 0xFF6EE7B7);
    private static final Tone TONE_WARN = new Tone(0xFF2B1F0E, 0xFF3B2A12, 0xFFB45309, 0xFFFCD34D);
    private static final Tone TONE_DANGER = new Tone(0xFF2B1317, 0xFF3B1A20, 0xFFB91C1C, 0xFFFCA5A5);

    private static final int BADGE_NEUTRAL = 0;
    private static final int BADGE_OK = 1;
    private static final int BADGE_WARN = 2;
    private static final int BADGE_ERROR = 3;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<Button> actionButtons = new ArrayList<Button>();
    private boolean pendingRebootInActivity;
    private Button adbToggleButton;
    private volatile boolean wifiAdbEnabled;
    private volatile boolean usbAdbEnabled;
    private volatile boolean supersuIconHidden;
    private volatile boolean supersuProEnabled;
    private volatile boolean installReady;
    private volatile boolean taskRunning;
    private volatile boolean exitRequested;
    private volatile String bootScriptsSummary = "未探测";
    private LinearLayout setupTopSlot;
    private Button openSuperSuButton;

    private TextView maintenanceHeaderBtn;
    private TextView aboutHeaderBtn;
    private TextView exitHeaderBtn;
    private TextView verBadgeView;
    private Button installButton;
    private Button testButton;
    private Button refreshButton;
    private Button superSuMenuBtn;
    private float cachedDensity;

    private TextView badgeRoot;
    private TextView badgeEngine;
    private TextView badgeHook;
    private TextView badgeAdb;
    private ProgressBar busyProgress;
    private TextView tvBusyState;

    private TextView tvStatus;
    private TextView tvOutput;
    private ScrollView svOutput;
    private Button rebootButton;
    private boolean rebootPendingInUi;

    private EditText etShellCmd;
    private TextView shellModeBtn;
    private Button shellRunBtn;
    private Button shellQuickBtn;
    private volatile boolean shellUseRoot = true;
    private final List<String> shellHistory = new ArrayList<String>();
    private static final int MAX_CMD_OUTPUT_CHARS = 65536;
    private final Object outputLock = new Object();
    private String currentOutputText = "";
    // 启动状态只在主线程合并。首次绘制和偏好读取的先后顺序不固定。
    private boolean firstFrameDrawn;
    private boolean startupLoaded;
    private boolean disclaimerAccepted;
    private String versionName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 静态深色扁平界面使用 16-bit RGB_565 帧缓冲，将窗口 Ashmem 占用直接减半
        getWindow().setFormat(PixelFormat.RGB_565);
        cachedDensity = getResources().getDisplayMetrics().density;
        submitTask(new Runnable() {
            @Override
            public void run() {
                SharedPreferences prefs = getPreferences(MODE_PRIVATE);
                final boolean accepted = prefs.getBoolean(DISCLAIMER_ACCEPTED_KEY, false);
                final boolean ready = prefs.getBoolean(LAST_INSTALL_READY_KEY, false);
                final boolean installed = prefs.getBoolean(LAST_SUPERSU_INSTALLED_KEY, false);
                final String version = readVersionName();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        versionName = version;
                        if (!version.isEmpty()) {
                            verBadgeView.setText("v" + version);
                            verBadgeView.setVisibility(View.VISIBLE);
                        }
                        installReady = ready;
                        setupTopSlot.setVisibility(ready ? View.GONE : View.VISIBLE);
                        openSuperSuButton.setVisibility(installed ? View.VISIBLE : View.GONE);
                        disclaimerAccepted = accepted;
                        startupLoaded = true;
                        continueStartup();
                    }
                });
            }
        });

        final View root = buildUi();
        applyActionState(false);
        aboutHeaderBtn.setEnabled(false);
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                root.getViewTreeObserver().removeOnPreDrawListener(this);
                // 绘制遍历返回后再执行，不等待整个消息队列空闲。
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        firstFrameDrawn = true;
                        continueStartup();
                    }
                });
                return true;
            }
        });
    }

    private void continueStartup() {
        if (!firstFrameDrawn || !startupLoaded || isFinishing() || isDestroyed()) return;
        aboutHeaderBtn.setEnabled(true);
        if (disclaimerAccepted) {
            refreshStatus();
        } else {
            showDisclaimerDialog(true);
        }
    }

    @Override
    public void onClick(View v) {
        if (v == maintenanceHeaderBtn) {
            if (!taskRunning) showMaintenanceMenu();
        } else if (v == aboutHeaderBtn) {
            showDisclaimerDialog(false);
        } else if (v == exitHeaderBtn) {
            requestCleanExit();
        } else if (v == installButton) {
            promptInstallSuperSU();
        } else if (v == rebootButton) {
            promptRebootDevice();
        } else if (v == testButton) {
            testRoot();
        } else if (v == refreshButton) {
            refreshStatus();
        } else if (v == adbToggleButton) {
            showAdbMenu();
        } else if (v == openSuperSuButton) {
            openSuperSUApp();
        } else if (v == superSuMenuBtn) {
            showSuperSUMenu();
        } else if (v == shellModeBtn) {
            shellUseRoot = !shellUseRoot;
            updateShellModeButton();
        } else if (v == shellRunBtn) {
            runShellCommand(etShellCmd.getText().toString());
        } else if (v == shellQuickBtn) {
            showShellQuickMenu();
        }
    }

    private void showDisclaimerDialog(final boolean requireAccept) {
        StringBuilder msg = new StringBuilder();
        msg.append("【适配范围】\n");
        msg.append("领克 CS11 车机（C50 已实测；C55 未验证）\n");
        msg.append("判据：SDK 19 + BRAND=Freescale + MODEL=CS11\n\n");
        msg.append("【当前设备】\n");
        msg.append(Build.MODEL).append(" / ").append(Build.PRODUCT)
                .append(" / Android ").append(Build.VERSION.RELEASE)
                .append(" / ").append(Build.CPU_ABI).append("\n");
        if (!isCs11Device()) {
            msg.append("⚠ 当前设备不匹配 CS11 判据，系统修改操作将被自动拦截。\n");
        }
        msg.append("\n【免责声明】\n");
        msg.append("仅限本人所有或已获授权的设备。修改 /system 可能导致无法启动、车辆功能异常、数据丢失、网络暴露或保修失效。请停车、保持供电并确认有恢复方案，风险自担。\n\n");
        msg.append("【项目地址】\n").append(PROJECT_URL);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("适配说明与免责声明" + (versionName.isEmpty() ? "" : " (v" + versionName + ")"))
                .setMessage(msg.toString());
        if (requireAccept) {
            builder.setCancelable(false)
                    .setPositiveButton("我已知晓并同意", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            getPreferences(MODE_PRIVATE).edit()
                                    .putBoolean(DISCLAIMER_ACCEPTED_KEY, true)
                                    .apply();
                            refreshStatus();
                        }
                    })
                    .setNegativeButton("退出应用", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            exitRequested = true;
                            finish();
                        }
                    });
        } else {
            builder.setPositiveButton("我知道了", null);
        }
        builder.show();
    }

    private void submitTask(Runnable task) {
        if (executor.isShutdown() || isFinishing() || isDestroyed()) {
            setButtonsEnabled(true);
            return;
        }
        try {
            executor.execute(task);
        } catch (RejectedExecutionException e) {
            setButtonsEnabled(true);
        }
    }

    private void requestCleanExit() {
        if (taskRunning) {
            new AlertDialog.Builder(this)
                    .setTitle("正在执行系统任务")
                    .setMessage("当前仍有命令或 /system 写入任务在执行，为避免留下半写状态，请等待右上角显示「就绪」后再退出。")
                    .setPositiveButton("我知道了", null)
                    .show();
            return;
        }
        exitRequested = true;
        finish();
    }

    @Override
    public void onBackPressed() {
        requestCleanExit();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacksAndMessages(null);
        // 不要 shutdownNow：正在往 /system 写 su 的脚本必须跑完，中断会留下半写状态
        executor.shutdown();
        if (exitRequested && !taskRunning) {
            // 仅在用户主动退出且无后台写入任务时彻底结束进程，不残留后台内存；
            // 已安装的 SuperSU / daemonsu / 开机钩子 / ADB 均独立于本进程运行，不受影响。
            android.os.Process.killProcess(android.os.Process.myPid());
        }
    }

    private int dp(int v) {
        return Math.round(v * cachedDensity);
    }

    private GradientDrawable roundBg(int color, int radiusDp) {
        return roundBorderBg(color, 0, 0, radiusDp);
    }

    private GradientDrawable roundBorderBg(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0 && strokeColor != 0) {
            d.setStroke(dp(strokeDp), strokeColor);
        }
        return d;
    }

    private Drawable buttonBg(Tone tone) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},
                roundBorderBg(tone.pressed, tone.border, 1, 10));
        states.addState(new int[]{},
                roundBorderBg(tone.bg, tone.border, 1, 10));
        return states;
    }

    private void applyButtonStyle(Button b, Tone tone, int textColor) {
        b.setBackground(buttonBg(tone));
        b.setTextColor(textColor);
    }

    private Button makeStyledBtn(String text, Tone tone, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(tone.text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setBackground(buttonBg(tone));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        lp.setMargins(dp(4), dp(5), dp(4), dp(5));
        b.setLayoutParams(lp);
        b.setOnClickListener(listener);
        actionButtons.add(b);
        return b;
    }

    private Button makePrimaryBtn(String text, View.OnClickListener listener) {
        Button b = makeStyledBtn(text, TONE_PRIMARY, listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1f);
        lp.setMargins(dp(4), dp(5), dp(4), dp(5));
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeSecondaryBtn(String text, View.OnClickListener listener) {
        return makeStyledBtn(text, TONE_SECONDARY, listener);
    }

    private Button makeWarnBtn(String text, View.OnClickListener listener) {
        return makeStyledBtn(text, TONE_WARN, listener);
    }

    private void setToggleBtnActive(Button b, boolean active) {
        if (b == null) return;
        if (active) {
            applyButtonStyle(b, TONE_OK, TONE_OK.text);
        } else {
            applyButtonStyle(b, TONE_SECONDARY, COLOR_TEXT_BODY);
        }
    }

    private void updateInstallVisibility(final boolean alreadyInstalled, final boolean hasSuperSuPkg) {
        installReady = alreadyInstalled;
        SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        SharedPreferences.Editor editor = null;
        if (prefs.getBoolean(LAST_INSTALL_READY_KEY, false) != alreadyInstalled) {
            editor = prefs.edit().putBoolean(LAST_INSTALL_READY_KEY, alreadyInstalled);
        }
        if (prefs.getBoolean(LAST_SUPERSU_INSTALLED_KEY, false) != hasSuperSuPkg) {
            if (editor == null) editor = prefs.edit();
            editor.putBoolean(LAST_SUPERSU_INSTALLED_KEY, hasSuperSuPkg);
        }
        if (editor != null) {
            editor.apply();
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                if (setupTopSlot != null) {
                    setupTopSlot.setVisibility(alreadyInstalled ? View.GONE : View.VISIBLE);
                }
                if (openSuperSuButton != null) {
                    openSuperSuButton.setVisibility(hasSuperSuPkg ? View.VISIBLE : View.GONE);
                }
            }
        });
    }

    private void promptInstallSuperSU() {
        new AlertDialog.Builder(MainActivity.this)
                .setTitle("离线安装 SuperSU v2.82 + 永久自启")
                .setMessage("仅限获授权的设备。请停车、保持供电并确认已有备份和恢复手段。安装会修改 /system、清理旧工具，可能丢失数据或无法启动，无法保证完整回滚。未禁用无线 ADB 时，重启后可能开放 5555 端口。是否继续？")
                .setPositiveButton("安装并自动重启", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        installSuperSUAndHook(true);
                    }
                })
                .setNeutralButton("仅安装（稍后重启）", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        installSuperSUAndHook(false);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showSuperSUMenu() {
        String[] items = new String[]{
                "打开 SuperSU",
                (supersuIconHidden ? "显示 SuperSU 图标（当前：已隐藏）" : "隐藏 SuperSU 图标（当前：显示）"),
                (supersuProEnabled ? "关闭 SuperSU Pro（当前：已启用）" : "启用 SuperSU Pro（当前：未启用）")
        };
        new AlertDialog.Builder(this)
                .setTitle("SuperSU 管理")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            openSuperSUApp();
                        } else if (which == 1) {
                            setSupersuIconHidden(!supersuIconHidden);
                        } else if (which == 2) {
                            toggleSuperSUPro();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void promptRebootDevice() {
        confirmAction("重启车机",
                "请确认车辆已安全停放。重启期间车机功能会中断。重启进桌面等约 10 秒后，打开本应用或 SuperSU 即可验证永久 Root 与无线 ADB 5555。是否重启？",
                new Runnable() {
                    @Override
                    public void run() {
                        rebootDevice();
                    }
                });
    }

    private void showMaintenanceMenu() {
        String[] items = new String[]{
                installReady ? "重新安装 SuperSU + 永久自启" : "安装 SuperSU + 永久自启",
                "仅配置开机自启钩子",
                "清理卓大师 / KingRoot 残留",
                rebootPendingInUi ? MANUAL_REBOOT_LABEL : "重启车机",
                "一键还原开机钩子（危险）"
        };
        new AlertDialog.Builder(this)
                .setTitle("高级维护")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            promptInstallSuperSU();
                        } else if (which == 1) {
                            confirmAction("仅配置开机自启钩子",
                                    "将修改系统启动脚本，可能影响车机启动。未禁用无线 ADB 时，重启后可能开放 5555 端口。请确认车辆已停稳、网络隔离且已有备份。是否继续？",
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            installHookOnly();
                                        }
                                    });
                        } else if (which == 2) {
                            confirmAction("清理卓大师与 KingRoot 残留",
                                    "将删除相关应用数据，无法撤销。仅在检测到 SuperSU 已就绪时执行：\n卸载卓大师 (com.nb.roottool)，解除 chattr 锁并删除 KingUser / ku.sud / kugote 等残留。是否继续？",
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            cleanupKingRootAndZhuodashi();
                                        }
                                    });
                        } else if (which == 3) {
                            if (rebootPendingInUi) {
                                setOutputText(PENDING_REBOOT_LABEL + "\n" + MANUAL_REBOOT_HINT);
                            } else {
                                promptRebootDevice();
                            }
                        } else if (which == 4) {
                            confirmAction("移除本应用的开机钩子",
                                    "将从启动脚本中移除本应用写入的钩子，并清理辅助脚本。此操作不会卸载 SuperSU 或恢复全部系统文件。是否继续？",
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            uninstallHookOnly();
                                        }
                                    });
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private TextView makeStatusBadge(String text) {
        TextView badge = new TextView(this);
        badge.setText(text);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setGravity(Gravity.CENTER);
        badge.setSingleLine(true);
        badge.setEllipsize(TextUtils.TruncateAt.END);
        badge.setPadding(dp(6), dp(5), dp(6), dp(5));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        badge.setLayoutParams(lp);
        styleStatusBadge(badge, text, BADGE_NEUTRAL);
        return badge;
    }

    private void styleStatusBadge(TextView badge, String text, int state) {
        if (badge == null) return;
        Tone tone;
        int fg;
        switch (state) {
            case BADGE_OK:
                tone = TONE_OK;
                fg = tone.text;
                break;
            case BADGE_WARN:
                tone = TONE_WARN;
                fg = tone.text;
                break;
            case BADGE_ERROR:
                tone = TONE_DANGER;
                fg = tone.text;
                break;
            default:
                tone = TONE_SECONDARY;
                fg = COLOR_TEXT_MUTED;
                break;
        }
        badge.setBackground(roundBorderBg(tone.bg, tone.border, 1, 7));
        badge.setTextColor(fg);
        badge.setText("● " + text);
    }

    private void updateStatusBadges(final String rootLabel, final int rootState,
                                    final String engineLabel, final int engineState,
                                    final String hookLabel, final int hookState,
                                    final String adbLabel, final int adbState) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                styleStatusBadge(badgeRoot, rootLabel, rootState);
                styleStatusBadge(badgeEngine, engineLabel, engineState);
                styleStatusBadge(badgeHook, hookLabel, hookState);
                styleStatusBadge(badgeAdb, adbLabel, adbState);
            }
        });
    }

    private View makeDivider(int verticalMarginDp) {
        View divider = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(0, dp(verticalMarginDp), 0, dp(verticalMarginDp));
        divider.setLayoutParams(lp);
        divider.setBackgroundColor(COLOR_BORDER);
        return divider;
    }

    private LinearLayout makeRow(Button leftBtn, Button rightBtn) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        row.addView(leftBtn);
        row.addView(rightBtn);
        return row;
    }

    private TextView makeLabel(String text, int sizeSp) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(COLOR_TEXT_MUTED);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        return label;
    }

    private String buildStatusSkeletonText() {
        return "Root 权限  : 检测中...\n"
                + "Root 引擎  : 检测中...\n"
                + "SU 版本    : 检测中...\n"
                + "SuperSU Pro: 检测中...\n"
                + "旧工具残留 : 检测中...\n"
                + "开机钩子   : 检测中...\n"
                + "启动脚本   : 检测中...\n"
                + "有线 ADB   : 检测中...\n"
                + "无线 ADB   : 检测中...\n"
                + "本机 IP    : 检测中...";
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        // 背景色由 AppTheme 的 android:windowBackground 提供，避免全屏重复绘制（Overdraw）
        root.setPadding(dp(16), dp(12), dp(16), dp(12));

        // Header bar: Title + version pill + subtitle
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setBaselineAligned(false);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(getTitle());
        title.setTextColor(COLOR_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        headerRow.addView(title);

        verBadgeView = new TextView(this);
        verBadgeView.setTextColor(COLOR_INFO_TEXT);
        verBadgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        verBadgeView.setTypeface(Typeface.DEFAULT_BOLD);
        verBadgeView.setBackground(roundBorderBg(TONE_SECONDARY.bg, TONE_SECONDARY.border, 1, 6));
        verBadgeView.setPadding(dp(7), dp(2), dp(7), dp(2));
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        verLp.setMargins(dp(8), 0, 0, 0);
        verBadgeView.setLayoutParams(verLp);
        verBadgeView.setVisibility(View.GONE);
        headerRow.addView(verBadgeView);

        View headerSpacer = new View(this);
        headerSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        headerRow.addView(headerSpacer);

        maintenanceHeaderBtn = new TextView(this);
        maintenanceHeaderBtn.setText("高级维护 ▾");
        maintenanceHeaderBtn.setTextColor(COLOR_TEXT_BODY);
        maintenanceHeaderBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        maintenanceHeaderBtn.setTypeface(Typeface.DEFAULT_BOLD);
        maintenanceHeaderBtn.setBackground(buttonBg(TONE_SECONDARY));
        maintenanceHeaderBtn.setPadding(dp(10), dp(5), dp(10), dp(5));
        maintenanceHeaderBtn.setClickable(true);
        LinearLayout.LayoutParams maintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        maintLp.setMargins(0, 0, dp(8), 0);
        maintenanceHeaderBtn.setLayoutParams(maintLp);
        maintenanceHeaderBtn.setOnClickListener(this);
        headerRow.addView(maintenanceHeaderBtn);

        aboutHeaderBtn = new TextView(this);
        aboutHeaderBtn.setText("适配 / 免责");
        aboutHeaderBtn.setTextColor(COLOR_TEXT_BODY);
        aboutHeaderBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        aboutHeaderBtn.setTypeface(Typeface.DEFAULT_BOLD);
        aboutHeaderBtn.setBackground(buttonBg(TONE_SECONDARY));
        aboutHeaderBtn.setPadding(dp(10), dp(5), dp(10), dp(5));
        aboutHeaderBtn.setClickable(true);
        aboutHeaderBtn.setOnClickListener(this);
        headerRow.addView(aboutHeaderBtn);

        exitHeaderBtn = new TextView(this);
        exitHeaderBtn.setText("退出");
        exitHeaderBtn.setTextColor(TONE_DANGER.text);
        exitHeaderBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        exitHeaderBtn.setTypeface(Typeface.DEFAULT_BOLD);
        exitHeaderBtn.setBackground(buttonBg(TONE_DANGER));
        exitHeaderBtn.setPadding(dp(12), dp(5), dp(12), dp(5));
        exitHeaderBtn.setClickable(true);
        LinearLayout.LayoutParams exitLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        exitLp.setMargins(dp(8), 0, 0, 0);
        exitHeaderBtn.setLayoutParams(exitLp);
        exitHeaderBtn.setOnClickListener(this);
        headerRow.addView(exitHeaderBtn);
        root.addView(headerRow);

        TextView subtitle = makeLabel("CS11 · ARMv7 · 离线安装SuperSU · 还原仅移除开机钩子", 12);
        subtitle.setPadding(0, dp(3), 0, dp(10));
        root.addView(subtitle);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        // 两列按权重分配宽度，无需为基线对齐预先测量整棵子树。
        body.setBaselineAligned(false);
        body.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Left column: Status card + segmented tabs + semantic action buttons
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1.08f);
        leftLp.setMargins(0, 0, dp(12), 0);
        left.setLayoutParams(leftLp);

        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setBackground(roundBorderBg(COLOR_BG_CARD, COLOR_BORDER, 1, 12));
        statusCard.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, dp(8));
        statusCard.setLayoutParams(cardLp);

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.setBaselineAligned(false);
        badgeRoot = makeStatusBadge("Root 检测中");
        badgeEngine = makeStatusBadge("引擎 检测中");
        badgeHook = makeStatusBadge("钩子 检测中");
        badgeAdb = makeStatusBadge("ADB 检测中");
        badgeRow.addView(badgeRoot);
        badgeRow.addView(badgeEngine);
        badgeRow.addView(badgeHook);
        badgeRow.addView(badgeAdb);
        statusCard.addView(badgeRow);
        statusCard.addView(makeDivider(6));

        tvStatus = new TextView(this);
        tvStatus.setTextColor(COLOR_TEXT_MUTED);
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvStatus.setTypeface(Typeface.MONOSPACE);
        tvStatus.setLineSpacing(0, 1.18f);
        // 固定 10 行高度 + 纯文本骨架占位（首帧不做 Spannable 着色），避免冷启动跳动与主线程分配
        tvStatus.setLines(10);
        tvStatus.setVerticalScrollBarEnabled(true);
        tvStatus.setMovementMethod(ScrollingMovementMethod.getInstance());
        tvStatus.setText(buildStatusSkeletonText());
        tvStatus.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        statusCard.addView(tvStatus);
        left.addView(statusCard);

        LinearLayout buttonsArea = new LinearLayout(this);
        buttonsArea.setOrientation(LinearLayout.VERTICAL);
        buttonsArea.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        left.addView(buttonsArea);

        installButton = makePrimaryBtn("安装 SuperSU + 永久自启", this);
        rebootButton = makeWarnBtn(REBOOT_BUTTON_LABEL, this);
        setupTopSlot = makeRow(installButton, rebootButton);
        setupTopSlot.setVisibility(View.GONE);
        buttonsArea.addView(setupTopSlot);

        // Row 1: Root verify + refresh
        testButton = makeSecondaryBtn("测试 Root (su)", this);
        refreshButton = makeSecondaryBtn("刷新状态 & 日志", this);
        buttonsArea.addView(makeRow(testButton, refreshButton));

        // Row 2: ADB control + standalone Open SuperSU (when installed) + SuperSU management
        adbToggleButton = makeSecondaryBtn("ADB 控制", this);
        openSuperSuButton = makeStyledBtn("打开 SuperSU", TONE_OK, this);
        openSuperSuButton.setVisibility(View.GONE);
        superSuMenuBtn = makeSecondaryBtn("SuperSU 管理", this);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setBaselineAligned(false);
        row2.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        row2.addView(adbToggleButton);
        row2.addView(openSuperSuButton);
        row2.addView(superSuMenuBtn);
        buttonsArea.addView(row2);

        // Guide & Disclaimer card filling remaining lower-left space
        LinearLayout guideCard = new LinearLayout(this);
        guideCard.setOrientation(LinearLayout.VERTICAL);
        guideCard.setBackground(roundBorderBg(COLOR_BG_CARD, COLOR_BORDER, 1, 10));
        guideCard.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams guideLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        guideLp.setMargins(dp(4), dp(5), dp(4), 0);
        guideCard.setLayoutParams(guideLp);

        ScrollView svGuide = new ScrollView(this);
        svGuide.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        TextView tvGuide = new TextView(this);
        tvGuide.setText(buildGuideAndDisclaimerText());
        tvGuide.setTextColor(COLOR_TEXT_BODY);
        tvGuide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvGuide.setLineSpacing(0, 1.22f);
        svGuide.addView(tvGuide);
        guideCard.addView(svGuide);
        left.addView(guideCard);

        // Right column: Terminal-style output & boot log panel
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setBackground(roundBorderBg(COLOR_BG_TERMINAL, COLOR_BORDER, 1, 12));
        right.setPadding(dp(12), dp(10), dp(12), dp(10));
        right.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 0.95f));

        LinearLayout logHeader = new LinearLayout(this);
        logHeader.setOrientation(LinearLayout.HORIZONTAL);
        logHeader.setBaselineAligned(false);
        logHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView logTitle = makeLabel("执行输出 & 开机日志 (" + LOG_PATH + ")", 12);
        logTitle.setTypeface(Typeface.DEFAULT_BOLD);
        logTitle.setSingleLine(true);
        logTitle.setEllipsize(TextUtils.TruncateAt.END);
        logTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        logHeader.addView(logTitle);

        busyProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        progLp.setMargins(dp(8), 0, dp(4), 0);
        busyProgress.setLayoutParams(progLp);
        busyProgress.setVisibility(View.GONE);
        logHeader.addView(busyProgress);

        tvBusyState = makeLabel("加载中...", 12);
        tvBusyState.setTextColor(COLOR_INFO_TEXT);
        tvBusyState.setTypeface(Typeface.DEFAULT_BOLD);
        logHeader.addView(tvBusyState);

        right.addView(logHeader);
        right.addView(makeDivider(6));

        svOutput = new ScrollView(this);
        svOutput.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        tvOutput = new TextView(this);
        tvOutput.setTextColor(COLOR_TEXT_BODY);
        tvOutput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvOutput.setTypeface(Typeface.MONOSPACE);
        tvOutput.setLineSpacing(0, 1.15f);
        tvOutput.setGravity(Gravity.TOP);
        svOutput.addView(tvOutput);
        right.addView(svOutput);

        right.addView(makeDivider(6));

        // Built-in simple shell input bar
        LinearLayout shellBar = new LinearLayout(this);
        shellBar.setOrientation(LinearLayout.HORIZONTAL);
        shellBar.setBaselineAligned(false);
        shellBar.setGravity(Gravity.CENTER_VERTICAL);

        shellModeBtn = new TextView(this);
        shellModeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        shellModeBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        shellModeBtn.setGravity(Gravity.CENTER);
        shellModeBtn.setPadding(dp(8), dp(7), dp(8), dp(7));
        shellModeBtn.setMinimumHeight(dp(36));
        shellModeBtn.setClickable(true);
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        modeLp.setMargins(0, 0, dp(6), 0);
        shellModeBtn.setLayoutParams(modeLp);
        shellModeBtn.setOnClickListener(this);
        updateShellModeButton();
        shellBar.addView(shellModeBtn);

        etShellCmd = new EditText(this);
        etShellCmd.setHint("输入 Shell 命令 (clear 清屏)");
        etShellCmd.setHintTextColor(COLOR_TEXT_SUBTLE);
        etShellCmd.setTextColor(COLOR_TEXT_PRIMARY);
        etShellCmd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        etShellCmd.setTypeface(Typeface.MONOSPACE);
        etShellCmd.setSingleLine(true);
        etShellCmd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        etShellCmd.setImeOptions(EditorInfo.IME_ACTION_SEND);
        etShellCmd.setBackground(roundBorderBg(COLOR_BG_CARD, COLOR_BORDER, 1, 8));
        etShellCmd.setPadding(dp(10), dp(7), dp(10), dp(7));
        etShellCmd.setMinimumHeight(dp(36));
        etShellCmd.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        etShellCmd.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND
                        || actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    runShellCommand(etShellCmd.getText().toString());
                    return true;
                }
                return false;
            }
        });
        shellBar.addView(etShellCmd);

        shellRunBtn = new Button(this);
        shellRunBtn.setText("执行");
        shellRunBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        shellRunBtn.setTypeface(Typeface.DEFAULT_BOLD);
        shellRunBtn.setAllCaps(false);
        shellRunBtn.setBackground(buttonBg(TONE_OK));
        shellRunBtn.setTextColor(TONE_OK.text);
        shellRunBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        shellRunBtn.setMinimumWidth(0);
        shellRunBtn.setMinWidth(0);
        shellRunBtn.setMinimumHeight(dp(36));
        LinearLayout.LayoutParams runLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        runLp.setMargins(dp(6), 0, 0, 0);
        shellRunBtn.setLayoutParams(runLp);
        shellRunBtn.setOnClickListener(this);
        actionButtons.add(shellRunBtn);
        shellBar.addView(shellRunBtn);

        shellQuickBtn = new Button(this);
        shellQuickBtn.setText("快捷");
        shellQuickBtn.setTextColor(COLOR_TEXT_BODY);
        shellQuickBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        shellQuickBtn.setTypeface(Typeface.DEFAULT_BOLD);
        shellQuickBtn.setAllCaps(false);
        shellQuickBtn.setBackground(buttonBg(TONE_SECONDARY));
        shellQuickBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        shellQuickBtn.setMinimumWidth(0);
        shellQuickBtn.setMinWidth(0);
        shellQuickBtn.setMinimumHeight(dp(36));
        LinearLayout.LayoutParams quickLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        quickLp.setMargins(dp(4), 0, 0, 0);
        shellQuickBtn.setLayoutParams(quickLp);
        shellQuickBtn.setOnClickListener(this);
        actionButtons.add(shellQuickBtn);
        shellBar.addView(shellQuickBtn);

        right.addView(shellBar);

        TextView footer = makeLabel(buildFooterText(), 11);
        footer.setTextColor(COLOR_TEXT_SUBTLE);
        footer.setPadding(0, dp(6), 0, 0);
        footer.setLineSpacing(0, 1.15f);
        right.addView(footer);

        body.addView(left);
        body.addView(right);
        root.addView(body);

        setContentView(root);
        return root;
    }

    private void setButtonsEnabled(final boolean enabled) {
        taskRunning = !enabled;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                applyActionState(enabled);
                busyProgress.setVisibility(enabled ? View.GONE : View.VISIBLE);
                tvBusyState.setText(enabled ? "● 就绪" : "执行中...");
                tvBusyState.setTextColor(enabled ? TONE_OK.text : COLOR_INFO_TEXT);
            }
        });
    }

    private void applyActionState(boolean enabled) {
        for (Button b : actionButtons) {
            boolean buttonEnabled = enabled && (b != rebootButton || !rebootPendingInUi);
            b.setEnabled(buttonEnabled);
            b.setAlpha(buttonEnabled ? 1.0f : 0.45f);
        }
        etShellCmd.setEnabled(enabled);
        shellModeBtn.setEnabled(enabled);
        shellModeBtn.setAlpha(enabled ? 1.0f : 0.45f);
        maintenanceHeaderBtn.setEnabled(enabled);
        maintenanceHeaderBtn.setAlpha(enabled ? 1.0f : 0.45f);
    }

    private CharSequence formatStatusText(String text) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (text == null) return sb;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int start = sb.length();
            sb.append(line);
            int sep = line.indexOf(':');
            if (sep > 0) {
                String key = line.substring(0, sep).trim();
                String val = line.substring(sep + 1).trim();
                sb.setSpan(new ForegroundColorSpan(COLOR_TEXT_MUTED),
                        start, start + sep + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                int valColor = COLOR_TEXT_PRIMARY;
                if (key.contains("IP")) {
                    valColor = COLOR_INFO_TEXT;
                } else if (val.contains("已获取") || val.contains("SuperSU (") || val.contains("已启用")
                        || val.contains("已检测到钩子") || val.contains("未发现已检查的残留")
                        || (key.contains("ADB") && (val.contains("运行中") || val.contains("已开启")))) {
                    valColor = TONE_OK.text;
                } else if (val.contains("待重启") || val.contains("部分异常") || val.contains("KingRoot")
                        || val.contains("卓大师") || val.contains("未运行") || val.contains("无线模式")) {
                    valColor = TONE_WARN.text;
                } else if (val.contains("未获取") || val.contains("未安装") || val.contains("失败")
                        || val.contains("未检测到") || val.contains("未启用") || val.contains("已关闭")
                        || val.contains("检测中")) {
                    valColor = COLOR_TEXT_MUTED;
                }
                sb.setSpan(new ForegroundColorSpan(valColor),
                        start + sep + 1, start + line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (i < lines.length - 1) {
                sb.append('\n');
            }
        }
        return sb;
    }

    private CharSequence formatOutputText(String text) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (text == null) return sb;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int start = sb.length();
            sb.append(line);
            String trimmed = line.trim();
            if ((trimmed.startsWith("---") && trimmed.endsWith("---")) || trimmed.startsWith("===")) {
                sb.setSpan(new ForegroundColorSpan(COLOR_INFO_TEXT),
                        start, start + line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new StyleSpan(Typeface.BOLD),
                        start, start + line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.contains("ERROR") || trimmed.contains("ABORT")
                    || trimmed.contains("失败") || trimmed.contains("超时")) {
                sb.setSpan(new ForegroundColorSpan(TONE_DANGER.text),
                        start, start + line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.contains("SUCCESS") || trimmed.contains("verified")
                    || trimmed.contains("boot done") || trimmed.contains("uid=0")) {
                sb.setSpan(new ForegroundColorSpan(TONE_OK.text),
                        start, start + line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.contains("WARN") || trimmed.contains("待重启")) {
                sb.setSpan(new ForegroundColorSpan(TONE_WARN.text),
                        start, start + line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (i < lines.length - 1) {
                sb.append('\n');
            }
        }
        return sb;
    }

    private void setStatusText(final String text, final boolean pendingReboot) {
        final CharSequence formatted = formatStatusText(text);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                tvStatus.setText(formatted);
                updateRebootButtonLabel(pendingReboot);
            }
        });
    }

    private void updateRebootButtonLabel(boolean pendingReboot) {
        rebootPendingInUi = pendingReboot;
        rebootButton.setText(pendingReboot ? MANUAL_REBOOT_LABEL : REBOOT_BUTTON_LABEL);
    }

    private void confirmAction(String title, String message, final Runnable onYes) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("确定执行", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        onYes.run();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void setOutputText(final String text) {
        final String safeText = text == null ? "" : text;
        synchronized (outputLock) {
            currentOutputText = safeText;
        }
        postFormattedOutput(safeText);
    }

    private void appendOutputText(String chunk) {
        final String safeChunk = chunk == null ? "" : chunk;
        final String combined;
        synchronized (outputLock) {
            String base = currentOutputText;
            String next = base.isEmpty() ? safeChunk : (base + "\n" + safeChunk);
            if (next.length() > 24000) {
                next = "...(已截断较早输出)\n" + next.substring(next.length() - 22000);
            }
            currentOutputText = next;
            combined = next;
        }
        postFormattedOutput(combined);
    }

    private void postFormattedOutput(String text) {
        final CharSequence formatted = formatOutputText(text);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                tvOutput.setText(formatted);
                svOutput.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing() && !isDestroyed()) {
                            svOutput.fullScroll(View.FOCUS_DOWN);
                        }
                    }
                });
            }
        });
    }

    private void updateShellModeButton() {
        if (shellModeBtn == null) return;
        if (shellUseRoot) {
            shellModeBtn.setText("# su");
            shellModeBtn.setBackground(roundBorderBg(TONE_WARN.bg, TONE_WARN.border, 1, 8));
            shellModeBtn.setTextColor(TONE_WARN.text);
        } else {
            shellModeBtn.setText("$ sh");
            shellModeBtn.setBackground(roundBorderBg(TONE_SECONDARY.bg, TONE_SECONDARY.border, 1, 8));
            shellModeBtn.setTextColor(COLOR_TEXT_BODY);
        }
    }

    private void recordShellHistory(String cmd) {
        shellHistory.remove(cmd);
        shellHistory.add(0, cmd);
        while (shellHistory.size() > 20) {
            shellHistory.remove(shellHistory.size() - 1);
        }
    }

    private void showShellQuickMenu() {
        final List<String> labels = new ArrayList<String>();
        final List<String> cmds = new ArrayList<String>();
        int histCount = Math.min(shellHistory.size(), 5);
        for (int i = 0; i < histCount; i++) {
            String h = shellHistory.get(i);
            labels.add("历史: " + h);
            cmds.add(h);
        }
        String[] presets = new String[]{
                "id; uname -a",
                "ps | grep -E 'daemonsu|adbd'",
                "df -h /system /data",
                "getprop | grep adb",
                "ls -la /system/xbin/su /system/xbin/daemonsu",
                "cat /data/local/cs11_root.log"
        };
        for (String preset : presets) {
            labels.add(preset);
            cmds.add(preset);
        }
        labels.add("清空终端输出");
        cmds.add("__CLEAR__");

        new AlertDialog.Builder(this)
                .setTitle("简易 Shell 快捷命令")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String chosen = cmds.get(which);
                        if ("__CLEAR__".equals(chosen)) {
                            setOutputText("");
                        } else {
                            if (etShellCmd != null) {
                                etShellCmd.setText(chosen);
                                etShellCmd.setSelection(chosen.length());
                            }
                            runShellCommand(chosen);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void runShellCommand(String rawCmd) {
        final String cmd = rawCmd == null ? "" : rawCmd.trim();
        if (cmd.isEmpty()) return;
        if (etShellCmd != null) {
            etShellCmd.setText("");
        }
        if ("clear".equals(cmd)) {
            setOutputText("");
            return;
        }
        recordShellHistory(cmd);
        final boolean asRoot = shellUseRoot;
        final String prompt = asRoot ? "# " : "$ ";
        setButtonsEnabled(false);
        appendOutputText("=== " + prompt + cmd + " ===");
        submitTask(new Runnable() {
            @Override
            public void run() {
                CmdResult r = asRoot ? runAsRoot(cmd, 20000) : runProcessWithTimeout("/system/bin/sh", cmd, 20000);
                String body = r.output == null ? "" : r.output.trim();
                StringBuilder res = new StringBuilder();
                if (!body.isEmpty()) {
                    res.append(body).append("\n");
                }
                res.append("[exit=").append(r.exitCode).append("]");
                appendOutputText(res.toString());
                setButtonsEnabled(true);
            }
        });
    }

    private boolean isPackageInstalled(String pkgName) {
        try {
            getPackageManager().getPackageInfo(pkgName, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String readVersionName() {
        try {
            String version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return version == null ? "" : version;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private boolean isCs11Device() {
        // 领克 CS11 设备判据：SDK 19 + BRAND=Freescale + MODEL=CS11。
        return Build.VERSION.SDK_INT == 19
                && "Freescale".equals(Build.BRAND)
                && "CS11".equals(Build.MODEL);
    }

    private boolean ensureCs11Device() {
        if (isCs11Device()) return true;
        setOutputText("ABORT: 本应用仅适配领克 CS11 车机（当前机型: " + Build.MODEL + " / " + Build.PRODUCT
                + " / Android " + Build.VERSION.RELEASE + "），未修改 /system。");
        return false;
    }

    private String detectActiveHookPath() {
        String recorded = readFileText(HOOK_TARGET_RECORD);
        if (recorded != null) {
            String path = recorded.trim();
            if (containsInstalledHook(path)) return path;
        }
        for (String candidate : HOOK_CANDIDATE_PATHS) {
            if (containsInstalledHook(candidate)) return candidate;
        }
        return null;
    }

    private boolean containsInstalledHook(String path) {
        if (!path.matches("/system/(etc|bin)/[A-Za-z0-9_.-]+\\.sh")) return false;
        File script = new File(path);
        try {
            if (!script.isFile() || !path.equals(script.getCanonicalPath())) return false;
        } catch (IOException e) {
            return false;
        }
        String contents = readFileText(path);
        return contents != null && ("\n" + contents).contains("\n# " + HOOK_MARKER + "\n" + HOOK_LINE + "\n");
    }

    private static class NonRootSnapshot {
        final String processes;
        final String suVersion;
        final Map<String, String> props;
        final boolean hasSupersuPkg;
        final boolean hasZdsPkg;

        NonRootSnapshot(String processes, String suVersion, Map<String, String> props,
                        boolean hasSupersuPkg, boolean hasZdsPkg) {
            this.processes = processes;
            this.suVersion = suVersion;
            this.props = props;
            this.hasSupersuPkg = hasSupersuPkg;
            this.hasZdsPkg = hasZdsPkg;
        }
    }

    private static class RootSnapshot {
        final int exitCode;
        final String idOutput;
        final String initRcOutput;
        final String supersuPrefs;

        RootSnapshot(int exitCode, String idOutput, String initRcOutput, String supersuPrefs) {
            this.exitCode = exitCode;
            this.idOutput = idOutput;
            this.initRcOutput = initRcOutput;
            this.supersuPrefs = supersuPrefs;
        }

        boolean hasRoot() {
            return exitCode == 0 && idOutput != null && idOutput.contains("uid=0");
        }
    }

    private String extractSection(String text, String startMarker, String endMarker) {
        if (text == null) return "";
        int start = text.indexOf(startMarker);
        if (start < 0) return "";
        start += startMarker.length();
        if (start < text.length() && text.charAt(start) == '\r') start++;
        if (start < text.length() && text.charAt(start) == '\n') start++;
        int end = endMarker == null ? text.length() : text.indexOf(endMarker, start);
        if (end < 0) end = text.length();
        return text.substring(start, end);
    }

    private Map<String, String> parsePropOutput(String out) {
        Map<String, String> props = new HashMap<String, String>();
        if (out == null || out.isEmpty()) return props;
        for (String raw : out.split("\n")) {
            String line = raw.trim();
            if (!line.startsWith("[")) continue;
            int sep = line.indexOf("]: [");
            int end = line.lastIndexOf("]");
            if (sep > 1 && end > sep + 4) {
                props.put(line.substring(1, sep), line.substring(sep + 4, end));
            }
        }
        return props;
    }

    private NonRootSnapshot probeNonRootSnapshot() {
        // 单次 /system/bin/sh 合并采集 ps、su -v、getprop，避免冷启动时连续 fork 6~7 个子进程
        String cmd =
                "echo '" + SEC_PS + "'\n" +
                "ps 2>/dev/null\n" +
                "echo '" + SEC_SUV + "'\n" +
                "/system/xbin/su -v 2>/dev/null\n" +
                "echo '" + SEC_PROP + "'\n" +
                "getprop 2>/dev/null\n";
        String out = runProcessWithTimeout("/system/bin/sh", cmd, 8000).output;
        String processes = extractSection(out, SEC_PS, SEC_SUV);
        String suVer = extractSection(out, SEC_SUV, SEC_PROP).trim();
        String propText = extractSection(out, SEC_PROP, null);
        return new NonRootSnapshot(processes, suVer, parsePropOutput(propText),
                isPackageInstalled(SUPERSU_PACKAGE), isPackageInstalled("com.nb.roottool"));
    }

    private RootSnapshot probeRootSnapshot(boolean includeInitRc, boolean readSupersuPrefs, long timeoutMs) {
        // 单次 su 合并采集 id、/init*.rc（可选）、SuperSU 偏好（可选），将冷启动 su 握手从 3 次降为 1 次
        StringBuilder script = new StringBuilder();
        script.append("echo '").append(SEC_ID).append("'\n");
        script.append("/system/bin/id\n");
        if (includeInitRc) {
            script.append("echo '").append(SEC_INITRC).append("'\n");
            script.append("for f in /init*.rc; do [ -r \"$f\" ] && echo \"### $f\" && cat \"$f\"; done\n");
        }
        if (readSupersuPrefs) {
            script.append("echo '").append(SEC_SUPREF).append("'\n");
            script.append("[ -r ").append(SUPERSU_PREF_FILE).append(" ] && cat ").append(SUPERSU_PREF_FILE).append(" 2>/dev/null\n");
        }
        script.append("exit 0\n");

        CmdResult r = runAsRoot(script.toString(), timeoutMs);
        String raw = r.output == null ? "" : r.output;
        String idOut;
        if (raw.contains(SEC_ID)) {
            String nextMarker = includeInitRc ? SEC_INITRC : (readSupersuPrefs ? SEC_SUPREF : null);
            idOut = extractSection(raw, SEC_ID, nextMarker).trim();
        } else {
            idOut = raw.trim();
        }
        String initRcOut = includeInitRc
                ? extractSection(raw, SEC_INITRC, readSupersuPrefs ? SEC_SUPREF : null)
                : "";
        String prefOut = readSupersuPrefs && raw.contains(SEC_SUPREF)
                ? extractSection(raw, SEC_SUPREF, null)
                : null;
        return new RootSnapshot(r.exitCode, idOut, initRcOut, prefOut);
    }

    private String propValue(Map<String, String> props, String key) {
        if (props == null) return "";
        String v = props.get(key);
        return v == null ? "" : v.trim();
    }

    private String buildStatusSummary(String rootStateLabel, NonRootSnapshot nonRoot, String supersuPrefs) {
        String processes = nonRoot.processes;
        boolean hasDaemonSu = processes.contains("daemonsu");
        boolean hasKuSud = processes.contains("ku.sud");
        String suVer = nonRoot.suVersion.isEmpty() ? "未检测到" : nonRoot.suVersion;
        String rootEngine;
        if (hasDaemonSu) {
            rootEngine = "SuperSU (daemonsu 运行中)";
        } else if (hasKuSud) {
            rootEngine = "KingRoot (ku.sud 运行中)";
        } else {
            rootEngine = "未检测到守护进程";
        }

        boolean kingLeft = new File("/system/xbin/ku.sud").exists()
                || new File("/system/app/Kinguser.apk").exists()
                || hasKuSud;
        boolean zdsInstalled = nonRoot.hasZdsPkg;

        File helperFile = new File(HELPER_PATH);
        boolean helperExists = helperFile.exists();
        boolean helperExec = helperExists && helperFile.canExecute();
        String activeHook = detectActiveHookPath();
        boolean hookInstalled = activeHook != null;
        boolean bakExists = hookInstalled && new File(activeHook + ".orig").exists();

        String adbPort = propValue(nonRoot.props, "service.adb.tcp.port");
        if (adbPort.isEmpty()) {
            adbPort = propValue(nonRoot.props, "persist.adb.tcp.port");
        }
        String adbSvc = propValue(nonRoot.props, "init.svc.adbd");
        String usbCfg = propValue(nonRoot.props, "sys.usb.config");
        if (usbCfg.isEmpty()) {
            usbCfg = propValue(nonRoot.props, "sys.usb.state");
        }
        String ip = getLocalIp();
        boolean supersuIconHidden = supersuPrefs != null && supersuPrefs.contains(SUPERSU_ICON_INVISIBLE_XML);
        boolean supersuPro = isProPrefEnabled(supersuPrefs);
        if (supersuPrefs != null) {
            updateSupersuIconButton(supersuIconHidden);
            updateSupersuProButton(supersuPro);
        }

        String hookDesc;
        if (hookInstalled && helperExists && helperExec) {
            hookDesc = "已检测到钩子 (" + new File(activeHook).getName() + ")" + (bakExists ? " [存在备份]" : "");
        } else if (hookInstalled) {
            hookDesc = "部分异常(" + new File(activeHook).getName() + " 已挂,脚本无+x)";
        } else {
            hookDesc = "未安装";
        }

        StringBuilder st = new StringBuilder();
        st.append("Root 权限  : ").append(rootStateLabel).append("\n");
        st.append("Root 引擎  : ").append(rootEngine).append("\n");
        st.append("SU 版本    : ").append(suVer).append("\n");
        st.append("SuperSU Pro: ").append(supersuPrefs == null
                ? ("检测中...".equals(rootStateLabel) ? "检测中..." : "未启用")
                : (supersuPro ? "已启用" : "未启用")).append("\n");
        st.append("旧工具残留 : ").append((kingLeft || zdsInstalled)
                ? ((kingLeft ? "KingRoot " : "") + (zdsInstalled ? "卓大师" : "")).trim()
                : "未发现已检查的残留").append("\n");
        st.append("开机钩子   : ").append(hookDesc).append("\n");
        st.append("启动脚本   : ").append(bootScriptsSummary).append("\n");
        boolean adbTcpOff = adbPort.isEmpty() || "-1".equals(adbPort) || "0".equals(adbPort);
        boolean adbdRunning = "running".equals(adbSvc);
        boolean wifiAdbOn = !adbTcpOff && adbdRunning;
        boolean usbHasAdb = usbConfigHasAdb(usbCfg);
        boolean usbAdbOn = usbHasAdb && adbdRunning && !wifiAdbOn;
        updateAdbControlButton(wifiAdbOn, usbAdbOn);

        String usbAdbText;
        if (usbAdbOn) {
            usbAdbText = "已开启（" + usbCfg + "）";
        } else if (usbHasAdb && wifiAdbOn) {
            usbAdbText = "已配置（当前无线模式）";
        } else if (usbHasAdb) {
            usbAdbText = "adbd 未运行（" + usbCfg + "）";
        } else {
            usbAdbText = "已关闭" + (usbCfg.isEmpty() ? "" : "（" + usbCfg + "）");
        }

        String wifiAdbText;
        if (wifiAdbOn) {
            wifiAdbText = adbPort + "（运行中）";
        } else if (adbPort.isEmpty()) {
            wifiAdbText = "状态未知";
        } else if (adbTcpOff) {
            wifiAdbText = "已关闭";
        } else {
            wifiAdbText = adbPort + "（adbd " + (adbSvc.isEmpty() ? "unknown" : adbSvc) + "）";
        }

        st.append("有线 ADB   : ").append(usbAdbText).append("\n");
        st.append("无线 ADB   : ").append(wifiAdbText).append("\n");
        st.append("本机 IP    : ").append(ip);
        updateInstallVisibility(hasDaemonSu && hookInstalled && helperExists && helperExec,
                nonRoot.hasSupersuPkg);

        String rootBadgeText;
        int rootBadgeState;
        if ("检测中...".equals(rootStateLabel)) {
            rootBadgeText = "Root 检测中";
            rootBadgeState = BADGE_NEUTRAL;
        } else if (PENDING_REBOOT_LABEL.equals(rootStateLabel)) {
            rootBadgeText = "待重启";
            rootBadgeState = BADGE_WARN;
        } else if (rootStateLabel != null && rootStateLabel.contains("uid=0")) {
            rootBadgeText = "Root 正常";
            rootBadgeState = BADGE_OK;
        } else {
            rootBadgeText = "未获取 Root";
            rootBadgeState = BADGE_ERROR;
        }

        String engineBadgeText = hasDaemonSu ? "SuperSU" : (hasKuSud ? "KingRoot" : "无守护");
        int engineBadgeState = hasDaemonSu ? BADGE_OK : (hasKuSud ? BADGE_WARN : BADGE_NEUTRAL);

        String hookBadgeText = (hookInstalled && helperExists && helperExec) ? "钩子就绪"
                : (hookInstalled ? "钩子异常" : "未挂钩子");
        int hookBadgeState = (hookInstalled && helperExists && helperExec) ? BADGE_OK
                : (hookInstalled ? BADGE_WARN : BADGE_NEUTRAL);

        String adbBadgeText;
        int adbBadgeState;
        if (wifiAdbOn) {
            adbBadgeText = "无线 ADB";
            adbBadgeState = BADGE_OK;
        } else if (usbAdbOn) {
            adbBadgeText = "有线 ADB";
            adbBadgeState = BADGE_OK;
        } else {
            adbBadgeText = "ADB 关闭";
            adbBadgeState = BADGE_NEUTRAL;
        }

        updateStatusBadges(rootBadgeText, rootBadgeState,
                engineBadgeText, engineBadgeState,
                hookBadgeText, hookBadgeState,
                adbBadgeText, adbBadgeState);
        return st.toString();
    }

    private void refreshStatus() {
        setButtonsEnabled(false);
        submitTask(new Runnable() {
            @Override
            public void run() {
                // 阶段 1：单次非 root 快速快照，不等待 su 即可秒出引擎/钩子/ADB/IP/开机日志
                NonRootSnapshot nonRoot = probeNonRootSnapshot();
                boolean pendingReboot = isPendingReboot(nonRoot.processes.contains("daemonsu"));
                String bootLog = readFileText(LOG_PATH);

                if (!pendingReboot) {
                    bootScriptsSummary = "检测中...";
                    setStatusText(buildStatusSummary("检测中...", nonRoot, null), false);
                    StringBuilder preOut = new StringBuilder();
                    preOut.append("--- Root 检测输出 ---\n检测中...\n\n");
                    preOut.append("--- 开机日志 (").append(LOG_PATH).append(") ---\n");
                    if (bootLog == null || bootLog.trim().isEmpty()) {
                        preOut.append("(暂无日志，安装钩子并重启车机后生成)\n");
                    } else {
                        preOut.append(bootLog);
                    }
                    setOutputText(preOut.toString());
                }

                // 阶段 2：单次 su 合并读取 id + /init*.rc + SuperSU 偏好
                RootSnapshot rootSnap = null;
                String probeReport;
                if (pendingReboot) {
                    bootScriptsSummary = "待重启后探测";
                    probeReport = "待重启后探测\n";
                } else {
                    rootSnap = probeRootSnapshot(true, nonRoot.hasSupersuPkg, 12000);
                    List<InitRcParser.Service> bootScripts =
                            (rootSnap.exitCode == 0 && !rootSnap.initRcOutput.trim().isEmpty())
                                    ? InitRcParser.parse(rootSnap.initRcOutput)
                                    : null;
                    bootScriptsSummary = buildBootScriptsSummary(bootScripts);
                    probeReport = buildBootScriptsReport(bootScripts, nonRoot.props);
                }

                String statusText = buildStatusSummary(
                        rootStateLabel(rootSnap),
                        nonRoot,
                        rootSnap == null ? null : rootSnap.supersuPrefs);

                final StringBuilder out = new StringBuilder();
                out.append("--- Root 检测输出 ---\n");
                if (pendingReboot) {
                    out.append(PENDING_REBOOT_LABEL).append("\n\n");
                } else {
                    out.append("exit=").append(rootSnap.exitCode).append(" ").append(rootSnap.idOutput).append("\n\n");
                }
                out.append("--- 启动脚本探测（只读，/init*.rc） ---\n");
                out.append(probeReport).append("\n");
                out.append("--- 开机日志 (").append(LOG_PATH).append(") ---\n");
                if (bootLog == null || bootLog.trim().isEmpty()) {
                    out.append("(暂无日志，安装钩子并重启车机后生成)\n");
                } else {
                    out.append(bootLog);
                }

                setStatusText(statusText, pendingReboot);
                setOutputText(out.toString());
                setButtonsEnabled(true);
            }
        });
    }

    private List<InitRcParser.Service> detectBootScripts() {
        // /init*.rc 在 CS11 上是 root:root 0750，普通 App 读不到，必须借已有 su 只读 cat。
        CmdResult r = runAsRoot(
                "for f in /init*.rc; do echo \"### $f\"; cat \"$f\"; done",
                5000);
        if (r.exitCode != 0 || r.output == null || r.output.trim().isEmpty()) {
            return null;
        }
        return InitRcParser.parse(r.output);
    }

    private String buildBootScriptsSummary(List<InitRcParser.Service> services) {
        if (services == null) return "读取 /init*.rc 失败（需要 root）";
        if (services.isEmpty()) return "未发现脚本 service";
        int boot = 0;
        int conditional = 0;
        StringBuilder names = new StringBuilder();
        for (InitRcParser.Service s : services) {
            if (s.bootCandidate) {
                boot++;
                if (names.length() > 0) names.append(", ");
                names.append(new File(s.scriptPath).getName());
            } else if (s.isRootUser() && s.disabled && s.hasPropertyTrigger()) {
                conditional++;
            }
        }
        StringBuilder sb = new StringBuilder();
        if (boot == 0) {
            sb.append("未发现 root 开机脚本");
        } else {
            sb.append("候选 ").append(boot).append(" 个 (").append(names).append(")");
        }
        if (conditional > 0) {
            sb.append("，条件触发 ").append(conditional).append(" 个");
        }
        return sb.toString();
    }

    private String buildBootScriptsReport(List<InitRcParser.Service> services, Map<String, String> cachedProps) {
        if (services == null) {
            return "无法读取 /init*.rc（需要 root 权限）\n";
        }
        if (services.isEmpty()) {
            return "未在 /init*.rc 中发现以 .sh 脚本为命令的 service\n";
        }
        Map<String, String> props = cachedProps != null ? cachedProps : getPropMap();
        StringBuilder sb = new StringBuilder();
        int boot = 0;
        int conditional = 0;
        int disabledOnly = 0;
        int nonRoot = 0;
        for (InitRcParser.Service s : services) {
            String tag;
            if (!s.isRootUser()) {
                tag = "[非root]";
                nonRoot++;
            } else if (s.bootCandidate) {
                tag = "[boot]";
                boot++;
            } else if (s.disabled && s.hasPropertyTrigger()) {
                tag = "[条件]";
                conditional++;
            } else if (s.disabled) {
                tag = "[禁用]";
                disabledOnly++;
            } else {
                tag = "[其他]";
            }
            sb.append(tag).append(" ").append(s.scriptPath).append("\n");
            sb.append("        svc=").append(s.name)
                    .append(" user=").append(s.user)
                    .append(" class=").append(s.className.length() == 0 ? "-" : s.className)
                    .append(" disabled=").append(s.disabled ? "yes" : "no")
                    .append(" oneshot=").append(s.oneshot ? "yes" : "no");
            if (s.seclabel != null && s.seclabel.length() > 0) {
                sb.append(" seclabel=").append(s.seclabel);
            }
            sb.append("\n");
            if (s.triggers.isEmpty()) {
                sb.append("        触发: (无)\n");
            } else {
                for (String trigger : s.triggers) {
                    sb.append("        触发: ").append(describeTrigger(trigger, props)).append("\n");
                }
            }
        }
        sb.append("汇总: boot=").append(boot)
                .append(" 条件=").append(conditional)
                .append(" 禁用=").append(disabledOnly)
                .append(" 非root=").append(nonRoot).append("\n");
        return sb.toString();
    }

    private String describeTrigger(String trigger, Map<String, String> props) {
        if (trigger == null || !trigger.startsWith("on property:")) {
            return trigger;
        }
        String rest = trigger.substring("on property:".length());
        int space = rest.indexOf(' ');
        String expr = space >= 0 ? rest.substring(0, space) : rest;
        int eq = expr.indexOf('=');
        String key = eq >= 0 ? expr.substring(0, eq) : expr;
        String expected = eq >= 0 ? expr.substring(eq + 1) : null;
        String actual = props.get(key);
        StringBuilder sb = new StringBuilder(trigger);
        sb.append(" [").append(key).append("=").append(actual == null ? "?" : actual);
        if (expected != null) {
            sb.append(actual != null && expected.equals(actual) ? " 匹配" : " 不匹配");
        }
        sb.append("]");
        return sb.toString();
    }

    private Map<String, String> getPropMap() {
        return parsePropOutput(runCmdSimple("getprop"));
    }

    private static class HookTarget {
        final String path;
        final boolean insertAfterShebang;
        final String serviceName;

        HookTarget(String path, boolean insertAfterShebang, String serviceName) {
            this.path = path;
            this.insertAfterShebang = insertAfterShebang;
            this.serviceName = serviceName;
        }
    }

    private HookTarget selectHookTarget() {
        List<InitRcParser.Service> services = detectBootScripts();
        if (services == null) return null;
        Map<String, String> props = getPropMap();
        for (String path : HOOK_CANDIDATE_PATHS) {
            InitRcParser.Service service = findServiceByScript(services, path);
            if (service == null || !service.isRootUser()) continue;

            boolean active;
            if (IFLYTEK_PATH.equals(path) || CARSPEED_PATH.equals(path)) {
                active = service.bootCandidate;
            } else {
                active = "1".equals(props.get("service.adbusbmuxd.enable"))
                        && service.hasPropertyTrigger();
            }
            if (!active) continue;

            File script = new File(path);
            if (!script.isFile()) continue;
            try {
                if (!path.equals(script.getCanonicalPath())) continue;
            } catch (IOException e) {
                continue;
            }
            return new HookTarget(path, !IFLYTEK_PATH.equals(path), service.name);
        }
        return null;
    }

    private InitRcParser.Service findServiceByScript(List<InitRcParser.Service> services, String path) {
        for (InitRcParser.Service service : services) {
            if (path.equals(service.scriptPath)) return service;
        }
        return null;
    }

    private File extractSuperSUAssets() throws Exception {
        File stage = new File(getCacheDir(), "ssu_stage");
        deleteRecursively(stage);
        if (!stage.mkdirs()) {
            throw new RuntimeException("无法创建缓存目录: " + stage.getAbsolutePath());
        }
        for (String name : SUPERSU_ASSETS) {
            copyAssetToFile("supersu/" + name, new File(stage, name));
        }
        return stage;
    }

    private void copyAssetToFile(String assetPath, File out) throws Exception {
        InputStream in = getAssets().open(assetPath);
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                fos.write(buf, 0, n);
            }
            fos.flush();
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) { }
            }
            try { in.close(); } catch (Exception ignored) { }
        }
        out.setReadable(true, false);
    }

    private void deleteRecursively(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) deleteRecursively(k);
            }
        }
        f.delete();
    }

    private String buildHookWritePreflight(String targetPath) {
        return "HOOK_TARGET='" + targetPath + "'\n" +
                "HOOK_BAK=\"${HOOK_TARGET}.orig\"\n" +
                "echo \"boot script target: $HOOK_TARGET\"\n" +
                "if [ -L /system/etc ] || [ -L /system/bin ] || [ -L \"$HOOK_TARGET\" ] || [ ! -f \"$HOOK_TARGET\" ] || ! /system/bin/sh -n \"$HOOK_TARGET\"; then\n" +
                "    echo 'ABORT: 未找到可用的开机脚本（/system 未改动）'\n" +
                "    exit 3\n" +
                "fi\n" +
                "if [ -L \"$HOOK_BAK\" ]; then\n" +
                "    echo 'ABORT: 备份路径是符号链接（/system 未改动）'\n" +
                "    exit 3\n" +
                "fi\n";
    }

    private String buildHookInstallSnippet(boolean insertAfterShebang) {
        StringBuilder sb = new StringBuilder();
        sb.append("if [ ! -f \"$HOOK_BAK\" ]; then\n")
                .append("    $BB cp -p \"$HOOK_TARGET\" \"$HOOK_BAK\"\n")
                .append("fi\n")
                .append("rm -f " + HELPER_PATH + "\n")
                .append("cat <<'__CS11_EOF__' > " + HELPER_PATH + "\n")
                .append(HELPER_SCRIPT)
                .append("__CS11_EOF__\n")
                .append("chown 0:0 " + HELPER_PATH + " 2>/dev/null || true\n")
                .append("chmod 0755 " + HELPER_PATH + "\n")
                .append("/system/bin/sh -n " + HELPER_PATH + "\n");

        if (!insertAfterShebang) {
            sb.append("if ! $BB grep -q '" + HOOK_MARKER + "' \"$HOOK_TARGET\"; then\n")
                    .append("    cat <<'__HOOK_EOF__' >> \"$HOOK_TARGET\"\n")
                    .append("\n")
                    .append("# " + HOOK_MARKER + "\n")
                    .append(HOOK_LINE + "\n")
                    .append("__HOOK_EOF__\n")
                    .append("fi\n")
                    .append("if ! /system/bin/sh -n \"$HOOK_TARGET\"; then\n")
                    .append("    echo \"ERROR: syntax check failed, rolling back $HOOK_TARGET!\"\n")
                    .append("    $BB cp -p \"$HOOK_BAK\" \"$HOOK_TARGET\"\n")
                    .append("    sync\n")
                    .append("    exit 2\n")
                    .append("fi\n")
                    .append("chmod 0644 \"$HOOK_TARGET\"\n");
        } else {
            sb.append("if ! $BB grep -q '" + HOOK_MARKER + "' \"$HOOK_TARGET\"; then\n")
                    .append("    TMP=\"${HOOK_TARGET}.cs11tmp.$$\"\n")
                    .append("    $BB cp -p \"$HOOK_TARGET\" \"$TMP\"\n")
                    .append("    if [ \"$($BB head -n 1 \"$HOOK_TARGET\" 2>/dev/null)\" = \"#!/system/bin/sh\" ]; then\n")
                    .append("        $BB awk -v marker='# " + HOOK_MARKER + "' -v hook='" + HOOK_LINE + "' 'NR == 1 { print; print \"\"; print marker; print hook; next } { print }' \"$HOOK_TARGET\" > \"$TMP\"\n")
                    .append("    else\n")
                    .append("        $BB awk -v marker='# " + HOOK_MARKER + "' -v hook='" + HOOK_LINE + "' 'NR == 1 { print; next } { print } END { print \"\"; print marker; print hook }' \"$HOOK_TARGET\" > \"$TMP\"\n")
                    .append("    fi\n")
                    .append("    if [ ! -s \"$TMP\" ] || ! /system/bin/sh -n \"$TMP\"; then\n")
                    .append("        rm -f \"$TMP\"\n")
                    .append("        echo \"ERROR: syntax check failed, rolling back $HOOK_TARGET!\"\n")
                    .append("        $BB cp -p \"$HOOK_BAK\" \"$HOOK_TARGET\"\n")
                    .append("        sync\n")
                    .append("        exit 2\n")
                    .append("    fi\n")
                    .append("    $BB mv -f \"$TMP\" \"$HOOK_TARGET\"\n")
                    .append("fi\n");
        }
        sb.append("echo \"$HOOK_TARGET\" > " + HOOK_TARGET_RECORD + "\n");
        return sb.toString();
    }

    @SuppressWarnings("deprecation")
    private void installSuperSUAndHook(final boolean autoReboot) {
        if (!ensureCs11Device()) return;
        String abi = Build.CPU_ABI != null ? Build.CPU_ABI : "";
        if (!"armeabi-v7a".equals(abi)) {
            setOutputText("ABORT: 离线安装仅适用于 领克 的 CS11 车机（当前设备架构: " + abi + "），未修改 /system。");
            return;
        }

        setButtonsEnabled(false);
        setOutputText("正在从安装包释放 SuperSU v2.82 (ARMv7) 文件...\n");
        submitTask(new Runnable() {
            @Override
            public void run() {
                File stage;
                try {
                    stage = extractSuperSUAssets();
                } catch (Exception e) {
                    setOutputText("无法读取 SuperSU 资源，公开源码默认不含第三方二进制文件。\n" + e.getMessage());
                    setPendingReboot(false);
                    updateStatusOnly();
                    return;
                }

                String stageDir = stage.getAbsolutePath();
                HookTarget target = selectHookTarget();
                if (target == null) {
                    setOutputText("ABORT: 未找到可用的 root 开机脚本（iflytek.sh / init.carspeed.sh / start_usbmuxd.sh 均不可用），未修改 /system。\n请先点“刷新状态 & 开机日志”查看启动脚本探测结果。");
                    setPendingReboot(false);
                    updateStatusOnly();
                    return;
                }
                String rebootTail = autoReboot
                        ? "echo '将在 2 秒后自动重启车机以完成 SuperSU 接管...'\nsleep 2\nreboot\n"
                        : "echo '" + MANUAL_REBOOT_HINT + "'\n";

                String script =
                        "set -e\n" +
                        "BB=/system/bin/busybox\n" +
                        "STAGE='" + stageDir + "'\n" +
                        "echo '[0/8] Preflight checks (busybox / boot script / free space)'\n" +
                        "if [ ! -x \"$BB\" ]; then echo 'ABORT: /system/bin/busybox 不存在（/system 未改动）'; exit 9; fi\n" +
                        buildHookWritePreflight(target.path) +
                        "if [ ! -f \"$STAGE/su\" ]; then echo 'ABORT: staging 缺少 su'; exit 9; fi\n" +
                        "AVAIL_KB=$($BB df -k /system 2>/dev/null | $BB awk 'END{print $(NF-2)}')\n" +
                        "case \"$AVAIL_KB\" in\n" +
                        "    ''|*[!0-9]*) echo 'ABORT: 无法确认 /system 剩余空间，已取消'; exit 8 ;;\n" +
                        "    *) if [ \"$AVAIL_KB\" -lt 12288 ]; then echo \"ABORT: /system 剩余空间不足 (${AVAIL_KB}KB < 12MB)，已取消\"; exit 8; fi ;;\n" +
                        "esac\n" +
                        "trap 'rm -f /system/xbin/su.new /system/xbin/supolicy.new /system/lib/libsupol.so.new /system/app/Superuser.apk.new' EXIT\n" +
                        "\n" +
                        "echo '[1/8] Remount /system rw'\n" +
                        "mount -o remount,rw /system 2>/dev/null || $BB mount -o remount,rw /system\n" +
                        "\n" +
                        "echo '[2/8] Stage SuperSU as *.new and self-check'\n" +
                        "rm -f /system/xbin/su.new /system/xbin/supolicy.new /system/lib/libsupol.so.new /system/app/Superuser.apk.new\n" +
                        "$BB cp \"$STAGE/su\" /system/xbin/su.new\n" +
                        "$BB cp \"$STAGE/supolicy\" /system/xbin/supolicy.new\n" +
                        "$BB cp \"$STAGE/libsupol.so\" /system/lib/libsupol.so.new\n" +
                        "$BB cp \"$STAGE/Superuser.apk\" /system/app/Superuser.apk.new\n" +
                        "chmod 0755 /system/xbin/su.new /system/xbin/supolicy.new\n" +
                        "chmod 0644 /system/lib/libsupol.so.new /system/app/Superuser.apk.new\n" +
                        "chown 0:0 /system/xbin/su.new /system/xbin/supolicy.new /system/lib/libsupol.so.new /system/app/Superuser.apk.new 2>/dev/null || true\n" +
                        "if ! /system/xbin/su.new -v 2>/dev/null | $BB grep -q SUPERSU; then\n" +
                        "    echo 'ERROR: staged su 自检失败，已回滚（KingRoot 未动）'\n" +
                        "    exit 10\n" +
                        "fi\n" +
                        "echo '  staged su verified'\n" +
                        "\n" +
                        "echo '[3/8] Clear chattr locks & detach old SuperSU targets (KingRoot kept until hook passes)'\n" +
                        "am force-stop com.kingroot.kinguser 2>/dev/null || true\n" +
                        "for p in /system/app/Kinguser.apk /system/xbin/ku.sud /system/xbin/kugote /system/xbin/su /system/bin/su /system/xbin/supolicy /system/xbin/daemonsu /system/bin/.ext/.su /system/lib/libsupol.so /system/app/Superuser.apk /system/bin/.usr /system/bin/.usr/.ku \"$HOOK_TARGET\"; do\n" +
                        "    [ -e \"$p\" ] || [ -L \"$p\" ] && $BB chattr -i -a \"$p\" 2>/dev/null || true\n" +
                        "done\n" +
                        "rm -f /system/xbin/daemonsu /system/bin/.ext/.su /system/xbin/supolicy /system/lib/libsupol.so /system/app/Superuser.apk\n" +
                        "\n" +
                        "echo '[4/8] Promote staged files (atomic rename on /system)'\n" +
                        "$BB mv -f /system/xbin/su.new /system/xbin/su\n" +
                        "$BB mv -f /system/xbin/supolicy.new /system/xbin/supolicy\n" +
                        "$BB mv -f /system/lib/libsupol.so.new /system/lib/libsupol.so\n" +
                        "$BB mv -f /system/app/Superuser.apk.new /system/app/Superuser.apk\n" +
                        "if ! /system/xbin/su -v 2>/dev/null | $BB grep -q SUPERSU; then\n" +
                        "    echo 'ERROR: promoted su 自检失败；系统文件已变更，Root 状态未验证'\n" +
                        "    exit 11\n" +
                        "fi\n" +
                        "echo '  promoted su verified'\n" +
                        "\n" +
                        "echo '[5/8] Install daemonsu / .ext'\n" +
                        "mkdir -p /system/bin/.ext\n" +
                        "chmod 0755 /system/bin/.ext\n" +
                        "chown 0:0 /system/bin/.ext 2>/dev/null || true\n" +
                        "$BB cp /system/xbin/su /system/xbin/daemonsu\n" +
                        "$BB cp /system/xbin/su /system/bin/.ext/.su\n" +
                        "echo 1 > /system/etc/.installed_su_daemon\n" +
                        "chmod 0755 /system/xbin/su /system/xbin/daemonsu /system/xbin/supolicy /system/bin/.ext/.su\n" +
                        "chmod 0644 /system/lib/libsupol.so /system/app/Superuser.apk /system/etc/.installed_su_daemon\n" +
                        "chown 0:0 /system/xbin/su /system/xbin/daemonsu /system/xbin/supolicy /system/bin/.ext/.su /system/lib/libsupol.so /system/app/Superuser.apk /system/etc/.installed_su_daemon 2>/dev/null || true\n" +
                        "\n" +
                        "echo '[6/8] Run su --install'\n" +
                        "if ! /system/xbin/su --install; then\n" +
                        "    echo 'ERROR: su --install 失败；已停止，未执行旧 Root 清理'\n" +
                        "    exit 12\n" +
                        "fi\n" +
                        "\n" +
                        "echo \"[7/8] Configure boot hook ($HOOK_TARGET)\"\n" +
                        buildHookInstallSnippet(target.insertAfterShebang) +
                        "\n" +
                        "echo '[8/8] Remove old KingRoot/Kinguser (SuperSU & hook verified)'\n" +
                        "rm -rf /system/bin/.usr\n" +
                        "rm -f /system/app/Kinguser.apk /system/xbin/ku.sud /system/xbin/kugote /system/bin/su\n" +
                        "rm -f /data/dalvik-cache/*Kinguser* /data/dalvik-cache/*Superuser* 2>/dev/null || true\n" +
                        "rm -rf \"$STAGE\"\n" +
                        "sync\n" +
                        "echo 'su version:' $(/system/xbin/su -v)\n" +
                        "echo \"boot hook: $HOOK_TARGET\"\n" +
                        "echo 'SUCCESS: SuperSU v2.82 + Permanent Root hook installed!'\n" +
                        rebootTail;

                CmdResult r = runAsRoot(script, 60000);
                setOutputText("=== 离线安装 SuperSU + 永久自启 (exit=" + r.exitCode + ") ===\n" + r.output);
                NonRootSnapshot nonRoot = probeNonRootSnapshot();
                setPendingReboot(r.exitCode == 0 && !nonRoot.processes.contains("daemonsu"));
                updateStatusOnly(nonRoot);
            }
        });
    }

    private void installHookOnly() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在配置开机自启钩子...\n");
        submitTask(new Runnable() {
            @Override
            public void run() {
                HookTarget target = selectHookTarget();
                if (target == null) {
                    setOutputText("ABORT: 未找到可用的 root 开机脚本（iflytek.sh / init.carspeed.sh / start_usbmuxd.sh 均不可用）。\n请先点“刷新状态 & 开机日志”查看启动脚本探测结果。");
                    updateStatusOnly();
                    return;
                }
                String script =
                        "set -e\n" +
                        "BB=/system/bin/busybox\n" +
                        "if [ ! -x \"$BB\" ]; then echo 'ABORT: /system/bin/busybox 不存在'; exit 9; fi\n" +
                        buildHookWritePreflight(target.path) +
                        "mount -o remount,rw /system 2>/dev/null || $BB mount -o remount,rw /system\n" +
                        buildHookInstallSnippet(target.insertAfterShebang) +
                        "sync\n" +
                        "echo \"SUCCESS: Boot hook configured on $HOOK_TARGET!\"\n" +
                        "cat \"$HOOK_TARGET\"\n";
                CmdResult r = runAsRoot(script, 20000);
                setOutputText("=== 仅配置开机自启钩子 (exit=" + r.exitCode + ") ===\n" + r.output);
                updateStatusOnly();
            }
        });
    }

    private void cleanupKingRootAndZhuodashi() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在安全检查并清理卓大师 / KingRoot 残留...\n");
        submitTask(new Runnable() {
            @Override
            public void run() {
                String script =
                        "set -e\n" +
                        "BB=/system/bin/busybox\n" +
                        "if [ ! -x \"$BB\" ]; then echo 'ABORT: /system/bin/busybox 不存在'; exit 9; fi\n" +
                        "if [ ! -x /system/xbin/daemonsu ] || ! /system/xbin/su -v 2>/dev/null | $BB grep -q SUPERSU; then\n" +
                        "    echo 'ABORT: 未检测到 SuperSU 已就绪，为防止丢失 Root，已取消清理！'\n" +
                        "    echo '请先点击【安装 SuperSU + 永久自启】并重启验证后再清理。'\n" +
                        "    exit 4\n" +
                        "fi\n" +
                        "mount -o remount,rw /system 2>/dev/null || $BB mount -o remount,rw /system\n" +
                        "if [ -n \"$(pm path com.nb.roottool 2>/dev/null)\" ]; then\n" +
                        "    echo '正在卸载卓大师 (com.nb.roottool)...'\n" +
                        "    pm uninstall com.nb.roottool 2>&1 || true\n" +
                        "else\n" +
                        "    echo '卓大师 (com.nb.roottool) 未安装，跳过卸载'\n" +
                        "fi\n" +
                        "am force-stop com.kingroot.kinguser 2>/dev/null || true\n" +
                        "for p in /system/app/Kinguser.apk /system/xbin/ku.sud /system/xbin/ku.sud.bak /system/xbin/kugote /system/bin/.usr /system/bin/.usr/.ku; do\n" +
                        "    [ -e \"$p\" ] || [ -L \"$p\" ] && $BB chattr -i -a \"$p\" 2>/dev/null || true\n" +
                        "done\n" +
                        "rm -rf /system/bin/.usr /data/data/com.kingroot.kinguser /data/data/com.nb.roottool /data/local/tmp/kingroot_bak\n" +
                        "rm -f /system/app/Kinguser.apk /system/xbin/ku.sud /system/xbin/ku.sud.bak /system/xbin/kugote\n" +
                        "sync\n" +
                        "echo '清理流程已结束。请核对卸载输出并刷新状态，部分文件或应用可能仍保留。'\n";
                CmdResult r = runAsRoot(script, 25000);
                setOutputText("=== 清理卓大师 / KingRoot 残留 (exit=" + r.exitCode + ") ===\n" + r.output);
                updateStatusOnly();
            }
        });
    }

    private void testRoot() {
        setButtonsEnabled(false);
        setOutputText("正在请求 su 执行测试命令...\n（如弹出 SuperSU 授权框请点击允许）");
        submitTask(new Runnable() {
            @Override
            public void run() {
                CmdResult r = runAsRoot(
                        "/system/bin/id\n" +
                        "echo 'su -v:' $(/system/xbin/su -v 2>/dev/null)\n" +
                        "echo 'uptime:' $(/system/bin/busybox uptime 2>/dev/null)\n" +
                        "echo 'date:' $(TZ=CST-8 /system/bin/busybox date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)\n" +
                        "echo '--- daemon ---'\n" +
                        "ps | /system/bin/busybox grep -E 'daemonsu|ku\\.sud' || echo '(none)'\n" +
                        "echo '--- files ---'\n" +
                        "ls -la " + IFLYTEK_PATH + " " + HELPER_PATH + " /system/xbin/su /system/xbin/daemonsu 2>&1\n",
                        15000);
                setOutputText("=== Root 测试结果 (exit=" + r.exitCode + ") ===\n" + r.output);
                setButtonsEnabled(true);
            }
        });
    }

    private void enableWifiAdbNow() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在开启无线 ADB 5555...");
        submitTask(new Runnable() {
            @Override
            public void run() {
                CmdResult r = runAsRoot(
                        "rm -f /data/local/.cs11_no_wifi_adb; " +
                        "setprop persist.adb.tcp.port 5555; " +
                        "setprop service.adb.tcp.port 5555; " +
                        "stop adbd; sleep 1; start adbd; sleep 1; " +
                        "echo port=$(getprop service.adb.tcp.port) svc=$(getprop init.svc.adbd)",
                        15000);
                setOutputText("=== 开启无线 ADB 结果 (exit=" + r.exitCode + ") ===\n"
                        + r.output + "\n连接命令：adb connect " + getLocalIp() + ":5555");
                updateStatusOnly();
            }
        });
    }

    private void disableWifiAdbNow() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在关闭无线 ADB 5555...\n（通过无线 ADB 连接的会话会断开，App 内 su 操作不受影响）");
        submitTask(new Runnable() {
            @Override
            public void run() {
                CmdResult r = runAsRoot(
                        "echo skip > /data/local/.cs11_no_wifi_adb; " +
                        "setprop persist.adb.tcp.port -1; " +
                        "setprop service.adb.tcp.port -1; " +
                        "stop adbd; sleep 1; start adbd; sleep 1; " +
                        "echo skip > /data/local/.cs11_no_wifi_adb; " +
                        "echo persist=$(getprop persist.adb.tcp.port) service=$(getprop service.adb.tcp.port) svc=$(getprop init.svc.adbd)",
                        15000);
                setOutputText("=== 关闭无线 ADB 结果 (exit=" + r.exitCode + ") ===\n" + r.output
                        + "\n请核实无线 ADB 已关闭，重启后再次检查。无法确认时请保持网络隔离。");
                updateStatusOnly();
            }
        });
    }

    private boolean usbConfigHasAdb(String cfg) {
        if (cfg == null || cfg.isEmpty()) return false;
        for (String tok : cfg.split(",")) {
            if ("adb".equals(tok.trim())) return true;
        }
        return false;
    }

    private void showAdbMenu() {
        String[] items = new String[]{
                wifiAdbEnabled ? "重新启用无线 ADB (5555)" : "开启无线 ADB (5555)",
                "关闭无线 ADB（切回有线 USB）",
                usbAdbEnabled ? "重启有线 USB ADB" : "开启有线 USB ADB",
                "关闭有线 USB ADB（停止 adbd）"
        };
        new AlertDialog.Builder(this)
                .setTitle("ADB 连接控制")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            enableWifiAdbNow();
                        } else if (which == 1) {
                            disableWifiAdbNow();
                        } else if (which == 2) {
                            enableUsbAdbNow();
                        } else if (which == 3) {
                            confirmAction("关闭有线与无线 ADB",
                                    "将关闭 USB 调试、移除 sys.usb.config 中的 adb 并停止 adbd 服务（所有有线/无线 ADB 连接会断开）。是否继续？",
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            disableUsbAdbNow();
                                        }
                                    });
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void enableUsbAdbNow() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在开启有线 USB ADB（并关闭无线 5555 端口）...");
        submitTask(new Runnable() {
            @Override
            public void run() {
                String script =
                        "echo skip > /data/local/.cs11_no_wifi_adb\n" +
                        "setprop persist.adb.tcp.port -1\n" +
                        "setprop service.adb.tcp.port -1\n" +
                        "settings put global adb_enabled 1 2>/dev/null || true\n" +
                        "CUR=$(getprop sys.usb.config)\n" +
                        "case \",$CUR,\" in\n" +
                        "    *,adb,*) NEW_CFG=\"$CUR\" ;;\n" +
                        "    ,,|,none,) NEW_CFG=\"adb\" ;;\n" +
                        "    *) NEW_CFG=\"${CUR},adb\" ;;\n" +
                        "esac\n" +
                        "setprop persist.sys.usb.config \"$NEW_CFG\"\n" +
                        "setprop sys.usb.config \"$NEW_CFG\"\n" +
                        "stop adbd; sleep 1; start adbd; sleep 1\n" +
                        "echo usb=$(getprop sys.usb.config) port=$(getprop service.adb.tcp.port) svc=$(getprop init.svc.adbd)\n";
                CmdResult r = runAsRoot(script, 15000);
                setOutputText("=== 开启有线 USB ADB 结果 (exit=" + r.exitCode + ") ===\n" + r.output);
                updateStatusOnly();
            }
        });
    }

    private void disableUsbAdbNow() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在关闭有线与无线 ADB 并停止 adbd...");
        submitTask(new Runnable() {
            @Override
            public void run() {
                String script =
                        "echo skip > /data/local/.cs11_no_wifi_adb\n" +
                        "setprop persist.adb.tcp.port -1\n" +
                        "setprop service.adb.tcp.port -1\n" +
                        "settings put global adb_enabled 0 2>/dev/null || true\n" +
                        "CUR=$(getprop sys.usb.config)\n" +
                        "NEW_CFG=\"\"\n" +
                        "OLD_IFS=\"$IFS\"\n" +
                        "IFS=,\n" +
                        "for tok in $CUR; do\n" +
                        "    [ \"$tok\" = \"adb\" ] || [ -z \"$tok\" ] && continue\n" +
                        "    NEW_CFG=\"${NEW_CFG:+${NEW_CFG},}$tok\"\n" +
                        "done\n" +
                        "IFS=\"$OLD_IFS\"\n" +
                        "[ -z \"$NEW_CFG\" ] && NEW_CFG=\"none\"\n" +
                        "setprop persist.sys.usb.config \"$NEW_CFG\"\n" +
                        "setprop sys.usb.config \"$NEW_CFG\"\n" +
                        "stop adbd; sleep 1\n" +
                        "echo usb=$(getprop sys.usb.config) port=$(getprop service.adb.tcp.port) svc=$(getprop init.svc.adbd)\n";
                CmdResult r = runAsRoot(script, 15000);
                setOutputText("=== 关闭有线与无线 ADB 结果 (exit=" + r.exitCode + ") ===\n" + r.output);
                updateStatusOnly();
            }
        });
    }

    private void updateAdbControlButton(final boolean wifiOn, final boolean usbOn) {
        wifiAdbEnabled = wifiOn;
        usbAdbEnabled = usbOn;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                if (adbToggleButton != null) {
                    if (wifiOn) {
                        adbToggleButton.setText("ADB: 无线 5555 ▾");
                    } else if (usbOn) {
                        adbToggleButton.setText("ADB: 有线 USB ▾");
                    } else {
                        adbToggleButton.setText("ADB: 已关闭 ▾");
                    }
                    setToggleBtnActive(adbToggleButton, wifiOn || usbOn);
                }
            }
        });
    }

    private void updateSupersuIconButton(final boolean hidden) {
        supersuIconHidden = hidden;
    }

    private boolean isProPrefEnabled(String prefs) {
        if (prefs == null) return false;
        int idx = prefs.indexOf("name=\"freeload\"");
        if (idx < 0) return false;
        int end = prefs.indexOf('>', idx);
        String tag = end > idx ? prefs.substring(idx, end) : prefs.substring(idx);
        return tag.contains("value=\"true\"");
    }

    private void updateSupersuProButton(final boolean enabled) {
        supersuProEnabled = enabled;
    }

    private void toggleSuperSUPro() {
        final boolean enable = !supersuProEnabled;
        confirmAction(enable ? "启用 SuperSU Pro" : "关闭 SuperSU Pro",
                enable
                        ? "将写入 SuperSU 自身的偏好 freeload=true（等同 SuperSU 设置中的「Enable Pro」），并重启 SuperSU 进程。是否继续？"
                        : "将把 SuperSU 的 freeload 设为 false（等同关闭「Enable Pro」），并重启 SuperSU 进程。是否继续？",
                new Runnable() {
                    @Override
                    public void run() {
                        setSuperSUPro(enable);
                    }
                });
    }

    private void setSuperSUPro(final boolean enable) {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText(enable ? "正在启用 SuperSU Pro..." : "正在关闭 SuperSU Pro...");
        submitTask(new Runnable() {
            @Override
            public void run() {
                CmdResult r = runAsRoot(buildSupersuProScript(enable), 20000);
                setOutputText("=== " + (enable ? "启用" : "关闭") + " SuperSU Pro (exit=" + r.exitCode + ") ===\n" + r.output
                        + "\n请打开 SuperSU 使设置生效。");
                updateStatusOnly();
            }
        });
    }

    private String buildSupersuProScript(boolean enable) {
        String value = enable ? "true" : "false";
        return "set -e\n" +
                "BB=/system/bin/busybox\n" +
                "if [ ! -x \"$BB\" ]; then echo 'ABORT: /system/bin/busybox 不存在'; exit 9; fi\n" +
                "SU=" + SUPERSU_PACKAGE + "\n" +
                "VALUE=" + value + "\n" +
                "APP_DIR=/data/data/$SU\n" +
                "PREF_DIR=$APP_DIR/shared_prefs\n" +
                "PREF_FILE=$PREF_DIR/${SU}_preferences.xml\n" +
                "if [ ! -d \"$APP_DIR\" ]; then echo 'ABORT: SuperSU 数据目录不存在（未安装？）'; exit 4; fi\n" +
                "am force-stop $SU 2>/dev/null || true\n" +
                "OWNER=$($BB stat -c %u:%g \"$APP_DIR\")\n" +
                "mkdir -p \"$PREF_DIR\"\n" +
                "chown \"$OWNER\" \"$PREF_DIR\"\n" +
                "if [ ! -f \"$PREF_FILE\" ]; then\n" +
                "    printf '%s\\n' '<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\" ?>' '<map>' \"    <boolean name=\\\"freeload\\\" value=\\\"$VALUE\\\" />\" '</map>' > \"$PREF_FILE\"\n" +
                "elif $BB grep -q 'name=\"freeload\"' \"$PREF_FILE\"; then\n" +
                "    $BB sed -i \"s#<boolean name=\\\"freeload\\\" value=\\\"[^\\\"]*\\\"[^>]*>#<boolean name=\\\"freeload\\\" value=\\\"$VALUE\\\" />#\" \"$PREF_FILE\"\n" +
                "else\n" +
                "    $BB sed -i \"s#</map>#    <boolean name=\\\"freeload\\\" value=\\\"$VALUE\\\" /></map>#\" \"$PREF_FILE\"\n" +
                "fi\n" +
                "chown \"$OWNER\" \"$PREF_FILE\"\n" +
                "chmod 0600 \"$PREF_FILE\"\n" +
                "echo \"SuperSU Pro preference: $($BB grep -o '<boolean name=\\\"freeload\\\"[^>]*>' \"$PREF_FILE\")\"\n";
    }

    private void setSupersuIconHidden(final boolean hidden) {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText(hidden
                ? "正在按 SuperSU 的方式隐藏其启动器图标（icon=invisible）..."
                : "正在按 SuperSU 的方式恢复其启动器图标（icon=material）...");
        submitTask(new Runnable() {
            @Override
            public void run() {
                CmdResult r = runAsRoot(buildSupersuIconScript(hidden ? "invisible" : "material"), 20000);
                setOutputText("=== " + (hidden ? "隐藏" : "显示") + " SuperSU 图标 (exit=" + r.exitCode + ") ===\n" + r.output);
                updateStatusOnly();
            }
        });
    }

    private String buildSupersuIconScript(String newIcon) {
        return "set -e\n" +
                "BB=/system/bin/busybox\n" +
                "if [ ! -x \"$BB\" ]; then echo 'ABORT: /system/bin/busybox 不存在'; exit 9; fi\n" +
                "SU=" + SUPERSU_PACKAGE + "\n" +
                "NEW=" + newIcon + "\n" +
                "APP_DIR=/data/data/$SU\n" +
                "PREF_DIR=$APP_DIR/shared_prefs\n" +
                "PREF_FILE=$PREF_DIR/${SU}_preferences.xml\n" +
                "if [ ! -d \"$APP_DIR\" ]; then echo 'ABORT: SuperSU 数据目录不存在（未安装？）'; exit 4; fi\n" +
                "am force-stop $SU 2>/dev/null || true\n" +
                "OWNER=$($BB stat -c %u:%g \"$APP_DIR\")\n" +
                "mkdir -p \"$PREF_DIR\"\n" +
                "chown \"$OWNER\" \"$PREF_DIR\"\n" +
                "if [ ! -f \"$PREF_FILE\" ]; then\n" +
                "    printf '%s\\n' '<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\" ?>' '<map>' \"    <string name=\\\"icon\\\">$NEW</string>\" '</map>' > \"$PREF_FILE\"\n" +
                "elif $BB grep -q 'name=\"icon\"' \"$PREF_FILE\"; then\n" +
                "    $BB sed -i \"s#<string name=\\\"icon\\\">[^<]*</string>#<string name=\\\"icon\\\">$NEW</string>#\" \"$PREF_FILE\"\n" +
                "else\n" +
                "    $BB sed -i \"s#</map>#    <string name=\\\"icon\\\">$NEW</string></map>#\" \"$PREF_FILE\"\n" +
                "fi\n" +
                "chown \"$OWNER\" \"$PREF_FILE\"\n" +
                "chmod 0600 \"$PREF_FILE\"\n" +
                "for c in TV Emblem Material SuperAndy Original Chip SuperSU; do\n" +
                "    if [ \"$NEW\" = \"material\" ] && [ \"$c\" = \"Material\" ]; then\n" +
                "        pm enable $SU/$SU.MainActivity-$c >/dev/null 2>&1 || true\n" +
                "    else\n" +
                "        pm disable $SU/$SU.MainActivity-$c >/dev/null 2>&1 || true\n" +
                "    fi\n" +
                "done\n" +
                "echo \"SuperSU icon preference: $($BB grep -o '<string name=\"icon\">[^<]*</string>' \"$PREF_FILE\")\"\n";
    }

    private void uninstallHookOnly() {
        if (!ensureCs11Device()) return;
        setButtonsEnabled(false);
        setOutputText("正在定位并还原已挂载的开机钩子脚本...\n");
        submitTask(new Runnable() {
            @Override
            public void run() {
                String script =
                        "set -e\n" +
                        "BB=/system/bin/busybox\n" +
                        "if [ ! -x \"$BB\" ]; then echo 'ABORT: /system/bin/busybox 不存在'; exit 9; fi\n" +
                        "if ! APPLETS=$(\"$BB\" --list 2>/dev/null); then\n" +
                        "    echo 'ABORT: 无法读取 BusyBox applet 列表，已取消还原'\n" +
                        "    exit 9\n" +
                        "fi\n" +
                        "NEWLINE='\n'\n" +
                        "for REQUIRED in mktemp awk; do\n" +
                        "    case \"$NEWLINE$APPLETS$NEWLINE\" in\n" +
                        "        *\"$NEWLINE$REQUIRED$NEWLINE\"*) ;;\n" +
                        "        *) echo \"ABORT: BusyBox 缺少 $REQUIRED，已取消还原\"; exit 9 ;;\n" +
                        "    esac\n" +
                        "done\n" +
                        "if [ -L /system/etc ] || [ -L /system/bin ]; then\n" +
                        "    echo 'ERROR: 系统脚本目录为符号链接，已取消还原'\n" +
                        "    exit 3\n" +
                        "fi\n" +
                        "MARKER='# " + HOOK_MARKER + "'\n" +
                        "HOOK='" + HOOK_LINE + "'\n" +
                        "TARGET=''\n" +
                        "for CANDIDATE in /system/etc/*.sh /system/bin/*.sh; do\n" +
                        "    [ -f \"$CANDIDATE\" ] && [ ! -L \"$CANDIDATE\" ] || continue\n" +
                        "    KIND=$($BB awk -v marker=\"$MARKER\" -v hook=\"$HOOK\" '\n" +
                        "        NR == 1 { first = $0 }\n" +
                        "        $0 == marker { markers++ }\n" +
                        "        $0 == hook { hooks++; if (previous == marker) pairs++ }\n" +
                        "        { previous = $0 }\n" +
                        "        END {\n" +
                        "            if (!markers && !hooks) print \"none\"\n" +
                        "            else if (markers != 1 || hooks != 1 || pairs != 1) print \"ambiguous\"\n" +
                        "            else if (NR == 3 && first == \"#!/system/bin/sh\") print \"generated\"\n" +
                        "            else print \"patched\"\n" +
                        "        }' \"$CANDIDATE\")\n" +
                        "    case \"$KIND\" in\n" +
                        "        none) continue ;;\n" +
                        "        generated|patched) ;;\n" +
                        "        *) echo \"ERROR: $CANDIDATE 的钩子格式无法确认，已取消还原\"; exit 3 ;;\n" +
                        "    esac\n" +
                        "    if [ -n \"$TARGET\" ]; then\n" +
                        "        echo 'ERROR: 发现多个钩子脚本，已取消还原'\n" +
                        "        exit 3\n" +
                        "    fi\n" +
                        "    TARGET=\"$CANDIDATE\"\n" +
                        "    TARGET_KIND=\"$KIND\"\n" +
                        "done\n" +
                        "if [ -z \"$TARGET\" ]; then\n" +
                        "    echo 'ERROR: 未找到本应用写入的钩子，已取消还原'\n" +
                        "    exit 3\n" +
                        "fi\n" +
                        "if [ \"$TARGET_KIND\" = generated ] && { [ -e \"${TARGET}.orig\" ] || [ -L \"${TARGET}.orig\" ]; }; then\n" +
                        "    echo 'ERROR: 发现同名备份，无法确认脚本原本不存在，已取消还原'\n" +
                        "    exit 3\n" +
                        "fi\n" +
                        "mount -o remount,rw /system 2>/dev/null || $BB mount -o remount,rw /system\n" +
                        "if [ \"$TARGET_KIND\" = generated ]; then\n" +
                        "    rm -f \"$TARGET\"\n" +
                        "else\n" +
                        "    TMP=$($BB mktemp \"$TARGET.restore.XXXXXX\")\n" +
                        "    trap 'rm -f \"$TMP\"' EXIT\n" +
                        "    $BB cp -p \"$TARGET\" \"$TMP\"\n" +
                        "    $BB awk -v marker=\"$MARKER\" -v hook=\"$HOOK\" '$0 != marker && $0 != hook' \"$TARGET\" > \"$TMP\"\n" +
                        "    if [ ! -s \"$TMP\" ] || ! /system/bin/sh -n \"$TMP\"; then\n" +
                        "        echo 'ERROR: 还原内容为空或语法检查失败，保留原文件'\n" +
                        "        exit 2\n" +
                        "    fi\n" +
                        "    if ! $BB awk '/[^[:space:]]/ { content=1 } /" + HOOK_MARKER + "|cs11-perm-root[.]sh/ { hook=1 } END { exit (!content || hook) }' \"$TMP\"; then\n" +
                        "        echo 'ERROR: 还原内容无有效文本或仍引用开机钩子，保留原文件'\n" +
                        "        exit 2\n" +
                        "    fi\n" +
                        "    $BB mv -f \"$TMP\" \"$TARGET\"\n" +
                        "fi\n" +
                        "rm -f " + HELPER_PATH + " " + HOOK_TARGET_RECORD + " /data/local/.cs11_root_boot_id\n" +
                        "sync\n" +
                        "echo \"SUCCESS: 已移除本应用的开机钩子 ($TARGET)\"\n";

                CmdResult r = runAsRoot(script, 20000);
                setOutputText("=== 还原开机钩子结果 (exit=" + r.exitCode + ") ===\n" + r.output);
                updateStatusOnly();
            }
        });
    }

    private CharSequence buildGuideAndDisclaimerText() {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String h1 = "操作流程：";
        int h1Start = sb.length();
        sb.append(h1);
        sb.setSpan(new ForegroundColorSpan(COLOR_INFO_TEXT), h1Start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), h1Start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("临时 Root 授权 → 安装 SuperSU + 自启 → 重启 → 点「测试 Root」验证 → (可选) 在「高级维护」清理卓大师 / KingRoot 残留。\n");

        String h2 = "免责声明：";
        int h2Start = sb.length();
        sb.append(h2);
        sb.setSpan(new ForegroundColorSpan(TONE_WARN.text), h2Start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), h2Start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("仅限授权的领克 CS11 车机（C50 已测，C55 未验证）。修改 /system 存在无法启动、功能异常、数据丢失或保修失效风险，请停车供电并自备恢复方案，风险自担。");
        return sb;
    }

    private String buildFooterText() {
        return "当前：" + Build.MODEL + " / " + Build.PRODUCT + " / Android " + Build.VERSION.RELEASE
                + " / " + Build.CPU_ABI + " · 仅限授权设备，风险自担";
    }

    private void openSuperSUApp() {
        try {
            // 用显式组件启动：即使启动器图标被隐藏（launcher alias 被禁用），MainActivity 仍可打开
            Intent intent = new Intent();
            intent.setClassName(SUPERSU_PACKAGE, SUPERSU_ACTIVITY);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            setOutputText("已请求打开 SuperSU。");
        } catch (Exception e) {
            setOutputText("打开 SuperSU 失败: " + e.getMessage());
        }
    }

    private void rebootDevice() {
        setButtonsEnabled(false);
        setOutputText("正在执行 sync && reboot ...");
        submitTask(new Runnable() {
            @Override
            public void run() {
                NonRootSnapshot nonRoot = probeNonRootSnapshot();
                if (isPendingReboot(nonRoot.processes.contains("daemonsu"))) {
                    setStatusText(buildStatusSummary(PENDING_REBOOT_LABEL, nonRoot, null), true);
                    setOutputText(PENDING_REBOOT_LABEL + "\n" + MANUAL_REBOOT_HINT);
                    setButtonsEnabled(true);
                    return;
                }
                CmdResult r = runAsRoot("sync; sleep 5; reboot", 10000);
                setOutputText("重启命令已发送 (exit=" + r.exitCode + ")\n" + r.output
                        + (r.exitCode != 0 ? "\n重启命令执行失败。" + MANUAL_REBOOT_HINT : ""));
                setButtonsEnabled(true);
            }
        });
    }

    private void updateStatusOnly() {
        if (!executor.isShutdown()) updateStatusOnly(probeNonRootSnapshot());
    }

    private void updateStatusOnly(NonRootSnapshot nonRoot) {
        if (executor.isShutdown()) return;
        boolean pendingReboot = isPendingReboot(nonRoot.processes.contains("daemonsu"));
        RootSnapshot rootSnap = pendingReboot
                ? null
                : probeRootSnapshot(false, nonRoot.hasSupersuPkg, 10000);
        setStatusText(buildStatusSummary(
                rootStateLabel(rootSnap),
                nonRoot,
                rootSnap == null ? null : rootSnap.supersuPrefs), pendingReboot);
        setButtonsEnabled(true);
    }

    private boolean isPendingReboot(boolean hasDaemonSu) {
        String pendingBootId = getPreferences(MODE_PRIVATE).getString(PENDING_REBOOT_BOOT_ID, null);
        if (!pendingRebootInActivity && pendingBootId == null) return false;

        String bootId = pendingBootId == null ? null : readBootId();
        if (hasDaemonSu || (bootId != null && !bootId.equals(pendingBootId.trim()))) {
            setPendingReboot(false);
            return false;
        }
        return pendingRebootInActivity || bootId != null;
    }

    private void setPendingReboot(boolean pendingReboot) {
        pendingRebootInActivity = pendingReboot;
        String bootId = pendingReboot ? readBootId() : null;
        SharedPreferences.Editor preferences = getPreferences(MODE_PRIVATE).edit();
        if (bootId == null) {
            preferences.remove(PENDING_REBOOT_BOOT_ID);
        } else {
            preferences.putString(PENDING_REBOOT_BOOT_ID, bootId);
        }
        preferences.apply();
    }

    private String readBootId() {
        String contents = readFileText(BOOT_ID_PATH);
        if (contents == null) return null;
        String bootId = contents.trim();
        return bootId.isEmpty() ? null : bootId;
    }

    private String rootStateLabel(RootSnapshot snap) {
        if (snap == null) return PENDING_REBOOT_LABEL;
        return snap.hasRoot() ? "已获取 (uid=0)" : "未获取 / 授权超时";
    }

    private static class CmdResult {
        int exitCode;
        String output;

        CmdResult(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output;
        }
    }

    private CmdResult runAsRoot(String commands, long timeoutMs) {
        return runProcessWithTimeout("su", commands, timeoutMs);
    }

    private CmdResult runProcessWithTimeout(String shellBin, String commands, long timeoutMs) {
        Process proc = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(shellBin);
            pb.redirectErrorStream(true);
            proc = pb.start();

            // 先启动输出读取线程，避免写入大脚本遇到 EPIPE 或缓冲满时丢失真实错误信息
            final StringBuffer output = new StringBuffer();
            final boolean[] truncated = new boolean[]{false};
            final Process pRef = proc;
            Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    BufferedReader br = null;
                    try {
                        br = new BufferedReader(new InputStreamReader(pRef.getInputStream(), "UTF-8"));
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (output.length() < MAX_CMD_OUTPUT_CHARS) {
                                int remain = MAX_CMD_OUTPUT_CHARS - output.length();
                                if (line.length() + 1 <= remain) {
                                    output.append(line).append('\n');
                                } else {
                                    output.append(line, 0, Math.max(0, remain));
                                    truncated[0] = true;
                                }
                            } else {
                                truncated[0] = true;
                            }
                        }
                        if (truncated[0]) {
                            output.append("\n...(输出过长已截断)\n");
                        }
                    } catch (Exception ignored) {
                    } finally {
                        if (br != null) {
                            try { br.close(); } catch (Exception ignored) { }
                        }
                    }
                }
            });
            reader.start();

            OutputStream os = proc.getOutputStream();
            try {
                os.write((commands + "\nexit\n").getBytes("UTF-8"));
                os.flush();
            } catch (IOException ignored) {
                // 若 su 立即拒绝退出导致 EPIPE，继续收集实际 stderr 输出与退出码
            } finally {
                try { os.close(); } catch (Exception ignored) { }
            }

            long start = SystemClock.elapsedRealtime();
            boolean finished = false;
            int code = -1;
            while (SystemClock.elapsedRealtime() - start < timeoutMs) {
                try {
                    code = proc.exitValue();
                    finished = true;
                    break;
                } catch (IllegalThreadStateException e) {
                    long elapsed = SystemClock.elapsedRealtime() - start;
                    Thread.sleep(elapsed < 200 ? 10 : 50);
                }
            }
            if (!finished) {
                proc.destroy();
                reader.join(1000);
                return new CmdResult(-2, output.toString() + "\n[超时: 等待 su 授权或命令超时]");
            }
            reader.join(2000);
            return new CmdResult(code, output.toString());
        } catch (Exception e) {
            if (proc != null) {
                proc.destroy();
            }
            return new CmdResult(-1, "执行异常: " + e.getMessage());
        }
    }

    private String runCmdSimple(String cmd) {
        Process p = null;
        BufferedReader br = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", cmd);
            pb.redirectErrorStream(true);
            p = pb.start();
            br = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            p.waitFor();
            return sb.toString();
        } catch (Exception e) {
            if (p != null) {
                p.destroy();
            }
            return "";
        } finally {
            if (br != null) {
                try { br.close(); } catch (Exception ignored) { }
            }
        }
    }

    private String readFileText(String path) {
        File f = new File(path);
        if (!f.exists() || !f.canRead()) {
            return null;
        }
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Exception ignored) { }
            }
        }
    }

    private String getLocalIp() {
        String fallback = null;
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            while (en != null && en.hasMoreElements()) {
                NetworkInterface intf = en.nextElement();
                if (!intf.isUp() || intf.isLoopback()) continue;
                Enumeration<InetAddress> addrs = intf.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr.isLoopbackAddress() || !(addr instanceof Inet4Address)) continue;
                    String hit = addr.getHostAddress() + " (" + intf.getName() + ")";
                    // 优先 WLAN，避免把 4G (rmnet0) 的地址当成 adb 连接地址
                    if (intf.getName().startsWith("wlan")) return hit;
                    if (fallback == null) fallback = hit;
                }
            }
        } catch (Exception ignored) {
        }
        return fallback != null ? fallback : "未知";
    }
}
