package com.ingsync.baliza.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import com.ingsync.baliza.BuildConfig;
import com.ingsync.baliza.config.DeviceConfigService;
import com.ingsync.baliza.gpio.GpioController;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Servicio que hace polling al API para obtener instrucciones de baliza
 * y ejecuta los comandos GPIO correspondientes
 *
 * @author Pedro Pena Villar - Depto. Informatica
 */
public class BalizaApiService {

    private static final String TAG = "BalizaApiService";

    private static BalizaApiService instance;

    private final Context context;
    private final OkHttpClient httpClient;
    private final Gson gson;
    private final DeviceConfigService configService;
    private final GpioController gpioController;
    private final Handler pollHandler;

    private final AtomicBoolean isPolling = new AtomicBoolean(false);
    private final AtomicInteger pollCount = new AtomicInteger(0);
    private final AtomicInteger commandCount = new AtomicInteger(0);

    public interface BalizaCallback {
        void onCommandReceived(BalizaPollResponse.BalizaCommand command);
        void onNoCommand();
        void onError(String error);
    }

    private BalizaCallback callback;

    private BalizaApiService(Context context) {
        this.context = context.getApplicationContext();
        this.configService = DeviceConfigService.getInstance(context);
        this.gpioController = GpioController.getInstance();
        this.pollHandler = new Handler(Looper.getMainLooper());

        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(BuildConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(BuildConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();

        this.gson = new Gson();
        Log.i(TAG, "BalizaApiService initialized");
    }

    public static synchronized BalizaApiService getInstance(Context context) {
        if (instance == null) {
            instance = new BalizaApiService(context);
        }
        return instance;
    }

    public void setCallback(BalizaCallback callback) {
        this.callback = callback;
    }

    /**
     * Inicia el polling para obtener instrucciones
     */
    public void startPolling() {
        if (isPolling.get()) return;

        isPolling.set(true);
        gpioController.init();
        Log.i(TAG, "Polling started - interval: " + BuildConfig.POLL_INTERVAL_MS + "ms");
        pollForCommand();
    }

    public void stopPolling() {
        isPolling.set(false);
        pollHandler.removeCallbacksAndMessages(null);
        gpioController.setOff();
        Log.i(TAG, "Polling stopped");
    }

    private void pollForCommand() {
        if (!isPolling.get()) return;

        int idEquipo = configService.getIdEquipo();
        String url = BuildConfig.API_BASE_URL + "/api/baliza/poll/" + idEquipo;

        pollCount.incrementAndGet();

        Request request = new Request.Builder().url(url).get().build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String body = response.body() != null ? response.body().string() : "";

                if (response.isSuccessful() && !body.isEmpty() && !body.equals("null")) {
                    try {
                        BalizaPollResponse pollResponse = gson.fromJson(body, BalizaPollResponse.class);

                        if (pollResponse != null && pollResponse.hasCommand() && pollResponse.getCommand() != null) {
                            BalizaPollResponse.BalizaCommand command = pollResponse.getCommand();
                            if (command.getState() != null) {
                                commandCount.incrementAndGet();
                                Log.i(TAG, "Command received: " + command.getState());

                                // Ejecutar comando GPIO
                                gpioController.setStateFromString(command.getState());

                                if (callback != null) {
                                    pollHandler.post(() -> callback.onCommandReceived(command));
                                }
                            } else {
                                if (callback != null) {
                                    pollHandler.post(() -> callback.onNoCommand());
                                }
                            }
                        } else {
                            if (callback != null) {
                                pollHandler.post(() -> callback.onNoCommand());
                            }
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Parse error: " + e.getMessage());
                    }
                } else if (response.code() == 204) {
                    // No content - normal
                    if (callback != null) {
                        pollHandler.post(() -> callback.onNoCommand());
                    }
                }

                scheduleNextPoll();
            }

            @Override
            public void onFailure(Call call, IOException e) {
                Log.w(TAG, "Poll failed: " + e.getMessage());
                if (callback != null) {
                    pollHandler.post(() -> callback.onError(e.getMessage()));
                }
                // Delay extra en error
                pollHandler.postDelayed(() -> pollForCommand(), BuildConfig.POLL_INTERVAL_MS * 2);
            }
        });
    }

    private void scheduleNextPoll() {
        if (isPolling.get()) {
            pollHandler.postDelayed(this::pollForCommand, BuildConfig.POLL_INTERVAL_MS);
        }
    }

    // Manual control
    public void setGreen() { gpioController.setGreen(); }
    public void setRed() { gpioController.setRed(); }
    public void setYellow() { gpioController.setYellow(); }
    public void setOff() { gpioController.setOff(); }

    // Stats
    public boolean isPolling() { return isPolling.get(); }
    public int getPollCount() { return pollCount.get(); }
    public int getCommandCount() { return commandCount.get(); }

    public String getStatusString() {
        return String.format("Polls: %d | Comandos: %d | Estado: %s",
                pollCount.get(), commandCount.get(), gpioController.getCurrentState());
    }

    public void shutdown() {
        stopPolling();
        gpioController.shutdown();
        Log.i(TAG, "BalizaApiService shutdown");
    }
}
