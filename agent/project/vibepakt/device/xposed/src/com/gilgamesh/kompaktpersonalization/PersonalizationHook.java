package com.gilgamesh.kompaktpersonalization;

import android.app.ActivityManager;
import android.app.AndroidAppHelper;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.KeyEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class PersonalizationHook implements IXposedHookLoadPackage {
    private static final String TAG = "kompaktpersonalization: ";
    private static final long RINGTONE_WAKE_LOCK_TIMEOUT_MS = 10000L;
    private static final String SMSGATEWAY_PACKAGE = "me.capcom.smsgateway";
    private static final String GOOGLE_VOICE_PACKAGE = "com.google.android.apps.googlevoice";
    private static final String GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel";
    private static final String FAKE_PLAY_STORE_PACKAGE = "com.android.vending";
    private static final String CAMERA_FRONT_FEATURE = "android.hardware.camera.front";
    private static final String CAMERA_FIX_SETTING = "camera_compat";
    private static final String SMSGATEWAY_SERVER_WAKE_LOCK_TAG = "android.os.PowerManager";
    private static final String SMSGATEWAY_WIFI_LOCK_TAG = "me.capcom.smsgateway.modules.localserver.WebService";
    private static final String NOTIF_MARKER = "/data/misc/kclock_notif_dirty";
    private static final String SIDESW_MODE_FILE = "/data/misc/sidesw_mode";
    private static final String SIDESW_PREV_ZEN = "sidesw_prev_zen";
    private static final String SIDESW_LOCKED_SETTING = "sidesw_switch_locked";
    private static final String SIDESW_MODE_GLOBAL = "sidesw_mode";
    private static final String WALLET_CHIME_SETTING = "wallet_chime_muted";
    private static final String WAKE_ON_PLUG_SETTING = "plug_wake_enabled";
    private static final String SMSGATEWAY_OPT_SETTING = "opt_smsgateway";
    private static final String RINGTONE_LIMIT_SETTING = "opt_ringtone_wakelock";
    private static final String HEAVY_APPS_SETTING = "heavy_apps";
    private static final String HEAVY_APPS_DELAY_SETTING = "heavy_apps_delay_s";
    private static final int HEAVY_APPS_DEFAULT_DELAY_S = 60;
    private static final long HEAVY_APPS_RETRY_MS = 15000L;
    private static final int HEAVY_APPS_FGS_OOM_ADJ = 200;
    private static Context sSideContext;
    private static volatile int sSideMode;
    private static boolean sSideReceiverRegistered;
    private static boolean sSideModeLoaded;
    private static int sSideSyncRetries;
    private static boolean sSideBootSyncScheduled;
    private static boolean sSideObserverRegistered;
    private static Handler sMainHandler;
    private static boolean sVoiceStoreLogged;
    private static final Object HEAVY_APPS_LOCK = new Object();
    private static final HashMap<String, Runnable> sHeavyAppsPending = new HashMap<>();
    private static Handler sHeavyAppsHandler;
    private static String sHeavyAppsForeground;
    private static boolean sHeavyAppsScreenReceiverRegistered;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpParam) {
        String pkg = lpParam.packageName;
        if ("android".equals(pkg)) {
            hookNoWakeOnPlug(lpParam);
            hookNotificationChanges(lpParam);
            hookHideFrontCameraFeature(lpParam);
            hookSideSwitch(lpParam);
            hookWeChatAlarmFilter(lpParam);
            hookHeavyAppsWatcher(lpParam);
        } else if ("com.android.systemui".equals(pkg)) {
            hookRingtoneWakeLock(lpParam);
            hookControlPanelOfflinePopup(lpParam);
            hookSideSwitchSystemUi(lpParam);
        } else if (SMSGATEWAY_PACKAGE.equals(pkg)) {
            hookSmsGatewayWakeLock(lpParam);
        } else if (GOOGLE_VOICE_PACKAGE.equals(pkg)) {
            hookPlayStoreVisibility(lpParam);
        } else if (GOOGLE_WALLET_PACKAGE.equals(pkg)) {
            hookWalletChime(lpParam);
        } else if ("com.mudita.launcher".equals(pkg)) {
            hookLauncherSystemFlags(lpParam);
        } else if ("org.fossify.camera".equals(pkg)) {
            hookFossifyCameraFrontProbe(lpParam);
        } else if ("com.discord".equals(pkg)) {
            hookDiscordCameraIntent(lpParam);
        }
    }

    private static int normalizeSideMode(int mode) {
        return mode != 0 ? 1 : 0;
    }

    private static int readGlobalInt(Context ctx, String key, int def) {
        if (ctx == null)
            return def;
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static boolean readGlobalFlag(Context ctx, String key, int def) {
        return readGlobalInt(ctx, key, def) != 0;
    }

    private static Context systemContext(Object service) {
        if (service == null)
            return null;
        try {
            Object ctx = XposedHelpers.getObjectField(service, "mContext");
            return ctx instanceof Context ? (Context) ctx : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static int readSideModeFile() {
        try (FileInputStream in = new FileInputStream(SIDESW_MODE_FILE)) {
            byte[] buf = new byte[8];
            int n = in.read(buf);
            if (n > 0) {
                String text = new String(buf, 0, n).trim();
                return normalizeSideMode(Integer.parseInt(text));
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

    private static Handler mainHandler() {
        if (sMainHandler == null)
            sMainHandler = new Handler(Looper.getMainLooper());
        return sMainHandler;
    }

    private static boolean readPhysicalLocked(ContentResolver cr) {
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

    private static boolean setSideZenMode(Context ctx, int filter) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.setInterruptionFilter(filter);
                return true;
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw zen mode failed: " + t);
        }
        return false;
    }

    private static boolean restoreSideZen(ContentResolver cr, Context ctx) {
        int prev = Settings.Global.getInt(cr, SIDESW_PREV_ZEN, -1);
        if (prev < 0)
            return true;
        if (!setSideZenMode(ctx, prev != 0
                ? prev : NotificationManager.INTERRUPTION_FILTER_ALL))
            return false;
        Settings.Global.putInt(cr, SIDESW_PREV_ZEN, -1);
        return true;
    }

    private static void syncSideSwitch(Context ctx) {
        if (ctx == null)
            return;
        boolean ok = applySideSwitchState(ctx, readPhysicalLocked(ctx.getContentResolver()));
        if (ok) {
            sSideSyncRetries = 0;
        } else if (sSideSyncRetries < 8) {
            sSideSyncRetries++;
            mainHandler().postDelayed(() -> {
                if (sSideContext != null)
                    syncSideSwitch(sSideContext);
            }, 4000);
        }
    }

    private static void sendBroadcastAsUserCompat(Context ctx, Intent intent, boolean ordered) {
        try {
            Class<?> userHandle = Class.forName("android.os.UserHandle");
            Object user = XposedHelpers.getStaticObjectField(userHandle,
                    ordered ? "CURRENT" : "ALL");
            if (ordered) {
                java.lang.reflect.Method m = Context.class.getMethod(
                        "sendOrderedBroadcastAsUser", Intent.class, userHandle,
                        String.class, BroadcastReceiver.class, Handler.class,
                        int.class, String.class, android.os.Bundle.class);
                m.invoke(ctx, intent, user, null, null, null, 0, null, null);
            } else {
                java.lang.reflect.Method m = Context.class.getMethod(
                        "sendBroadcastAsUser", Intent.class, userHandle);
                m.invoke(ctx, intent, user);
            }
        } catch (Throwable t) {
            try {
                ctx.sendBroadcast(intent);
            } catch (Throwable t2) {
                XposedBridge.log(TAG + "sidesw broadcast failed: " + t2);
            }
        }
    }

    private static void broadcastSideSwitchState(Context ctx, boolean locked) {
        try {
            Intent intent = new Intent(locked
                    ? "android.intent.action.ACTION_HWSWITCH_LOCKED"
                    : "android.intent.action.ACTION_HWSWITCH_UNLOCKED");
            sendBroadcastAsUserCompat(ctx, intent, true);
        } catch (IllegalStateException e) {
            // Boot not completed yet; the BOOT_COMPLETED receiver resyncs later.
        } catch (Throwable t) {
            XposedBridge.log(TAG + "sidesw broadcast failed: " + t);
        }
    }

    private static void ensureRadioOn(Context ctx) {
        ContentResolver cr = ctx.getContentResolver();
        int wasLocked = Settings.Global.getInt(cr, "HWSwitch_lock", 0);
        boolean cellOff = Settings.Global.getInt(cr, "cell_on", 1) == 0
                || Settings.Global.getInt(cr, "enable_cellular_on_boot", 1) == 0;
        if (wasLocked != 0)
            Settings.Global.putInt(cr, "HWSwitch_lock", 0);
        if ((wasLocked != 0 || cellOff)
                && Settings.Global.getInt(cr, "airplane_mode_on", 0) == 0) {
            try {
                sendBroadcastAsUserCompat(ctx,
                        new Intent("android.intent.action.HWSWITCH_LOCK"), false);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "sidesw radio restore broadcast failed: " + t);
            }
        }
    }

    private static boolean applySideSwitchState(Context ctx, boolean locked) {
        if (ctx == null)
            return true;
        ContentResolver cr = ctx.getContentResolver();
        int mode = normalizeSideMode(sSideMode);
        sSideMode = mode;
        writeSideModeFile(mode);
        Settings.Global.putInt(cr, SIDESW_MODE_GLOBAL, mode);

        if (mode == 0) {
            restoreSideZen(cr, ctx);
            broadcastSideSwitchState(ctx, locked);
            return true;
        }
        ensureRadioOn(ctx);
        if (!locked) {
            boolean ok = restoreSideZen(cr, ctx);
            broadcastSideSwitchState(ctx, false);
            return ok;
        }
        int curFilter = getSideInterruptionFilter(ctx);
        int prevFilter = Settings.Global.getInt(cr, SIDESW_PREV_ZEN, -1);
        if (prevFilter < 0)
            Settings.Global.putInt(cr, SIDESW_PREV_ZEN, curFilter);
        boolean ok = true;
        if (curFilter != NotificationManager.INTERRUPTION_FILTER_NONE)
            ok = setSideZenMode(ctx, NotificationManager.INTERRUPTION_FILTER_NONE);
        broadcastSideSwitchState(ctx, false);
        return ok;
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
                IntentFilter filter = new IntentFilter(Intent.ACTION_BOOT_COMPLETED);
                ctx.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent intent) {
                        try {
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
        if (!sSideObserverRegistered) {
            try {
                ContentResolver cr = ctx.getContentResolver();
                cr.registerContentObserver(
                        Settings.Global.getUriFor(SIDESW_MODE_GLOBAL), false,
                        new ContentObserver(mainHandler()) {
                            @Override
                            public void onChange(boolean self) {
                                try {
                                    if (sSideContext == null)
                                        return;
                                    ContentResolver c = sSideContext.getContentResolver();
                                    int mode = normalizeSideMode(Settings.Global.getInt(
                                            c, SIDESW_MODE_GLOBAL, sSideMode));
                                    if (mode != sSideMode) {
                                        sSideMode = mode;
                                        syncSideSwitch(sSideContext);
                                    }
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG
                                            + "sidesw mode observer failed: " + t);
                                }
                            }
                        });
                sSideObserverRegistered = true;
            } catch (Throwable t) {
                XposedBridge.log(TAG + "sidesw mode observer register failed: " + t);
            }
        }
        syncSideSwitch(ctx);
        if (!sSideBootSyncScheduled) {
            sSideBootSyncScheduled = true;
            mainHandler().postDelayed(() -> {
                if (sSideContext != null)
                    syncSideSwitch(sSideContext);
            }, 20000);
        }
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
                                int settingMode = Settings.Global.getInt(cr,
                                        SIDESW_MODE_GLOBAL, -1);
                                if (settingMode >= 0)
                                    sSideMode = normalizeSideMode(settingMode);
                                boolean nonStock = normalizeSideMode(sSideMode) != 0;
                                if (ev.getAction() == KeyEvent.ACTION_DOWN) {
                                    int lockedVal = lockKey ? 1 : 0;
                                    int prev = Settings.Global.getInt(cr,
                                            SIDESW_LOCKED_SETTING, -1);
                                    if (prev != lockedVal) {
                                        Settings.Global.putInt(cr, SIDESW_LOCKED_SETTING,
                                                lockedVal);
                                        if (nonStock)
                                            applySideSwitchState(ctx, lockKey);
                                    }
                                }
                                if (nonStock)
                                    param.setResult(0);
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "sidesw key hook failed: " + t);
                            }
                        }
                    });
            XposedHelpers.findAndHookMethod(pwm, "setHWSwitchLock", boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (sideModeIsNonStock())
                                param.setResult(null);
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

    private static boolean sideModeNonStock() {
        try {
            Class<?> at = XposedHelpers.findClass("android.app.ActivityThread", null);
            Context app = (Context) XposedHelpers.callStaticMethod(at, "currentApplication");
            if (app == null)
                return false;
            return Settings.Global.getInt(app.getContentResolver(),
                    SIDESW_MODE_GLOBAL, 0) != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private void hookSideSwitchSystemUi(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> signal = XposedHelpers.findClass(
                    "com.android.systemui.statusbar.phone.StatusBarSignalPolicy",
                    lpParam.classLoader);
            XposedBridge.hookAllMethods(signal, "setIsDisconnectMode",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.args.length > 0 && param.args[0] instanceof Boolean
                                    && ((Boolean) param.args[0]) && sideModeNonStock())
                                param.setResult(null);
                        }
                    });
            Class<?> policy = XposedHelpers.findClass(
                    "com.android.systemui.statusbar.phone.PhoneStatusBarPolicy",
                    lpParam.classLoader);
            XposedBridge.hookAllMethods(policy, "setIsDisconnectMode",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.args.length > 0 && param.args[0] instanceof Boolean
                                    && ((Boolean) param.args[0]) && sideModeNonStock())
                                param.setResult(null);
                        }
                    });
            XposedBridge.log(TAG + "hooked SystemUI side switch disconnect suppression");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "SystemUI side switch hook failed: " + t);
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
                            && CAMERA_FRONT_FEATURE.equals(param.args[0])
                            && readGlobalFlag(systemContext(param.thisObject),
                                    CAMERA_FIX_SETTING, 1)) {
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
                    if (!readGlobalFlag(AndroidAppHelper.currentApplication(),
                            CAMERA_FIX_SETTING, 1))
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

    private void hookDiscordCameraIntent(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> activity = XposedHelpers.findClass(
                    "android.app.Activity", lpParam.classLoader);
            XposedBridge.hookAllMethods(activity, "startActivityForResult",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args.length < 1
                                        || !(param.args[0] instanceof Intent))
                                    return;
                                Intent intent = (Intent) param.args[0];
                                String action = intent.getAction();
                                if (!"android.media.action.IMAGE_CAPTURE".equals(action)
                                        && !"android.media.action.VIDEO_CAPTURE".equals(action))
                                    return;
                                if (intent.getComponent() != null)
                                    return;
                                intent.setComponent(new ComponentName(
                                        "gr.nikolasspyr.integritycheck",
                                        "com.gilgamesh.vibepakt.CameraProxyActivity"));
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "discord camera redirect failed: " + t);
                            }
                        }
                    });
            XposedBridge.log(TAG + "hooked Discord camera intent redirect");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "discord camera hook failed: " + t);
        }
    }

    private void hookWeChatAlarmFilter(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> alarmClass = XposedHelpers.findClass(
                    "com.android.server.alarm.Alarm", lpParam.classLoader);
            Class<?> ams = XposedHelpers.findClass(
                    "com.android.server.alarm.AlarmManagerService", lpParam.classLoader);
            XposedHelpers.findAndHookMethod(ams, "setImplLocked", alarmClass,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args.length != 1 || param.args[0] == null)
                                    return;
                                Object alarm = param.args[0];
                                if (!"com.tencent.mm".equals(XposedHelpers.getObjectField(
                                        alarm, "packageName")))
                                    return;
                                String tag = (String) XposedHelpers.getObjectField(
                                        alarm, "statsTag");
                                if (tag != null
                                        && (tag.contains("ALARM_ACTION(10000)")
                                            || tag.contains("com.tencent.mm.TrafficStatsReceiver")))
                                    param.setResult(null);
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "wechat alarm filter failed: " + t);
                            }
                        }
                    });
            XposedBridge.log(TAG + "hooked WeChat alarm filter");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "wechat alarm hook failed: " + t);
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
                    if (!sVoiceStoreLogged) {
                        sVoiceStoreLogged = true;
                        XposedBridge.log(TAG + "exposed fake Play Store to Voice");
                    }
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
                            if (!readGlobalFlag(systemContext(param.thisObject),
                                    WAKE_ON_PLUG_SETTING, 0))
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
                            if (reason == 3 && !readGlobalFlag(systemContext(param.thisObject),
                                    WAKE_ON_PLUG_SETTING, 0)) {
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
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (!readGlobalFlag(AndroidAppHelper.currentApplication(),
                                    RINGTONE_LIMIT_SETTING, 1))
                                return;
                            try {
                                Object wl = XposedHelpers.getObjectField(param.thisObject, "mWakeLock");
                                if (wl instanceof PowerManager.WakeLock) {
                                    ((PowerManager.WakeLock) wl).acquire(RINGTONE_WAKE_LOCK_TIMEOUT_MS);
                                }
                                param.setResult(null);
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "ringtone hook: " + t);
                            }
                        }
                    });
            XposedBridge.log(TAG + "bounded NotificationPlayer wake lock to "
                    + RINGTONE_WAKE_LOCK_TIMEOUT_MS + "ms");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "ringtone hook failed: " + t);
        }
    }

    private static final Object SMSGATEWAY_WIFI_LOCK_STATE = new Object();
    private static final ThreadLocal<Boolean> SMSGATEWAY_WIFI_INTERNAL_RELEASE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> SMSGATEWAY_WIFI_INTERNAL_ACQUIRE = new ThreadLocal<>();
    private static WifiManager.WifiLock smsgatewayWifiLock;
    private static boolean smsgatewayWifiLockHeld;
    private static boolean smsgatewayWifiReceiverRegistered;

    private static boolean registerSmsGatewayScreenReceiver(final Context context) {
        if (smsgatewayWifiReceiverRegistered) {
            return true;
        }
        try {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    String action = intent == null ? null : intent.getAction();
                    WifiManager.WifiLock lock;
                    synchronized (SMSGATEWAY_WIFI_LOCK_STATE) {
                        lock = smsgatewayWifiLock;
                    }
                    if (lock == null) {
                        return;
                    }
                    if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                        synchronized (SMSGATEWAY_WIFI_LOCK_STATE) {
                            if (smsgatewayWifiLockHeld) {
                                SMSGATEWAY_WIFI_INTERNAL_RELEASE.set(Boolean.TRUE);
                                try {
                                    lock.release();
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG
                                            + "smsgateway screen-off release failed: " + t);
                                } finally {
                                    SMSGATEWAY_WIFI_INTERNAL_RELEASE.set(null);
                                }
                                smsgatewayWifiLockHeld = false;
                                XposedBridge.log(TAG
                                        + "released smsgateway WebService Wi-Fi lock on screen off");
                            }
                        }
                    } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                        synchronized (SMSGATEWAY_WIFI_LOCK_STATE) {
                            if (!smsgatewayWifiLockHeld) {
                                SMSGATEWAY_WIFI_INTERNAL_ACQUIRE.set(Boolean.TRUE);
                                try {
                                    lock.acquire();
                                    smsgatewayWifiLockHeld = true;
                                    XposedBridge.log(TAG
                                            + "reacquired smsgateway WebService Wi-Fi lock on screen on");
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG
                                            + "smsgateway screen-on acquire failed: " + t);
                                } finally {
                                    SMSGATEWAY_WIFI_INTERNAL_ACQUIRE.set(null);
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
            smsgatewayWifiReceiverRegistered = true;
            return true;
        } catch (Throwable t) {
            XposedBridge.log(TAG + "smsgateway screen receiver failed: " + t);
            return false;
        }
    }

    private void hookSmsGatewayWakeLock(XC_LoadPackage.LoadPackageParam lpParam) {
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (!readGlobalFlag(AndroidAppHelper.currentApplication(),
                            SMSGATEWAY_OPT_SETTING, 1))
                        return;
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
                        if (!readGlobalFlag(AndroidAppHelper.currentApplication(),
                                SMSGATEWAY_OPT_SETTING, 1))
                            return;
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

            XC_MethodHook wifiLockAcquireHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Context context = AndroidAppHelper.currentApplication();
                        if (!readGlobalFlag(context, SMSGATEWAY_OPT_SETTING, 1))
                            return;
                        if (!(param.thisObject instanceof WifiManager.WifiLock))
                            return;
                        WifiManager.WifiLock lock = (WifiManager.WifiLock) param.thisObject;
                        Object tag = XposedHelpers.getObjectField(lock, "mTag");
                        if (!SMSGATEWAY_WIFI_LOCK_TAG.equals(tag))
                            return;
                        synchronized (SMSGATEWAY_WIFI_LOCK_STATE) {
                            smsgatewayWifiLock = lock;
                        }
                        if (Boolean.TRUE.equals(SMSGATEWAY_WIFI_INTERNAL_ACQUIRE.get()))
                            return;
                        if (context == null || !registerSmsGatewayScreenReceiver(context))
                            return;
                        if (isScreenInteractive(context)) {
                            smsgatewayWifiLockHeld = true;
                            return;
                        }
                        smsgatewayWifiLockHeld = false;
                        param.setResult(null);
                        XposedBridge.log(TAG
                                + "skipped smsgateway WebService Wi-Fi lock while screen is off");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "smsgateway wifi acquire hook: " + t);
                    }
                }
            };
            XC_MethodHook wifiLockReleaseHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (!readGlobalFlag(AndroidAppHelper.currentApplication(),
                                SMSGATEWAY_OPT_SETTING, 1))
                            return;
                        if (!(param.thisObject instanceof WifiManager.WifiLock))
                            return;
                        synchronized (SMSGATEWAY_WIFI_LOCK_STATE) {
                            if (Boolean.TRUE.equals(SMSGATEWAY_WIFI_INTERNAL_RELEASE.get())) {
                                smsgatewayWifiLockHeld = false;
                                return;
                            }
                            if (!smsgatewayWifiLockHeld) {
                                param.setResult(null);
                                return;
                            }
                            smsgatewayWifiLockHeld = false;
                            smsgatewayWifiLock = null;
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "smsgateway wifi release hook: " + t);
                    }
                }
            };
            Class<?> wifiLockClass = XposedHelpers.findClass(
                    "android.net.wifi.WifiManager$WifiLock", lpParam.classLoader);
            XposedHelpers.findAndHookMethod(wifiLockClass, "acquire", wifiLockAcquireHook);
            XposedHelpers.findAndHookMethod(wifiLockClass, "release", wifiLockReleaseHook);
            XposedBridge.log(TAG + "hooked smsgateway Wi-Fi lock screen-off release");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "smsgateway wifi hook failed: " + t);
        }
    }

    private static boolean isScreenInteractive(Context context) {
        if (context == null) {
            return true;
        }
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    private static Handler heavyAppsHandler() {
        synchronized (HEAVY_APPS_LOCK) {
            if (sHeavyAppsHandler == null) {
                HandlerThread thread = new HandlerThread("vibepakt-heavyapps",
                        android.os.Process.THREAD_PRIORITY_BACKGROUND);
                thread.start();
                sHeavyAppsHandler = new Handler(thread.getLooper());
            }
            return sHeavyAppsHandler;
        }
    }

    private static HashMap<String, Boolean> readHeavyApps(Context ctx) {
        HashMap<String, Boolean> result = new HashMap<>();
        if (ctx == null)
            return result;
        try {
            String raw = Settings.Global.getString(ctx.getContentResolver(), HEAVY_APPS_SETTING);
            if (raw == null || raw.isEmpty())
                return result;
            for (String rawLine : raw.split("\n")) {
                String line = rawLine.trim();
                if (line.isEmpty())
                    continue;
                int sep = line.lastIndexOf('|');
                String pkg;
                boolean keepPush = true;
                if (sep > 0) {
                    pkg = line.substring(0, sep).trim();
                    keepPush = "1".equals(line.substring(sep + 1).trim());
                } else {
                    pkg = line;
                }
                if (!pkg.isEmpty())
                    result.put(pkg, keepPush);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "heavy apps read settings failed: " + t);
        }
        return result;
    }

    private static long readHeavyDelayMs(Context ctx) {
        int sec = readGlobalInt(ctx, HEAVY_APPS_DELAY_SETTING, HEAVY_APPS_DEFAULT_DELAY_S);
        if (sec < 5)
            sec = 5;
        if (sec > 3600)
            sec = 3600;
        return sec * 1000L;
    }

    private static boolean isNumeric(String value) {
        if (value == null || value.isEmpty())
            return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9')
                return false;
        }
        return true;
    }

    private static String readProcName(int pid) {
        try (FileInputStream in = new FileInputStream("/proc/" + pid + "/cmdline")) {
            byte[] buf = new byte[256];
            int n = in.read(buf);
            if (n <= 0)
                return null;
            int end = 0;
            while (end < n && buf[end] != 0)
                end++;
            if (end == 0)
                return null;
            return new String(buf, 0, end).trim();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int readOomAdj(int pid) {
        try (FileInputStream in = new FileInputStream("/proc/" + pid + "/oom_score_adj")) {
            byte[] buf = new byte[16];
            int n = in.read(buf);
            if (n <= 0)
                return 0;
            return Integer.parseInt(new String(buf, 0, n).trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static HashMap<String, ArrayList<Integer>> scanPackages(Collection<String> packages) {
        HashMap<String, ArrayList<Integer>> result = new HashMap<>();
        if (packages == null || packages.isEmpty())
            return result;
        String[] entries = new File("/proc").list();
        if (entries == null)
            return result;
        for (String entry : entries) {
            if (!isNumeric(entry))
                continue;
            int pid;
            try {
                pid = Integer.parseInt(entry);
            } catch (Throwable t) {
                continue;
            }
            String name = readProcName(pid);
            if (name == null)
                continue;
            for (String pkg : packages) {
                if (name.equals(pkg) || name.startsWith(pkg + ":")) {
                    ArrayList<Integer> list = result.get(pkg);
                    if (list == null) {
                        list = new ArrayList<>();
                        result.put(pkg, list);
                    }
                    list.add(pid);
                    break;
                }
            }
        }
        return result;
    }

    private static boolean isPushProcess(String procName) {
        if (procName == null)
            return false;
        String lower = procName.toLowerCase(Locale.US);
        int colon = lower.indexOf(':');
        return colon >= 0 && lower.substring(colon + 1).startsWith("push");
    }

    private static void cancelHeavyPending(String pkg) {
        Runnable pending;
        Handler handler;
        synchronized (HEAVY_APPS_LOCK) {
            pending = sHeavyAppsPending.remove(pkg);
            handler = sHeavyAppsHandler;
        }
        if (pending != null && handler != null)
            handler.removeCallbacks(pending);
    }

    private static boolean scheduleHeavyKill(Context ctx, String pkg, long delayMs,
            boolean skipIfPending) {
        if (ctx == null || pkg == null || pkg.isEmpty())
            return false;
        final Context appCtx = ctx.getApplicationContext() != null
                ? ctx.getApplicationContext() : ctx;
        Handler handler = heavyAppsHandler();
        Runnable existing;
        synchronized (HEAVY_APPS_LOCK) {
            existing = sHeavyAppsPending.get(pkg);
        }
        if (skipIfPending && existing != null)
            return false;
        if (existing != null)
            handler.removeCallbacks(existing);
        final Runnable[] holder = new Runnable[1];
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                synchronized (HEAVY_APPS_LOCK) {
                    if (sHeavyAppsPending.get(pkg) == holder[0])
                        sHeavyAppsPending.remove(pkg);
                }
                try {
                    evaluateHeavyAppKill(appCtx, pkg);
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "heavy apps kill failed: " + t);
                }
            }
        };
        holder[0] = runnable;
        synchronized (HEAVY_APPS_LOCK) {
            sHeavyAppsPending.put(pkg, runnable);
        }
        handler.postDelayed(runnable, delayMs);
        return true;
    }

    private static void registerHeavyAppsScreenReceiver(final Context ctx) {
        synchronized (HEAVY_APPS_LOCK) {
            if (sHeavyAppsScreenReceiverRegistered)
                return;
            sHeavyAppsScreenReceiverRegistered = true;
        }
        try {
            final Handler handler = heavyAppsHandler();
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                    try {
                        if (intent != null
                                && Intent.ACTION_SCREEN_OFF.equals(intent.getAction()))
                            scheduleRunningHeavyApps(c);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "heavy apps screen-off failed: " + t);
                    }
                }
            };
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            ctx.registerReceiver(receiver, filter, null, handler);
        } catch (Throwable t) {
            synchronized (HEAVY_APPS_LOCK) {
                sHeavyAppsScreenReceiverRegistered = false;
            }
            XposedBridge.log(TAG + "heavy apps screen receiver failed: " + t);
        }
    }

    private static void scheduleRunningHeavyApps(Context ctx) {
        HashMap<String, Boolean> apps = readHeavyApps(ctx);
        if (apps.isEmpty())
            return;
        ArrayList<String> candidates = new ArrayList<>();
        for (String pkg : apps.keySet()) {
            if (!pkg.equals(ctx.getPackageName()))
                candidates.add(pkg);
        }
        if (candidates.isEmpty())
            return;
        HashMap<String, ArrayList<Integer>> running = scanPackages(candidates);
        if (running.isEmpty())
            return;
        long delay = readHeavyDelayMs(ctx);
        for (String pkg : running.keySet()) {
            scheduleHeavyKill(ctx, pkg, delay, true);
        }
    }

    private static void handleHeavyForegroundChanged(Context ctx, String fgPackage) {
        if (ctx == null || fgPackage == null)
            return;
        registerHeavyAppsScreenReceiver(ctx);
        cancelHeavyPending(fgPackage);
        HashMap<String, Boolean> apps = readHeavyApps(ctx);
        if (apps.isEmpty())
            return;
        ArrayList<String> candidates = new ArrayList<>();
        for (String pkg : apps.keySet()) {
            if (!pkg.equals(fgPackage) && !pkg.equals(ctx.getPackageName()))
                candidates.add(pkg);
        }
        if (candidates.isEmpty())
            return;
        HashMap<String, ArrayList<Integer>> running = scanPackages(candidates);
        if (running.isEmpty())
            return;
        long delay = readHeavyDelayMs(ctx);
        for (String pkg : running.keySet()) {
            scheduleHeavyKill(ctx, pkg, delay, true);
        }
    }

    private static boolean forceStopPackage(Context ctx, String pkg) {
        try {
            Object service = XposedHelpers.callStaticMethod(ActivityManager.class, "getService");
            if (service != null) {
                XposedHelpers.callMethod(service, "forceStopPackage", pkg, 0);
                return true;
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "heavy apps force-stop proxy failed: " + t);
        }
        try {
            Object am = ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                XposedHelpers.callMethod(am, "forceStopPackage", pkg, 0);
                return true;
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "heavy apps force-stop manager failed: " + t);
        }
        return false;
    }

    private static Boolean hasForegroundService(Context ctx, String pkg) {
        if (ctx == null)
            return null;
        try {
            Object am = ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null)
                return null;
            Object result = XposedHelpers.callMethod(am, "getRunningServices", 1000);
            if (!(result instanceof List) || ((List<?>) result).isEmpty())
                return null;
            for (Object item : (List<?>) result) {
                if (item == null)
                    continue;
                Object service = XposedHelpers.getObjectField(item, "service");
                if (!(service instanceof ComponentName))
                    continue;
                if (!pkg.equals(((ComponentName) service).getPackageName()))
                    continue;
                if (XposedHelpers.getBooleanField(item, "foreground"))
                    return Boolean.TRUE;
            }
            return Boolean.FALSE;
        } catch (Throwable t) {
            XposedBridge.log(TAG + "heavy apps fgs check failed: " + t);
            return null;
        }
    }

    private static void evaluateHeavyAppKill(Context ctx, String pkg) {
        HashMap<String, Boolean> apps = readHeavyApps(ctx);
        Boolean keepPushValue = apps.get(pkg);
        if (keepPushValue == null)
            return;
        if (pkg.equals(ctx.getPackageName()))
            return;
        boolean keepPush = keepPushValue;
        boolean interactive = isScreenInteractive(ctx);
        String foreground;
        synchronized (HEAVY_APPS_LOCK) {
            foreground = sHeavyAppsForeground;
        }
        if (interactive && pkg.equals(foreground))
            return;
        Boolean hasFgs = hasForegroundService(ctx, pkg);
        if (Boolean.TRUE.equals(hasFgs)) {
            scheduleHeavyKill(ctx, pkg, HEAVY_APPS_RETRY_MS, false);
            return;
        }
        ArrayList<Integer> pids = scanPackages(Collections.singletonList(pkg)).get(pkg);
        if (pids == null || pids.isEmpty())
            return;
        ArrayList<Integer> targets = new ArrayList<>();
        for (int pid : pids) {
            String name = readProcName(pid);
            if (name == null)
                continue;
            if (keepPush && isPushProcess(name))
                continue;
            int adj = readOomAdj(pid);
            if (adj <= 0 && interactive) {
                scheduleHeavyKill(ctx, pkg, HEAVY_APPS_RETRY_MS, false);
                return;
            }
            if (hasFgs == null && adj <= HEAVY_APPS_FGS_OOM_ADJ) {
                scheduleHeavyKill(ctx, pkg, HEAVY_APPS_RETRY_MS, false);
                return;
            }
            targets.add(pid);
        }
        if (targets.isEmpty())
            return;
        if (keepPush) {
            int killed = 0;
            for (int pid : targets) {
                try {
                    android.os.Process.killProcess(pid);
                    killed++;
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "heavy apps kill pid " + pid + " failed: " + t);
                }
            }
            if (killed > 0)
                XposedBridge.log(TAG + "heavy apps: killed " + pkg + " main processes (" + killed + ")");
        } else {
            boolean ok = forceStopPackage(ctx, pkg);
            XposedBridge.log(TAG + "heavy apps: force-stopped " + pkg
                    + (ok ? "" : " failed"));
        }
    }

    private void hookHeavyAppsWatcher(XC_LoadPackage.LoadPackageParam lpParam) {
        try {
            Class<?> atms = XposedHelpers.findClass(
                    "com.android.server.wm.ActivityTaskManagerService", lpParam.classLoader);
            Class<?> record = XposedHelpers.findClass(
                    "com.android.server.wm.ActivityRecord", lpParam.classLoader);
            XposedHelpers.findAndHookMethod(atms, "setResumedActivityUncheckLocked",
                    record, String.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args.length < 1 || param.args[0] == null)
                                    return;
                                Object pkgValue = XposedHelpers.getObjectField(
                                        param.args[0], "packageName");
                                if (!(pkgValue instanceof String))
                                    return;
                                final String pkg = (String) pkgValue;
                                synchronized (HEAVY_APPS_LOCK) {
                                    if (pkg.equals(sHeavyAppsForeground))
                                        return;
                                    sHeavyAppsForeground = pkg;
                                }
                                final Context ctx = systemContext(param.thisObject);
                                if (ctx == null)
                                    return;
                                final Context appCtx = ctx.getApplicationContext() != null
                                        ? ctx.getApplicationContext() : ctx;
                                heavyAppsHandler().post(new Runnable() {
                                    @Override
                                    public void run() {
                                        try {
                                            handleHeavyForegroundChanged(appCtx, pkg);
                                        } catch (Throwable t) {
                                            XposedBridge.log(TAG
                                                    + "heavy apps foreground handler failed: " + t);
                                        }
                                    }
                                });
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "heavy apps foreground hook: " + t);
                            }
                        }
                    });
            Class<?> processList = XposedHelpers.findClass(
                    "com.android.server.am.ProcessList", lpParam.classLoader);
            XposedBridge.hookAllMethods(processList, "startProcessLocked", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        final String procName = extractProcessName(param.args);
                        if (procName == null)
                            return;
                        Context ctx = null;
                        try {
                            Object ams = XposedHelpers.getObjectField(param.thisObject, "mService");
                            ctx = systemContext(ams);
                        } catch (Throwable ignored) {
                        }
                        if (ctx == null)
                            return;
                        final Context appCtx = ctx.getApplicationContext() != null
                                ? ctx.getApplicationContext() : ctx;
                        heavyAppsHandler().post(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    handleHeavyProcessStarted(appCtx, procName);
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG
                                            + "heavy apps process handler failed: " + t);
                                }
                            }
                        });
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "heavy apps process hook: " + t);
                    }
                }
            });
            XposedBridge.log(TAG + "hooked heavy app watcher");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "heavy apps hook failed: " + t);
        }
    }

    private static String extractProcessName(Object[] args) {
        if (args == null || args.length == 0)
            return null;
        Object first = args[0];
        if (first instanceof String)
            return (String) first;
        if (first != null) {
            try {
                Object name = XposedHelpers.getObjectField(first, "processName");
                if (name instanceof String)
                    return (String) name;
            } catch (Throwable ignored) {
            }
            if (first.getClass().getName().contains("HostingRecord")) {
                if (args.length > 1 && args[1] instanceof String)
                    return (String) args[1];
            }
        }
        return null;
    }

    private static void handleHeavyProcessStarted(Context ctx, String procName) {
        if (ctx == null || procName == null || procName.isEmpty())
            return;
        HashMap<String, Boolean> apps = readHeavyApps(ctx);
        if (apps.isEmpty())
            return;
        String pkg = null;
        if (apps.containsKey(procName)) {
            pkg = procName;
        } else {
            int colon = procName.indexOf(':');
            if (colon > 0) {
                String base = procName.substring(0, colon);
                if (apps.containsKey(base))
                    pkg = base;
            }
        }
        if (pkg == null || isPushProcess(procName))
            return;
        boolean interactive = isScreenInteractive(ctx);
        String foreground;
        synchronized (HEAVY_APPS_LOCK) {
            foreground = sHeavyAppsForeground;
        }
        if (interactive && pkg.equals(foreground))
            return;
        long delayMs = readHeavyDelayMs(ctx);
        if (scheduleHeavyKill(ctx, pkg, delayMs, true)) {
            XposedBridge.log(TAG + "heavy apps: background start " + procName
                    + " -> scheduled in " + (delayMs / 1000) + "s");
        }
    }
}