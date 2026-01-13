package com.ingsync.baliza.activity;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.ingsync.baliza.BuildConfig;
import com.ingsync.baliza.R;
import com.ingsync.baliza.api.BalizaApiService;
import com.ingsync.baliza.api.BalizaPollResponse;
import com.ingsync.baliza.config.DeviceConfig;
import com.ingsync.baliza.config.DeviceConfigService;
import com.ingsync.baliza.gpio.GpioController;

/**
 * Main Activity - INGSync Baliza Controller
 *
 * Recibe instrucciones de la API y controla GPIO del U300
 *
 * @author Pedro Pena Villar - Depto. Informatica
 */
public class BalizaMainActivity extends AppCompatActivity {

    private static final String TAG = "BalizaMainActivity";

    private TextView tvStatus;
    private TextView tvConfig;
    private TextView tvCurrentState;
    private TextView tvStats;
    private Button btnStartStop;
    private View viewGreen, viewRed, viewYellow;

    private DeviceConfigService configService;
    private BalizaApiService apiService;
    private GpioController gpioController;

    private boolean isConfigured = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_baliza_main);

        setTitle(getString(R.string.app_name) + " v" + BuildConfig.VERSION_NAME);

        initViews();

        configService = DeviceConfigService.getInstance(this);
        apiService = BalizaApiService.getInstance(this);
        gpioController = GpioController.getInstance();

        setupCallbacks();
        loadConfiguration();
    }

    private void initViews() {
        tvStatus = findViewById(R.id.tvStatus);
        tvConfig = findViewById(R.id.tvConfig);
        tvCurrentState = findViewById(R.id.tvCurrentState);
        tvStats = findViewById(R.id.tvStats);
        btnStartStop = findViewById(R.id.btnStartStop);
        viewGreen = findViewById(R.id.viewGreen);
        viewRed = findViewById(R.id.viewRed);
        viewYellow = findViewById(R.id.viewYellow);

        btnStartStop.setOnClickListener(v -> togglePolling());
        btnStartStop.setEnabled(false);

        // Manual test buttons
        if (viewGreen != null) viewGreen.setOnClickListener(v -> {
            apiService.setGreen();
            updateStateDisplay();
        });
        if (viewRed != null) viewRed.setOnClickListener(v -> {
            apiService.setRed();
            updateStateDisplay();
        });
        if (viewYellow != null) viewYellow.setOnClickListener(v -> {
            apiService.setYellow();
            updateStateDisplay();
        });

        updateStatus("Cargando configuracion...");
    }

    private void setupCallbacks() {
        apiService.setCallback(new BalizaApiService.BalizaCallback() {
            @Override
            public void onCommandReceived(BalizaPollResponse.BalizaCommand command) {
                mainHandler.post(() -> {
                    updateStateDisplay();
                    updateStats();
                });
            }

            @Override
            public void onNoCommand() {
                // Normal - no hay comando
            }

            @Override
            public void onError(String error) {
                mainHandler.post(() -> updateStats());
            }
        });
    }

    private void loadConfiguration() {
        configService.loadConfigFromServer(new DeviceConfigService.ConfigCallback() {
            @Override
            public void onConfigLoaded(DeviceConfig config) {
                mainHandler.post(() -> {
                    isConfigured = true;
                    btnStartStop.setEnabled(true);

                    String configInfo = String.format("%s | ID: %d",
                            config.getNombre(), config.getIdEquipo());
                    if (tvConfig != null) tvConfig.setText(configInfo);

                    updateStatus("Listo");
                    setTitle(config.getNombre() + " v" + BuildConfig.VERSION_NAME);

                    Toast.makeText(BalizaMainActivity.this,
                            "Config: " + config.getNombre(), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String error) {
                mainHandler.post(() -> {
                    DeviceConfig cached = configService.getConfig();
                    if (cached != null) {
                        isConfigured = true;
                        btnStartStop.setEnabled(true);
                        updateStatus("Usando cache: " + cached.getNombre());
                        if (tvConfig != null) tvConfig.setText("CACHE: " + cached.getNombre());
                    } else {
                        new AlertDialog.Builder(BalizaMainActivity.this)
                                .setTitle("Error")
                                .setMessage("No se pudo obtener config.\n\nIP: " + configService.getDeviceIp())
                                .setPositiveButton("Reintentar", (d, w) -> loadConfiguration())
                                .setNegativeButton("Salir", (d, w) -> finish())
                                .show();
                    }
                });
            }
        });
    }

    private void togglePolling() {
        if (!isConfigured) {
            Toast.makeText(this, "Esperando config...", Toast.LENGTH_SHORT).show();
            return;
        }

        if (apiService.isPolling()) {
            apiService.stopPolling();
            btnStartStop.setText(R.string.btn_start);
            btnStartStop.setBackgroundColor(getResources().getColor(android.R.color.holo_green_dark, null));
            updateStatus("Detenido");
        } else {
            apiService.startPolling();
            btnStartStop.setText(R.string.btn_stop);
            btnStartStop.setBackgroundColor(getResources().getColor(android.R.color.holo_red_dark, null));
            updateStatus("Escuchando comandos...");
        }
        updateStateDisplay();
    }

    private void updateStatus(String status) {
        if (tvStatus != null) tvStatus.setText(status);
    }

    private void updateStateDisplay() {
        if (tvCurrentState != null) {
            tvCurrentState.setText("Estado: " + gpioController.getCurrentState());
        }
    }

    private void updateStats() {
        if (tvStats != null) {
            tvStats.setText(apiService.getStatusString());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (apiService != null) apiService.shutdown();
    }
}
