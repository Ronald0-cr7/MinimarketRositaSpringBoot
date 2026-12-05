package com.negocio.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SupabaseStorageService {

    @Value("${supabase.url}")
    private String supabaseUrl;

    @Value("${supabase.service-key}")
    private String serviceKey;

    @Value("${supabase.storage.bucket}")
    private String bucket;

    private static final long MAXIMO_BYTES = 2 * 1024 * 1024;

    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    // ==========================================
    // SUBIR IMAGEN A SUPABASE STORAGE
    // ==========================================

    public String subirImagen(MultipartFile archivo) {

        validarArchivo(archivo);

        try {

            byte[] contenido = archivo.getBytes();

            String tipo = detectarTipoImagen(contenido);

            String extension = switch (tipo) {
                case "image/jpeg" -> ".jpg";
                case "image/png" -> ".png";
                case "image/webp" -> ".webp";
                default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Formato de imagen no permitido");
            };

            // Generar nombre unico
            String nombreArchivo = UUID.randomUUID() + extension;

            // Construir URL de Supabase Storage
            String url = supabaseUrl.replaceAll("/+$", "")
                    + "/storage/v1/object/"
                    + bucket + "/"
                    + nombreArchivo;

            // Construir peticion HTTP
            HttpRequest peticion = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("apikey", serviceKey)
                    .header("Content-Type", tipo)
                    .header("x-upsert", "false")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(contenido))
                    .build();

            // Enviar imagen a Supabase
            HttpResponse<String> respuesta = cliente.send(
                    peticion,
                    HttpResponse.BodyHandlers.ofString()
            );

            // Verificar respuesta
            if (respuesta.statusCode() < 200
                    || respuesta.statusCode() >= 300) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Supabase no pudo almacenar la imagen. HTTP "
                                + respuesta.statusCode()
                );
            }

            // Mantener compatibilidad con el sistema JSP
            return "/imagenProducto?archivo=" + nombreArchivo;

        } catch (IOException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Error al procesar o enviar la imagen"
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "La subida de la imagen fue interrumpida"
            );
        }
    }

    // ==========================================
    // VALIDAR ARCHIVO
    // ==========================================

    private void validarArchivo(MultipartFile archivo) {

        if (archivo == null || archivo.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debes seleccionar una imagen"
            );
        }

        if (archivo.getSize() > MAXIMO_BYTES) {

            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "La imagen no debe superar los 2 MB"
            );
        }
    }

    // ==========================================
    // DETECTAR FORMATO REAL DE LA IMAGEN
    // ==========================================

    private String detectarTipoImagen(byte[] datos) {

        // JPEG
        if (datos.length >= 3
                && (datos[0] & 0xFF) == 0xFF
                && (datos[1] & 0xFF) == 0xD8
                && (datos[2] & 0xFF) == 0xFF) {

            return "image/jpeg";
        }

        // PNG
        if (datos.length >= 8
                && (datos[0] & 0xFF) == 0x89
                && datos[1] == 0x50
                && datos[2] == 0x4E
                && datos[3] == 0x47
                && datos[4] == 0x0D
                && datos[5] == 0x0A
                && datos[6] == 0x1A
                && datos[7] == 0x0A) {

            return "image/png";
        }

        // WEBP
        if (datos.length >= 12
                && datos[0] == 'R'
                && datos[1] == 'I'
                && datos[2] == 'F'
                && datos[3] == 'F'
                && datos[8] == 'W'
                && datos[9] == 'E'
                && datos[10] == 'B'
                && datos[11] == 'P') {

            return "image/webp";
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Solo se permiten imagenes JPG, PNG o WebP"
        );
    }
}