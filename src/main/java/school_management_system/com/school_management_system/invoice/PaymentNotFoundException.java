package school_management_system.com.school_management_system.invoice;

import org.springframework.http.HttpStatus;

import school_management_system.com.school_management_system.common.exception.ApiException;

public class PaymentNotFoundException extends ApiException {

    public PaymentNotFoundException(Long paymentId) {
        super(HttpStatus.NOT_FOUND, "Payment not found with id " + paymentId);
    }
}
