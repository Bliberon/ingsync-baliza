package com.ingsync.baliza.config;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.util.Log;

import com.google.gson.Gson;
import com.ingsync.baliza.BuildConfig;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class DeviceConfigService {

    private static final String TAG = "DeviceConfigService";
    private static DeviceConfigService instance;

    private final Context context;
    private final OkHttpClient httpClient;
    private final Gson gson;
    private final SharedPreferences prefs;

    private DeviceConfig config;
    private String deviceIp;

    public interface ConfigCallback {
        void onConfigLoaded(DeviceConfig config);
        void onError(String error);
    }

    private DeviceConfigService(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = context.getSharedPreferences("BalizaConfig", Context.MODE_PRIVATE);
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(BuildConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(BuildConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        loadCachedConfig();
        this.deviceIp = obtainDeviceIp();
    }

    public static synchronized DeviceConfigService getInstance(Context context) {
        if (instance == null) instance = new DeviceConfigService(context);
        return instance;
    }

    private String obtainDeviceIp() {
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null && wm.isWifiEnabled()) {
                WifiInfo info = wm.getConnectionInfo();
                int ipInt = info.getIpAddress();
                if (ipInt != 0) {
                    String ip = String.format("%d.%d.%d.%d",
                            (ipInt & 0xff), (ipInt >> 8 & 0xff),
                            (ipInt >> 16 & 0xff), (ipInt >> 24 & 0xff));
                    if (!ip.equals("0.0.0.0")) return ip;
                }
            }
        } catch (Exception e) { }

        try {
            List<NetworkInterface> interfaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface intf : interfaces) {
                for (InetAddress addr : Collections.list(intf.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception e) { }
        return null;
    }

    public void loadConfigFromServer(ConfigCallback callback) {
        if (deviceIp == null) deviceIp = obtainDeviceIp();
        if (deviceIp == null) {
            if (callback != null) callback.onError("No IP");
            return;
        }

        String url = BuildConfig.API_BASE_URL + "/api/maestros/terminal/ip/" + deviceIp;
        Request request = new Request.Builder().url(url).get().build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String body = response.body() != null ? response.body().string() : "";
                if (response.isSuccessful() && !body.isEmpty()) {
                    try {
                        config = gson.fromJson(body, DeviceConfig.class);
                        config.setDeviceIp(deviceIp);
                        prefs.edit().putString("config", body).apply();
                        if (callback != null) callback.onConfigLoaded(config);
                    } catch (Exception e) {
                        if (callback != null) callback.onError("Parse error");
                    }
                } else {
                    if (callback != null) callback.onError("HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call call, IOException e) {
                if (callback != null) callback.onError(e.getMessage());
            }
        });
    }

    private void loadCachedConfig() {
        String json = prefs.getString("config", null);
        if (json != null) {
            try { config = gson.fromJson(json, DeviceConfig.class); }
            catch (Exception e) { }
        }
    }

    public DeviceConfig getConfig() { return config; }
    public String getDeviceIp() { return deviceIp; }
    public int getIdEquipo() { return config != null ? config.getIdEquipo() : 0; }
}
