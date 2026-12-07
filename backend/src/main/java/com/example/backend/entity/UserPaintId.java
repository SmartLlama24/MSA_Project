package com.example.backend.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class UserPaintId implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID userId;
    private UUID paintId;

    public UserPaintId() {
    }

    public UserPaintId(UUID userId, UUID paintId) {
        this.userId = userId;
        this.paintId = paintId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserPaintId that)) {
            return false;
        }
        return Objects.equals(userId, that.userId) && Objects.equals(paintId, that.paintId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, paintId);
    }
}
