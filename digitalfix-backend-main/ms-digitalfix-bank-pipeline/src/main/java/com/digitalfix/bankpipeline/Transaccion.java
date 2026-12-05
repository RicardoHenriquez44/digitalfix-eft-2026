package com.digitalfix.bankpipeline;

public class Transaccion {
    private String usuario;
    private Double monto;
    private String origen;
    private Long timestamp;
    private String moneda;
    private Double montoUsd;

    public Transaccion() {
    }

    public Transaccion(Transaccion source) {
        this.usuario = source.usuario;
        this.monto = source.monto;
        this.origen = source.origen;
        this.timestamp = source.timestamp;
        this.moneda = source.moneda;
        this.montoUsd = source.montoUsd;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public Double getMonto() {
        return monto;
    }

    public void setMonto(Double monto) {
        this.monto = monto;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public String getMoneda() {
        return moneda;
    }

    public void setMoneda(String moneda) {
        this.moneda = moneda;
    }

    public Double getMontoUsd() {
        return montoUsd;
    }

    public void setMontoUsd(Double montoUsd) {
        this.montoUsd = montoUsd;
    }
}