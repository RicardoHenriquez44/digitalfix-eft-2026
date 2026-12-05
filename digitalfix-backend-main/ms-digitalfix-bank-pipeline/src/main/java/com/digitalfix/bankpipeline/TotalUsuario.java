package com.digitalfix.bankpipeline;

public class TotalUsuario {
    private String usuario;
    private Double totalUsd;

    public TotalUsuario() {
    }

    public TotalUsuario(String usuario, Double totalUsd) {
        this.usuario = usuario;
        this.totalUsd = totalUsd;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public Double getTotalUsd() {
        return totalUsd;
    }

    public void setTotalUsd(Double totalUsd) {
        this.totalUsd = totalUsd;
    }
}