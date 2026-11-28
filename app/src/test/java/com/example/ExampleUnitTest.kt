package com.example

import com.example.data.model.Bill
import com.example.data.model.BillItem
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.ShopSettings
import com.example.util.buildCustomerWhatsAppStatement
import com.example.util.formatInr
import com.example.util.normalizeIndianPhoneForWhatsApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun formatInr_formatsIndianNumberingCorrectly() {
        assertEquals("₹1,25,450.5", formatInr(125450.5))
        assertEquals("₹0", formatInr(0.001))
    }

    @Test
    fun normalizeIndianPhone_normalizes10And11DigitNumbers() {
        assertEquals("919876543210", normalizeIndianPhoneForWhatsApp("98765 43210"))
        assertEquals("919876543210", normalizeIndianPhoneForWhatsApp("09876543210"))
        assertEquals("919876543210", normalizeIndianPhoneForWhatsApp("+91-9876543210"))
        assertNull(normalizeIndianPhoneForWhatsApp("12345"))
    }

    @Test
    fun buildCustomerWhatsAppStatement_includesSocietyRoomAndFinancialSummary() {
        val settings = ShopSettings(shopName = "Mahalaxmi Kirana")
        val customer = Customer(
            id = "c1",
            customerType = CustomerType.SOCIETY.name,
            name = "Ramesh Sharma",
            phone = "9876543210",
            societyName = "Shreeji Residency",
            buildingName = "A",
            roomNumber = "101",
            totalPurchases = 1500.0,
            totalPaid = 1000.0,
            pendingUdhaar = 500.0
        )
        val bill = Bill(
            id = "b1",
            billNumber = "SKM-0001",
            customerId = "c1",
            customerName = "Ramesh Sharma",
            grandTotal = 550.0,
            billDateMillis = 1730000000000L
        )
        val item = BillItem(
            id = "bi1",
            billId = "b1",
            productName = "Toor Dal",
            unit = "kg",
            quantity = 2.0,
            unitPrice = 150.0,
            lineTotal = 300.0
        )
        val msg = buildCustomerWhatsAppStatement(
            settings = settings,
            customer = customer,
            bills = listOf(bill),
            allBillItems = listOf(item),
            payments = emptyList(),
            dateRangeLabel = "This Month"
        )
        assertTrue(msg.contains("MAHALAXMI KIRANA"))
        assertTrue(msg.contains("Society: Shreeji Residency"))
        assertTrue(msg.contains("Room: A-101"))
        assertTrue(msg.contains("Toor Dal 2kg - ₹300"))
        assertTrue(msg.contains("Remaining Balance: ₹500"))
    }
}
