package com.ingsync.baliza.api;

import com.google.gson.annotations.SerializedName;

/**
 * Modelo de respuesta del endpoint GET /api/baliza/poll/{id_equipo}
 *
 * Response example:
 * {
 *   "success": true,
 *   "hasCommand": true,
 *   "command": { "id_comando": 123, "state": "GREEN" },
 *   "timestamp": "2025-01-13T12:00:00"
 * }
 */
public class BalizaPollResponse {

    @SerializedName("success")
    private boolean success;

    @SerializedName("hasCommand")
    private boolean hasCommand;

    @SerializedName("command")
    private BalizaCommand command;

    @SerializedName("timestamp")
    private String timestamp;

    public boolean isSuccess() { return success; }
    public boolean hasCommand() { return hasCommand; }
    public BalizaCommand getCommand() { return command; }
    public String getTimestamp() { return timestamp; }

    /**
     * Comando de baliza
     */
    public static class BalizaCommand {
        @SerializedName("id_comando")
        private Long idComando;

        @SerializedName("state")
        private String state;  // GREEN, RED, YELLOW, OFF

        @SerializedName("duration")
        private Integer duration;  // Duracion en ms (opcional)

        @SerializedName("blink")
        private Boolean blink;  // Si debe parpadear

        public Long getIdComando() { return idComando; }
        public String getState() { return state; }
        public Integer getDuration() { return duration; }
        public Boolean getBlink() { return blink; }
    }
}
