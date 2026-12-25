// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if ((Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a))
                && Prefs.get(c).getBoolean(Prefs.ENABLED, false)) {
            c.startForegroundService(new Intent(c, ChopService.class));
        }
    }
}
