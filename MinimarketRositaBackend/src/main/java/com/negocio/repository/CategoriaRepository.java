package com.negocio.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.Categoria;
@Repository
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
	
	   // Listar solamente las categorias activas
    List<Categoria> findByActivoTrue();
    
 // Verificar si existe una categoria por su nombre
    boolean existsByNombreIgnoreCase(String nombre);

}
