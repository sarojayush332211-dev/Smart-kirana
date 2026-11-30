package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Bill
import com.example.data.model.BillItem
import com.example.data.model.CartItem
import com.example.data.model.Category
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.InventoryChangeType
import com.example.data.model.InventoryTransaction
import com.example.data.model.InvoiceFormat
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentType
import com.example.data.model.Product
import com.example.data.model.ShopSettings
import com.example.data.model.Society
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToLong

class KiranaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed; cancelling write." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(
        userId: String,
        collectionName: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeShopSettings(userId: String): Flow<ShopSettings> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/shop"
        emitAll(
            userDoc(uid).collection("settings").document("shop")
                .snapshots()
                .map { snap ->
                    snap.toObject(ShopSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: ShopSettings(userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<List<Category>> =
        observeCollection<Category>(userId, "categories").map { list -> list.sortedBy { it.name.lowercase() } }

    fun observeProducts(userId: String): Flow<List<Product>> =
        observeCollection<Product>(userId, "products").map { list -> list.sortedBy { it.name.lowercase() } }

    fun observeSocieties(userId: String): Flow<List<Society>> =
        observeCollection<Society>(userId, "societies").map { list -> list.sortedBy { it.name.lowercase() } }

    fun observeCustomers(userId: String): Flow<List<Customer>> =
        observeCollection<Customer>(userId, "customers").map { list -> list.sortedBy { it.name.lowercase() } }

    fun observeBills(userId: String): Flow<List<Bill>> =
        observeCollection<Bill>(userId, "bills").map { list -> list.sortedByDescending { it.billDateMillis } }

    fun observeBillItems(userId: String): Flow<List<BillItem>> =
        observeCollection<BillItem>(userId, "billItems").map { list -> list.sortedByDescending { it.billDateMillis } }

    fun observePayments(userId: String): Flow<List<Payment>> =
        observeCollection<Payment>(userId, "payments").map { list -> list.sortedByDescending { it.paidAtMillis } }

    fun observeInventoryTransactions(userId: String): Flow<List<InventoryTransaction>> =
        observeCollection<InventoryTransaction>(userId, "inventoryTransactions")
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    suspend fun ensureDefaultShopSetup(userId: String): Result<Unit> {
        var path = "users/$userId/settings/shop"
        return try {
            val uid = requireUserId(userId)
            val settingsRef = userDoc(uid).collection("settings").document("shop")
            path = settingsRef.path
            val snap = settingsRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to "Smart Kirana Store",
                    "shopAddress" to "",
                    "shopPhone" to "",
                    "shopLogoUri" to "",
                    "gstEnabled" to false,
                    "defaultGstPercent" to 5.0,
                    "invoicePrefix" to "SKM",
                    "invoiceFormat" to InvoiceFormat.STANDARD.name,
                    "currencySymbol" to "₹",
                    "defaultLanguage" to "English",
                    "supportPhonePrimary" to "",
                    "supportPhoneSecondary" to "",
                    "supportEmail" to "",
                    "allowNegativeStock" to false,
                    "nextBillSeq" to 1L,
                    "nextReceiptSeq" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                settingsRef.set(payload).await()
            }

            // Ensure basic grocery categories exist on first launch so adding products is effortless
            val catSnap = userDoc(uid).collection("categories").limit(1).get().await()
            if (catSnap.isEmpty) {
                val defaults = listOf(
                    "Grains & Pulses" to "#16794B",
                    "Oil & Ghee" to "#C76D1B",
                    "Dairy & Bakery" to "#0B6B7C",
                    "Snacks & Biscuits" to "#7B4B94",
                    "Beverages" to "#2E7D32",
                    "Spices & Masala" to "#B83B2A",
                    "Personal & Home Care" to "#3D5A80"
                )
                val batch = db.batch()
                defaults.forEach { (name, color) ->
                    val ref = userDoc(uid).collection("categories").document()
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "name" to name,
                            "colorHex" to color,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveShopSettings(userId: String, settings: ShopSettings): Result<Unit> {
        var path = "users/$userId/settings/shop"
        return try {
            val uid = requireUserId(userId)
            val cleanName = settings.shopName.trim().ifEmpty { "Smart Kirana Store" }.take(100)
            val cleanPrefix = settings.invoicePrefix.trim().ifEmpty { "SKM" }.take(20)
            val cleanGst = settings.defaultGstPercent.coerceIn(0.0, 28.0)
            val ref = userDoc(uid).collection("settings").document("shop")
            path = ref.path
            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                ref.update(
                    mapOf(
                        "shopName" to cleanName,
                        "shopAddress" to settings.shopAddress.trim().take(300),
                        "shopPhone" to settings.shopPhone.trim().take(20),
                        "shopLogoUri" to settings.shopLogoUri.trim().take(500),
                        "gstEnabled" to settings.gstEnabled,
                        "defaultGstPercent" to cleanGst,
                        "invoicePrefix" to cleanPrefix,
                        "invoiceFormat" to InvoiceFormat.fromRaw(settings.invoiceFormat).name,
                        "currencySymbol" to settings.currencySymbol.trim().ifEmpty { "₹" }.take(5),
                        "defaultLanguage" to settings.defaultLanguage.trim().ifEmpty { "English" }.take(30),
                        "supportPhonePrimary" to settings.supportPhonePrimary.trim().take(20),
                        "supportPhoneSecondary" to settings.supportPhoneSecondary.trim().take(20),
                        "supportEmail" to settings.supportEmail.trim().take(100),
                        "allowNegativeStock" to settings.allowNegativeStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "shopName" to cleanName,
                        "shopAddress" to settings.shopAddress.trim().take(300),
                        "shopPhone" to settings.shopPhone.trim().take(20),
                        "shopLogoUri" to settings.shopLogoUri.trim().take(500),
                        "gstEnabled" to settings.gstEnabled,
                        "defaultGstPercent" to cleanGst,
                        "invoicePrefix" to cleanPrefix,
                        "invoiceFormat" to InvoiceFormat.fromRaw(settings.invoiceFormat).name,
                        "currencySymbol" to settings.currencySymbol.trim().ifEmpty { "₹" }.take(5),
                        "defaultLanguage" to settings.defaultLanguage.trim().ifEmpty { "English" }.take(30),
                        "supportPhonePrimary" to settings.supportPhonePrimary.trim().take(20),
                        "supportPhoneSecondary" to settings.supportPhoneSecondary.trim().take(20),
                        "supportEmail" to settings.supportEmail.trim().take(100),
                        "allowNegativeStock" to settings.allowNegativeStock,
                        "nextBillSeq" to settings.nextBillSeq.coerceAtLeast(1L),
                        "nextReceiptSeq" to settings.nextReceiptSeq.coerceAtLeast(1L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCategory(userId: String, name: String, colorHex: String = "#16794B"): Result<Unit> {
        var path = "users/$userId/categories"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
            val ref = userDoc(uid).collection("categories").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "colorHex" to colorHex.take(12),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        userId: String,
        product: Product,
        existingProducts: List<Product>
    ): Result<String> {
        var path = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val cleanName = product.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            val cleanBarcode = product.barcode.trim().take(64)
            if (cleanBarcode.isNotEmpty()) {
                val dup = existingProducts.firstOrNull {
                    it.barcode.equals(cleanBarcode, ignoreCase = true) && it.id != product.id
                }
                require(dup == null) {
                    "Barcode $cleanBarcode is already assigned to '${dup?.name}'."
                }
            }
            require(product.purchasePrice >= 0.0) { "Purchase price cannot be negative." }
            require(product.sellingPrice >= 0.0) { "Selling price cannot be negative." }
            require(product.lowStockThreshold >= 0.0) { "Low-stock alert threshold cannot be negative." }

            val cleanCategory = product.categoryName.trim().ifEmpty { "General" }.take(60)
            val cleanUnit = product.unit.trim().ifEmpty { "pcs" }.take(30)

            if (product.id.isBlank()) {
                val prodRef = userDoc(uid).collection("products").document()
                path = prodRef.path
                val batch = db.batch()
                batch.set(
                    prodRef,
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "barcode" to cleanBarcode,
                        "categoryId" to product.categoryId.trim().take(128),
                        "categoryName" to cleanCategory,
                        "purchasePrice" to round2(product.purchasePrice),
                        "sellingPrice" to round2(product.sellingPrice),
                        "stockQty" to round2(product.stockQty),
                        "lowStockThreshold" to round2(product.lowStockThreshold),
                        "unit" to cleanUnit,
                        "imageUri" to product.imageUri.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (product.stockQty != 0.0) {
                    val txRef = userDoc(uid).collection("inventoryTransactions").document()
                    batch.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to prodRef.id,
                            "productName" to cleanName,
                            "barcode" to cleanBarcode,
                            "changeType" to InventoryChangeType.OPENING.name,
                            "quantityDelta" to round2(product.stockQty),
                            "stockBefore" to 0.0,
                            "stockAfter" to round2(product.stockQty),
                            "referenceId" to prodRef.id,
                            "note" to "Opening stock",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                Result.success(prodRef.id)
            } else {
                val prodRef = userDoc(uid).collection("products").document(product.id)
                path = prodRef.path
                val oldSnap = prodRef.get().await()
                val oldStock = oldSnap.getDouble("stockQty") ?: 0.0
                val newStock = round2(product.stockQty)
                val delta = round2(newStock - oldStock)
                val batch = db.batch()
                batch.update(
                    prodRef,
                    mapOf(
                        "name" to cleanName,
                        "barcode" to cleanBarcode,
                        "categoryId" to product.categoryId.trim().take(128),
                        "categoryName" to cleanCategory,
                        "purchasePrice" to round2(product.purchasePrice),
                        "sellingPrice" to round2(product.sellingPrice),
                        "stockQty" to newStock,
                        "lowStockThreshold" to round2(product.lowStockThreshold),
                        "unit" to cleanUnit,
                        "imageUri" to product.imageUri.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (delta != 0.0) {
                    val txRef = userDoc(uid).collection("inventoryTransactions").document()
                    val changeType = if (delta > 0) InventoryChangeType.ADJUSTMENT_ADD else InventoryChangeType.ADJUSTMENT_SUB
                    batch.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to prodRef.id,
                            "productName" to cleanName,
                            "barcode" to cleanBarcode,
                            "changeType" to changeType.name,
                            "quantityDelta" to delta,
                            "stockBefore" to round2(oldStock),
                            "stockAfter" to newStock,
                            "referenceId" to prodRef.id,
                            "note" to "Stock updated via product edit",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                Result.success(prodRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        userId: String,
        productId: String,
        delta: Double,
        changeType: InventoryChangeType,
        note: String,
        allowNegativeStock: Boolean
    ): Result<Unit> {
        var path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "Invalid product ID." }
            require(delta != 0.0) { "Quantity adjustment cannot be zero." }
            val prodRef = userDoc(uid).collection("products").document(productId)
            path = prodRef.path
            val txRef = userDoc(uid).collection("inventoryTransactions").document()
            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                check(snap.exists()) { "Product not found." }
                val current = snap.getDouble("stockQty") ?: 0.0
                val name = snap.getString("name") ?: "Product"
                val barcode = snap.getString("barcode") ?: ""
                val signedDelta = when (changeType) {
                    InventoryChangeType.ADJUSTMENT_SUB, InventoryChangeType.SALE -> -kotlin.math.abs(delta)
                    else -> kotlin.math.abs(delta)
                }
                val after = round2(current + signedDelta)
                if (!allowNegativeStock && after < 0.0) {
                    throw IllegalStateException("Negative stock is disabled in Shop Settings (available: $current).")
                }
                tx.update(
                    prodRef,
                    mapOf(
                        "stockQty" to after,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to productId,
                        "productName" to name.take(120),
                        "barcode" to barcode.take(64),
                        "changeType" to changeType.name,
                        "quantityDelta" to round2(signedDelta),
                        "stockBefore" to round2(current),
                        "stockAfter" to after,
                        "referenceId" to "",
                        "note" to note.trim().ifEmpty { changeType.label }.take(250),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        val path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank())
            userDoc(uid).collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun applyLowStockThresholdToAllProducts(
        userId: String,
        threshold: Double
    ): Result<Int> {
        val path = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val cleanThreshold = round2(threshold)
            require(cleanThreshold >= 0.0) { "Low-stock threshold cannot be negative." }
            val snap = userDoc(uid).collection("products").get().await()
            val docs = snap.documents
            if (docs.isEmpty()) return Result.success(0)

            docs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "lowStockThreshold" to cleanThreshold,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(docs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSociety(userId: String, society: Society): Result<String> {
        var path = "users/$userId/societies"
        return try {
            val uid = requireUserId(userId)
            val cleanName = society.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Society name is required." }
            val ref = if (society.id.isBlank()) {
                userDoc(uid).collection("societies").document()
            } else {
                userDoc(uid).collection("societies").document(society.id)
            }
            path = ref.path
            if (society.id.isBlank()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "area" to society.area.trim().take(120),
                        "wings" to society.wings.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "area" to society.area.trim().take(120),
                        "wings" to society.wings.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSociety(userId: String, societyId: String): Result<Unit> {
        val path = "users/$userId/societies/$societyId"
        return try {
            val uid = requireUserId(userId)
            require(societyId.isNotBlank())
            userDoc(uid).collection("societies").document(societyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomer(
        userId: String,
        customer: Customer,
        existingCustomers: List<Customer>
    ): Result<String> {
        var path = "users/$userId/customers"
        return try {
            val uid = requireUserId(userId)
            val type = CustomerType.fromRaw(customer.customerType)
            val cleanName = if (type == CustomerType.NORMAL) {
                customer.name.trim().ifEmpty { "Walk-in Customer" }.take(100)
            } else {
                customer.name.trim().take(100)
            }
            require(cleanName.isNotEmpty()) { "Customer name is required." }

            if (type == CustomerType.SOCIETY) {
                require(customer.societyId.isNotBlank() && customer.societyName.isNotBlank()) {
                    "Please select a society."
                }
                require(customer.roomNumber.isNotBlank()) {
                    "Room / flat number is required for society customers."
                }
                val duplicateRoom = existingCustomers.firstOrNull {
                    it.id != customer.id &&
                        it.customerType == CustomerType.SOCIETY.name &&
                        it.societyId == customer.societyId &&
                        it.buildingName.trim().equals(customer.buildingName.trim(), ignoreCase = true) &&
                        it.roomNumber.trim().equals(customer.roomNumber.trim(), ignoreCase = true)
                }
                require(duplicateRoom == null) {
                    "Room ${customer.roomNumber} already exists in ${customer.societyName} (${duplicateRoom?.name})."
                }
            }

            val ref = if (customer.id.isBlank()) {
                userDoc(uid).collection("customers").document()
            } else {
                userDoc(uid).collection("customers").document(customer.id)
            }
            path = ref.path
            val code = customer.customerCode.trim().ifEmpty {
                if (type == CustomerType.SOCIETY) {
                    val wingPrefix = customer.buildingName.trim().take(4).let { if (it.isNotEmpty()) "$it-" else "" }
                    "$wingPrefix${customer.roomNumber.trim()}".take(40)
                } else {
                    "CUST-${ref.id.take(6).uppercase()}"
                }
            }.take(40)

            if (customer.id.isBlank()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "customerType" to type.name,
                        "name" to cleanName,
                        "phone" to customer.phone.trim().take(20),
                        "societyId" to if (type == CustomerType.SOCIETY) customer.societyId.trim().take(128) else "",
                        "societyName" to if (type == CustomerType.SOCIETY) customer.societyName.trim().take(120) else "",
                        "buildingName" to if (type == CustomerType.SOCIETY) customer.buildingName.trim().take(60) else "",
                        "roomNumber" to if (type == CustomerType.SOCIETY) customer.roomNumber.trim().take(40) else "",
                        "customerCode" to code,
                        "totalPurchases" to 0.0,
                        "totalPaid" to 0.0,
                        "pendingUdhaar" to 0.0,
                        "billCount" to 0L,
                        "lastPurchaseMillis" to 0L,
                        "lastPaymentMillis" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "customerType" to type.name,
                        "name" to cleanName,
                        "phone" to customer.phone.trim().take(20),
                        "societyId" to if (type == CustomerType.SOCIETY) customer.societyId.trim().take(128) else "",
                        "societyName" to if (type == CustomerType.SOCIETY) customer.societyName.trim().take(120) else "",
                        "buildingName" to if (type == CustomerType.SOCIETY) customer.buildingName.trim().take(60) else "",
                        "roomNumber" to if (type == CustomerType.SOCIETY) customer.roomNumber.trim().take(40) else "",
                        "customerCode" to code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(userId: String, customerId: String): Result<Unit> {
        val path = "users/$userId/customers/$customerId"
        return try {
            val uid = requireUserId(userId)
            require(customerId.isNotBlank())
            userDoc(uid).collection("customers").document(customerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBillAtomic(
        userId: String,
        cartItems: List<CartItem>,
        customerType: CustomerType,
        selectedCustomer: Customer?,
        walkInName: String,
        walkInPhone: String,
        discountAmount: Double,
        gstEnabled: Boolean,
        gstPercent: Double,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        paidAmountInput: Double,
        allowNegativeStock: Boolean
    ): Result<Bill> {
        var path = "users/$userId/bills"
        return try {
            val uid = requireUserId(userId)
            require(cartItems.isNotEmpty()) { "Add at least one product to the bill." }

            val subtotal = round2(cartItems.sumOf { it.lineTotal })
            val cleanDiscount = round2(discountAmount.coerceIn(0.0, subtotal))
            val taxable = round2((subtotal - cleanDiscount).coerceAtLeast(0.0))
            val effectiveGstPercent = if (gstEnabled) gstPercent.coerceIn(0.0, 28.0) else 0.0
            val gstAmount = round2(taxable * effectiveGstPercent / 100.0)
            val grandTotal = round2(taxable + gstAmount)

            val paidAmount = when (paymentStatus) {
                PaymentStatus.PAID -> grandTotal
                PaymentStatus.PENDING -> 0.0
                PaymentStatus.PARTIAL -> round2(paidAmountInput.coerceIn(0.0, grandTotal))
            }
            val pendingAmount = round2((grandTotal - paidAmount).coerceAtLeast(0.0))
            val resolvedStatus = when {
                pendingAmount <= 0.01 -> PaymentStatus.PAID
                paidAmount <= 0.01 -> PaymentStatus.PENDING
                else -> PaymentStatus.PARTIAL
            }

            if (resolvedStatus != PaymentStatus.PAID && selectedCustomer == null) {
                throw IllegalStateException("Please select a customer account to record pending udhaar.")
            }

            val nowMillis = System.currentTimeMillis()
            val settingsRef = userDoc(uid).collection("settings").document("shop")
            val billRef = userDoc(uid).collection("bills").document()
            path = billRef.path
            val custRef = selectedCustomer?.id?.takeIf { it.isNotBlank() }?.let {
                userDoc(uid).collection("customers").document(it)
            }
            val prodRefs = cartItems.map { userDoc(uid).collection("products").document(it.product.id) }
            val billItemRefs = cartItems.map { userDoc(uid).collection("billItems").document() }
            val txRefs = cartItems.map { userDoc(uid).collection("inventoryTransactions").document() }
            val payRef = if (paidAmount > 0.0 && custRef != null) {
                userDoc(uid).collection("payments").document()
            } else null

            val savedBill = db.runTransaction { tx ->
                // 1. ALL READS FIRST
                val settingsSnap = tx.get(settingsRef)
                val prodSnaps = prodRefs.map { tx.get(it) }
                val custSnap = custRef?.let { tx.get(it) }

                // 2. VALIDATE STOCK & BUILD NUMBERS
                prodSnaps.forEachIndexed { idx, snap ->
                    val item = cartItems[idx]
                    check(snap.exists()) { "Product '${item.product.name}' no longer exists." }
                    val avail = snap.getDouble("stockQty") ?: 0.0
                    val after = round2(avail - item.quantity)
                    if (!allowNegativeStock && after < 0.0) {
                        throw IllegalStateException("Insufficient stock for '${item.product.name}' (Available: $avail ${item.product.unit}).")
                    }
                }

                val prefix = settingsSnap.getString("invoicePrefix")?.ifBlank { "SKM" } ?: "SKM"
                val billSeq = (settingsSnap.getLong("nextBillSeq") ?: 1L).coerceAtLeast(1L)
                val receiptSeq = (settingsSnap.getLong("nextReceiptSeq") ?: 1L).coerceAtLeast(1L)
                val billNumber = "$prefix-${billSeq.toString().padStart(4, '0')}"
                val receiptNumber = "RCP-${receiptSeq.toString().padStart(4, '0')}"

                val cName = selectedCustomer?.name?.ifBlank { "Walk-in Customer" }
                    ?: walkInName.trim().ifEmpty { "Walk-in Customer" }.take(100)
                val cPhone = selectedCustomer?.phone ?: walkInPhone.trim().take(20)
                val cType = selectedCustomer?.customerType ?: customerType.name
                val cId = selectedCustomer?.id ?: ""
                val sId = selectedCustomer?.societyId ?: ""
                val sName = selectedCustomer?.societyName ?: ""
                val bName = selectedCustomer?.buildingName ?: ""
                val rNum = selectedCustomer?.roomNumber ?: ""

                // 3. ALL WRITES
                if (settingsSnap.exists()) {
                    tx.update(
                        settingsRef,
                        mapOf(
                            "nextBillSeq" to (billSeq + 1L),
                            "nextReceiptSeq" to if (payRef != null) receiptSeq + 1L else receiptSeq,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        settingsRef,
                        mapOf(
                            "userId" to uid,
                            "shopName" to "Smart Kirana Store",
                            "shopAddress" to "",
                            "shopPhone" to "",
                            "shopLogoUri" to "",
                            "gstEnabled" to gstEnabled,
                            "defaultGstPercent" to effectiveGstPercent,
                            "invoicePrefix" to prefix,
                            "invoiceFormat" to InvoiceFormat.STANDARD.name,
                            "currencySymbol" to "₹",
                            "defaultLanguage" to "English",
                            "supportPhonePrimary" to "",
                            "supportPhoneSecondary" to "",
                            "supportEmail" to "",
                            "allowNegativeStock" to allowNegativeStock,
                            "nextBillSeq" to (billSeq + 1L),
                            "nextReceiptSeq" to if (payRef != null) receiptSeq + 1L else receiptSeq,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    billRef,
                    mapOf(
                        "userId" to uid,
                        "billNumber" to billNumber,
                        "customerId" to cId,
                        "customerName" to cName,
                        "customerType" to cType,
                        "customerPhone" to cPhone,
                        "societyId" to sId,
                        "societyName" to sName,
                        "buildingName" to bName,
                        "roomNumber" to rNum,
                        "itemCount" to cartItems.size.toLong(),
                        "subtotal" to subtotal,
                        "discountAmount" to cleanDiscount,
                        "gstPercent" to effectiveGstPercent,
                        "gstAmount" to gstAmount,
                        "grandTotal" to grandTotal,
                        "paidAmount" to paidAmount,
                        "pendingAmount" to pendingAmount,
                        "paymentMethod" to paymentMethod.name,
                        "paymentStatus" to resolvedStatus.name,
                        "billDateMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                cartItems.forEachIndexed { idx, item ->
                    val prodSnap = prodSnaps[idx]
                    val prodBefore = prodSnap.getDouble("stockQty") ?: 0.0
                    val prodAfter = round2(prodBefore - item.quantity)
                    val pName = prodSnap.getString("name") ?: item.product.name
                    val pBarcode = prodSnap.getString("barcode") ?: item.product.barcode
                    val pUnit = prodSnap.getString("unit") ?: item.product.unit

                    tx.set(
                        billItemRefs[idx],
                        mapOf(
                            "userId" to uid,
                            "billId" to billRef.id,
                            "billNumber" to billNumber,
                            "customerId" to cId,
                            "productId" to item.product.id,
                            "productName" to pName.take(120),
                            "unit" to pUnit.take(30),
                            "quantity" to round2(item.quantity),
                            "unitPrice" to round2(item.product.sellingPrice),
                            "lineTotal" to round2(item.lineTotal),
                            "billDateMillis" to nowMillis,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )

                    tx.update(
                        prodRefs[idx],
                        mapOf(
                            "stockQty" to prodAfter,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    tx.set(
                        txRefs[idx],
                        mapOf(
                            "userId" to uid,
                            "productId" to item.product.id,
                            "productName" to pName.take(120),
                            "barcode" to pBarcode.take(64),
                            "changeType" to InventoryChangeType.SALE.name,
                            "quantityDelta" to round2(-item.quantity),
                            "stockBefore" to round2(prodBefore),
                            "stockAfter" to prodAfter,
                            "referenceId" to billRef.id,
                            "note" to "Billed on $billNumber",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (custRef != null && custSnap != null && custSnap.exists()) {
                    val prevPurchases = custSnap.getDouble("totalPurchases") ?: 0.0
                    val prevPaid = custSnap.getDouble("totalPaid") ?: 0.0
                    val prevPending = custSnap.getDouble("pendingUdhaar") ?: 0.0
                    val prevCount = custSnap.getLong("billCount") ?: 0L
                    val prevPayMillis = custSnap.getLong("lastPaymentMillis") ?: 0L

                    tx.update(
                        custRef,
                        mapOf(
                            "totalPurchases" to round2(prevPurchases + grandTotal),
                            "totalPaid" to round2(prevPaid + paidAmount),
                            "pendingUdhaar" to round2(prevPending + pendingAmount),
                            "billCount" to (prevCount + 1L),
                            "lastPurchaseMillis" to nowMillis,
                            "lastPaymentMillis" to if (paidAmount > 0.0) nowMillis else prevPayMillis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (payRef != null) {
                    tx.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "receiptNumber" to receiptNumber,
                            "customerId" to cId,
                            "customerName" to cName,
                            "societyName" to sName,
                            "roomNumber" to rNum,
                            "billId" to billRef.id,
                            "billNumber" to billNumber,
                            "amount" to paidAmount,
                            "paymentMethod" to paymentMethod.name,
                            "paymentType" to PaymentType.BILL_PAYMENT.name,
                            "note" to "Payment for $billNumber",
                            "paidAtMillis" to nowMillis,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                Bill(
                    id = billRef.id,
                    userId = uid,
                    billNumber = billNumber,
                    customerId = cId,
                    customerName = cName,
                    customerType = cType,
                    customerPhone = cPhone,
                    societyId = sId,
                    societyName = sName,
                    buildingName = bName,
                    roomNumber = rNum,
                    itemCount = cartItems.size.toLong(),
                    subtotal = subtotal,
                    discountAmount = cleanDiscount,
                    gstPercent = effectiveGstPercent,
                    gstAmount = gstAmount,
                    grandTotal = grandTotal,
                    paidAmount = paidAmount,
                    pendingAmount = pendingAmount,
                    paymentMethod = paymentMethod.name,
                    paymentStatus = resolvedStatus.name,
                    billDateMillis = nowMillis
                )
            }.await()

            Result.success(savedBill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCustomerPaymentOrUdhaar(
        userId: String,
        customerId: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType,
        note: String,
        targetBillId: String = ""
    ): Result<Payment> {
        var path = "users/$userId/payments"
        return try {
            val uid = requireUserId(userId)
            require(customerId.isNotBlank()) { "Customer is required." }
            val cleanAmount = round2(amount)
            require(cleanAmount > 0.0) { "Amount must be greater than zero." }

            val nowMillis = System.currentTimeMillis()
            val settingsRef = userDoc(uid).collection("settings").document("shop")
            val custRef = userDoc(uid).collection("customers").document(customerId)
            val payRef = userDoc(uid).collection("payments").document()
            path = payRef.path
            val billRef = targetBillId.takeIf { it.isNotBlank() }?.let {
                userDoc(uid).collection("bills").document(it)
            }

            val savedPayment = db.runTransaction { tx ->
                val settingsSnap = tx.get(settingsRef)
                val custSnap = tx.get(custRef)
                val billSnap = billRef?.let { tx.get(it) }

                check(custSnap.exists()) { "Customer not found." }
                val cName = custSnap.getString("name") ?: "Customer"
                val sName = custSnap.getString("societyName") ?: ""
                val rNum = custSnap.getString("roomNumber") ?: ""
                val prevPurchases = custSnap.getDouble("totalPurchases") ?: 0.0
                val prevPaid = custSnap.getDouble("totalPaid") ?: 0.0
                val prevPending = custSnap.getDouble("pendingUdhaar") ?: 0.0
                val prevPayMillis = custSnap.getLong("lastPaymentMillis") ?: 0L
                val prevPurchMillis = custSnap.getLong("lastPurchaseMillis") ?: 0L
                val prevBillCount = custSnap.getLong("billCount") ?: 0L

                val receiptSeq = (settingsSnap.getLong("nextReceiptSeq") ?: 1L).coerceAtLeast(1L)
                val receiptNumber = "RCP-${receiptSeq.toString().padStart(4, '0')}"

                var linkedBillNumber = ""
                if (billSnap != null && billSnap.exists() && paymentType == PaymentType.UDHAAR_SETTLEMENT) {
                    linkedBillNumber = billSnap.getString("billNumber") ?: ""
                    val currentStatus = billSnap.getString("paymentStatus") ?: PaymentStatus.PENDING.name
                    if (currentStatus != PaymentStatus.PAID.name) {
                        val bTotal = billSnap.getDouble("grandTotal") ?: 0.0
                        val bOldPaid = billSnap.getDouble("paidAmount") ?: 0.0
                        val bNewPaid = round2((bOldPaid + cleanAmount).coerceAtMost(bTotal))
                        val bNewPending = round2((bTotal - bNewPaid).coerceAtLeast(0.0))
                        val bNewStatus = if (bNewPending <= 0.01) PaymentStatus.PAID.name else PaymentStatus.PARTIAL.name
                        tx.update(
                            billRef,
                            mapOf(
                                "paidAmount" to bNewPaid,
                                "pendingAmount" to bNewPending,
                                "paymentStatus" to bNewStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                if (settingsSnap.exists()) {
                    tx.update(
                        settingsRef,
                        mapOf(
                            "nextReceiptSeq" to (receiptSeq + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                when (paymentType) {
                    PaymentType.NEW_UDHAAR -> {
                        tx.update(
                            custRef,
                            mapOf(
                                "totalPurchases" to round2(prevPurchases + cleanAmount),
                                "totalPaid" to round2(prevPaid),
                                "pendingUdhaar" to round2(prevPending + cleanAmount),
                                "billCount" to prevBillCount,
                                "lastPurchaseMillis" to nowMillis,
                                "lastPaymentMillis" to prevPayMillis,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    else -> {
                        val newPending = round2((prevPending - cleanAmount).coerceAtLeast(0.0))
                        tx.update(
                            custRef,
                            mapOf(
                                "totalPurchases" to round2(prevPurchases),
                                "totalPaid" to round2(prevPaid + cleanAmount),
                                "pendingUdhaar" to newPending,
                                "billCount" to prevBillCount,
                                "lastPurchaseMillis" to prevPurchMillis,
                                "lastPaymentMillis" to nowMillis,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val cleanNote = note.trim().ifEmpty { paymentType.label }.take(250)
                tx.set(
                    payRef,
                    mapOf(
                        "userId" to uid,
                        "receiptNumber" to receiptNumber,
                        "customerId" to customerId,
                        "customerName" to cName.take(100),
                        "societyName" to sName.take(120),
                        "roomNumber" to rNum.take(40),
                        "billId" to targetBillId.take(128),
                        "billNumber" to linkedBillNumber.take(40),
                        "amount" to cleanAmount,
                        "paymentMethod" to paymentMethod.name,
                        "paymentType" to paymentType.name,
                        "note" to cleanNote,
                        "paidAtMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                Payment(
                    id = payRef.id,
                    userId = uid,
                    receiptNumber = receiptNumber,
                    customerId = customerId,
                    customerName = cName,
                    societyName = sName,
                    roomNumber = rNum,
                    billId = targetBillId,
                    billNumber = linkedBillNumber,
                    amount = cleanAmount,
                    paymentMethod = paymentMethod.name,
                    paymentType = paymentType.name,
                    note = cleanNote,
                    paidAtMillis = nowMillis
                )
            }.await()

            Result.success(savedPayment)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun buildBackupJsonFile(
        context: Context,
        settings: ShopSettings,
        categories: List<Category>,
        products: List<Product>,
        societies: List<Society>,
        customers: List<Customer>,
        bills: List<Bill>,
        billItems: List<BillItem>,
        payments: List<Payment>,
        inventoryTx: List<InventoryTransaction>
    ): File {
        val root = JSONObject().apply {
            put("app", "Smart Kirana Manager")
            put("exportedAtMillis", System.currentTimeMillis())
            put("shopSettings", JSONObject().apply {
                put("shopName", settings.shopName)
                put("shopAddress", settings.shopAddress)
                put("shopPhone", settings.shopPhone)
                put("gstEnabled", settings.gstEnabled)
                put("defaultGstPercent", settings.defaultGstPercent)
                put("invoicePrefix", settings.invoicePrefix)
                put("currencySymbol", settings.currencySymbol)
            })
            put("categories", JSONArray().apply {
                categories.forEach { c -> put(JSONObject().apply { put("id", c.id); put("name", c.name) }) }
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("name", p.name); put("barcode", p.barcode)
                        put("category", p.categoryName); put("purchasePrice", p.purchasePrice)
                        put("sellingPrice", p.sellingPrice); put("stockQty", p.stockQty); put("unit", p.unit)
                    })
                }
            })
            put("societies", JSONArray().apply {
                societies.forEach { s ->
                    put(JSONObject().apply { put("id", s.id); put("name", s.name); put("area", s.area); put("wings", s.wings) })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id); put("type", c.customerType); put("name", c.name); put("phone", c.phone)
                        put("society", c.societyName); put("building", c.buildingName); put("room", c.roomNumber)
                        put("totalPurchases", c.totalPurchases); put("totalPaid", c.totalPaid); put("pendingUdhaar", c.pendingUdhaar)
                    })
                }
            })
            put("bills", JSONArray().apply {
                bills.forEach { b ->
                    put(JSONObject().apply {
                        put("billNumber", b.billNumber); put("customerName", b.customerName)
                        put("grandTotal", b.grandTotal); put("paidAmount", b.paidAmount); put("pendingAmount", b.pendingAmount)
                        put("paymentMethod", b.paymentMethod); put("paymentStatus", b.paymentStatus); put("billDateMillis", b.billDateMillis)
                    })
                }
            })
            put("billItemsCount", billItems.size)
            put("paymentsCount", payments.size)
            put("inventoryTransactionsCount", inventoryTx.size)
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "smart_kirana_backup_${System.currentTimeMillis()}.json")
        file.writeText(root.toString(2))
        return file
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
