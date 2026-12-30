package com.toko.kasir

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "kasir_lokal.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE products (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                barcode TEXT UNIQUE NOT NULL,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                buy_price INTEGER NOT NULL,
                sell_price INTEGER NOT NULL,
                stock INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                invoice_no TEXT UNIQUE NOT NULL,
                created_at TEXT NOT NULL,
                subtotal INTEGER NOT NULL,
                discount INTEGER NOT NULL,
                total INTEGER NOT NULL,
                profit INTEGER NOT NULL,
                paid_amount INTEGER NOT NULL,
                change_amount INTEGER NOT NULL,
                payment_method TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE transaction_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                transaction_id INTEGER NOT NULL,
                product_id INTEGER NOT NULL,
                product_name TEXT NOT NULL,
                qty INTEGER NOT NULL,
                buy_price INTEGER NOT NULL,
                sell_price INTEGER NOT NULL,
                subtotal INTEGER NOT NULL,
                FOREIGN KEY(transaction_id) REFERENCES transactions(id)
            )
            """.trimIndent()
        )

        val samples = listOf(
            Product(0, "8990001", "Mi Instan Goreng", "Makanan", 2800, 3500, 50),
            Product(0, "8990002", "Teh Botol 350ml", "Minuman", 3000, 4000, 40),
            Product(0, "8990003", "Air Mineral 600ml", "Minuman", 2500, 4000, 60),
            Product(0, "8990004", "Kopi Sachet", "Minuman", 1200, 2000, 100),
            Product(0, "8990005", "Beras Premium 5kg", "Sembako", 68000, 75000, 15)
        )

        samples.forEach { p ->
            val cv = ContentValues().apply {
                put("barcode", p.barcode)
                put("name", p.name)
                put("category", p.category)
                put("buy_price", p.buyPrice)
                put("sell_price", p.sellPrice)
                put("stock", p.stock)
            }
            db.insert("products", null, cv)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS transaction_items")
        db.execSQL("DROP TABLE IF EXISTS transactions")
        db.execSQL("DROP TABLE IF EXISTS products")
        onCreate(db)
    }

    fun getAllProducts(): List<Product> {
        val list = mutableListOf<Product>()
        readableDatabase.rawQuery(
            "SELECT id, barcode, name, category, buy_price, sell_price, stock FROM products ORDER BY name ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Product(
                        id = c.getLong(0),
                        barcode = c.getString(1),
                        name = c.getString(2),
                        category = c.getString(3),
                        buyPrice = c.getLong(4),
                        sellPrice = c.getLong(5),
                        stock = c.getInt(6)
                    )
                )
            }
        }
        return list
    }

    fun saveProduct(product: Product): Result<Unit> = runCatching {
        val cv = ContentValues().apply {
            put("barcode", product.barcode.trim())
            put("name", product.name.trim())
            put("category", product.category.trim().ifEmpty { "Umum" })
            put("buy_price", product.buyPrice)
            put("sell_price", product.sellPrice)
            put("stock", product.stock)
        }

        if (product.id == 0L) {
            val rowId = writableDatabase.insertOrThrow("products", null, cv)
            if (rowId == -1L) error("Gagal menambah produk")
        } else {
            val updated = writableDatabase.update(
                "products", cv, "id = ?", arrayOf(product.id.toString())
            )
            if (updated == 0) error("Produk tidak ditemukan")
        }
    }

    fun deleteProduct(id: Long) {
        writableDatabase.delete("products", "id = ?", arrayOf(id.toString()))
    }

    fun checkout(
        cartItems: List<CartItem>,
        discountInput: Long,
        paidAmount: Long,
        paymentMethod: String
    ): Result<TransactionReceipt> = runCatching {
        if (cartItems.isEmpty()) error("Keranjang masih kosong")

        val db = writableDatabase
        db.beginTransaction()
        try {
            var subtotal = 0L
            var totalCost = 0L
            val receiptItems = mutableListOf<ReceiptItem>()
            val preparedItems = mutableListOf<PreparedItem>()

            for (item in cartItems) {
                if (item.qty <= 0) error("Jumlah barang harus lebih dari 0")

                var name = ""
                var buyPrice = 0L
                var sellPrice = 0L
                var stock = 0

                db.rawQuery(
                    "SELECT name, buy_price, sell_price, stock FROM products WHERE id = ?",
                    arrayOf(item.product.id.toString())
                ).use { c ->
                    if (!c.moveToFirst()) error("Produk ${item.product.name} tidak ditemukan")
                    name = c.getString(0)
                    buyPrice = c.getLong(1)
                    sellPrice = c.getLong(2)
                    stock = c.getInt(3)
                }

                if (stock < item.qty) {
                    error("Stok '$name' tidak cukup (tersisa $stock)")
                }

                val lineSubtotal = sellPrice * item.qty
                subtotal += lineSubtotal
                totalCost += buyPrice * item.qty

                db.execSQL(
                    "UPDATE products SET stock = stock - ? WHERE id = ?",
                    arrayOf(item.qty, item.product.id)
                )

                preparedItems.add(
                    PreparedItem(item.product.id, name, item.qty, buyPrice, sellPrice, lineSubtotal)
                )
                receiptItems.add(ReceiptItem(name, item.qty, sellPrice, lineSubtotal))
            }

            val discount = discountInput.coerceAtLeast(0L)
            val total = (subtotal - discount).coerceAtLeast(0L)
            if (paidAmount < total) error("Nominal bayar kurang dari total belanja")

            val changeAmount = paidAmount - total
            val profit = total - totalCost
            val now = Date()
            val invoiceNo = "INV-${SimpleDateFormat("yyyyMMddHHmmssSSS", Locale.US).format(now)}"
            val createdAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(now)

            val txValues = ContentValues().apply {
                put("invoice_no", invoiceNo)
                put("created_at", createdAt)
                put("subtotal", subtotal)
                put("discount", discount)
                put("total", total)
                put("profit", profit)
                put("paid_amount", paidAmount)
                put("change_amount", changeAmount)
                put("payment_method", paymentMethod)
            }
            val txId = db.insertOrThrow("transactions", null, txValues)

            for (p in preparedItems) {
                val itemValues = ContentValues().apply {
                    put("transaction_id", txId)
                    put("product_id", p.productId)
                    put("product_name", p.name)
                    put("qty", p.qty)
                    put("buy_price", p.buyPrice)
                    put("sell_price", p.sellPrice)
                    put("subtotal", p.lineSubtotal)
                }
                db.insertOrThrow("transaction_items", null, itemValues)
            }

            db.setTransactionSuccessful()
            TransactionReceipt(
                id = txId,
                invoiceNo = invoiceNo,
                createdAt = createdAt,
                subtotal = subtotal,
                discount = discount,
                total = total,
                paidAmount = paidAmount,
                changeAmount = changeAmount,
                paymentMethod = paymentMethod,
                items = receiptItems
            )
        } finally {
            db.endTransaction()
        }
    }

    fun getSalesReport(): SalesReport {
        val db = readableDatabase
        var count = 0
        var revenue = 0L
        var profit = 0L

        db.rawQuery(
            "SELECT COUNT(*), COALESCE(SUM(total), 0), COALESCE(SUM(profit), 0) FROM transactions",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                count = c.getInt(0)
                revenue = c.getLong(1)
                profit = c.getLong(2)
            }
        }

        val recent = mutableListOf<TransactionSummary>()
        db.rawQuery(
            "SELECT id, invoice_no, created_at, total, profit, payment_method FROM transactions ORDER BY id DESC LIMIT 30",
            null
        ).use { c ->
            while (c.moveToNext()) {
                recent.add(
                    TransactionSummary(
                        id = c.getLong(0),
                        invoiceNo = c.getString(1),
                        createdAt = c.getString(2),
                        total = c.getLong(3),
                        profit = c.getLong(4),
                        paymentMethod = c.getString(5)
                    )
                )
            }
        }

        return SalesReport(count, revenue, profit, recent)
    }

    private data class PreparedItem(
        val productId: Long,
        val name: String,
        val qty: Int,
        val buyPrice: Long,
        val sellPrice: Long,
        val lineSubtotal: Long
    )
}
