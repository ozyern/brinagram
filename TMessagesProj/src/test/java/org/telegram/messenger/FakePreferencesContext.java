package org.telegram.messenger;

import android.content.ContextWrapper;
import android.content.SharedPreferences;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public class FakePreferencesContext extends ContextWrapper {

    private final Map<String, Map<String, Object>> files = new HashMap<>();

    private FakePreferencesContext() {
        super(null);
    }

    public static FakePreferencesContext install() {
        final FakePreferencesContext context = new FakePreferencesContext();
        ApplicationLoader.applicationContext = context;
        return context;
    }

    public Map<String, Object> values(String file) {
        return files.computeIfAbsent(file, k -> new HashMap<>());
    }

    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        final Map<String, Object> values = values(name);
        final SharedPreferences.Editor[] editor = new SharedPreferences.Editor[1];
        editor[0] = (SharedPreferences.Editor) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{SharedPreferences.Editor.class}, (proxy, method, args) -> {
            if (method.getName().startsWith("put")) {
                values.put((String) args[0], args[1]);
            }
            return method.getReturnType() == SharedPreferences.Editor.class ? editor[0] : null;
        });
        return (SharedPreferences) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{SharedPreferences.class}, (proxy, method, args) -> {
            if ("edit".equals(method.getName())) {
                return editor[0];
            }
            return values.getOrDefault((String) args[0], args[1]);
        });
    }
}
