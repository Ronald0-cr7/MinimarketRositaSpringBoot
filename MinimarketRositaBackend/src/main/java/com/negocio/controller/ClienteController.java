package com.negocio.controller;
import com.negocio.dto.*;
import com.negocio.entidades.*;
import com.negocio.service.*;
import com.negocio.repository.PedidoRepository;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/clientes")
public class ClienteController {
 private final ClienteService clientes; private final PedidoRepository pedidos; private final PedidoService servicio; private final SecurityContextRepository contextos; private final CsrfTokenRepository csrf;
 public ClienteController(ClienteService clientes,PedidoRepository pedidos,PedidoService servicio,SecurityContextRepository contextos,CsrfTokenRepository csrf){this.clientes=clientes;this.pedidos=pedidos;this.servicio=servicio;this.contextos=contextos;this.csrf=csrf;}
 @PostMapping("/registro") @ResponseStatus(HttpStatus.CREATED) public ClienteResponse registrar(@RequestBody ClienteRequest d){return clientes.registrar(d);}
 @PostMapping("/login") public ClienteResponse login(@RequestBody LoginRequest d,HttpServletRequest req,HttpServletResponse res){
  Cliente c=clientes.autenticar(d);req.getSession(true);req.changeSessionId();csrf.saveToken(null,req,res);
  var ctx=SecurityContextHolder.createEmptyContext();ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(c.getId().toString(),null,List.of(new SimpleGrantedAuthority("ROLE_CLIENTE"))));SecurityContextHolder.setContext(ctx);contextos.saveContext(ctx,req,res);return ClienteResponse.desde(c);
 }
 private UUID id(Authentication a){return clientes.activo(UUID.fromString(a.getName())).getId();}
 @GetMapping("/me") public ClienteResponse me(Authentication a){return ClienteResponse.desde(clientes.activo(id(a)));}
 @GetMapping("/pedidos") public List<Pedido> historial(Authentication a){return pedidos.findByCuentaClienteIdOrderByCreadoEnDesc(id(a));}
 @GetMapping("/pedidos/{pedidoId}/detalles") public List<PedidoDetalle> detalles(@PathVariable("pedidoId") UUID pedidoId,Authentication a){Pedido p=servicio.buscarPedido(pedidoId);if(!id(a).equals(p.getCuentaClienteId()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido no encontrado");return servicio.listarDetalles(pedidoId);}
}
