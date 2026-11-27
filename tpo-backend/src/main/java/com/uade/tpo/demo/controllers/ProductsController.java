package com.uade.tpo.demo.controllers;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.uade.tpo.demo.entity.dto.DiscountRequest;
import com.uade.tpo.demo.entity.dto.ProductRequest;
import com.uade.tpo.demo.entity.dto.ProductResponse;
import com.uade.tpo.demo.entity.dto.ProductUpdateRequest;
import com.uade.tpo.demo.entity.dto.StockRequest;
import com.uade.tpo.demo.exceptions.CategoryNotFoundException;
import com.uade.tpo.demo.exceptions.ProductNotFoundException;
import com.uade.tpo.demo.service.ProductService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("products")
public class ProductsController {

    @Autowired
    private ProductService productService;

    /**
     * Catálogo con paginado y filtros opcionales.
     * Ej: /products?page=0&size=10&categoryId=1&minPrice=5000&search=catan
     *
     * sort es opcional: priceAsc, priceDesc o nameAsc. Sin sort (o con un valor
     * que no conocemos) se ordena por id, que es el orden en que se cargaron.
     */
    @GetMapping
    public ResponseEntity<Page<ProductResponse>> getProducts(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false, defaultValue = "false") boolean onlyAvailable,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {

        Sort orden = ordenDelCatalogo(sort);
        PageRequest pageRequest = (page == null || size == null)
                ? PageRequest.of(0, Integer.MAX_VALUE, orden)
                : PageRequest.of(page, size, orden);

        return ResponseEntity.ok(productService.getProducts(
                categoryId, minPrice, maxPrice, onlyAvailable, search, pageRequest));
    }

    /**
     * Traduce el parámetro sort a un Sort de Spring. Usamos una lista cerrada
     * de valores para que nadie pueda pedir ordenar por cualquier columna.
     *
     * El precio se ordena por el precio FINAL, con el descuento aplicado: es el
     * que ve el comprador, y si ordenáramos por el precio de lista un juego en
     * oferta podría aparecer después de uno que en realidad sale más caro. Como
     * el precio final no es una columna sino una cuenta, se ordena por esa
     * expresión con JpaSort ("p" es el alias de la consulta del repositorio).
     */
    private Sort ordenDelCatalogo(String sort) {
        String precioFinal = "p.price * (100 - coalesce(p.discount, 0))";

        if ("priceAsc".equals(sort))
            return JpaSort.unsafe(Sort.Direction.ASC, precioFinal);
        if ("priceDesc".equals(sort))
            return JpaSort.unsafe(Sort.Direction.DESC, precioFinal);
        if ("nameAsc".equals(sort))
            return Sort.by("name").ascending();
        return Sort.by("id").ascending();
    }

    /** Detalle del producto: imágenes, descripción, precio y disponibilidad. */
    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long productId)
            throws ProductNotFoundException {
        return ResponseEntity.ok(productService.getProductById(productId));
    }

    /** Alta de una publicación. Con seguridad, queda restringido al rol ADMIN. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> createProduct(
        @Valid @ModelAttribute ProductRequest productRequest)
        throws CategoryNotFoundException {

        ProductResponse result = productService.createProduct(productRequest);
        return ResponseEntity.created(URI.create("/products/" + result.getId())).body(result);
    }

    /** Modificación de la publicación. */
    @PutMapping(value = "/{productId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> updateProduct(
        @PathVariable Long productId,
        @Valid @ModelAttribute ProductUpdateRequest productRequest)
            throws ProductNotFoundException, CategoryNotFoundException {

        return ResponseEntity.ok(productService.updateProduct(productId, productRequest));
    }

    /** Manejo del stock del producto. */
    @PatchMapping("/{productId}/stock")
    public ResponseEntity<ProductResponse> updateStock(
            @PathVariable Long productId,
            @Valid @RequestBody StockRequest stockRequest) throws ProductNotFoundException {

        return ResponseEntity.ok(productService.updateStock(productId, stockRequest));
    }

    /** Gestión de descuentos sobre un producto individual. */
    @PatchMapping("/{productId}/discount")
    public ResponseEntity<ProductResponse> updateDiscount(
            @PathVariable Long productId,
            @Valid @RequestBody DiscountRequest discountRequest) throws ProductNotFoundException {

        return ResponseEntity.ok(productService.updateDiscount(productId, discountRequest));
    }

    /** Baja de la publicación. Es lógica: el producto queda en la base con active = false. */
    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long productId) throws ProductNotFoundException {

        productService.deleteProduct(productId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Productos dados de baja. No son parte del catálogo: solo los ve la tienda,
     * para decidir cuál vuelve a publicar (la regla está en SecurityConfig).
     *
     * Spring no lo confunde con GET /products/{productId}: cuando una ruta fija
     * y una con variable coinciden, gana la fija.
     */
    @GetMapping("/inactive")
    public ResponseEntity<List<ProductResponse>> getInactiveProducts() {
        return ResponseEntity.ok(productService.getInactiveProducts());
    }

    /** Reactivación: deshace la baja lógica y el producto vuelve al catálogo. */
    @PatchMapping("/{productId}/activate")
    public ResponseEntity<ProductResponse> activateProduct(@PathVariable Long productId)
            throws ProductNotFoundException {

        return ResponseEntity.ok(productService.activateProduct(productId));
    }
}
