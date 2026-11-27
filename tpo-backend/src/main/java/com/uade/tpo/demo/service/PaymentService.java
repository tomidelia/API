package com.uade.tpo.demo.service;

import com.uade.tpo.demo.entity.dto.CheckoutRequest;
import com.uade.tpo.demo.entity.dto.PaymentResult;
import com.uade.tpo.demo.exceptions.InvalidPaymentException;
import com.uade.tpo.demo.exceptions.PaymentRejectedException;

/**
 * La pasarela de pago. Hoy la implementación es un simulador (no cobra nada),
 * pero como el checkout depende de esta interfaz y no de la clase concreta,
 * si un día se conectara una pasarela real se cambia la implementación y el
 * checkout no se entera.
 */
public interface PaymentService {

    /**
     * Valida los datos de la tarjeta y "cobra".
     *
     * @throws InvalidPaymentException  si los datos no son válidos (400).
     * @throws PaymentRejectedException si la pasarela rechaza el cobro (402).
     */
    public PaymentResult charge(CheckoutRequest payment)
            throws InvalidPaymentException, PaymentRejectedException;
}
