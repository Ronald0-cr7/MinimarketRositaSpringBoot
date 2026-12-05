package com.negocio.repository;
import com.negocio.entidades.Tienda;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TiendaRepository extends JpaRepository<Tienda,Integer> {}