package org.telegram.messenger;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;

public class TransferService extends Service {

    private static final int NOTIFICATION_ID = 41;
    private static final String ACTION_PAUSE = "org.telegram.messenger.TRANSFER_PAUSE";
    private static final String ACTION_CANCEL = "org.telegram.messenger.TRANSFER_CANCEL";

    private static TransferService running;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        running = this;
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, createNotification(), Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC : 0);
        } catch (Throwable e) {
            FileLog.e(e);
            stopSelf();
            return START_NOT_STICKY;
        }
        final String action = intent == null ? null : intent.getAction();
        if (ACTION_PAUSE.equals(action)) {
            TransferMonitor.getInstance().pause();
        } else if (ACTION_CANCEL.equals(action)) {
            TransferMonitor.getInstance().cancel();
        }
        update();
        return START_NOT_STICKY;
    }

    static void update() {
        final TransferService service = running;
        if (service == null) {
            return;
        }
        if (TransferMonitor.getInstance().getTransfers().isEmpty()) {
            running = null;
            ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE);
            service.stopSelf();
            return;
        }
        try {
            ServiceCompat.startForeground(service, NOTIFICATION_ID, service.createNotification(), Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC : 0);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    // Android 15 limits dataSync services to six hours a day.
    @Override
    public void onTimeout(int startId, int fgsType) {
        running = null;
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (running == this) {
            running = null;
        }
        super.onDestroy();
    }

    private Notification createNotification() {
        final ArrayList<TransferMonitor.Transfer> transfers = TransferMonitor.getInstance().getTransfers();
        long loaded = 0, total = 0;
        float speed = 0;
        int seconds = 0, downloads = 0;
        boolean cancellable = false;
        for (TransferMonitor.Transfer transfer : transfers) {
            loaded += transfer.loaded;
            total += transfer.total;
            speed += transfer.speed;
            seconds = seconds < 0 || transfer.secondsLeft() < 0 ? -1 : Math.max(seconds, transfer.secondsLeft());
            downloads += transfer.upload ? 0 : 1;
            cancellable |= transfer.message != null;
        }
        final boolean uploadsOnly = downloads == 0;
        String title = LocaleController.getString(uploadsOnly ? R.string.BrinaTransferUploading : R.string.BrinaTransferDownloading);
        if (transfers.size() == 1 && transfers.get(0).message != null) {
            final String name = transfers.get(0).message.getDocumentName();
            if (name != null && name.length() > 0) {
                title = name;
            }
        }
        final StringBuilder text = new StringBuilder(AndroidUtilities.formatFileSize(loaded)).append(" / ").append(AndroidUtilities.formatFileSize(total));
        if (speed > 0) {
            text.append(" · ").append(AndroidUtilities.formatFileSize((long) speed)).append("/s");
        }
        if (seconds > 0) {
            text.append(" · ").append(AndroidUtilities.formatShortDuration(seconds));
        }
        NotificationsController.checkOtherNotificationsChannel();
        final Intent open = new Intent(this, LaunchActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final NotificationCompat.Builder builder = new NotificationCompat.Builder(this, NotificationsController.OTHER_NOTIFICATIONS_CHANNEL)
            .setSmallIcon(uploadsOnly ? android.R.drawable.stat_sys_upload : android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setProgress(1000, total == 0 ? 0 : (int) (loaded * 1000 / total), total == 0);
        if (downloads > 0) {
            builder.addAction(0, LocaleController.getString(R.string.BrinaTransferPause), actionIntent(ACTION_PAUSE, 1));
        }
        if (cancellable) {
            builder.addAction(0, LocaleController.getString(R.string.Cancel), actionIntent(ACTION_CANCEL, 2));
        }
        return builder.build();
    }

    private PendingIntent actionIntent(String action, int code) {
        return PendingIntent.getService(this, code, new Intent(this, TransferService.class).setAction(action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
