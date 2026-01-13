package com.ingsync.baliza.gpio;

import android.util.Log;

/**
 * Controlador GPIO para baliza del U300
 *
 * Controla los pines GPIO del dispositivo U300 para encender/apagar
 * las luces de la baliza (torre de luz)
 *
 * Colores tipicos:
 * - VERDE: OK / Validado
 * - ROJO: Error / Rechazado
 * - AMARILLO: Advertencia / En proceso
 * - OFF: Apagado
 *
 * @author Pedro Pena Villar - Depto. Informatica
 */
public class GpioController {

    private static final String TAG = "GpioController";

    // Estados de la baliza
    public enum BalizaState {
        OFF,        // Apagado
        GREEN,      // Verde - OK
        RED,        // Rojo - Error
        YELLOW,     // Amarillo - Warning
        GREEN_BLINK,// Verde parpadeando
        RED_BLINK   // Rojo parpadeando
    }

    private static GpioController instance;
    private BalizaState currentState = BalizaState.OFF;

    // TODO: Pines GPIO del U300 - verificar con SDK
    private static final int GPIO_GREEN = 1;
    private static final int GPIO_RED = 2;
    private static final int GPIO_YELLOW = 3;

    private GpioController() {
        Log.i(TAG, "GpioController initialized");
    }

    public static synchronized GpioController getInstance() {
        if (instance == null) {
            instance = new GpioController();
        }
        return instance;
    }

    /**
     * Inicializa los pines GPIO
     */
    public void init() {
        Log.i(TAG, "Initializing GPIO pins");
        // TODO: Inicializar GPIO usando SDK del U300
        // Ejemplo: DeviceControl.setGpioOutput(GPIO_GREEN);
        //          DeviceControl.setGpioOutput(GPIO_RED);
        //          DeviceControl.setGpioOutput(GPIO_YELLOW);
        setOff();
    }

    /**
     * Establece el estado de la baliza
     */
    public void setState(BalizaState state) {
        if (state == currentState) return;

        Log.i(TAG, "Setting baliza state: " + state);
        currentState = state;

        // Apagar todos primero
        setGpioLow(GPIO_GREEN);
        setGpioLow(GPIO_RED);
        setGpioLow(GPIO_YELLOW);

        // Encender segun estado
        switch (state) {
            case GREEN:
                setGpioHigh(GPIO_GREEN);
                break;
            case RED:
                setGpioHigh(GPIO_RED);
                break;
            case YELLOW:
                setGpioHigh(GPIO_YELLOW);
                break;
            case GREEN_BLINK:
                // TODO: Implementar parpadeo con timer
                setGpioHigh(GPIO_GREEN);
                break;
            case RED_BLINK:
                // TODO: Implementar parpadeo con timer
                setGpioHigh(GPIO_RED);
                break;
            case OFF:
            default:
                // Ya apagado arriba
                break;
        }
    }

    /**
     * Establece estado desde string (para API)
     */
    public void setStateFromString(String state) {
        if (state == null) {
            setOff();
            return;
        }

        switch (state.toUpperCase()) {
            case "GREEN":
            case "VERDE":
            case "OK":
                setState(BalizaState.GREEN);
                break;
            case "RED":
            case "ROJO":
            case "ERROR":
                setState(BalizaState.RED);
                break;
            case "YELLOW":
            case "AMARILLO":
            case "WARNING":
                setState(BalizaState.YELLOW);
                break;
            case "GREEN_BLINK":
                setState(BalizaState.GREEN_BLINK);
                break;
            case "RED_BLINK":
                setState(BalizaState.RED_BLINK);
                break;
            case "OFF":
            default:
                setOff();
                break;
        }
    }

    public void setGreen() { setState(BalizaState.GREEN); }
    public void setRed() { setState(BalizaState.RED); }
    public void setYellow() { setState(BalizaState.YELLOW); }
    public void setOff() { setState(BalizaState.OFF); }

    public BalizaState getCurrentState() { return currentState; }

    // GPIO control methods - TODO: Implementar con SDK del U300
    private void setGpioHigh(int pin) {
        Log.d(TAG, "GPIO " + pin + " -> HIGH");
        // TODO: DeviceControl.setGpioValue(pin, 1);
    }

    private void setGpioLow(int pin) {
        Log.d(TAG, "GPIO " + pin + " -> LOW");
        // TODO: DeviceControl.setGpioValue(pin, 0);
    }

    public void shutdown() {
        setOff();
        Log.i(TAG, "GpioController shutdown");
    }
}
