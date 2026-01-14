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
        Log.d(TAG, "=== loadConfigFromServer START ===");

        try {
            if (deviceIp == null) {
                Log.d(TAG, "deviceIp is null, obtaining...");
                deviceIp = obtainDeviceIp();
            }

            if (deviceIp == null) {
                String error = "No se pudo obtener IP del dispositivo";
                Log.e(TAG, error);
                if (callback != null) callback.onError(error);
                return;
            }

            String url = BuildConfig.API_BASE_URL + "/api/maestros/terminal/ip/" + deviceIp;
            Log.i(TAG, "API_BASE_URL: " + BuildConfig.API_BASE_URL);
            Log.i(TAG, "Device IP: " + deviceIp);
            Log.i(TAG, "Full URL: " + url);

            Request request = new Request.Builder().url(url).get().build();
            Log.d(TAG, "Request created, executing...");

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    try {
                        String body = response.body() != null ? response.body().string() : "";
                        Log.d(TAG, "Response code: " + response.code());
                        Log.d(TAG, "Response body length: " + body.length());

                        if (response.isSuccessful() && !body.isEmpty()) {
                            try {
                                config = gson.fromJson(body, DeviceConfig.class);
                                config.setDeviceIp(deviceIp);
                                prefs.edit().putString("config", body).apply();
                                Log.i(TAG, "Config loaded successfully: " + config.getNombre());
                                if (callback != null) callback.onConfigLoaded(config);
                            } catch (Exception e) {
                                String error = "Parse error: " + e.getMessage();
                                Log.e(TAG, error, e);
                                if (callback != null) callback.onError(error);
                            }
                        } else {
                            String error = "HTTP " + response.code() + ": " + body;
                            Log.e(TAG, error);
                            if (callback != null) callback.onError(error);
                        }
                    } catch (Exception e) {
                        String error = "Response processing error: " + e.getMessage();
                        Log.e(TAG, error, e);
                        if (callback != null) callback.onError(error);
                    }
                }

                @Override
                public void onFailure(Call call, IOException e) {
                    String error = "Connection error: " + e.getClass().getSimpleName() + " - " + e.getMessage();
                    Log.e(TAG, error, e);
                    Log.e(TAG, "URL attempted: " + call.request().url());
                    if (callback != null) callback.onError(error);
                }
            });
        } catch (Exception e) {
            String error = "Unexpected error: " + e.getMessage();
            Log.e(TAG, error, e);
            if (callback != null) callback.onError(error);
        }

        Log.d(TAG, "=== loadConfigFromServer END (async) ===");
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
