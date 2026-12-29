package org.telegram.ui.setup;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Base64;
import android.widget.ImageView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BottomSheet;

/** QR sign-in, see https://core.telegram.org/api/qr-login */
public final class QrLogin implements NotificationCenter.NotificationCenterDelegate {

    public interface Listener {
        void onAuthorized(TLRPC.TL_auth_authorization authorization);

        void onPasswordNeeded();

        void onError(TLRPC.TL_error error);
    }

    private final int account;
    private final Listener listener;
    private final BottomSheet sheet;
    private final ImageView image;
    private final Runnable renew = this::request;
    private int requestId;
    private int generation;
    private boolean closed;

    public static void show(@NonNull Context context, int account, @NonNull Listener listener) {
        new QrLogin(context, account, listener);
    }

    private QrLogin(Context context, int account, Listener listener) {
        this.account = account;
        this.listener = listener;
        image = new ImageView(context);
        sheet = SetupWizardActivity.qrSheet(context, image, null);
        sheet.setOnDismissListener(d -> close());
        NotificationCenter.getInstance(account).addObserver(this, NotificationCenter.loginTokenUpdated);
        sheet.show();
        request();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.loginTokenUpdated) {
            request(); // Once scanned and accepted, the same request returns the authorization.
        }
    }

    private void request() {
        final TLRPC.TL_auth_exportLoginToken req = new TLRPC.TL_auth_exportLoginToken();
        req.api_id = BuildVars.APP_ID;
        req.api_hash = BuildVars.APP_HASH;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            final UserConfig config = UserConfig.getInstance(a);
            if (a != account && config.isClientActivated() && ConnectionsManager.getInstance(a).isTestBackend() == ConnectionsManager.getInstance(account).isTestBackend()) {
                req.except_ids.add(config.getClientUserId());
            }
        }
        send(req);
    }

    private void send(TLObject req) {
        if (closed) {
            return;
        }
        AndroidUtilities.cancelRunOnUIThread(renew);
        if (requestId != 0) {
            ConnectionsManager.getInstance(account).cancelRequest(requestId, true);
        }
        final int current = ++generation;
        requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (closed || current != generation) {
                return;
            }
            requestId = 0;
            if (error != null) {
                fail(error);
            } else {
                handle(response);
            }
        }), ConnectionsManager.RequestFlagFailOnServerErrors | ConnectionsManager.RequestFlagWithoutLogin);
    }

    private void handle(TLObject response) {
        if (response instanceof TLRPC.TL_auth_loginToken) {
            final TLRPC.TL_auth_loginToken token = (TLRPC.TL_auth_loginToken) response;
            draw("tg://login?token=" + Base64.encodeToString(token.token, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING));
            // Never more often than every five seconds, even if the device clock is wrong.
            final int left = token.expires - ConnectionsManager.getInstance(account).getCurrentTime();
            AndroidUtilities.runOnUIThread(renew, 1000L * Math.max(5, Math.min(60, left)));
        } else if (response instanceof TLRPC.TL_auth_loginTokenMigrateTo) {
            final TLRPC.TL_auth_loginTokenMigrateTo migrate = (TLRPC.TL_auth_loginTokenMigrateTo) response;
            ConnectionsManager.getInstance(account).setDefaultDatacenterId(migrate.dc_id);
            final TLRPC.TL_auth_importLoginToken req = new TLRPC.TL_auth_importLoginToken();
            req.token = migrate.token;
            send(req);
        } else if (response instanceof TLRPC.TL_auth_loginTokenSuccess && ((TLRPC.TL_auth_loginTokenSuccess) response).authorization instanceof TLRPC.TL_auth_authorization) {
            final TLRPC.TL_auth_authorization authorization = (TLRPC.TL_auth_authorization) ((TLRPC.TL_auth_loginTokenSuccess) response).authorization;
            sheet.dismiss();
            close();
            listener.onAuthorized(authorization);
        }
    }

    private void fail(TLRPC.TL_error error) {
        final boolean password = error.text != null && error.text.contains("SESSION_PASSWORD_NEEDED");
        // Any other error ends the flow, FLOOD_WAIT included; retrying is left to the user.
        sheet.dismiss();
        close();
        if (password) {
            listener.onPasswordNeeded();
        } else {
            listener.onError(error);
        }
    }

    private void draw(String link) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                final Bitmap bitmap = SetupWizardActivity.encodeQr(link);
                AndroidUtilities.runOnUIThread(() -> {
                    if (!closed) {
                        image.setImageBitmap(bitmap);
                    }
                });
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    private void close() {
        if (closed) {
            return;
        }
        closed = true;
        AndroidUtilities.cancelRunOnUIThread(renew);
        NotificationCenter.getInstance(account).removeObserver(this, NotificationCenter.loginTokenUpdated);
        if (requestId != 0) {
            ConnectionsManager.getInstance(account).cancelRequest(requestId, true);
            requestId = 0;
        }
    }
}
