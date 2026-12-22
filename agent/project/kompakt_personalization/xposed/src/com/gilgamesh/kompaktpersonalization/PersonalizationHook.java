package com.gilgamesh.kompaktpersonalization;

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
    private static final String SMSGATEWAY_SERVER_WAKE_LOCK_TAG = "android.os.PowerManager";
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
    }
}
