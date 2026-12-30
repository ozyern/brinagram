package org.telegram.messenger;

import android.content.Intent;
import android.os.SystemClock;

import androidx.core.content.ContextCompat;

import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;

/** Tracks transfers the user started: measures speed, restarts stalled connections and keeps the process alive. */
public final class TransferMonitor implements NotificationCenter.NotificationCenterDelegate {

    public static final long LARGE_TRANSFER = 10 * 1024 * 1024;
    private static final long TICK_MS = 1000;
    private static final long STALL_MS = 8000;
    private static final long IDLE_MS = 60000;
    private static final int MAX_RESETS = 3;

    public static final class Transfer {
        public final int account;
        public final String name;
        public final boolean upload;
        public MessageObject message;
        public long loaded, total;
        public float speed;
        private long sampleBytes, sampleTime, progressTime, resetTime;
        private int resets;

        private Transfer(int account, String name, boolean upload) {
            this.account = account;
            this.name = name;
            this.upload = upload;
        }

        public int secondsLeft() {
            return speed < 1024 ? -1 : (int) Math.ceil((total - loaded) / speed);
        }
    }

    private static TransferMonitor instance;

    private final HashMap<String, Transfer> transfers = new HashMap<>();
    private final Runnable tick = this::onTick;
    private boolean ticking;

    public static TransferMonitor getInstance() {
        if (instance == null) {
            instance = new TransferMonitor();
        }
        return instance;
    }

    private TransferMonitor() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            final NotificationCenter center = NotificationCenter.getInstance(a);
            center.addObserver(this, NotificationCenter.fileLoadProgressChanged);
            center.addObserver(this, NotificationCenter.fileLoaded);
            center.addObserver(this, NotificationCenter.fileLoadFailed);
            center.addObserver(this, NotificationCenter.fileUploadProgressChanged);
            center.addObserver(this, NotificationCenter.fileUploaded);
            center.addObserver(this, NotificationCenter.fileUploadFailed);
        }
    }

    public ArrayList<Transfer> getTransfers() {
        return new ArrayList<>(transfers.values());
    }

    public float getSpeed() {
        float speed = 0;
        for (Transfer transfer : transfers.values()) {
            speed += transfer.speed;
        }
        return speed;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        final String name = (String) args[0];
        final boolean upload = id == NotificationCenter.fileUploadProgressChanged || id == NotificationCenter.fileUploaded || id == NotificationCenter.fileUploadFailed;
        final String key = (upload ? "u" : "d") + account + "_" + name;
        if (id != NotificationCenter.fileLoadProgressChanged && id != NotificationCenter.fileUploadProgressChanged) {
            transfers.remove(key);
            return;
        }
        final long loaded = (Long) args[1], total = (Long) args[2];
        Transfer transfer = transfers.get(key);
        if (transfer == null) {
            if (total < LARGE_TRANSFER) {
                return;
            }
            final MessageObject message = upload ? findUpload(account, name) : findDownload(account, name);
            if (!upload && message == null) {
                return;
            }
            transfer = new Transfer(account, name, upload);
            transfer.message = message;
            transfer.sampleBytes = loaded;
            transfer.sampleTime = transfer.progressTime = SystemClock.elapsedRealtime();
            transfers.put(key, transfer);
            startService();
        }
        if (loaded != transfer.loaded) {
            transfer.progressTime = SystemClock.elapsedRealtime();
            transfer.resets = 0;
        }
        transfer.loaded = loaded;
        transfer.total = total;
        if (!ticking) {
            ticking = true;
            AndroidUtilities.runOnUIThread(tick, TICK_MS);
        }
    }

    private static MessageObject findUpload(int account, String location) {
        final ArrayList<MessageObject> messages = SendMessagesHelper.getInstance(account).getUploadingMessages(location);
        return messages.isEmpty() ? null : messages.get(0);
    }

    private static MessageObject findDownload(int account, String name) {
        for (MessageObject message : DownloadController.getInstance(account).downloadingFiles) {
            final TLRPC.Document document = message.getDocument();
            if (document != null && name.equals(FileLoader.getAttachFileName(document))) {
                return message;
            }
        }
        return null;
    }

    private void onTick() {
        final long now = SystemClock.elapsedRealtime();
        final boolean online = ApplicationLoader.isNetworkOnline();
        for (Iterator<Transfer> it = transfers.values().iterator(); it.hasNext(); ) {
            final Transfer transfer = it.next();
            final long elapsed = now - transfer.sampleTime;
            if (elapsed >= TICK_MS) {
                final float current = Math.max(0, transfer.loaded - transfer.sampleBytes) * 1000f / elapsed;
                transfer.speed = transfer.speed == 0 ? current : transfer.speed * 0.7f + current * 0.3f;
                transfer.sampleBytes = transfer.loaded;
                transfer.sampleTime = now;
            }
            if (!online) {
                transfer.progressTime = now;
                continue;
            }
            final long silent = now - transfer.progressTime;
            if (silent > IDLE_MS) {
                it.remove();
            } else if (silent > STALL_MS && transfer.resets < MAX_RESETS && now - transfer.resetTime > STALL_MS * (transfer.resets + 1)) {
                transfer.resets++;
                transfer.resetTime = now;
                FileLog.d("transfer stalled, resetting connections of account " + transfer.account);
                ConnectionsManager.getInstance(transfer.account).resetConnections();
            }
        }
        ticking = !transfers.isEmpty();
        if (ticking) {
            AndroidUtilities.runOnUIThread(tick, TICK_MS);
        }
        TransferService.update();
    }

    void pause() {
        stopDownloads(false);
        TransferService.update();
    }

    void cancel() {
        stopDownloads(true);
        for (Transfer transfer : getTransfers()) {
            if (!transfer.upload || transfer.message == null) {
                continue;
            }
            final SendMessagesHelper helper = SendMessagesHelper.getInstance(transfer.account);
            for (MessageObject message : helper.getUploadingMessages(transfer.name)) {
                if (message.isSending()) {
                    helper.cancelSendingMessage(message);
                }
            }
            transfers.remove("u" + transfer.account + "_" + transfer.name);
        }
        TransferService.update();
    }

    private void stopDownloads(boolean deleteFiles) {
        for (Transfer transfer : getTransfers()) {
            if (!transfer.upload && transfer.message != null && transfer.message.getDocument() != null) {
                FileLoader.getInstance(transfer.account).cancelLoadFile(transfer.message.getDocument(), deleteFiles);
                transfers.remove("d" + transfer.account + "_" + transfer.name);
            }
        }
    }

    private static void startService() {
        BrinaConfig.load();
        if (!BrinaConfig.keepTransfersAlive) {
            return;
        }
        try {
            ContextCompat.startForegroundService(ApplicationLoader.applicationContext, new Intent(ApplicationLoader.applicationContext, TransferService.class));
        } catch (Throwable e) {
            // Android 12+ refuses this while the app is in the background; the transfer still runs.
            FileLog.e(e);
        }
    }
}
