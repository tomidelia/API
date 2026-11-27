package com.uade.tpo.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Levanta la API en un puerto real y le pega por HTTP, igual que Insomnia.
 *
 * Verifica las tres capas de la seguridad: que el catálogo siga siendo público,
 * que lo protegido rechace a quien no trae token, y que un comprador no pueda
 * hacer cosas de la tienda aunque esté logueado.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:apitestdb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1" })
class ApiEndpointsTests {

    @Autowired
    private TestRestTemplate rest;

    // ---------------------------------------------------------------- helpers

    @SuppressWarnings("rawtypes")
    private String tokenDe(String email, String password) {
        ResponseEntity<Map> response = rest.postForEntity("/api/v1/auth/authenticate",
                Map.of("email", email, "password", password), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody().get("access_token").toString();
    }

    private String tokenAdmin() {
        return tokenDe("admin@juegosdemesa.com", "TestAdminPassword123!");
    }

    private String tokenComprador() {
        return tokenDe("sofia@mail.com", "123456");
    }

    @SuppressWarnings("rawtypes")
    /** El body de un pago con la VISA de prueba que la pasarela simulada aprueba. */
    private static final Map<String, Object> PAGO_APROBADO = Map.of(
            "paymentMethod", "CREDIT_CARD",
            "cardHolder", "Comprador de Prueba",
            "cardNumber", "4111111111111111",
            "expiryMonth", 12,
            "expiryYear", 2030,
            "cvv", "123",
            "installments", 1);

    private ResponseEntity<Map> conToken(String token, HttpMethod method, String url, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null)
            headers.setBearerAuth(token);
        return rest.exchange(url, method, new HttpEntity<>(body, headers), Map.class);
    }

    // ------------------------------------------------- registro y login

    @SuppressWarnings("rawtypes")
    @Test
    void elRegistroDevuelveUnTokenYSiempreCreaCompradores() {
        ResponseEntity<Map> response = rest.postForEntity("/api/v1/auth/register", Map.of(
                "username", "nuevoUsuario",
                "email", "nuevo@mail.com",
                "password", "123456",
                "name", "Juan",
                "surname", "Perez"), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("access_token").toString()).contains(".");
        // Aunque el request no manda rol, el servicio lo fuerza a USER.
        assertThat(response.getBody().get("role")).isEqualTo("USER");
    }

    @SuppressWarnings("rawtypes")
    @Test
    void noSePuedeRegistrarDosVecesElMismoEmail() {
        Map<String, String> body = Map.of(
                "username", "repetido", "email", "repetido@mail.com",
                "password", "123456", "name", "Ana", "surname", "Lopez");

        assertThat(rest.postForEntity("/api/v1/auth/register", body, Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> segunda = rest.postForEntity("/api/v1/auth/register", body, Map.class);
        assertThat(segunda.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(segunda.getBody().get("message").toString()).contains("Ya existe");
    }

    @SuppressWarnings("rawtypes")
    @Test
    void elRegistroValidaLosDatosObligatorios() {
        ResponseEntity<Map> response = rest.postForEntity("/api/v1/auth/register",
                Map.of("username", "", "email", "no-es-un-mail", "password", "123"), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @SuppressWarnings("rawtypes")
    @Test
    void elLoginConDatosMalDevuelve401ConMensajeGenerico() {
        ResponseEntity<Map> response = rest.postForEntity("/api/v1/auth/authenticate",
                Map.of("email", "sofia@mail.com", "password", "equivocada"), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        // No aclara si falló el email o la contraseña, a propósito.
        assertThat(response.getBody().get("message").toString()).isEqualTo("Email o contraseña incorrectos");
    }

    // ------------------------------------------------- endpoints públicos

    @SuppressWarnings("rawtypes")
    @Test
    void elCatalogoSeNavegaSinEstarLogueado() {
        ResponseEntity<Map> lista = rest.getForEntity("/products?page=0&size=10", Map.class);
        assertThat(lista.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(lista.getBody().toString()).contains("Catan");

        assertThat(rest.getForEntity("/products/1", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rest.getForEntity("/products?search=cartas", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rest.getForEntity("/categories", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // ------------------------------------------------- sin token

    @SuppressWarnings("rawtypes")
    @Test
    void sinTokenNoSePuedeUsarElCarritoNiComprar() {
        // 401 y no 403: el problema no es que la cuenta no alcance, es que no
        // hay ninguna cuenta. Así el cliente sabe que tiene que loguearse.
        assertThat(rest.getForEntity("/carts", Map.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(rest.postForEntity("/orders/checkout", PAGO_APROBADO, Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(rest.getForEntity("/orders/my", Map.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

@SuppressWarnings("rawtypes")
@Test
void sinTokenNoSePuedePublicarNiBorrarProductos() {

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);

    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add("name", "Producto sin autorizacion");
    body.add("description", "No deberia poder crearse.");
    body.add("price", "1000");
    body.add("stock", "1");
    body.add("categoryId", "1");

    ByteArrayResource image = new ByteArrayResource(new byte[] { 1, 2, 3 }) {
        @Override
        public String getFilename() {
            return "producto.jpg";
        }
    };

    body.add("images", image);

    ResponseEntity<Map> response = rest.exchange(
            "/products",
            HttpMethod.POST,
            new HttpEntity<>(body, headers),
            Map.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

    assertThat(conToken(null, HttpMethod.DELETE, "/products/1", null)
            .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
}

    @SuppressWarnings("rawtypes")
    @Test
    void unTokenManipuladoNoSirve() {
        String token = tokenComprador();
        String manipulado = token.substring(0, token.length() - 4) + "AAAA";

        assertThat(conToken(manipulado, HttpMethod.GET, "/carts", null)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ------------------------------------------------- separación de roles

@SuppressWarnings("rawtypes")
@Test
void unCompradorNoPuedePublicarProductos() {

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    headers.setBearerAuth(tokenComprador());

    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add("name", "Juego pirata");
    body.add("description", "No deberia poder crearse.");
    body.add("price", "1000");
    body.add("stock", "1");
    body.add("categoryId", "1");

    ByteArrayResource image = new ByteArrayResource(new byte[] { 1, 2, 3 }) {
        @Override
        public String getFilename() {
            return "pirata.jpg";
        }
    };

    body.add("images", image);

    ResponseEntity<Map> response = rest.exchange(
            "/products",
            HttpMethod.POST,
            new HttpEntity<>(body, headers),
            Map.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
}

    @SuppressWarnings("rawtypes")
    @Test
    void unCompradorNoPuedeCrearCategorias() {
        assertThat(conToken(tokenComprador(), HttpMethod.POST, "/categories", Map.of("description", "Pirata"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @SuppressWarnings("rawtypes")
    @Test
    void laTiendaNoUsaElCarrito() {
        // El ADMIN vende, no compra: el carrito es solo para el rol USER.
        assertThat(conToken(tokenAdmin(), HttpMethod.GET, "/carts", null)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

@SuppressWarnings("rawtypes")
@Test
void laTiendaSiPuedePublicarYAdministrarProductos() {
    String admin = tokenAdmin();

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    headers.setBearerAuth(admin);

    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add("name", "Aventureros al Tren");
    body.add("description", "Juego de rutas ferroviarias.");
    body.add("price", "70000.00");
    body.add("stock", "5");
    body.add("discount", "10");
    body.add("categoryId", "1");

    ByteArrayResource image = new ByteArrayResource(new byte[] { 1, 2, 3, 4 }) {
        @Override
        public String getFilename() {
            return "ticket.jpg";
        }
    };

    body.add("images", image);

    ResponseEntity<Map> creado = rest.exchange(
            "/products",
            HttpMethod.POST,
            new HttpEntity<>(body, headers),
            Map.class);

    assertThat(creado.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    Object id = creado.getBody().get("id");

    assertThat(conToken(admin, HttpMethod.PATCH, "/products/" + id + "/stock", Map.of("stock", 20))
            .getStatusCode()).isEqualTo(HttpStatus.OK);

    assertThat(conToken(admin, HttpMethod.PATCH, "/products/" + id + "/discount", Map.of("discount", 25))
            .getStatusCode()).isEqualTo(HttpStatus.OK);

    assertThat(conToken(admin, HttpMethod.DELETE, "/products/" + id, null)
            .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

    // Dado de baja: desaparece del catálogo, pero la tienda lo ve en su lista.
    assertThat(rest.getForEntity("/products/" + id, Map.class).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(idsDadosDeBaja(admin)).contains(id);

    // Reactivado: vuelve al catálogo con lo que tenía (el stock de 20 y el 25% de descuento).
    ResponseEntity<Map> reactivado = conToken(admin, HttpMethod.PATCH, "/products/" + id + "/activate", null);
    assertThat(reactivado.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(reactivado.getBody().get("stock")).isEqualTo(20);
    assertThat(reactivado.getBody().get("discount")).isEqualTo(25);

    assertThat(rest.getForEntity("/products/" + id, Map.class).getStatusCode())
            .isEqualTo(HttpStatus.OK);
    assertThat(idsDadosDeBaja(admin)).doesNotContain(id);

    // Reactivar algo que ya está publicado no es un error.
    assertThat(conToken(admin, HttpMethod.PATCH, "/products/" + id + "/activate", null)
            .getStatusCode()).isEqualTo(HttpStatus.OK);
}

    /** Los ids de GET /products/inactive. Devuelve una lista, por eso no sirve conToken (que espera un objeto). */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private List<Object> idsDadosDeBaja(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<List> response = rest.exchange("/products/inactive", HttpMethod.GET,
                new HttpEntity<>(headers), List.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return ((List<Map<String, Object>>) response.getBody()).stream()
                .map(producto -> producto.get("id"))
                .toList();
    }

    @SuppressWarnings("rawtypes")
    @Test
    void soloLaTiendaVeYReactivaLosProductosDadosDeBaja() {
        // Sin token: 401. Con la cuenta de un comprador: 403.
        assertThat(conToken(null, HttpMethod.GET, "/products/inactive", null)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(conToken(tokenComprador(), HttpMethod.GET, "/products/inactive", null)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(conToken(tokenComprador(), HttpMethod.PATCH, "/products/1/activate", null)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Un id que no existe: 404, con el mensaje de siempre.
        ResponseEntity<Map> inexistente = conToken(tokenAdmin(), HttpMethod.PATCH, "/products/999999/activate", null);
        assertThat(inexistente.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(inexistente.getBody().get("message")).isEqualTo("No existe el producto con id 999999");
    }

    // ------------------------------------------------- flujo de compra

    @SuppressWarnings("rawtypes")
    @Test
    void flujoCompletoDeCompraConToken() {
        String comprador = tokenDe("martin@mail.com", "123456");

        ResponseEntity<Map> productos = rest.getForEntity("/products?search=Dixit", Map.class);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) productos.getBody().get("content");
        Object dixitId = content.get(0).get("id");

        // 44900 con 20% de descuento = 35920 por unidad
        ResponseEntity<Map> carrito = conToken(comprador, HttpMethod.POST, "/carts/items",
                Map.of("productId", dixitId, "quantity", 3));
        assertThat(carrito.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new BigDecimal(carrito.getBody().get("total").toString()))
                .isEqualByComparingTo(new BigDecimal("107760.00"));

        ResponseEntity<Map> orden = conToken(comprador, HttpMethod.POST, "/orders/checkout", PAGO_APROBADO);
        assertThat(orden.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        // De la tarjeta solo vuelven la marca y los últimos 4 números.
        assertThat(orden.getBody().get("cardLast4")).isEqualTo("1111");
        assertThat(orden.getBody()).doesNotContainKeys("cardNumber", "cvv");
        assertThat(new BigDecimal(orden.getBody().get("total").toString()))
                .isEqualByComparingTo(new BigDecimal("107760.00"));

        // Dixit arranca con stock 9: después de comprar 3 tienen que quedar 6.
        assertThat(rest.getForEntity("/products/" + dixitId, Map.class).getBody().get("stock")).isEqualTo(6);

        @SuppressWarnings("unchecked")
        List<Object> items = (List<Object>) conToken(comprador, HttpMethod.GET, "/carts", null)
                .getBody().get("items");
        assertThat(items).isEmpty();
    }

    @SuppressWarnings("rawtypes")
    @Test
    void unCompradorNoVeLasOrdenesDeOtro() {
        // martin genera una orden en el test de arriba; sofia no debe poder verla.
        String martin = tokenDe("martin@mail.com", "123456");
        conToken(martin, HttpMethod.POST, "/carts/items", Map.of("productId", 2, "quantity", 1));
        ResponseEntity<Map> orden = conToken(martin, HttpMethod.POST, "/orders/checkout", PAGO_APROBADO);
        Object ordenId = orden.getBody().get("id");

        ResponseEntity<Map> ajena = conToken(tokenComprador(), HttpMethod.GET, "/orders/" + ordenId, null);

        // Responde 404 y no 403: no le confirma a nadie que esa orden existe.
        assertThat(ajena.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @SuppressWarnings("rawtypes")
    @Test
    void elCarritoValidaElStockAunEstandoLogueado() {
        // "Azul" se carga con stock 0 en el catálogo inicial.
        ResponseEntity<Map> productos = rest.getForEntity("/products?search=Azul", Map.class);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) productos.getBody().get("content");
        Object unoId = content.get(0).get("id");

        ResponseEntity<Map> response = conToken(tokenComprador(), HttpMethod.POST, "/carts/items",
                Map.of("productId", unoId, "quantity", 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("message").toString()).contains("stock");
    }

    // ------------------------------------------------- administración de cuentas

    @SuppressWarnings("rawtypes")
    @Test
    void laTiendaPuedeListarLasCuentas() {
        ResponseEntity<Map> response = conToken(tokenAdmin(), HttpMethod.GET, "/users", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        // Nunca expone contraseñas, ni siquiera hasheadas.
        assertThat(response.getBody().toString()).doesNotContain("password");
    }

    @SuppressWarnings("rawtypes")
    @Test
    void unCompradorNoPuedeVerLasCuentas() {
        assertThat(conToken(tokenComprador(), HttpMethod.GET, "/users", null)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @SuppressWarnings("rawtypes")
    @Test
    void laTiendaPuedeAsignarPermisos() {
        String admin = tokenAdmin();

        ResponseEntity<Map> alta = rest.postForEntity("/api/v1/auth/register", Map.of(
                "username", "ascendido", "email", "ascendido@mail.com", "password", "123456",
                "name", "Lucia", "surname", "Diaz"), Map.class);
        assertThat(alta.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> usuarios = conToken(admin, HttpMethod.GET, "/users", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) usuarios.getBody().get("content");
        Object id = content.stream()
                .filter(u -> "ascendido@mail.com".equals(u.get("email")))
                .findFirst().orElseThrow().get("id");

        ResponseEntity<Map> cambio = conToken(admin, HttpMethod.PATCH, "/users/" + id + "/role",
                Map.of("role", "ADMIN"));

        assertThat(cambio.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cambio.getBody().get("role")).isEqualTo("ADMIN");
    }

    @SuppressWarnings("rawtypes")
    @Test
    void unAdminNoPuedeCambiarseElRolASiMismo() {
        String admin = tokenAdmin();

        ResponseEntity<Map> usuarios = conToken(admin, HttpMethod.GET, "/users", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) usuarios.getBody().get("content");
        Object id = content.stream()
                .filter(u -> "admin@juegosdemesa.com".equals(u.get("email")))
                .findFirst().orElseThrow().get("id");

        ResponseEntity<Map> cambio = conToken(admin, HttpMethod.PATCH, "/users/" + id + "/role",
                Map.of("role", "USER"));

        // Si pudiera, la tienda podría quedarse sin ningún administrador.
        assertThat(cambio.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @SuppressWarnings("rawtypes")
@Test
void noSePuedeCrearProductoConImagenVacia() {

    String admin = tokenAdmin();

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    headers.setBearerAuth(admin);

    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add("name", "Producto sin imagen");
    body.add("description", "Debe fallar porque la imagen esta vacia.");
    body.add("price", "1000");
    body.add("stock", "1");
    body.add("categoryId", "1");

    ByteArrayResource image = new ByteArrayResource(new byte[] {}) {
        @Override
        public String getFilename() {
            return "vacia.jpg";
        }
    };

    body.add("images", image);

    ResponseEntity<Map> response = rest.exchange(
            "/products",
            HttpMethod.POST,
            new HttpEntity<>(body, headers),
            Map.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
}
}

