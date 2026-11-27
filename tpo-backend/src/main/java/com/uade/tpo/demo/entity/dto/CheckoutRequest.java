package com.uade.tpo.demo.entity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Los datos del pago que manda el comprador al confirmar la compra.
 *
 * El pago es SIMULADO: el enunciado pide el checkout "sin procesamiento de
 * pago", así que no hay ningún cobro real. Igual lo tratamos como si fueran
 * datos sensibles de verdad: el número completo y el código de seguridad se
 * usan solo para validar y NO se guardan en ningún lado. De la tarjeta, la
 * orden se queda únicamente con la marca y los últimos 4 números.
 *
 * Estas anotaciones validan el formato. Lo que no se puede chequear con una
 * anotación (que el número sea válido, que la tarjeta no esté vencida, las
 * cuotas) lo valida PaymentServiceImpl.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutRequest {

    @NotBlank(message = "El medio de pago es obligatorio")
    @Pattern(regexp = "CREDIT_CARD|DEBIT_CARD", message = "El medio de pago tiene que ser CREDIT_CARD o DEBIT_CARD")
    private String paymentMethod;

    @NotBlank(message = "El nombre del titular es obligatorio")
    @Size(max = 60, message = "El nombre del titular puede tener hasta 60 caracteres")
    private String cardHolder;

    @NotBlank(message = "El número de tarjeta es obligatorio")
    @Pattern(regexp = "\\d{13,19}", message = "El número de tarjeta tiene que tener entre 13 y 19 dígitos")
    private String cardNumber;

    @NotNull(message = "El mes de vencimiento es obligatorio")
    @Min(value = 1, message = "El mes de vencimiento va de 1 a 12")
    @Max(value = 12, message = "El mes de vencimiento va de 1 a 12")
    private Integer expiryMonth;

    @NotNull(message = "El año de vencimiento es obligatorio")
    @Min(value = 2000, message = "El año de vencimiento tiene que tener 4 dígitos")
    @Max(value = 2099, message = "El año de vencimiento tiene que tener 4 dígitos")
    private Integer expiryYear;

    @NotBlank(message = "El código de seguridad es obligatorio")
    @Pattern(regexp = "\\d{3,4}", message = "El código de seguridad tiene que tener 3 o 4 dígitos")
    private String cvv;

    /** Cantidad de cuotas. Si no viene, se paga en una sola. */
    @Min(value = 1, message = "Las cuotas tienen que ser al menos 1")
    private Integer installments;
}
