package com.mymusic.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Hears back from Android's installer: asks you to confirm the update, or says clearly why it failed. */
public class UpdateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { c.startActivity(confirm); } catch (Exception e) { say(c, "Open My Music and tap Save & update again."); }
            }
            return;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) return; // the new version starts
        String why;
        switch (status) {
            case PackageInstaller.STATUS_FAILURE_ABORTED: why = "The update was cancelled."; break;
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                why = "This phone has My Music from a different download, so Android won't update it. "
                        + "Uninstall My Music, then install it again from the link."; break;
            case PackageInstaller.STATUS_FAILURE_STORAGE: why = "Not enough space on the phone for the update."; break;
            case PackageInstaller.STATUS_FAILURE_BLOCKED: why = "Android blocked the update (Play Protect?). Try again and tap Install anyway."; break;
            case PackageInstaller.STATUS_FAILURE_INVALID: why = "The download was broken. Try again on WiFi."; break;
            default: why = "The update didn't install" + detail(i) + ". Try again.";
        }
        c.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit().putString("upd_error", why).apply();
        say(c, why);
    }

    static String detail(Intent i) {
        String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        return m == null || m.isEmpty() ? "" : " (" + m + ")";
    }

    static void say(Context c, String s) { try { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); } catch (Exception ignored) { } }
}
