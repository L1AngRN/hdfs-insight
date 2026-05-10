package com.example.hdfsmanager.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class StorageUnitUtils {

    private StorageUnitUtils() {
    }

    public static double usedPercent(long usedBytes, long capacityBytes) {
        if (capacityBytes <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(usedBytes * 100.0 / capacityBytes)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
