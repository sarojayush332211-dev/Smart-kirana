package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Bill
import com.example.data.model.BillItem
import com.example.data.model.CartItem
import com.example.data.model.Category
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.InventoryChangeType
import com.example.data.model.InventoryTransaction
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentType
import com.example.data.model.Product
import com.example.data.model.ShopSettings
import com.example.data.model.Society
import com.example.data.model.UiState
import com.example.data.preferences.LowStockPreferences
import com.example.data.preferences.LowStockSettings
import com.example.data.repository.KiranaRepository
import com.example.util.LowStockItemAlert
import com.example.util.StockAlertLevel
import com.example.util.collectLowStockAlerts
import com.example.util.evaluateProductStockLevel
import com.example.util.formatQty
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class KiranaShopData(
    val settings: ShopSettings = ShopSettings(),
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val societies: List<Society> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val billItems: List<BillItem> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val inventoryTransactions: List<InventoryTransaction> = emptyList()
)

data class BillingDraftState(
    val customerType: CustomerType = CustomerType.NORMAL,
    val selectedCustomerId: String = "",
    val walkInName: String = "",
    val walkInPhone: String = "",
    val cartItems: List<CartItem> = emptyList(),
    val discountText: String = "",
    val gstEnabledOverride: Boolean? = null,
    val gstPercentText: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val paidAmountText: String = "",
    val isSaving: Boolean = false
)

class KiranaViewModel(
    private val repository: KiranaRepository,
    val currentUserId: String,
    private val lowStockPreferences: LowStockPreferences? = null
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private val _pendingUnknownBarcode = MutableStateFlow<String?>(null)
    val pendingUnknownBarcode: StateFlow<String?> = _pendingUnknownBarcode.asStateFlow()

    private val _billingDraft = MutableStateFlow(BillingDraftState())
    val billingDraft: StateFlow<BillingDraftState> = _billingDraft.asStateFlow()

    private val _lastSavedBill = MutableStateFlow<Bill?>(null)
    val lastSavedBill: StateFlow<Bill?> = _lastSavedBill.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultShopSetup(currentUserId)
        }
    }

    private fun <T> Flow<T>.toSafeUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("KiranaVM", "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val part1Flow = combine(
        repository.observeShopSettings(currentUserId),
        repository.observeCategories(currentUserId),
        repository.observeProducts(currentUserId),
        repository.observeSocieties(currentUserId),
        repository.observeCustomers(currentUserId)
    ) { settings, categories, products, societies, customers ->
        Triple(settings to categories, products, societies to customers)
    }

    private val part2Flow = combine(
        repository.observeBills(currentUserId),
        repository.observeBillItems(currentUserId),
        repository.observePayments(currentUserId),
        repository.observeInventoryTransactions(currentUserId)
    ) { bills, billItems, payments, invTx ->
        listOf(bills, billItems, payments, invTx)
    }

    @Suppress("UNCHECKED_CAST")
    val shopState: StateFlow<UiState<KiranaShopData>> = combine(part1Flow, part2Flow) { p1, p2 ->
        KiranaShopData(
            settings = p1.first.first,
            categories = p1.first.second,
            products = p1.second,
            societies = p1.third.first,
            customers = p1.third.second,
            bills = p2[0] as List<Bill>,
            billItems = p2[1] as List<BillItem>,
            payments = p2[2] as List<Payment>,
            inventoryTransactions = p2[3] as List<InventoryTransaction>
        )
    }.toSafeUiState("shop data")

    val lowStockSettings: StateFlow<LowStockSettings> =
        (lowStockPreferences?.settingsFlow ?: MutableStateFlow(LowStockSettings()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = LowStockSettings()
            )

    val lowStockAlerts: StateFlow<List<LowStockItemAlert>> = shopState
        .map { state ->
            when (state) {
                is UiState.Success -> collectLowStockAlerts(state.data.products)
                else -> emptyList()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private fun currentData(): KiranaShopData? =
        (shopState.value as? UiState.Success)?.data

    fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    fun setPendingUnknownBarcode(barcode: String?) {
        _pendingUnknownBarcode.value = barcode
    }

    fun dismissSavedBillSheet() {
        _lastSavedBill.value = null
    }

    // --- Billing Draft Operations ---

    fun setBillingCustomerType(type: CustomerType) {
        _billingDraft.update {
            it.copy(
                customerType = type,
                selectedCustomerId = "",
                paymentStatus = if (type == CustomerType.NORMAL && it.paymentStatus != PaymentStatus.PAID && it.selectedCustomerId.isBlank()) {
                    PaymentStatus.PAID
                } else it.paymentStatus
            )
        }
    }

    fun selectBillingCustomer(customer: Customer?) {
        _billingDraft.update {
            it.copy(
                customerType = if (customer != null) CustomerType.fromRaw(customer.customerType) else it.customerType,
                selectedCustomerId = customer?.id ?: ""
            )
        }
    }

    fun updateWalkInDetails(name: String, phone: String) {
        _billingDraft.update { it.copy(walkInName = name, walkInPhone = phone) }
    }

    fun addProductToCart(product: Product, quantity: Double = 1.0) {
        if (quantity <= 0.0) return
        _billingDraft.update { state ->
            val existingIdx = state.cartItems.indexOfFirst { it.product.id == product.id }
            val updated = if (existingIdx >= 0) {
                state.cartItems.toMutableList().apply {
                    val cur = this[existingIdx]
                    this[existingIdx] = cur.copy(product = product, quantity = cur.quantity + quantity)
                }
            } else {
                state.cartItems + CartItem(product = product, quantity = quantity)
            }
            state.copy(cartItems = updated)
        }
        emitMessage("Added ${product.name} to bill")
    }

    fun updateCartItemQuantity(productId: String, newQty: Double) {
        _billingDraft.update { state ->
            val updated = if (newQty <= 0.0) {
                state.cartItems.filterNot { it.product.id == productId }
            } else {
                state.cartItems.map {
                    if (it.product.id == productId) it.copy(quantity = newQty) else it
                }
            }
            state.copy(cartItems = updated)
        }
    }

    fun removeFromCart(productId: String) {
        _billingDraft.update { state ->
            state.copy(cartItems = state.cartItems.filterNot { it.product.id == productId })
        }
    }

    fun clearCart() {
        _billingDraft.value = BillingDraftState()
    }

    fun updateBillingCharges(discountText: String, gstEnabled: Boolean?, gstPercentText: String) {
        _billingDraft.update {
            it.copy(
                discountText = discountText,
                gstEnabledOverride = gstEnabled,
                gstPercentText = gstPercentText
            )
        }
    }

    fun updateBillingPayment(method: PaymentMethod, status: PaymentStatus, paidAmountText: String) {
        _billingDraft.update {
            it.copy(
                paymentMethod = method,
                paymentStatus = status,
                paidAmountText = paidAmountText
            )
        }
    }

    fun saveCurrentBill(onSuccess: (Bill) -> Unit = {}) {
        val data = currentData() ?: return
        val draft = _billingDraft.value
        if (draft.cartItems.isEmpty()) {
            emitMessage("Please add at least one product to the bill.")
            return
        }
        val selectedCustomer = data.customers.firstOrNull { it.id == draft.selectedCustomerId }
        val discount = draft.discountText.toDoubleOrNull() ?: 0.0
        val gstEnabled = draft.gstEnabledOverride ?: data.settings.gstEnabled
        val gstPercent = draft.gstPercentText.toDoubleOrNull() ?: data.settings.defaultGstPercent
        val paidInput = draft.paidAmountText.toDoubleOrNull() ?: 0.0

        viewModelScope.launch {
            _billingDraft.update { it.copy(isSaving = true) }
            val result = repository.saveBillAtomic(
                userId = currentUserId,
                cartItems = draft.cartItems,
                customerType = draft.customerType,
                selectedCustomer = selectedCustomer,
                walkInName = draft.walkInName,
                walkInPhone = draft.walkInPhone,
                discountAmount = discount,
                gstEnabled = gstEnabled,
                gstPercent = gstPercent,
                paymentMethod = draft.paymentMethod,
                paymentStatus = draft.paymentStatus,
                paidAmountInput = paidInput,
                allowNegativeStock = data.settings.allowNegativeStock
            )
            _billingDraft.update { it.copy(isSaving = false) }
            result.onSuccess { savedBill ->
                _lastSavedBill.value = savedBill
                _billingDraft.value = BillingDraftState()
                val newlyLowItems = draft.cartItems.mapNotNull { item ->
                    val predicted = item.product.copy(stockQty = item.product.stockQty - item.quantity)
                    val level = evaluateProductStockLevel(predicted)
                    if (level != StockAlertLevel.NORMAL) {
                        "${item.product.name} (${formatQty(predicted.stockQty)} ${item.product.unit})"
                    } else null
                }
                if (newlyLowItems.isNotEmpty() && lowStockSettings.value.notificationsEnabled) {
                    val preview = newlyLowItems.take(2).joinToString(", ")
                    val more = if (newlyLowItems.size > 2) " +${newlyLowItems.size - 2} more" else ""
                    emitMessage("Bill ${savedBill.billNumber} saved • Low stock: $preview$more")
                } else {
                    emitMessage("Bill ${savedBill.billNumber} saved!")
                }
                onSuccess(savedBill)
            }.onFailure { e ->
                emitMessage(e.message ?: "Failed to save bill.")
            }
        }
    }

    // --- Product & Inventory Operations ---

    fun findProductByBarcode(barcode: String): Product? {
        val clean = barcode.trim()
        if (clean.isEmpty()) return null
        return currentData()?.products?.firstOrNull { it.barcode.equals(clean, ignoreCase = true) }
    }

    fun saveProduct(product: Product, onSaved: (String) -> Unit = {}) {
        val products = currentData()?.products ?: emptyList()
        viewModelScope.launch {
            repository.saveProduct(currentUserId, product, products)
                .onSuccess { id ->
                    emitMessage(if (product.id.isBlank()) "Product saved!" else "Product updated!")
                    onSaved(id)
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not save product.") }
        }
    }

    fun adjustStock(
        productId: String,
        delta: Double,
        changeType: InventoryChangeType,
        note: String
    ) {
        val data = currentData()
        val allowNegative = data?.settings?.allowNegativeStock ?: false
        val targetProduct = data?.products?.firstOrNull { it.id == productId }
        viewModelScope.launch {
            repository.adjustProductStock(currentUserId, productId, delta, changeType, note, allowNegative)
                .onSuccess {
                    if (targetProduct != null && changeType == InventoryChangeType.ADJUSTMENT_SUB) {
                        val afterQty = targetProduct.stockQty - kotlin.math.abs(delta)
                        val predicted = targetProduct.copy(stockQty = afterQty)
                        val level = evaluateProductStockLevel(predicted)
                        if (level != StockAlertLevel.NORMAL && lowStockSettings.value.notificationsEnabled) {
                            emitMessage("Low stock alert: ${targetProduct.name} is now ${formatQty(afterQty)} ${targetProduct.unit}")
                            return@onSuccess
                        }
                    }
                    emitMessage("Stock adjusted successfully.")
                }
                .onFailure { e -> emitMessage(e.message ?: "Failed to adjust stock.") }
        }
    }

    fun setLowStockNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            lowStockPreferences?.setNotificationsEnabled(enabled)
            emitMessage(if (enabled) "Low-stock alerts enabled." else "Low-stock alerts muted.")
        }
    }

    fun updateDefaultLowStockThreshold(threshold: Double) {
        if (threshold < 0.0) {
            emitMessage("Threshold cannot be negative.")
            return
        }
        viewModelScope.launch {
            lowStockPreferences?.setDefaultThreshold(threshold)
            emitMessage("Default low-stock threshold saved (${formatQty(threshold)}).")
        }
    }

    fun applyThresholdToAllProducts(threshold: Double) {
        if (threshold < 0.0) {
            emitMessage("Threshold cannot be negative.")
            return
        }
        viewModelScope.launch {
            lowStockPreferences?.setDefaultThreshold(threshold)
            repository.applyLowStockThresholdToAllProducts(currentUserId, threshold)
                .onSuccess { count ->
                    emitMessage("Applied ≤ ${formatQty(threshold)} threshold to $count products.")
                }
                .onFailure { e ->
                    emitMessage(e.message ?: "Could not update product thresholds.")
                }
        }
    }

    fun dismissLowStockBanner(signature: String) {
        viewModelScope.launch {
            lowStockPreferences?.setDismissedBannerSignature(signature)
        }
    }

    fun markLowStockNotified(signature: String) {
        viewModelScope.launch {
            lowStockPreferences?.setLastNotifiedSignature(signature)
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(currentUserId, productId)
                .onSuccess { emitMessage("Product deleted.") }
                .onFailure { e -> emitMessage(e.message ?: "Could not delete product.") }
        }
    }

    fun saveCategory(name: String) {
        viewModelScope.launch {
            repository.saveCategory(currentUserId, name)
                .onSuccess { emitMessage("Category added.") }
                .onFailure { e -> emitMessage(e.message ?: "Could not add category.") }
        }
    }

    // --- Society & Customer Operations ---

    fun saveSociety(society: Society, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveSociety(currentUserId, society)
                .onSuccess { id ->
                    emitMessage(if (society.id.isBlank()) "Society added!" else "Society updated!")
                    onSaved(id)
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not save society.") }
        }
    }

    fun deleteSociety(societyId: String) {
        viewModelScope.launch {
            repository.deleteSociety(currentUserId, societyId)
                .onSuccess { emitMessage("Society deleted.") }
                .onFailure { e -> emitMessage(e.message ?: "Could not delete society.") }
        }
    }

    fun saveCustomer(customer: Customer, onSaved: (String) -> Unit = {}) {
        val existing = currentData()?.customers ?: emptyList()
        viewModelScope.launch {
            repository.saveCustomer(currentUserId, customer, existing)
                .onSuccess { id ->
                    emitMessage(if (customer.id.isBlank()) "Customer saved!" else "Customer updated!")
                    onSaved(id)
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not save customer.") }
        }
    }

    fun deleteCustomer(customerId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCustomer(currentUserId, customerId)
                .onSuccess {
                    emitMessage("Customer removed.")
                    onDeleted()
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not delete customer.") }
        }
    }

    // --- Udhaar & Payments ---

    fun recordPaymentOrUdhaar(
        customerId: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType,
        note: String,
        targetBillId: String = "",
        onSuccess: (Payment) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordCustomerPaymentOrUdhaar(
                userId = currentUserId,
                customerId = customerId,
                amount = amount,
                paymentMethod = paymentMethod,
                paymentType = paymentType,
                note = note,
                targetBillId = targetBillId
            ).onSuccess { payment ->
                emitMessage("Receipt ${payment.receiptNumber} recorded!")
                onSuccess(payment)
            }.onFailure { e ->
                emitMessage(e.message ?: "Could not record transaction.")
            }
        }
    }

    // --- Settings & Backup ---

    fun saveShopSettings(settings: ShopSettings) {
        viewModelScope.launch {
            repository.saveShopSettings(currentUserId, settings)
                .onSuccess { emitMessage("Shop settings saved!") }
                .onFailure { e -> emitMessage(e.message ?: "Failed to save settings.") }
        }
    }

    fun createBackupFile(context: Context): File? {
        val data = currentData() ?: return null
        return repository.buildBackupJsonFile(
            context = context,
            settings = data.settings,
            categories = data.categories,
            products = data.products,
            societies = data.societies,
            customers = data.customers,
            bills = data.bills,
            billItems = data.billItems,
            payments = data.payments,
            inventoryTx = data.inventoryTransactions
        )
    }
}
