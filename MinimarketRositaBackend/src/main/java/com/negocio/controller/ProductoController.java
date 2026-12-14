package com.negocio.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.BeanUtils;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.negocio.dto.ProductoRequest;
import com.negocio.entidades.Categoria;
import com.negocio.entidades.Producto;
import com.negocio.repository.CategoriaRepository;
import com.negocio.repository.ProductoRepository;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;

    public ProductoController(
            ProductoRepository productoRepository,
            CategoriaRepository categoriaRepository) {

        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    // LISTAR PRODUCTOS DEL INVENTARIO
    @GetMapping
    public List<Producto> listarProductos() {
        return productoRepository.findByEliminadoFalse();
    }

    // LISTAR CATALOGO PUBLICO
    @GetMapping("/catalogo")
    public List<Producto> listarCatalogo() {
        var productos = productoRepository.findByActivoTrueAndEliminadoFalseAndCategoria_ActivoTrue();
        var disponibles = disponibilidadCatalogo();
        return productos.stream().map(producto -> {
            // La disponibilidad solo se aplica a la copia enviada al cliente.
            Producto copia = new Producto();
            BeanUtils.copyProperties(producto, copia);
            copia.setStock(disponibles.getOrDefault(producto.getId(), 0));
            return copia;
        }).toList();
    }

    @GetMapping(value = "/catalogo", params = "disponibilidad")
    public Map<Long, Integer> disponibilidadCatalogo() {
        return productoRepository.disponibilidadCatalogo().stream()
                .collect(Collectors.toMap(ProductoRepository.Disponibilidad::getId,
                        fila -> Math.toIntExact(Math.max(0L, fila.getDisponible()))));
    }

    // FILTRAR POR CATEGORIA
    @GetMapping("/categoria/{id}")
    public List<Producto> listarPorCategoria(
            @PathVariable("id") Long id) {

        return productoRepository
                .findByCategoria_IdAndActivoTrueAndEliminadoFalseAndCategoria_ActivoTrue(id);
    }

    // BUSCAR POR NOMBRE
    @GetMapping("/buscar")
    public List<Producto> buscarProductos(
            @RequestParam("nombre") String nombre) {

        return productoRepository
                .findByNombreContainingIgnoreCaseAndActivoTrueAndEliminadoFalseAndCategoria_ActivoTrue(nombre);
    }

    // BUSCAR PRODUCTO POR ID
    @GetMapping("/{id}")
    public Producto buscarProducto(
            @PathVariable("id") Long id) {

        return productoRepository
                .findByIdAndEliminadoFalse(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Producto no encontrado"));
    }

    // REGISTRAR PRODUCTO
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Producto registrarProducto(
            @RequestBody ProductoRequest datos) {

        validarDatos(datos);

        Categoria categoria = buscarCategoria(
                datos.getCategoriaId());

        String nombre = datos.getNombre().trim();

        if (productoRepository
                .existsByNombreIgnoreCaseAndCategoria_IdAndEliminadoFalse(
                        nombre, categoria.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El producto ya existe en esta categoria");
        }

        if (datos.getStock() == null || datos.getStock() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El stock inicial no es valido");
        }

        Producto producto = new Producto();

        asignarDatos(producto, datos, categoria);

        producto.setStock(datos.getStock());
        producto.setActivo(true);
        producto.setEliminado(false);

        return productoRepository.save(producto);
    }

 // ACTUALIZAR PRODUCTO
    @PutMapping("/{id}")
    public Producto actualizarProducto(
            @PathVariable("id") Long id,
            @RequestBody ProductoRequest datos) {

        Producto producto = buscarProducto(id);

        validarDatos(datos);

        // VALIDAR STOCK ACTUALIZADO
        if (datos.getStock() == null || datos.getStock() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El stock no puede ser negativo");
        }

        Categoria categoria = buscarCategoria(
                datos.getCategoriaId());

        String nombre = datos.getNombre().trim();

        if (productoRepository
                .existsByNombreIgnoreCaseAndCategoria_IdAndEliminadoFalseAndIdNot(
                        nombre, categoria.getId(), id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ya existe otro producto con ese nombre");
        }

        asignarDatos(producto, datos, categoria);

        // ACTUALIZAR STOCK DEL PRODUCTO
        producto.setStock(datos.getStock());

        return productoRepository.save(producto);
    }

    // ACTIVAR O DESACTIVAR PRODUCTO
    @PatchMapping("/{id}/estado")
    public Producto cambiarEstado(
            @PathVariable("id") Long id,
            @RequestParam("activo") boolean activo) {

        Producto producto = buscarProducto(id);

        if (activo && !Boolean.TRUE.equals(
                producto.getCategoria().getActivo())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La categoria del producto esta desactivada");
        }

        producto.setActivo(activo);

        return productoRepository.save(producto);
    }

    // ELIMINACION LOGICA
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarProducto(
            @PathVariable("id") Long id) {

        Producto producto = buscarProducto(id);

        producto.setActivo(false);
        producto.setEliminado(true);

        productoRepository.save(producto);
    }

    // BUSCAR CATEGORIA ACTIVA
    private Categoria buscarCategoria(Long id) {

        if (id == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debe seleccionar una categoria");
        }

        Categoria categoria = categoriaRepository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Categoria no encontrada"));

        if (!Boolean.TRUE.equals(categoria.getActivo())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La categoria esta desactivada");
        }

        return categoria;
    }

    // VALIDAR DATOS DEL PRODUCTO
    private void validarDatos(ProductoRequest datos) {

        if (datos.getNombre() == null
                || datos.getNombre().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre es obligatorio");
        }

        if (datos.getPrecio() == null
                || datos.getPrecio().signum() <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El precio debe ser mayor que cero");
        }

        if (datos.getMinimo() == null
                || datos.getMinimo() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El stock minimo no es valido");
        }
    }

    // ASIGNAR DATOS A LA ENTIDAD
    private void asignarDatos(
            Producto producto,
            ProductoRequest datos,
            Categoria categoria) {

        producto.setCategoria(categoria);
        producto.setNombre(datos.getNombre().trim());
        producto.setDescripcion(datos.getDescripcion());
        producto.setPrecio(datos.getPrecio());
        producto.setMinimo(datos.getMinimo());
        producto.setImagen(datos.getImagen());
        producto.setVencimiento(datos.getVencimiento());
    }
}
