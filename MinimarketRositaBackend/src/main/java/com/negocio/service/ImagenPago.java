package com.negocio.service;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

final class ImagenPago {
    static final int MAX_BYTES = 2 * 1024 * 1024;

    private ImagenPago() {}

    static byte[] validar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty() || archivo.getSize() > MAX_BYTES) {
            throw invalida();
        }
        try (var entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(archivo.getBytes()))) {
            var lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) throw invalida();
            var lector = lectores.next();
            try {
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                if (!formato.equals("jpeg") && !formato.equals("png")) throw invalida();
                lector.setInput(entrada, true, true);
                int ancho = lector.getWidth(0);
                int alto = lector.getHeight(0);
                if (ancho <= 0 || alto <= 0 || ancho > 5000 || alto > 5000
                        || (long) ancho * alto > 12_000_000) throw invalida();
                // Guardar solo píxeles, sin el nombre, metadatos ni bytes anexos del archivo.
                var limpia = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
                var grafico = limpia.createGraphics();
                try {
                    grafico.setColor(Color.WHITE);
                    grafico.fillRect(0, 0, ancho, alto);
                    grafico.drawImage(lector.read(0), 0, 0, null);
                } finally {
                    grafico.dispose();
                }
                var bytes = new ByteArrayOutputStream();
                try (var salida = new MemoryCacheImageOutputStream(bytes)) {
                    if (!ImageIO.write(limpia, "png", salida)) throw invalida();
                    salida.flush();
                }
                if (bytes.size() > MAX_BYTES) throw invalida();
                return bytes.toByteArray();
            } finally {
                lector.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw invalida();
        }
    }

    private static ResponseStatusException invalida() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Adjunta una imagen JPG o PNG válida de hasta 2 MB y 12 megapíxeles");
    }
}
