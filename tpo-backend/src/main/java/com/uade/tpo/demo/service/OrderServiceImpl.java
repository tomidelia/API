package com.uade.tpo.demo.service;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.uade.tpo.demo.entity.Cart;
import com.uade.tpo.demo.entity.CartItem;
import com.uade.tpo.demo.entity.Order;
import com.uade.tpo.demo.entity.OrderItem;
import com.uade.tpo.demo.entity.Product;
import com.uade.tpo.demo.entity.dto.CheckoutRequest;
import com.uade.tpo.demo.entity.dto.OrderResponse;
import com.uade.tpo.demo.entity.dto.PaymentResult;
import com.uade.tpo.demo.exceptions.EmptyCartException;
import com.uade.tpo.demo.exceptions.InsufficientStockException;
import com.uade.tpo.demo.exceptions.InvalidPaymentException;
import com.uade.tpo.demo.exceptions.OrderNotFoundException;
import com.uade.tpo.demo.exceptions.PaymentRejectedException;
import com.uade.tpo.demo.exceptions.UserNotFoundException;
import com.uade.tpo.demo.repository.CartRepository;
import com.uade.tpo.demo.repository.OrderRepository;
import com.uade.tpo.demo.repository.ProductRepository;
import com.uade.tpo.demo.repository.UserRepository;

@Service
public class OrderServiceImpl implements OrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    // La pasarela de pago. Se inyecta la interfaz: hoy es el simulador, pero
    // el checkout no depende de eso.
    @Autowired
    private PaymentService paymentService;

    /**
     * Checkout con pago simulado:
     * 1) valida que el carrito tenga productos,
     * 2) valida el stock de cada línea,
     * 3) calcula el total aplicando los descuentos vigentes,
     * 4) descuenta el stock,
     * 5) cobra con la pasarela (simulada), y
     * 6) vacía el carrito.
     *
     * Va todo en una única transacción: si falla una línea o si la tarjeta se
     * rechaza, el @Transactional deshace todo. No se descuenta stock de
     * ningún producto y no queda una orden a medias.
     */
    @Override
    @Transactional(rollbackFor = Throwable.class)
    public OrderResponse checkout(Long userId, CheckoutRequest payment)
            throws UserNotFoundException, EmptyCartException, InsufficientStockException,
            InvalidPaymentException, PaymentRejectedException {

        if (!userRepository.existsById(userId))
            throw new UserNotFoundException("No existe el usuario con id " + userId);

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EmptyCartException("El carrito del usuario " + userId + " está vacío"));

        // PASO 1: no se puede comprar un carrito vacío.
        if (cart.getItems().isEmpty())
            throw new EmptyCartException("El carrito del usuario " + userId + " está vacío");

        Order order = new Order(cart.getUser());
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();

            // PASO 2: se revalida el stock. El carrito ya lo validó al agregar,
            // pero pudo pasar tiempo y otra persona pudo llevarse las unidades.
            if (product.getStock() < cartItem.getQuantity())
                throw new InsufficientStockException("Stock insuficiente para " + product.getName()
                        + ". Disponible: " + product.getStock() + ", solicitado: " + cartItem.getQuantity());

            // PASO 3: el OrderItem copia precio y descuento de ahora. Si mañana
            // cambia el precio del producto, esta orden no cambia.
            OrderItem orderItem = new OrderItem(order, product, cartItem.getQuantity());
            order.getItems().add(orderItem);
            total = total.add(orderItem.getSubtotal());

            // PASO 4: se descuenta el stock. Si una línea posterior falla en el
            // paso 2, el @Transactional revierte también este descuento.
            product.setStock(product.getStock() - cartItem.getQuantity());
            productRepository.save(product);
        }

        order.setTotal(total);

        // PASO 5: se cobra. Va después de validar el stock de todas las
        // líneas, así no se le cobra a nadie una compra que no se puede
        // entregar. Si la tarjeta se rechaza, la excepción hace que el
        // @Transactional deshaga el descuento de stock del paso 4.
        PaymentResult paid = paymentService.charge(payment);
        order.setPaymentMethod(payment.getPaymentMethod());
        order.setCardBrand(paid.cardBrand());
        order.setCardLast4(paid.cardLast4());
        order.setInstallments(paid.installments());
        order.setPaymentCode(paid.authorizationCode());

        Order saved = orderRepository.save(order);

        // PASO 6: el carrito ya se convirtió en orden, queda vacío.
        cart.getItems().clear();
        cartRepository.save(cart);

        return OrderResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByUser(Long userId, PageRequest pageRequest) throws UserNotFoundException {
        if (!userRepository.existsById(userId))
            throw new UserNotFoundException("No existe el usuario con id " + userId);

        return orderRepository.findByUserIdOrderByDateDesc(userId, pageRequest).map(OrderResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId, Long userId) throws OrderNotFoundException {
        // Se filtra por usuario antes de responder: si la orden es de otro,
        // devuelve 404 igual que si no existiera.
        Order order = orderRepository.findById(orderId)
                .filter(o -> o.getUser().getId().equals(userId))
                .orElseThrow(() -> new OrderNotFoundException("No existe la orden con id " + orderId));

        return OrderResponse.from(order);
    }
}
