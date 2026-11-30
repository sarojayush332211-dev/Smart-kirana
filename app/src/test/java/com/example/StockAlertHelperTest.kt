package com.example

import com.example.data.model.Product
import com.example.util.StockAlertLevel
import com.example.util.buildLowStockSignature
import com.example.util.buildLowStockSummaryLine
import com.example.util.collectLowStockAlerts
import com.example.util.evaluateProductStockLevel
import com.example.util.isProductLowStock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockAlertHelperTest {

    @Test
    fun evaluateProductStockLevel_handlesOutLowAndNormalCorrectly() {
        val outZero = Product(id = "p1", name = "Sugar", stockQty = 0.0, lowStockThreshold = 5.0)
        val outNegative = Product(id = "p2", name = "Salt", stockQty = -2.0, lowStockThreshold = 5.0)
        val atThreshold = Product(id = "p3", name = "Toor Dal", stockQty = 5.0, lowStockThreshold = 5.0)
        val belowThreshold = Product(id = "p4", name = "Rice", stockQty = 2.5, lowStockThreshold = 5.0)
        val aboveThreshold = Product(id = "p5", name = "Oil", stockQty = 6.0, lowStockThreshold = 5.0)
        val zeroThresholdPositiveStock = Product(id = "p6", name = "Tea", stockQty = 1.0, lowStockThreshold = 0.0)

        assertEquals(StockAlertLevel.OUT_OF_STOCK, evaluateProductStockLevel(outZero))
        assertEquals(StockAlertLevel.OUT_OF_STOCK, evaluateProductStockLevel(outNegative))
        assertEquals(StockAlertLevel.LOW_STOCK, evaluateProductStockLevel(atThreshold))
        assertEquals(StockAlertLevel.LOW_STOCK, evaluateProductStockLevel(belowThreshold))
        assertEquals(StockAlertLevel.NORMAL, evaluateProductStockLevel(aboveThreshold))
        assertEquals(StockAlertLevel.NORMAL, evaluateProductStockLevel(zeroThresholdPositiveStock))

        assertTrue(isProductLowStock(outZero))
        assertTrue(isProductLowStock(atThreshold))
        assertFalse(isProductLowStock(aboveThreshold))
    }

    @Test
    fun collectLowStockAlerts_sortsByUrgencyAndCalculatesDeficit() {
        val products = listOf(
            Product(id = "1", name = "Normal Flour", stockQty = 20.0, lowStockThreshold = 5.0, unit = "kg"),
            Product(id = "2", name = "Low Rice", stockQty = 4.0, lowStockThreshold = 5.0, unit = "kg"),
            Product(id = "3", name = "Critical Milk", stockQty = 1.0, lowStockThreshold = 10.0, unit = "L"),
            Product(id = "4", name = "Out Sugar", stockQty = 0.0, lowStockThreshold = 8.0, unit = "kg")
        )

        val alerts = collectLowStockAlerts(products)

        assertEquals(3, alerts.size)
        // Out-of-stock must appear first
        assertEquals("4", alerts[0].product.id)
        assertEquals(StockAlertLevel.OUT_OF_STOCK, alerts[0].level)
        assertEquals(8.0, alerts[0].deficitQty, 0.01)

        // Next most severe ratio (1/10 = 0.1 vs 4/5 = 0.8)
        assertEquals("3", alerts[1].product.id)
        assertEquals(StockAlertLevel.LOW_STOCK, alerts[1].level)
        assertEquals(9.0, alerts[1].deficitQty, 0.01)

        assertEquals("2", alerts[2].product.id)
        assertEquals(1.0, alerts[2].deficitQty, 0.01)
    }

    @Test
    fun signaturesAndSummary_reflectChangesAccurately() {
        val initial = collectLowStockAlerts(
            listOf(
                Product(id = "p1", name = "Dal", stockQty = 0.0, lowStockThreshold = 5.0),
                Product(id = "p2", name = "Atta", stockQty = 3.0, lowStockThreshold = 5.0)
            )
        )
        val afterRestock = collectLowStockAlerts(
            listOf(
                Product(id = "p1", name = "Dal", stockQty = 10.0, lowStockThreshold = 5.0),
                Product(id = "p2", name = "Atta", stockQty = 3.0, lowStockThreshold = 5.0)
            )
        )

        assertEquals("1 out of stock, 1 below threshold", buildLowStockSummaryLine(initial))
        assertEquals("1 item at or below stock threshold", buildLowStockSummaryLine(afterRestock))
        assertNotEquals(buildLowStockSignature(initial), buildLowStockSignature(afterRestock))
        assertEquals("", buildLowStockSignature(emptyList()))
    }
}
