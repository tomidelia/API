package com.uade.tpo.demo.exceptions;

/**
 * Los datos del pago estaban bien, pero la pasarela (simulada) rechazó el
 * cobro, por ejemplo por fondos insuficientes. Se traduce a un HTTP 402
 * "Payment Required" en el GlobalExceptionHandler: es el código que usan las
 * pasarelas de pago reales para avisar que la tarjeta fue rechazada.
 */
public class PaymentRejectedException extends Exception {

    public PaymentRejectedException(String message) {
        super(message);
    }
}
