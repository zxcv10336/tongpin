package com.shengqing.couple;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 重启、装更新之后闹钟会丢，这里补排一次。不弹任何东西。 */
public class WakeUp extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent in) {
        try {
            LocDaemon.arm(ctx.getApplicationContext());
        } catch (Throwable ignored) {
        }
    }
}
