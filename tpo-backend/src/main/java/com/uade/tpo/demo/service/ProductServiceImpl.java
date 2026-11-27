package com.uade.tpo.demo.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Blob;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

import javax.sql.rowset.serial.SerialBlob;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.uade.tpo.demo.entity.Category;
import com.uade.tpo.demo.entity.Product;
import com.uade.tpo.demo.entity.ProductImage;
import com.uade.tpo.demo.entity.dto.DiscountRequest;
import com.uade.tpo.demo.entity.dto.ProductRequest;
import com.uade.tpo.demo.entity.dto.ProductResponse;
import com.uade.tpo.demo.entity.dto.ProductUpdateRequest;
import com.uade.tpo.demo.entity.dto.StockRequest;
import com.uade.tpo.demo.exceptions.CategoryNotFoundException;
import com.uade.tpo.demo.exceptions.ProductNotFoundException;
import com.uade.tpo.demo.repository.CartItemRepository;
import com.uade.tpo.demo.repository.CategoryRepository;
import com.uade.tpo.demo.repository.ProductRepository;
import com.uade.tpo.demo.exceptions.InvalidImageException;

/**
 * La tienda tiene un único vendedor: cualquier alta, modificación o baja
 * la realiza el ADMIN.
 */
@Service
public class ProductServiceImpl implements ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> getProducts(
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean onlyAvailable,
            String search,
            PageRequest pageRequest) {

        String term = (search == null || search.isBlank()) ? null : search.trim();

        return productRepository
                .search(categoryId, minPrice, maxPrice, onlyAvailable, term, pageRequest)
                .map(ProductResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long productId)
            throws ProductNotFoundException {

        return ProductResponse.from(findActiveProduct(productId));
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public ProductResponse createProduct(ProductRequest productRequest)
            throws CategoryNotFoundException {

        Category category = findCategory(productRequest.getCategoryId());

        Product product = new Product();
        product.setName(productRequest.getName());
        product.setDescription(productRequest.getDescription());
        product.setPrice(productRequest.getPrice());
        product.setStock(productRequest.getStock());
        product.setDiscount(
                productRequest.getDiscount() == null ? 0 : productRequest.getDiscount());
        product.setCategory(category);
        product.setActive(true);

        // Ficha técnica: es opcional, si no viene queda en null y el frontend
        // simplemente no muestra ese dato.
        product.setMinPlayers(productRequest.getMinPlayers());
        product.setMaxPlayers(productRequest.getMaxPlayers());
        product.setDurationMinutes(productRequest.getDurationMinutes());
        product.setMinAge(productRequest.getMinAge());
        product.setHowToPlay(productRequest.getHowToPlay());

        replaceImages(product, productRequest.getImages());

        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public ProductResponse updateProduct(
            Long productId,
            ProductUpdateRequest productRequest)
            throws ProductNotFoundException, CategoryNotFoundException {

        Product product = findActiveProduct(productId);

        if (productRequest.getName() != null)
            product.setName(productRequest.getName());

        if (productRequest.getDescription() != null)
            product.setDescription(productRequest.getDescription());

        if (productRequest.getPrice() != null)
            product.setPrice(productRequest.getPrice());

        if (productRequest.getStock() != null)
            product.setStock(productRequest.getStock());

        if (productRequest.getDiscount() != null)
            product.setDiscount(productRequest.getDiscount());

        if (productRequest.getCategoryId() != null)
            product.setCategory(findCategory(productRequest.getCategoryId()));

        // Ficha técnica. Igual que el resto: solo se toca lo que llega, así
        // una modificación parcial no borra los datos que ya tenía cargados.
        if (productRequest.getMinPlayers() != null)
            product.setMinPlayers(productRequest.getMinPlayers());

        if (productRequest.getMaxPlayers() != null)
            product.setMaxPlayers(productRequest.getMaxPlayers());

        if (productRequest.getDurationMinutes() != null)
            product.setDurationMinutes(productRequest.getDurationMinutes());

        if (productRequest.getMinAge() != null)
            product.setMinAge(productRequest.getMinAge());

        if (productRequest.getHowToPlay() != null)
            product.setHowToPlay(productRequest.getHowToPlay());

        if (productRequest.getImages() != null)
            replaceImages(product, productRequest.getImages());

        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public ProductResponse updateStock(
            Long productId,
            StockRequest stockRequest)
            throws ProductNotFoundException {

        Product product = findActiveProduct(productId);
        product.setStock(stockRequest.getStock());

        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public ProductResponse updateDiscount(
            Long productId,
            DiscountRequest discountRequest)
            throws ProductNotFoundException {

        Product product = findActiveProduct(productId);
        product.setDiscount(discountRequest.getDiscount());

        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public void deleteProduct(Long productId)
            throws ProductNotFoundException {

        Product product = findActiveProduct(productId);

        cartItemRepository.deleteAll(
                cartItemRepository.findByProductId(productId));

        product.setActive(false);
        productRepository.save(product);
    }

    /**
     * Los productos dados de baja, ordenados por nombre. Devuelve una lista y
     * no un Page porque son pocos: los que la tienda sacó del catálogo.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getInactiveProducts() {
        return productRepository.findByActiveFalse(Sort.by("name").ascending())
                .stream()
                .map(ProductResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Deshace la baja lógica: el producto vuelve al catálogo con los mismos
     * datos, fotos, precio y stock que tenía. Lo único que no vuelve es lo que
     * se borró al darlo de baja: los ítems de los carritos.
     *
     * Reactivar un producto que ya está publicado no es un error: lo deja
     * como está y lo devuelve. Pedir dos veces lo mismo da el mismo resultado.
     */
    @Override
    @Transactional(rollbackFor = Throwable.class)
    public ProductResponse activateProduct(Long productId)
            throws ProductNotFoundException {

        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "No existe el producto con id " + productId));

        product.setActive(true);

        return ProductResponse.from(productRepository.save(product));
    }

    private Product findActiveProduct(Long productId)
            throws ProductNotFoundException {

        return productRepository.findById(productId)
                .filter(Product::getActive)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "No existe el producto con id " + productId));
    }

    private Category findCategory(Long categoryId)
            throws CategoryNotFoundException {

        return categoryRepository.findById(categoryId)
                .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "No existe la categoría con id " + categoryId));
    }

    /**
     * Reemplaza las imágenes del producto convirtiendo cada archivo recibido
     * mediante multipart en un Blob para almacenarlo en la base de datos.
     */
    private void replaceImages(Product product, List<MultipartFile> files) {

    if (files == null)
        return;

    if (files.isEmpty()) {
        throw new InvalidImageException(
                "El producto tiene que tener al menos una imagen");
    }

    for (MultipartFile file : files) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException(
                    "La imagen del producto no puede estar vacía");
        }
    }

    product.getImages().clear();

    for (MultipartFile file : files) {
        try {
            byte[] bytes = file.getBytes();
            Blob blob = new SerialBlob(bytes);
            product.getImages().add(new ProductImage(blob, product));
        } catch (IOException | SQLException e) {
            throw new InvalidImageException(
                    "No se pudo procesar la imagen del producto");
        }
    }
}
}