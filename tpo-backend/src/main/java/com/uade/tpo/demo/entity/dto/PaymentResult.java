package com.uade.tpo.demo.entity.dto;

/**
 * Lo que devuelve la pasarela de pago (simulada) cuando aprueba un cobro.
 *
 * Fijate que no trae el número completo de la tarjeta ni el código de
 * seguridad: solo lo que se puede guardar sin riesgo y mostrar en el
 * comprobante ("VISA terminada en 1111").
 *
 * @param cardBrand         VISA, MASTERCARD, AMEX o TARJETA si no se reconoce.
 * @param cardLast4         los últimos 4 números de la tarjeta.
 * @param installments      en cuántas cuotas se pagó.
 * @param authorizationCode el código de la operación, como el que da un posnet.
 */
public record PaymentResult(
        String cardBrand,
        String cardLast4,
        int installments,
        String authorizationCode) {
}
