package com.digitalfix.bankpipeline;

public class AlertaFraude {
    private String usuario;
    private Double monto;
    private Double montoUsd;
    private String motivo;
    private String severidad;
    private String estado;
    private Long timestamp;

    public AlertaFraude() {
    }

    public AlertaFraude(String usuario, Double monto, Double montoUsd, String motivo,
            String severidad, String estado, Long timestamp) {
        this.usuario = usuario;
        this.monto = monto;
        this.montoUsd = montoUsd;
        this.motivo = motivo;
        this.severidad = severidad;
        this.estado = estado;
        this.timestamp = timestamp;
    }

    public String getUsuario() {
        return usuario;
    }

    public Double getMonto() {
        return monto;
    }

    public Double getMontoUsd() {
        return montoUsd;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getSeveridad() {
        return severidad;
    }

    public String getEstado() {
        return estado;
    }

    public Long getTimestamp() {
        return timestamp;
    }
}