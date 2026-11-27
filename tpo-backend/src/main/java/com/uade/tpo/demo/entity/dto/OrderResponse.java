package com.uade.tpo.demo.entity.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import com.uade.tpo.demo.entity.Order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderResponse {

    private Long id;
    private Long userId;
    private LocalDateTime date;
    private BigDecimal total;
    private List<OrderItemResponse> items;

    // --- Pago (null en las órdenes anteriores al pago simulado) ---
    private String paymentMethod;
    private String cardBrand;
    private String cardLast4;
    private Integer installments;
    /** Cuánto es cada cuota. Las cuotas son sin interés: total / cuotas. */
    private BigDecimal installmentAmount;
    private String paymentCode;

    public static OrderResponse from(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUser().getId())
                .date(order.getDate())
                .total(order.getTotal())
                .items(order.getItems().stream()
                        .map(OrderItemResponse::from)
                        .collect(Collectors.toList()))
                .paymentMethod(order.getPaymentMethod())
                .cardBrand(order.getCardBrand())
                .cardLast4(order.getCardLast4())
                .installments(order.getInstallments())
                .installmentAmount(order.getInstallments() == null ? null
                        : order.getTotal().divide(BigDecimal.valueOf(order.getInstallments()), 2,
                                RoundingMode.HALF_UP))
                .paymentCode(order.getPaymentCode())
                .build();
    }
}
