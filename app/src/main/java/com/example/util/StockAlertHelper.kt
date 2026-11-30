package com.example.util

import com.example.data.model.Product

enum class StockAlertLevel {
    NORMAL,
    LOW_STOCK,
    OUT_OF_STOCK
}

data class LowStockItemAlert(
    val product: Product,
    val level: StockAlertLevel,
    val threshold: Double,
    val deficitQty: Double
)

fun evaluateProductStockLevel(product: Product): StockAlertLevel {
    return when {
        product.stockQty <= 0.0 -> StockAlertLevel.OUT_OF_STOCK
        product.lowStockThreshold > 0.0 && product.stockQty <= product.lowStockThreshold -> StockAlertLevel.LOW_STOCK
        else -> StockAlertLevel.NORMAL
    }
}

fun isProductLowStock(product: Product): Boolean =
    evaluateProductStockLevel(product) != StockAlertLevel.NORMAL

fun collectLowStockAlerts(products: List<Product>): List<LowStockItemAlert> {
    return products.mapNotNull { product ->
        val level = evaluateProductStockLevel(product)
        if (level == StockAlertLevel.NORMAL) return@mapNotNull null
        val threshold = product.lowStockThreshold.coerceAtLeast(0.0)
        val deficit = (threshold - product.stockQty).coerceAtLeast(0.0)
        LowStockItemAlert(
            product = product,
            level = level,
            threshold = threshold,
            deficitQty = deficit
        )
    }.sortedWith(
        compareBy<LowStockItemAlert> { alert ->
            when (alert.level) {
                StockAlertLevel.OUT_OF_STOCK -> 0
                StockAlertLevel.LOW_STOCK -> 1
                StockAlertLevel.NORMAL -> 2
            }
        }.thenBy { alert ->
            if (alert.threshold > 0.0) alert.product.stockQty / alert.threshold else alert.product.stockQty
        }.thenBy { it.product.name.lowercase() }
    )
}

fun buildLowStockSignature(alerts: List<LowStockItemAlert>): String {
    if (alerts.isEmpty()) return ""
    return alerts.joinToString("|") { alert ->
        "${alert.product.id}:${alert.level.name}:${formatQty(alert.product.stockQty)}:${formatQty(alert.threshold)}"
    }
}

fun buildLowStockSummaryLine(alerts: List<LowStockItemAlert>): String {
    if (alerts.isEmpty()) return "All products are above their stock thresholds."
    val outCount = alerts.count { it.level == StockAlertLevel.OUT_OF_STOCK }
    val lowCount = alerts.count { it.level == StockAlertLevel.LOW_STOCK }
    return when {
        outCount > 0 && lowCount > 0 -> "$outCount out of stock, $lowCount below threshold"
        outCount > 0 -> "$outCount ${if (outCount == 1) "item" else "items"} out of stock"
        else -> "$lowCount ${if (lowCount == 1) "item" else "items"} at or below stock threshold"
    }
}
