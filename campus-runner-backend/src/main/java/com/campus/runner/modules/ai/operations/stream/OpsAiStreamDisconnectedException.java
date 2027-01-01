package com.campus.runner.modules.ai.operations.stream;

public class OpsAiStreamDisconnectedException extends RuntimeException {

    public OpsAiStreamDisconnectedException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }
}
