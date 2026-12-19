package tv.corner.app;

import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;

/**
 * Phone (touch) mode. A TV, a TV box, or anything that reports leanback or the
 * television UI mode is never a phone, so it keeps the remote-control screens
 * exactly as before. BlueStacks and tablets are kept on the TV path too: only a
 * touch device without leanback whose smaller side is under 600dp counts as a
 * phone.
 */
final class PhoneMode {
    private PhoneMode() {}

    static boolean isPhone(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            if (pm.hasSystemFeature("android.software.leanback")) return false;
            if (pm.hasSystemFeature("android.hardware.type.television")) return false;
            UiModeManager ui = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
            if (ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION) return false;
            if (!pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)) return false;
            int sw = context.getResources().getConfiguration().smallestScreenWidthDp;
            return sw > 0 && sw < 600;
        } catch (Exception error) {
            return false;
        }
    }
}
