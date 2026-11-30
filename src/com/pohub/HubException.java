package com.pohub;

/**
 * Base class of all application errors. The specific error situations are
 * small nested classes, so the whole error family lives in one file.
 */
@SuppressWarnings("serial")
public class HubException extends Exception {

    public HubException(String message) {
        super(message);
    }

    public HubException(String message, Throwable cause) {
        super(message, cause);
    }

    /** A supplier ID that already exists is registered again. */
    @SuppressWarnings("serial")
    public static class DuplicateSupplier extends HubException {
        public DuplicateSupplier(String supplierId) {
            super("Supplier ID '" + supplierId + "' already exists. Supplier IDs must be unique.");
        }
    }

    /** An action is not allowed in the current state of a purchase order. */
    @SuppressWarnings("serial")
    public static class InvalidStatus extends HubException {
        public InvalidStatus(String message) {
            super(message);
        }
    }

    /** The received quantity is greater than the outstanding quantity. */
    @SuppressWarnings("serial")
    public static class ExcessQuantity extends HubException {
        public ExcessQuantity(String product, int received, int outstanding) {
            super("Excess quantity rejected for '" + product + "': received " + received
                    + " but only " + outstanding + " still outstanding.");
        }
    }

    /** A purchase order number does not exist in the database. */
    @SuppressWarnings("serial")
    public static class OrderNotFound extends HubException {
        public OrderNotFound(int poId) {
            super("Purchase order PO-" + poId + " was not found.");
        }
    }

    /** Input is empty, not a number, not a valid date or breaks a rule. */
    @SuppressWarnings("serial")
    public static class InvalidInput extends HubException {
        public InvalidInput(String message) {
            super(message);
        }
    }

    /** Wraps an SQLException so the other classes only deal with HubException. */
    @SuppressWarnings("serial")
    public static class Database extends HubException {
        public Database(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
