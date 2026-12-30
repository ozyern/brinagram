package org.telegram.ui;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.ProxyRotationController;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BrinaConfig;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.TransferMonitor;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Objects;

public class NetworkSettingsActivity extends UniversalFragment {

    static final int ID_FASTEST_PROXY = 90;
    static final int ID_DIRECT = 91;
    static final int ID_PROFILE = 1;
    static final int ID_UPLOAD = 10;
    static final int ID_PRIORITIZE = 11;
    static final int ID_KEEP_ALIVE = 12;
    static final int ID_IPV4 = 13;
    static final int ID_IPV6 = 14;
    static final int ID_TEST = 20;
    static final int ID_RESET = 21;
    static final int ID_INFO = 30;

    // Telegram's public production addresses, same as the built-in list in tgnet.
    private static final String[] DC_ADDRESSES = {"149.154.175.50", "149.154.167.51", "149.154.175.100", "149.154.167.91", "149.154.171.5"};
    private static final int PING_TIMEOUT_MS = 3000;
    private static final int PING_NONE = 0, PING_RUNNING = -1, PING_FAILED = -2;

    private final int[] pings = new int[DC_ADDRESSES.length];
    private int pendingPings;
    private int shownState;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            final int state = Objects.hash(statusName(), transportName(), speedName(), SharedConfig.isProxyEnabled());
            if (shownState != state) {
                shownState = state;
                update();
            }
            AndroidUtilities.runOnUIThread(this, 1000);
        }
    };

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.BrinaNetworkTitle);
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        listView.setPadding(0, 0, 0, bottom);
        listView.setClipToPadding(false);
    }

    @Override
    public View createView(Context context) {
        BrinaConfig.load();
        super.createView(context);
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        AndroidUtilities.cancelRunOnUIThread(refresh);
        AndroidUtilities.runOnUIThread(refresh, 1000);
    }

    @Override
    public void onPause() {
        super.onPause();
        AndroidUtilities.cancelRunOnUIThread(refresh);
    }

    private void update() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.BrinaDownloadSpeed)));
        items.add(UItem.asRadio(ID_PROFILE + BrinaConfig.DOWNLOAD_STOCK, getString(R.string.BrinaDownloadStock)).setChecked(BrinaConfig.downloadProfile == BrinaConfig.DOWNLOAD_STOCK));
        items.add(UItem.asRadio(ID_PROFILE + BrinaConfig.DOWNLOAD_FAST, getString(R.string.BrinaDownloadFast)).setChecked(BrinaConfig.downloadProfile == BrinaConfig.DOWNLOAD_FAST));
        items.add(UItem.asRadio(ID_PROFILE + BrinaConfig.DOWNLOAD_EXTREME, getString(R.string.BrinaDownloadExtreme)).setChecked(BrinaConfig.downloadProfile == BrinaConfig.DOWNLOAD_EXTREME));
        items.add(UItem.asShadow(getString(R.string.BrinaDownloadInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaTransfers)));
        items.add(UItem.asCheck(ID_UPLOAD, getString(R.string.BrinaUploadBoost)).setChecked(BrinaConfig.uploadBoost));
        items.add(UItem.asCheck(ID_PRIORITIZE, getString(R.string.BrinaPrioritizeManual)).setChecked(BrinaConfig.prioritizeManualDownloads));
        items.add(UItem.asCheck(ID_KEEP_ALIVE, getString(R.string.BrinaKeepAlive)).setChecked(BrinaConfig.keepTransfersAlive));
        items.add(UItem.asShadow(getString(R.string.BrinaKeepAliveInfo)));

        items.add(UItem.asHeader(getString(R.string.BrinaSettingsConnection)));
        items.add(UItem.asCheck(ID_IPV4, getString(R.string.BrinaFastIpv4)).setChecked(BrinaConfig.fastIpv4Fallback));
        items.add(UItem.asCheck(ID_IPV6, getString(R.string.BrinaPreferIPv6)).setChecked(BrinaConfig.preferIPv6));
        items.add(UItem.asShadow(getString(R.string.BrinaPreferIPv6Info)));

        items.add(UItem.asHeader(getString(R.string.BrinaProxy)));
        items.add(UItem.asCheck(ID_FASTEST_PROXY, getString(R.string.BrinaFastestProxy)).setChecked(SharedConfig.proxyRotationEnabled));
        items.add(UItem.asCheck(ID_DIRECT, getString(R.string.BrinaDirectWithoutProxy)).setChecked(BrinaConfig.directWithoutProxy));
        items.add(UItem.asShadow(getString(R.string.BrinaProxyInfo)));

        final int home = ConnectionsManager.getInstance(currentAccount).getCurrentDatacenterId();
        items.add(UItem.asHeader(getString(R.string.BrinaDiagnostics)));
        items.add(UItem.asButton(ID_INFO, getString(R.string.BrinaDiagStatus), statusName()));
        items.add(UItem.asButton(ID_INFO + 1, getString(R.string.BrinaDiagTransport), transportName()));
        items.add(UItem.asButton(ID_INFO + 2, getString(R.string.BrinaDiagSpeed), speedName()));
        if (!SharedConfig.isProxyEnabled()) {
            for (int i = 0; i < pings.length; i++) {
                items.add(UItem.asButton(ID_INFO + 3 + i, formatString(i + 1 == home ? R.string.BrinaDiagHomeServer : R.string.BrinaDiagServer, i + 1), pingName(pings[i])));
            }
            items.add(UItem.asButton(ID_TEST, getString(R.string.BrinaDiagTest)).accent());
        }
        items.add(UItem.asButton(ID_RESET, getString(R.string.BrinaDiagReset)).accent());
        items.add(UItem.asShadow(getString(SharedConfig.isProxyEnabled() ? R.string.BrinaDiagProxyInfo : R.string.BrinaDiagResetInfo)));
    }

    private String statusName() {
        switch (ConnectionsManager.getInstance(currentAccount).getConnectionState()) {
            case ConnectionsManager.ConnectionStateConnected: return getString(R.string.BrinaDiagConnected);
            case ConnectionsManager.ConnectionStateUpdating: return getString(R.string.Updating);
            case ConnectionsManager.ConnectionStateWaitingForNetwork: return getString(R.string.BrinaDiagOffline);
            default: return getString(R.string.Connecting);
        }
    }

    private static String speedName() {
        return AndroidUtilities.formatFileSize((long) TransferMonitor.getInstance().getSpeed()) + "/s";
    }

    private static String transportName() {
        if (!ApplicationLoader.isNetworkOnline()) {
            return getString(R.string.BrinaDiagOffline);
        }
        return getString(ApplicationLoader.isConnectedToWiFi() ? R.string.BrinaDiagWifi : R.string.BrinaDiagMobile);
    }

    private static String pingName(int ping) {
        switch (ping) {
            case PING_NONE: return "–";
            case PING_RUNNING: return "…";
            case PING_FAILED: return getString(R.string.BrinaDiagNoAnswer);
            default: return formatString(R.string.BrinaDiagMs, ping);
        }
    }

    private void runTest() {
        if (pendingPings > 0) {
            return;
        }
        pendingPings = pings.length;
        for (int i = 0; i < pings.length; i++) {
            final int index = i;
            pings[index] = PING_RUNNING;
            new Thread(() -> {
                final int result = ping(DC_ADDRESSES[index]);
                AndroidUtilities.runOnUIThread(() -> {
                    pings[index] = result;
                    pendingPings--;
                    update();
                });
            }).start();
        }
        update();
    }

    private static int ping(String address) {
        final long start = SystemClock.elapsedRealtime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, 443), PING_TIMEOUT_MS);
            return Math.max(1, (int) (SystemClock.elapsedRealtime() - start));
        } catch (Exception e) {
            return PING_FAILED;
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_PROFILE + BrinaConfig.DOWNLOAD_STOCK:
            case ID_PROFILE + BrinaConfig.DOWNLOAD_FAST:
            case ID_PROFILE + BrinaConfig.DOWNLOAD_EXTREME:
                BrinaConfig.setDownloadProfile(item.id - ID_PROFILE);
                applyTuning(false);
                break;
            case ID_UPLOAD:
                BrinaConfig.toggle("uploadBoost");
                break;
            case ID_PRIORITIZE:
                BrinaConfig.toggle("prioritizeManualDownloads");
                break;
            case ID_KEEP_ALIVE:
                BrinaConfig.toggle("keepTransfersAlive");
                break;
            case ID_FASTEST_PROXY:
                SharedConfig.proxyRotationEnabled = !SharedConfig.proxyRotationEnabled;
                SharedConfig.saveConfig();
                if (SharedConfig.proxyRotationEnabled) {
                    ProxyRotationController.selectFastest();
                }
                break;
            case ID_DIRECT:
                BrinaConfig.toggle("directWithoutProxy");
                break;
            case ID_IPV4:
                BrinaConfig.toggle("fastIpv4Fallback");
                applyTuning(false);
                break;
            case ID_IPV6:
                BrinaConfig.toggle("preferIPv6");
                applyTuning(true);
                break;
            case ID_TEST:
                runTest();
                return;
            case ID_RESET:
                ConnectionsManager.getInstance(currentAccount).resetConnections();
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, getString(R.string.BrinaDiagResetDone)).show();
                return;
            default:
                return;
        }
        listView.adapter.update(true);
    }

    private static void applyTuning(boolean checkConnection) {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                if (checkConnection) {
                    ConnectionsManager.getInstance(a).checkConnection();
                } else {
                    ConnectionsManager.getInstance(a).applyNetworkTuning();
                }
            }
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
