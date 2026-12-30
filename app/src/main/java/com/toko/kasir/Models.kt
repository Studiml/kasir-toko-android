package com.toko.kasir

data class Product(
    val id: Long = 0,
    val barcode: String,
    val name: String,
    val category: String,
    val buyPrice: Long,
    val sellPrice: Long,
    val stock: Int
)

data class CartItem(
    val product: Product,
    val qty: Int
)

data class ReceiptItem(
    val productName: String,
    val qty: Int,
    val price: Long,
    val subtotal: Long
)

data class TransactionReceipt(
    val id: Long,
    val invoiceNo: String,
    val createdAt: String,
    val subtotal: Long,
    val discount: Long,
    val total: Long,
    val paidAmount: Long,
    val changeAmount: Long,
    val paymentMethod: String,
    val items: List<ReceiptItem>
)

data class TransactionSummary(
    val id: Long,
    val invoiceNo: String,
    val createdAt: String,
    val total: Long,
    val profit: Long,
    val paymentMethod: String
)

data class SalesReport(
    val totalTransactions: Int,
    val totalRevenue: Long,
    val totalProfit: Long,
    val recentTransactions: List<TransactionSummary>
)
