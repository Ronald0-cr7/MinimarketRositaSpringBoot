package com.negocio.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class LimpiezaReservasService {

    private final ReservaStockService reservaService;

    public LimpiezaReservasService(
            ReservaStockService reservaService) {

        this.reservaService = reservaService;
    }

    @Scheduled(fixedDelay = 30000)
    public void limpiarReservas() {

        reservaService.limpiarReservasVencidas();
    }
}