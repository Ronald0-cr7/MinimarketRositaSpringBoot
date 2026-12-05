package com.negocio.controller;

import java.net.URI;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.negocio.service.SupabaseStorageService;

@RestController
public class ImagenProductoController {

    private final SupabaseStorageService storageService;

    @Value("${supabase.url}")
    private String supabaseUrl;

    @Value("${supabase.storage.bucket}")
    private String bucket;

    // INYECCION DE DEPENDENCIAS

    public ImagenProductoController(
            SupabaseStorageService storageService) {

        this.storageService = storageService;
    }

    // ==========================================
    // VISUALIZAR IMAGEN DEL PRODUCTO
    // ==========================================

    @GetMapping("/imagenProducto")
    public ResponseEntity<Void> mostrarImagen(
            @RequestParam("archivo") String archivo) {

        // Validar nombre del archivo
        if (!archivo.matches(
                "(?i)[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|jpeg|png|webp)")) {

            return ResponseEntity.badRequest().build();
        }

        // Construir URL publica de Supabase Storage
        String url = supabaseUrl.replaceAll("/+$", "")
                + "/storage/v1/object/public/"
                + bucket + "/"
                + archivo;

        // Redireccionar hacia la imagen
        return ResponseEntity
                .status(HttpStatus.FOUND)
                .location(URI.create(url))
                .build();
    }

    // ==========================================
    // SUBIR IMAGEN DEL PRODUCTO
    // ==========================================

    @PostMapping(
            value = "/api/productos/imagen",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Map<String, String>> subirImagen(
            @RequestParam("archivo") MultipartFile archivo) {

        String imagen = storageService.subirImagen(archivo);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "mensaje", "Imagen subida correctamente",
                        "imagen", imagen
                ));
    }
}