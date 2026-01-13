package com.ingsync.baliza.config;

import com.google.gson.annotations.SerializedName;

/**
 * Configuracion del dispositivo desde API
 */
public class DeviceConfig {

    @SerializedName("id_equipo")
    private int idEquipo;

    @SerializedName("codigo")
    private String codigo;

    @SerializedName("nombre")
    private String nombre;

    @SerializedName("tipo_equipo")
    private String tipoEquipo;

    private transient String deviceIp;

    public int getIdEquipo() { return idEquipo; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getTipoEquipo() { return tipoEquipo; }
    public String getDeviceIp() { return deviceIp; }

    public void setDeviceIp(String deviceIp) { this.deviceIp = deviceIp; }

    @Override
    public String toString() {
        return "DeviceConfig{idEquipo=" + idEquipo + ", nombre='" + nombre + "'}";
    }
}
