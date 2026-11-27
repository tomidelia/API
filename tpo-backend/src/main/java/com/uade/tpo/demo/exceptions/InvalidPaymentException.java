package com.uade.tpo.demo.exceptions;

/**
 * Los datos del pago no son válidos (número de tarjeta inexistente, tarjeta
 * vencida, cuotas que no se ofrecen...). Se traduce a un HTTP 400 en el
 * GlobalExceptionHandler.
 */
public class InvalidPaymentException extends Exception {

    public InvalidPaymentException(String message) {
        super(message);
    }
}
