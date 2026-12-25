package com.gilgamesh.kompaktpersonalization;

import android.app.AndroidAppHelper;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import java.io.FileOutputStream;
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
    private static final String SMSGATEWAY_SERVER_WAKE_LOCK_TAG = "android.os.PowerManager";
    private static final String SMSGATEWAY_WIFI_LOCK_TAG = "me.capcom.smsgateway.modules.localserver.WebService";
    private static final String NOTIF_MARKER = "/data/misc/kclock_notif_dirty";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpParam) {
        String pkg = lpParam.packageName;
        if ("android".equals(pkg)) {
            hookNoWakeOnPlug(lpParam);
            hookNotificationChanges(lpParam);
        } else if ("com.android.systemui".equals(pkg)) {
            hookRingtoneWakeLock(lpParam);
        } else if (SMSGATEWAY_PACKAGE.equals(pkg)) {
            hookSmsGatewayWakeLock(lpParam);
        } else if (SYNCTHING_PACKAGE.equals(pkg)) {
            hookSyncthingMulticastLock(lpParam);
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