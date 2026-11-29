package com.voyagecraft.packageservice.exception;

public class InvalidPackageRequestException extends RuntimeException {
    public InvalidPackageRequestException(String message) {
        super(message);
    }
}

