
package com.elysium.persistence;

/**
 * Operations supported inside a WAL transaction.
 */
public enum WalOperation {

    PUT((byte) 1),
    DELETE((byte) 2),
    ACCESS((byte) 3);

    private final byte code;

    WalOperation(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public static WalOperation fromCode(byte code) {
        for (WalOperation operation : values()) {
            if (operation.code == code) {
                return operation;
            }
        }

        throw new IllegalArgumentException(
                "Unknown WAL operation code: " + code
        );
    }
}
