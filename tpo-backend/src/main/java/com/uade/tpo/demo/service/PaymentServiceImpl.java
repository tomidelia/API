package com.uade.tpo.demo.service;

import java.security.SecureRandom;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.uade.tpo.demo.entity.dto.CheckoutRequest;
import com.uade.tpo.demo.entity.dto.PaymentResult;
import com.uade.tpo.demo.exceptions.InvalidPaymentException;
import com.uade.tpo.demo.exceptions.PaymentRejectedException;

/**
 * Pasarela de pago SIMULADA.
 *
 * El enunciado pide el checkout "sin procesamiento de pago", así que acá no se
 * cobra nada ni se habla con ningún banco. Lo que sí hace es comportarse como
 * una pasarela de verdad en modo de prueba:
 *
 * 1) Valida el número con el algoritmo de Luhn, el mismo que usan todas las
 *    tarjetas para detectar un número mal tipeado.
 * 2) Rechaza tarjetas vencidas y códigos de seguridad que no corresponden.
 * 3) Controla las cuotas: débito en una sola, crédito en 1, 3, 6 o 12.
 * 4) Tiene tarjetas de prueba que siempre se rechazan, igual que las de
 *    prueba de Mercado Pago o Stripe, para poder mostrar un pago rechazado.
 * 5) Si todo está bien, aprueba y devuelve un código de autorización.
 */
@Service
public class PaymentServiceImpl implements PaymentService {

    /** Tarjetas de prueba que el simulador rechaza siempre, con su motivo. */
    private static final Map<String, String> REJECTED_TEST_CARDS = Map.of(
            "4000000000000002", "la tarjeta fue rechazada por el banco emisor",
            "4000000000009995", "la tarjeta no tiene fondos suficientes");

    /** Las cuotas sin interés que ofrece la tienda con tarjeta de crédito. */
    private static final Set<Integer> ALLOWED_INSTALLMENTS = Set.of(1, 3, 6, 12);

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public PaymentResult charge(CheckoutRequest payment)
            throws InvalidPaymentException, PaymentRejectedException {

        String number = payment.getCardNumber();

        // 1) ¿Es un número de tarjeta posible?
        if (!passesLuhn(number))
            throw new InvalidPaymentException("El número de tarjeta no es válido. Revisá que esté bien escrito");

        // 2) ¿Está vencida? Una tarjeta vence al terminar el mes que dice.
        YearMonth expiry = YearMonth.of(payment.getExpiryYear(), payment.getExpiryMonth());
        if (expiry.isBefore(YearMonth.now()))
            throw new InvalidPaymentException("La tarjeta está vencida");

        // American Express usa 4 dígitos de seguridad; las demás, 3.
        String brand = detectBrand(number);
        int cvvLength = "AMEX".equals(brand) ? 4 : 3;
        if (payment.getCvv().length() != cvvLength)
            throw new InvalidPaymentException("El código de seguridad de esta tarjeta tiene " + cvvLength + " dígitos");

        // 3) Cuotas.
        int installments = payment.getInstallments() == null ? 1 : payment.getInstallments();
        if ("DEBIT_CARD".equals(payment.getPaymentMethod()) && installments != 1)
            throw new InvalidPaymentException("Con tarjeta de débito se paga en una sola cuota");
        if (!ALLOWED_INSTALLMENTS.contains(installments))
            throw new InvalidPaymentException("Las cuotas pueden ser 1, 3, 6 o 12");

        // 4) Tarjetas de prueba que se rechazan.
        String rejection = REJECTED_TEST_CARDS.get(number);
        if (rejection != null)
            throw new PaymentRejectedException("El pago fue rechazado: " + rejection + ". Probá con otra tarjeta");

        // 5) Aprobado. Del número solo viajan los últimos 4.
        return new PaymentResult(brand, number.substring(number.length() - 4), installments,
                newAuthorizationCode());
    }

    /**
     * Algoritmo de Luhn: desde la derecha, se duplica un dígito sí y uno no
     * (si el doble pasa de 9 se le resta 9) y se suma todo. Si la suma es
     * múltiplo de 10, el número es válido.
     */
    private boolean passesLuhn(String number) {
        int sum = 0;
        boolean duplicate = false;

        for (int i = number.length() - 1; i >= 0; i--) {
            int digit = number.charAt(i) - '0';
            if (duplicate) {
                digit *= 2;
                if (digit > 9)
                    digit -= 9;
            }
            sum += digit;
            duplicate = !duplicate;
        }
        return sum % 10 == 0;
    }

    /** La marca sale de los primeros dígitos de la tarjeta. */
    private String detectBrand(String number) {
        if (number.startsWith("4"))
            return "VISA";
        if (number.startsWith("34") || number.startsWith("37"))
            return "AMEX";

        int firstTwo = Integer.parseInt(number.substring(0, 2));
        int firstFour = Integer.parseInt(number.substring(0, 4));
        if ((firstTwo >= 51 && firstTwo <= 55) || (firstFour >= 2221 && firstFour <= 2720))
            return "MASTERCARD";

        return "TARJETA";
    }

    /** Un código como "SIM-7KQ2M9XA". El SIM deja claro que es una simulación. */
    private String newAuthorizationCode() {
        String characters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder code = new StringBuilder("SIM-");
        for (int i = 0; i < 8; i++)
            code.append(characters.charAt(RANDOM.nextInt(characters.length())));
        return code.toString();
    }
}
