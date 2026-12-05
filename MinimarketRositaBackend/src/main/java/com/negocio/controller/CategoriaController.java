
package com.negocio.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.negocio.dto.CategoriaRequest;
import com.negocio.entidades.Categoria;
import com.negocio.repository.CategoriaRepository;

@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private final CategoriaRepository categoriaRepository;

    // Inyeccion de dependencias
    public CategoriaController(CategoriaRepository categoriaRepository) {
        this.categoriaRepository = categoriaRepository;
    }

    // Listar todas las categorias
    @GetMapping
    public List<Categoria> listarCategorias() {
        return categoriaRepository.findAll();
    }

    // Listar categorias activas
    @GetMapping("/activas")
    public List<Categoria> listarCategoriasActivas() {
        return categoriaRepository.findByActivoTrue();
    }

    // Buscar categoria por ID
    @GetMapping("/{id}")
    public Categoria buscarCategoria(@PathVariable("id") Long id) {

        return categoriaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Categoria no encontrada"));
    }

    // Registrar categoria
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria registrarCategoria(
            @RequestBody CategoriaRequest datos) {

        String nombre = validarNombre(datos.getNombre());

        if (categoriaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La categoria ya existe");
        }

        Categoria categoria = new Categoria();

        categoria.setNombre(nombre);
        categoria.setDescripcion(datos.getDescripcion());
        categoria.setActivo(true);

        return categoriaRepository.save(categoria);
    }

    // Actualizar categoria
    @PutMapping("/{id}")
    public Categoria actualizarCategoria(
            @PathVariable("id") Long id,
            @RequestBody CategoriaRequest datos) {

        Categoria categoria = buscarCategoria(id);

        String nombre = validarNombre(datos.getNombre());

        if (!categoria.getNombre().equalsIgnoreCase(nombre)
                && categoriaRepository.existsByNombreIgnoreCase(nombre)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La categoria ya existe");
        }

        categoria.setNombre(nombre);
        categoria.setDescripcion(datos.getDescripcion());

        return categoriaRepository.save(categoria);
    }

    // Activar o desactivar categoria
    @PatchMapping("/{id}/estado")
    public Categoria cambiarEstado(
            @PathVariable("id") Long id,
            @RequestParam("activo") boolean activo) {

        Categoria categoria = buscarCategoria(id);

        categoria.setActivo(activo);

        return categoriaRepository.save(categoria);
    }

    // Validar nombre de categoria
    private String validarNombre(String nombre) {

        if (nombre == null || nombre.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre es obligatorio");
        }

        return nombre.trim();
    }
}
