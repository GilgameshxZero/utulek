package com.gilgamesh.kompaktpersonalization;

import android.app.AndroidAppHelper;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.KeyEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.List;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class PersonalizationHook implements IXposedHookLoadPackage {
    private static final String TAG = "kompaktpersonalization: ";
    private static final long RINGTONE_WAKE_LOCK_TIMEOUT_MS = 10000L;
    private static final String SMSGATEWAY_PACKAGE = "me.capcom.smsgateway";
    private static final String SYNCTHING_PACKAGE = "com.github.catfriend1.syncthingfork";
    private static final String GOOGLE_VOICE_PACKAGE = "com.google.android.apps.googlevoice";
    private static final String GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel";
    private static final String FAKE_PLAY_STORE_PACKAGE = "com.android.vending";
    private static final String CAMERA_FRONT_FEATURE = "android.hardware.camera.front";
    private static final String SMSGATEWAY_SERVER_WAKE_LOCK_TAG = "android.os.PowerManager";
    private static final String SMSGATEWAY_WIFI_LOCK_TAG = "me.capcom.smsgateway.modules.localserver.WebService";
    private static final String NOTIF_MARKER = "/data/misc/kclock_notif_dirty";
    private static final String SIDESW_MODE_FILE = "/data/misc/sidesw_mode";
    private static final String SIDESW_ACTION = "com.gilgamesh.sidesw.MODE";
    private static final String SIDESW_EXTRA_MODE = "mode";
    private static final String SIDESW_PREV_RINGER = "sidesw_prev_ringer";
    private static final String SIDESW_PREV_ZEN = "sidesw_prev_zen";
    private static final String SIDESW_LOCKED_SETTING = "sidesw_switch_locked";
    private static final String SIDESW_MODE_GLOBAL = "sidesw_mode";
    private static final String WALLET_CHIME_SETTING = "wallet_chime_muted";
    private static Context sSideContext;
    private static volatile int sSideMode;
    private static boolean sSideReceiverRegistered;
    private static boolean sSideModeLoaded;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpParam) {
        String pkg = lpParam.packageName;
        if ("android".equals(pkg)) {
            hookNoWakeOnPlug(lpParam);
            hookNotificationChanges(lpParam);
            hookHideFrontCameraFeature(lpParam);
            hookSideSwitch(lpParam);
        } else if ("com.android.systemui".equals(pkg)) {
            hookRingtoneWakeLock(lpParam);
            hookControlPanelOfflinePopup(lpParam);
        } else if (SMSGATEWAY_PACKAGE.equals(pkg)) {
            hookSmsGatewayWakeLock(lpParam);
        } else if (SYNCTHING_PACKAGE.equals(pkg)) {
            hookSyncthingMulticastLock(lpParam);
        } else if (GOOGLE_VOICE_PACKAGE.equals(pkg)) {
            hookPlayStoreVisibility(lpParam);
        } else if (GOOGLE_WALLET_PACKAGE.equals(pkg)) {
            hookWalletChime(lpParam);
        } else if ("com.mudita.launcher".equals(pkg)) {
            hookLauncherSystemFlags(lpParam);
        } else if ("org.fossify.camera".equals(pkg)) {
            hookFossifyCameraFrontProbe(lpParam);
        }
    }

    private static int readSideMode() {
        return sSideMode;
    }

    private static int readSideModeFile() {
        try (FileInputStream in = new FileInputStream(SIDESW_MODE_FILE)) {
            byte[] buf = new byte[8];
            int n = in.read(buf);
            if (n > 0) {
                String text = new String(buf, 0, n).trim();
                int mode = Integer.parseInt(text);
                if (mode >= 0 && mode <= 2)
                    return mode;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static void writeSideModeFile(int mode) {
        try (FileOutputStream out = new FileOutputStream(SIDESW_MODE_FILE, false)) {
            out.write(String.valueOf(mode).getBytes());
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw mode file write failed: " + t);
        }
    }

    private static boolean readPhysicalLocked(ContentResolver cr) {
        try (FileInputStream in = new FileInputStream(
                "/sys/devices/platform/irqkey_drv/irq_key")) {
            int b = in.read();
            if (b == '0' || b == '1') {
                boolean locked = b == '0';
                Settings.Global.putInt(cr, SIDESW_LOCKED_SETTING, locked ? 1 : 0);
                return locked;
            }
        } catch (Throwable ignored) {
        }
        return Settings.Global.getInt(cr, SIDESW_LOCKED_SETTING, 0) == 1;
    }

    private static int getSideInterruptionFilter(Context ctx) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm != null)
                return nm.getCurrentInterruptionFilter();
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw read dnd failed: " + t);
        }
        return NotificationManager.INTERRUPTION_FILTER_ALL;
    }

    private static void setSideZenMode(Context ctx, int filter) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm != null)
                nm.setInterruptionFilter(filter);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw zen mode failed: " + t);
        }
    }

    private static void restoreSideRinger(ContentResolver cr, AudioManager am) {
        int prev = Settings.Global.getInt(cr, SIDESW_PREV_RINGER, -1);
        if (prev >= 0) {
            try {
                if (am != null)
                    am.setRingerMode(prev);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "sidesw ringer restore failed: " + t);
            }
            Settings.Global.putInt(cr, SIDESW_PREV_RINGER, -1);
        }
    }

    private static void restoreSideZen(ContentResolver cr, Context ctx) {
        int prev = Settings.Global.getInt(cr, SIDESW_PREV_ZEN, -1);
        if (prev >= 0) {
            setSideZenMode(ctx, prev >= NotificationManager.INTERRUPTION_FILTER_ALL
                    ? prev : NotificationManager.INTERRUPTION_FILTER_ALL);
            Settings.Global.putInt(cr, SIDESW_PREV_ZEN, -1);
        }
    }

    private static void syncSideSwitch(Context ctx) {
        if (ctx == null)
            return;
        applySideSwitchState(ctx, readPhysicalLocked(ctx.getContentResolver()));
    }

    private static void broadcastSideSwitchState(Context ctx, boolean locked) {
        try {
            Intent intent = new Intent(locked
                    ? "android.intent.action.ACTION_HWSWITCH_LOCKED"
                    : "android.intent.action.ACTION_HWSWITCH_UNLOCKED");
            ctx.sendBroadcast(intent);
        } catch (IllegalStateException e) {
            // Boot not completed yet; the BOOT_COMPLETED receiver resyncs later.
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw broadcast failed: " + t);
        }
    }

    private static void applySideSwitchState(Context ctx, boolean locked) {
        if (ctx == null)
            return;
        ContentResolver cr = ctx.getContentResolver();
        int mode = readSideMode();
        writeSideModeFile(mode);
        Settings.Global.putInt(cr, SIDESW_MODE_GLOBAL, mode);
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);

        if (mode == 0) {
            restoreSideRinger(cr, am);
            restoreSideZen(cr, ctx);
            broadcastSideSwitchState(ctx, locked);
            return;
        }
        if (mode == 1) {
            restoreSideZen(cr, ctx);
            if (!locked) {
                restoreSideRinger(cr, am);
                broadcastSideSwitchState(ctx, false);
                return;
            }
            if (am != null) {
                int cur = am.getRingerMode();
                int prev = Settings.Global.getInt(cr, SIDESW_PREV_RINGER, -1);
                if (cur != AudioManager.RINGER_MODE_SILENT) {
                    if (prev < 0)
                        Settings.Global.putInt(cr, SIDESW_PREV_RINGER, cur);
                    am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
                } else if (prev < 0) {
                    Settings.Global.putInt(cr, SIDESW_PREV_RINGER,
                            AudioManager.RINGER_MODE_NORMAL);
                }
            }
            broadcastSideSwitchState(ctx, false);
            return;
        }
        restoreSideRinger(cr, am);
        if (!locked) {
            restoreSideZen(cr, ctx);
            broadcastSideSwitchState(ctx, false);
            return;
        }
        int curFilter = getSideInterruptionFilter(ctx);
        int prevFilter = Settings.Global.getInt(cr, SIDESW_PREV_ZEN, -1);
        if (prevFilter < 0)
            Settings.Global.putInt(cr, SIDESW_PREV_ZEN, curFilter);
        if (curFilter != NotificationManager.INTERRUPTION_FILTER_NONE)
            setSideZenMode(ctx, NotificationManager.INTERRUPTION_FILTER_NONE);
        broadcastSideSwitchState(ctx, false);
    }

    private static void initSideSwitch(Context ctx) {
        if (ctx == null)
            return;
        sSideContext = ctx;
        if (!sSideModeLoaded) {
            sSideMode = readSideModeFile();
            sSideModeLoaded = true;
        }
        if (!sSideReceiverRegistered) {
            try {
                IntentFilter filter = new IntentFilter(SIDESW_ACTION);
                filter.addAction(Intent.ACTION_BOOT_COMPLETED);
                ctx.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent intent) {
                        try {
                            if (intent == null)
                                return;
                            if (SIDESW_ACTION.equals(intent.getAction()))
                                sSideMode = intent.getIntExtra(SIDESW_EXTRA_MODE, 0);
                            syncSideSwitch(sSideContext);
                        } catch (Throwable t) {
                            XposedBridge.log(TAG + "sidesw broadcast failed: " + t);
                        }
                    }
                }, filter);
                sSideReceiverRegistered = true;
            } catch (Throwable t) {
                XposedBridge.log(TAG + "sidesw receiver failed: " + t);
            }
        }
        syncSideSwitch(ctx);
    }

    private static boolean sideModeIsNonStock() {
        return sSideMode != 0;
    }

    private void hookSideSwitch(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> pwm = XposedHelpers.findClass(
                    "com.android.server.policy.PhoneWindowManager", lpParam.classLoader);
            XposedHelpers.findAndHookMethod(
                    pwm, "interceptKeyBeforeQueueing", KeyEvent.class, int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args.length < 1 || !(param.args[0] instanceof KeyEvent))
                                    return;
                                KeyEvent ev = (KeyEvent) param.args[0];
                                int kc = ev.getKeyCode();
                                boolean unlockKey = kc == KeyEvent.KEYCODE_F6
                                        || kc == KeyEvent.KEYCODE_GUIDE;
                                boolean lockKey = kc == KeyEvent.KEYCODE_F7
                                        || kc == KeyEvent.KEYCODE_DVR;
                                if (!unlockKey && !lockKey)
                                    return;
                                Context ctx = (Context) XposedHelpers.getObjectField(
                                        param.thisObject, "mContext");
                                if (ctx == null)
                                    return;
                                if (sSideContext == null)
                                    initSideSwitch(ctx);
                                ContentResolver cr = ctx.getContentResolver();
                                if (ev.getAction() == KeyEvent.ACTION_DOWN)
                                    Settings.Global.putInt(cr, SIDESW_LOCKED_SETTING,
                                            lockKey ? 1 : 0);
                                if (sSideMode == 0)
                                    return;
                                if (ev.getAction() == KeyEvent.ACTION_DOWN
                                        && (kc == KeyEvent.KEYCODE_DVR
                                            || kc == KeyEvent.KEYCODE_GUIDE)) {
                                    applySideSwitchState(ctx,
                                            kc == KeyEvent.KEYCODE_DVR);
                                }
                                param.setResult(0);
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "sidesw key hook failed: " + t);
                            }
                        }
                    });
            XposedBridge.log(TAG + "hooked side switch key handling");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw key hook setup failed: " + t);
        }

        try {
            Class<?> aux = XposedHelpers.findClass(
                    "com.android.server.kompakt.aux.KompaktAuxService",
                    lpParam.classLoader);
            try {
                XposedHelpers.findAndHookMethod(aux, "create", Context.class,
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    initSideSwitch((Context) param.args[0]);
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + "sidesw init hook failed: " + t);
                                }
                            }
                        });
                XposedBridge.log(TAG + "hooked KompaktAuxService create");
            } catch (Throwable t) {
                XposedBridge.log(TAG + "sidesw create hook failed: " + t);
            }
            try {
                XposedBridge.hookAllMethods(aux, "handleHWKSChange", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (sideModeIsNonStock())
                            param.setResult(null);
                    }
                });
                XposedBridge.log(TAG + "hooked KompaktAuxService side switch");
            } catch (Throwable t) {
                XposedBridge.log(TAG + "sidesw aux handle hook failed: " + t);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw aux hook failed: " + t);
        }

        try {
            Class<?> helpers = XposedHelpers.findClass(
                    "com.kompakt.kompaktauxutils.KompaktAuxUtils$Helpers",
                    lpParam.classLoader);
            XposedHelpers.findAndHookMethod(helpers, "isHWKSOn",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (sideModeIsNonStock())
                                param.setResult(Boolean.FALSE);
                        }
                    });
            XposedBridge.log(TAG + "hooked KompaktAuxUtils isHWKSOn");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw utils hook failed: " + t);
        }
    }

    private void hookControlPanelOfflinePopup(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> receiver = XposedHelpers.findClass(
                    "com.kompakt.controlpanel.ControlPanel$mHwksStateReceiver$1",
                    lpParam.classLoader);
            XposedBridge.hookAllMethods(receiver, "onReceive", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args.length < 1 || !(param.args[0] instanceof Context))
                            return;
                        Context ctx = (Context) param.args[0];
                        if (Settings.Global.getInt(ctx.getContentResolver(),
                                SIDESW_MODE_GLOBAL, 0) != 0)
                            param.setResult(null);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "ControlPanel popup hook failed: " + t);
                    }
                }
            });
            XposedBridge.log(TAG + "hooked ControlPanel side-switch popup suppression");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "ControlPanel popup hook setup failed: " + t);
        }
    }

    private void hookHideFrontCameraFeature(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> pms = XposedHelpers.findClass(
                    "com.android.server.pm.PackageManagerService", lpParam.classLoader);
            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length > 0
                            && CAMERA_FRONT_FEATURE.equals(param.args[0])) {
                        param.setResult(Boolean.FALSE);
                    }
                }
            };
            for (Class<?> c = pms; c != null && c != Object.class; c = c.getSuperclass()) {
                try {
                    XposedBridge.hookAllMethods(c, "hasSystemFeature", hook);
                } catch (Throwable ignored) {
                }
            }
            XposedBridge.log(TAG + "hooked hidden camera.front feature");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "front camera feature hook failed: " + t);
        }
    }

    private void hookFossifyCameraFrontProbe(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> provider = XposedHelpers.findClass("d0.g", lpParam.classLoader);
            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length != 3 || param.args[1] == null)
                        return;
                    try {
                        Object available = XposedHelpers.callMethod(
                                param.thisObject, "c", param.args[1]);
                        if (Boolean.FALSE.equals(available))
                            param.setResult(null);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "fossify camera probe check failed: " + t);
                    }
                }
            };
            XposedBridge.hookAllMethods(provider, "b", hook);
            XposedBridge.log(TAG + "hooked Fossify camera unavailable selector bind");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "fossify camera hook failed: " + t);
        }
    }

    private void hookLauncherSystemFlags(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "android.app.ApplicationPackageManager",
                    lpParam.classLoader,
                    "queryIntentActivities",
                    Intent.class,
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                Object result = param.getResult();
                                if (!(result instanceof List)) {
                                    return;
                                }
                                for (Object item : (List<?>) result) {
                                    if (!(item instanceof ResolveInfo)) {
                                        continue;
                                    }
                                    ResolveInfo info = (ResolveInfo) item;
                                    if (info.activityInfo != null
                                            && FAKE_PLAY_STORE_PACKAGE.equals(info.activityInfo.packageName)
                                            && info.activityInfo.applicationInfo != null) {
                                        info.activityInfo.applicationInfo.flags &= ~ApplicationInfo.FLAG_SYSTEM;
                                    }
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "launcher query hook: " + t);
                            }
                        }
                    });
            XposedBridge.log(TAG + "hooked launcher Play Store visibility");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "launcher visibility hook failed: " + t);
        }
    }

    private void hookWalletChime(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> soundPool = XposedHelpers.findClass(
                    "android.media.SoundPool", lpParam.classLoader);
            XposedBridge.hookAllMethods(soundPool, "play", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    boolean mute = true;
                    try {
                        Context ctx = AndroidAppHelper.currentApplication();
                        if (ctx != null) {
                            mute = Settings.Global.getInt(ctx.getContentResolver(),
                                    WALLET_CHIME_SETTING, 1) != 0;
                        }
                    } catch (Throwable ignored) {
                    }
                    if (mute)
                        param.setResult(0);
                }
            });
            XposedBridge.log(TAG + "hooked Wallet SoundPool.play (tap-to-pay chime configurable)");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "wallet chime hook failed: " + t);
        }
    }

    private void hookPlayStoreVisibility(XC_LoadPackage.LoadPackageParam lpParam) {
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (param.args.length < 1 || !(param.args[0] instanceof String)) {
                        return;
                    }
                    if (!FAKE_PLAY_STORE_PACKAGE.equals(param.args[0])) {
                        return;
                    }
                    Context context = AndroidAppHelper.currentApplication();
                    if (context == null) {
                        return;
                    }
                    int flags = 0;
                    if (param.args.length > 1 && param.args[1] instanceof Integer) {
                        flags = (Integer) param.args[1];
                    }
                    PackageInfo gms = context.getPackageManager()
                            .getPackageInfo("com.google.android.gms", flags);
                    PackageInfo store = new PackageInfo();
                    store.packageName = FAKE_PLAY_STORE_PACKAGE;
                    store.versionCode = 82000000;
                    store.versionName = "1.0";
                    store.signatures = gms.signatures;
                    ApplicationInfo appInfo = new ApplicationInfo(gms.applicationInfo);
                    appInfo.packageName = FAKE_PLAY_STORE_PACKAGE;
                    appInfo.enabled = true;
                    store.applicationInfo = appInfo;
                    if (param.method.getName().startsWith("getApplicationInfo")) {
                        param.setResult(appInfo);
                    } else {
                        param.setResult(store);
                    }
                    XposedBridge.log(TAG + "exposed fake Play Store to Voice ("
                            + param.method.getName() + ")");
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "voice play store hook: " + t);
                }
            }
        };
        try {
            Class<?> pm = XposedHelpers.findClass(
                    "android.app.ApplicationPackageManager", lpParam.classLoader);
            XposedBridge.hookAllMethods(pm, "getPackageInfo", hook);
            XposedBridge.hookAllMethods(pm, "getApplicationInfo", hook);
            XposedBridge.log(TAG + "hooked Voice Play Store visibility");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "voice visibility hook failed: " + t);
        }
    }

    private void hookNoWakeOnPlug(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.server.power.PowerManagerService",
                    lpParam.classLoader,
                    "shouldWakeUpWhenPluggedOrUnpluggedLocked",
                    boolean.class, int.class, boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            param.setResult(Boolean.FALSE);
                        }
                    });
            XposedHelpers.findAndHookMethod(
                    "com.android.server.power.PowerManagerService",
                    lpParam.classLoader,
                    "wakeDisplayGroupNoUpdateLocked",
                    int.class, long.class, int.class, String.class,
                    int.class, String.class, int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            int reason = (Integer) param.args[2];
                            if (reason == 3) { // PowerManager.WAKE_REASON_PLUGGED_IN
                                XposedBridge.log(TAG + "blocked plugged wake");
                                param.setResult(Boolean.FALSE);
                            }
                        }
                    });
            XposedBridge.log(TAG + "hooked plug/unplug screen wake");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "plug/unplug hook failed: " + t);
        }
    }


    private static void markNotificationsDirty() {
        try (FileOutputStream out = new FileOutputStream(NOTIF_MARKER, false)) {
            out.write('1');
        } catch (Throwable t) {
            XposedBridge.log(TAG + "notification marker write failed: " + t);
        }
    }

    private void hookNotificationChanges(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> listeners = XposedHelpers.findClass(
                    "com.android.server.notification.NotificationManagerService$NotificationListeners",
                    lpParam.classLoader);
            XC_MethodHook postedHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args.length > 1 && param.args[1] != null)
                        return; // content update of an existing notification
                    markNotificationsDirty();
                }
            };
            XC_MethodHook removedHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    markNotificationsDirty();
                }
            };
            XposedBridge.hookAllMethods(listeners, "notifyPostedLocked", postedHook);
            XposedBridge.hookAllMethods(listeners, "notifyRemovedLocked", removedHook);
            XposedBridge.log(TAG + "hooked notification change marker");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "notification hook failed: " + t);
        }
    }

    private void hookRingtoneWakeLock(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.systemui.media.NotificationPlayer",
                    lpParam.classLoader,
                    "acquireWakeLock",
                    new XC_MethodReplacement() {
                        @Override
                        protected Object replaceHookedMethod(MethodHookParam param) throws Throwable {
                            Object wl = XposedHelpers.getObjectField(param.thisObject, "mWakeLock");
                            if (wl instanceof PowerManager.WakeLock) {
                                ((PowerManager.WakeLock) wl).acquire(RINGTONE_WAKE_LOCK_TIMEOUT_MS);
                            }
                            return null;
                        }
                    });
            XposedBridge.log(TAG + "bounded NotificationPlayer wake lock to "
                    + RINGTONE_WAKE_LOCK_TIMEOUT_MS + "ms");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "ringtone hook failed: " + t);
        }
    }

    private void hookSmsGatewayWakeLock(XC_LoadPackage.LoadPackageParam lpParam) {
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    Object tag = XposedHelpers.getObjectField(param.thisObject, "mTag");
                    if (SMSGATEWAY_SERVER_WAKE_LOCK_TAG.equals(tag)) {
                        XposedBridge.log(TAG + "skipped smsgateway WebService wake lock acquire");
                        param.setResult(null);
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "smsgateway hook: " + t);
                }
            }
        };
        try {
            XposedHelpers.findAndHookMethod("android.os.PowerManager$WakeLock",
                    lpParam.classLoader, "acquire", hook);
            XposedHelpers.findAndHookMethod("android.os.PowerManager$WakeLock",
                    lpParam.classLoader, "acquire", long.class, hook);
            XposedBridge.log(TAG + "hooked smsgateway wake lock skip");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "smsgateway hook failed: " + t);
        }
        try {
            XC_MethodHook wifiHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args.length > 1 && SMSGATEWAY_WIFI_LOCK_TAG.equals(param.args[1])) {
                            int mode = (Integer) param.args[0];
                            if (mode == 3) {
                                param.args[0] = 1; // WifiManager.WIFI_MODE_FULL
                                XposedBridge.log(TAG + "downgraded smsgateway WebService Wi-Fi lock high-perf -> FULL");
                            }
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "smsgateway wifi hook: " + t);
                    }
                }
            };
            XposedHelpers.findAndHookMethod("android.net.wifi.WifiManager",
                    lpParam.classLoader, "createWifiLock", int.class, String.class, wifiHook);
            XposedBridge.log(TAG + "hooked smsgateway Wi-Fi lock downgrade");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "smsgateway wifi hook failed: " + t);
        }
    }

    private static final Object SYNCTHING_LOCK_STATE = new Object();
    private static final ThreadLocal<Boolean> SYNCTHING_INTERNAL_RELEASE = new ThreadLocal<>();
    private static WifiManager.MulticastLock syncthingMulticastLock;
    private static boolean syncthingLockHeld;
    private static boolean syncthingScreenReceiverRegistered;

    private static boolean isScreenInteractive(Context context) {
        if (context == null) {
            return true;
        }
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    private static boolean registerSyncthingScreenReceiver(final Context context) {
        if (syncthingScreenReceiverRegistered) {
            return true;
        }
        try {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    String action = intent == null ? null : intent.getAction();
                    WifiManager.MulticastLock lock;
                    synchronized (SYNCTHING_LOCK_STATE) {
                        lock = syncthingMulticastLock;
                    }
                    if (lock == null) {
                        return;
                    }
                    if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                        synchronized (SYNCTHING_LOCK_STATE) {
                            if (syncthingLockHeld) {
                                SYNCTHING_INTERNAL_RELEASE.set(Boolean.TRUE);
                                try {
                                    lock.release();
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + "syncthing screen-off release failed: " + t);
                                } finally {
                                    SYNCTHING_INTERNAL_RELEASE.set(null);
                                }
                                syncthingLockHeld = false;
                                XposedBridge.log(TAG + "released Syncthing multicast lock on screen off");
                            }
                        }
                    } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                        synchronized (SYNCTHING_LOCK_STATE) {
                            if (!syncthingLockHeld) {
                                try {
                                    lock.acquire();
                                    XposedBridge.log(TAG + "reacquired Syncthing multicast lock on screen on");
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + "syncthing screen-on acquire failed: " + t);
                                }
                            }
                        }
                    }
                }
            };
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            context.registerReceiver(receiver, filter);
            syncthingScreenReceiverRegistered = true;
            return true;
        } catch (Throwable t) {
            XposedBridge.log(TAG + "syncthing screen receiver failed: " + t);
            return false;
        }
    }

    private void hookSyncthingMulticastLock(XC_LoadPackage.LoadPackageParam lpParam) {
        XC_MethodHook acquireHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (!(param.thisObject instanceof WifiManager.MulticastLock)) {
                        return;
                    }
                    WifiManager.MulticastLock lock = (WifiManager.MulticastLock) param.thisObject;
                    Context context = AndroidAppHelper.currentApplication();
                    synchronized (SYNCTHING_LOCK_STATE) {
                        syncthingMulticastLock = lock;
                        if (context == null || !registerSyncthingScreenReceiver(context)) {
                            return;
                        }
                        if (isScreenInteractive(context)) {
                            syncthingLockHeld = true;
                            return;
                        }
                        if (syncthingLockHeld) {
                            param.setResult(null);
                            syncthingLockHeld = false;
                            XposedBridge.log(TAG + "skipped Syncthing multicast lock while screen is off");
                        } else {
                            param.setResult(null);
                        }
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "syncthing multicast acquire hook: " + t);
                }
            }
        };
        XC_MethodHook releaseHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (!(param.thisObject instanceof WifiManager.MulticastLock)) {
                        return;
                    }
                    synchronized (SYNCTHING_LOCK_STATE) {
                        if (Boolean.TRUE.equals(SYNCTHING_INTERNAL_RELEASE.get())) {
                            syncthingLockHeld = false;
                            return;
                        }
                        if (!syncthingLockHeld) {
                            param.setResult(null);
                        }
                        syncthingLockHeld = false;
                        syncthingMulticastLock = null;
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "syncthing multicast release hook: " + t);
                }
            }
        };
        try {
            XposedHelpers.findAndHookMethod("android.net.wifi.WifiManager$MulticastLock",
                    lpParam.classLoader, "acquire", acquireHook);
            XposedHelpers.findAndHookMethod("android.net.wifi.WifiManager$MulticastLock",
                    lpParam.classLoader, "release", releaseHook);
            XposedBridge.log(TAG + "hooked Syncthing multicast lock screen-off release");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "syncthing multicast hook failed: " + t);
        }
    }
}