package tv.corner.app;

import androidx.multidex.MultiDexApplication;

public class TvApp extends MultiDexApplication {
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW) Thumbs.trim();
    }
}
