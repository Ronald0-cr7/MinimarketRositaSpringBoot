package com.negocio.controller;
import com.negocio.entidades.Tienda;
import com.negocio.dto.TiendaRequest;
import com.negocio.repository.TiendaRepository;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
@RestController
@RequestMapping("/api/tienda")
public class TiendaController {
    private final TiendaRepository repository;
    public TiendaController(TiendaRepository repository) { this.repository=repository; }
    @GetMapping
    public Tienda consultar() {
        return repository.findById(1).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Tienda no configurada"));
    }
    @PutMapping
    @Transactional
    public Tienda actualizar(@RequestBody TiendaRequest datos) {
        if (datos.nombre()==null || datos.nombre().isBlank() || datos.direccion()==null || datos.direccion().isBlank()
            || datos.whatsapp()==null || !datos.whatsapp().matches("[1-9][0-9]{7,14}")
            || datos.costoDelivery()==null || datos.costoDelivery().signum()<0
            || datos.tasaIgv()==null || datos.tasaIgv().signum()<0 || datos.tasaIgv().compareTo(new BigDecimal("100"))>0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos de tienda invalidos");
        }
        Tienda tienda = repository.findById(1).orElseGet(() -> {
            Tienda nueva = new Tienda();
            nueva.setId(1);
            return nueva;
        });
        tienda.setNombre(datos.nombre().trim());
        tienda.setDireccion(datos.direccion().trim());
        tienda.setWhatsapp(datos.whatsapp());
        tienda.setMaps(datos.maps());
        tienda.setImagen(datos.imagen());
        tienda.setCostoDelivery(datos.costoDelivery());
        tienda.setTasaIgv(datos.tasaIgv());
        return repository.saveAndFlush(tienda);
    }
}
