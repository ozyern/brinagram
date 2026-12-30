package org.telegram.messenger;

import android.content.SharedPreferences;
import android.os.SystemClock;

import org.telegram.tgnet.ConnectionsManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ProxyRotationController implements NotificationCenter.NotificationCenterDelegate {
    private final static ProxyRotationController INSTANCE = new ProxyRotationController();

    public final static int DEFAULT_TIMEOUT_INDEX = 1;
    public final static List<Integer> ROTATION_TIMEOUTS = Arrays.asList(
            5, 10, 15, 30, 60
    );

    private static final long FRESH_MS = 20_000;
    private static final long PROBE_LIMIT_MS = 5_000;
    private static final long GRACE_MS = 600;
    private static final long RECHECK_MS = 60_000;
    private static final long CLEARLY_FASTER_MS = 80;

    private boolean probing;
    private boolean onlyIfFaster;
    private boolean direct;
    private boolean applying;
    private final Runnable probe = () -> startProbe(false);
    private final Runnable decide = this::decide;

    public static void init() {
        INSTANCE.initInternal();
    }

    public static void selectFastest() {
        INSTANCE.startProbe(true);
    }

    private void startProbe(boolean onlyIfFaster) {
        if (probing || SharedConfig.proxyList.isEmpty()) {
            return;
        }
        probing = true;
        this.onlyIfFaster = onlyIfFaster;
        for (SharedConfig.ProxyInfo proxy : new ArrayList<>(SharedConfig.proxyList)) {
            final boolean failed = !onlyIfFaster && !direct && proxy == SharedConfig.currentProxy;
            if (failed) {
                proxy.available = false;
            }
            if (proxy.checking || !failed && proxy.available && SystemClock.elapsedRealtime() - proxy.availableCheckTime < FRESH_MS) {
                continue;
            }
            proxy.checking = true;
            ConnectionsManager.getInstance(UserConfig.selectedAccount).checkProxy(proxy.settings, time -> AndroidUtilities.runOnUIThread(() -> {
                proxy.availableCheckTime = SystemClock.elapsedRealtime();
                proxy.checking = false;
                proxy.available = time != -1;
                proxy.ping = time == -1 ? 0 : time;
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.proxyCheckDone, proxy);
            }));
        }
        AndroidUtilities.runOnUIThread(decide, PROBE_LIMIT_MS);
        onProbeResult();
    }

    private void onProbeResult() {
        if (!probing) {
            return;
        }
        boolean waiting = false;
        for (SharedConfig.ProxyInfo proxy : SharedConfig.proxyList) {
            waiting |= proxy.checking;
        }
        if (!waiting || fastest() != null) {
            AndroidUtilities.cancelRunOnUIThread(decide);
            AndroidUtilities.runOnUIThread(decide, waiting ? GRACE_MS : 0);
        }
    }

    private static SharedConfig.ProxyInfo fastest() {
        SharedConfig.ProxyInfo best = null;
        for (SharedConfig.ProxyInfo proxy : SharedConfig.proxyList) {
            if (proxy.available && !proxy.checking && (best == null || proxy.ping < best.ping)) {
                best = proxy;
            }
        }
        return best;
    }

    private void decide() {
        AndroidUtilities.cancelRunOnUIThread(decide);
        probing = false;
        if (!SharedConfig.isProxyEnabled() || !SharedConfig.proxyRotationEnabled && !BrinaConfig.directWithoutProxy) {
            return;
        }
        final SharedConfig.ProxyInfo current = SharedConfig.currentProxy;
        final SharedConfig.ProxyInfo best = SharedConfig.proxyRotationEnabled ? fastest() : current != null && current.available ? current : null;
        if (best == null) {
            if (!onlyIfFaster && BrinaConfig.directWithoutProxy) {
                direct = true;
                ConnectionsManager.setProxySettings(false, null);
            }
            if (!onlyIfFaster) {
                schedule(RECHECK_MS);
            }
            return;
        }
        if (best == current && !direct) {
            if (!onlyIfFaster && ConnectionsManager.getInstance(UserConfig.selectedAccount).getConnectionState() == ConnectionsManager.ConnectionStateConnectingToProxy) {
                schedule(ROTATION_TIMEOUTS.get(SharedConfig.proxyRotationTimeout) * 1000L);
            }
            return;
        }
        if (onlyIfFaster && current != null && current.available && current.ping - best.ping < CLEARLY_FASTER_MS) {
            return;
        }
        use(best);
    }

    private void use(SharedConfig.ProxyInfo proxy) {
        final SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
        editor.putBoolean("proxy_enabled", true);
        proxy.settings.toSharedPreferences(editor);
        editor.apply();
        direct = false;
        SharedConfig.currentProxy = proxy;
        applying = true;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.proxySettingsChanged);
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.proxyChangedByRotation);
        applying = false;
        ConnectionsManager.setProxySettings(true, proxy.settings);
    }

    private void schedule(long delay) {
        AndroidUtilities.cancelRunOnUIThread(probe);
        AndroidUtilities.runOnUIThread(probe, delay);
    }

    private void initInternal() {
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            NotificationCenter.getInstance(i).addObserver(this, NotificationCenter.didUpdateConnectionState);
        }
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.proxyCheckDone);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.proxySettingsChanged);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.proxyCheckDone) {
            onProbeResult();
        } else if (id == NotificationCenter.proxySettingsChanged) {
            if (!applying) {
                direct = false;
            }
            AndroidUtilities.cancelRunOnUIThread(probe);
        } else if (id == NotificationCenter.didUpdateConnectionState && account == UserConfig.selectedAccount) {
            if (direct || !SharedConfig.isProxyEnabled() || !SharedConfig.proxyRotationEnabled && !BrinaConfig.directWithoutProxy) {
                return;
            }
            if (ConnectionsManager.getInstance(account).getConnectionState() == ConnectionsManager.ConnectionStateConnectingToProxy) {
                schedule(ROTATION_TIMEOUTS.get(SharedConfig.proxyRotationTimeout) * 1000L);
            } else {
                AndroidUtilities.cancelRunOnUIThread(probe);
            }
        }
    }
}
