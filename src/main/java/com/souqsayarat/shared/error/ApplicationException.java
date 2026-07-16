package com.souqsayarat.shared.error;

public class ApplicationException extends RuntimeException {

    private final ErrorType type;

    /**
     * Creates an application failure with a transport-neutral category and safe message.
     *
     * @param type error category used by transport adapters
     * @param message user-facing error description
     */
    public ApplicationException(ErrorType type, String message) {
        super(message);
        this.type = type;
    }

    /**
     * Returns the error category used to map this failure at system boundaries.
     *
     * @return application error category
     */
    public ErrorType type() {
        return type;
    }
}
