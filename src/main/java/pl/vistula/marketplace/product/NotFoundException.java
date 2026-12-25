package pl.vistula.marketplace.product;

/** Turned into a 404 response by ApiExceptionHandler. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
