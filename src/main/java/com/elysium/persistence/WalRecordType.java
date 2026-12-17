package com.elysium.persistence;

/**
 * Supported WAL record types.
 */
public enum WalRecordType {

    TRANSACTION((byte) 1);

    private final byte code;

    WalRecordType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    static WalRecordType fromCode(byte code) {

        for (WalRecordType type : values()) {
            if (type.code == code) {
                return type;
            }
        }

        throw new IllegalArgumentException(
                "Unknown WAL record type: " + code
        );
    }
}