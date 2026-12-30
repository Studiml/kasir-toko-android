package com.toko.kasir

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = DatabaseHelper(this)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF0F9D58),
                    onPrimary = Color.White,
                    secondary = Color(0xFF0B7D45)
                )
            ) {
                KasirApp(db)
            }
        }
    }
}

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
    formatter.maximumFractionDigits = 0
    return formatter.format(amount)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirApp(db: DatabaseHelper) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var products by remember { mutableStateOf(db.getAllProducts()) }
    var report by remember { mutableStateOf(db.getSalesReport()) }
    var cart by remember { mutableStateOf(listOf<CartItem>()) }

    var showCheckoutSheet by remember { mutableStateOf(false) }
    var activeReceipt by remember { mutableStateOf<TransactionReceipt?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }

    fun refreshAll() {
        products = db.getAllProducts()
        report = db.getSalesReport()
    }

    fun addToCart(product: Product) {
        if (product.stock <= 0) {
            Toast.makeText(context, "Stok habis", Toast.LENGTH_SHORT).show()
            return
        }
        val existing = cart.find { it.product.id == product.id }
        if (existing != null) {
            if (existing.qty >= product.stock) {
                Toast.makeText(context, "Melebihi stok tersedia", Toast.LENGTH_SHORT).show()
                return
            }
            cart = cart.map {
                if (it.product.id == product.id) it.copy(qty = it.qty + 1) else it
            }
        } else {
            cart = cart + CartItem(product, 1)
        }
    }

    fun updateCartQty(productId: Long, delta: Int) {
        cart = cart.mapNotNull { item ->
            if (item.product.id != productId) return@mapNotNull item
            val nextQty = item.qty + delta
            when {
                nextQty <= 0 -> null
                nextQty > item.product.stock -> {
                    Toast.makeText(context, "Batas stok tercapai", Toast.LENGTH_SHORT).show()
                    item
                }
                else -> item.copy(qty = nextQty)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (selectedTab) {
                            0 -> "Kasir Toko"
                            1 -> "Kelola Barang"
                            else -> "Laporan Penjualan"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Barang")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                    label = { Text("Kasir") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Menu, contentDescription = null) },
                    label = { Text("Barang") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        refreshAll()
                        selectedTab = 2
                    },
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = { Text("Laporan") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> PosScreen(
                    products = products,
                    cart = cart,
                    onAddProduct = ::addToCart,
                    onOpenCheckout = { showCheckoutSheet = true }
                )
                1 -> ProductsScreen(
                    products = products,
                    onEdit = {
                        editingProduct = it
                        showProductDialog = true
                    },
                    onDelete = {
                        db.deleteProduct(it.id)
                        refreshAll()
                    }
                )
                2 -> ReportsScreen(report = report)
            }
        }
    }

    if (showCheckoutSheet) {
        CheckoutSheet(
            cart = cart,
            onDismiss = { showCheckoutSheet = false },
            onUpdateQty = ::updateCartQty,
            onConfirmPayment = { discount, paid, method ->
                db.checkout(cart, discount, paid, method)
                    .onSuccess { receipt ->
                        cart = emptyList()
                        showCheckoutSheet = false
                        refreshAll()
                        activeReceipt = receipt
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.message ?: "Transaksi gagal", Toast.LENGTH_LONG).show()
                    }
            }
        )
    }

    if (showProductDialog) {
        ProductFormDialog(
            initial = editingProduct,
            onDismiss = { showProductDialog = false },
            onSave = { product ->
                db.saveProduct(product)
                    .onSuccess {
                        showProductDialog = false
                        refreshAll()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.message ?: "Gagal menyimpan", Toast.LENGTH_LONG).show()
                    }
            }
        )
    }

    activeReceipt?.let { receipt ->
        ReceiptDialog(
            receipt = receipt,
            onShare = { shareReceipt(context, receipt) },
            onDismiss = { activeReceipt = null }
        )
    }
}

@Composable
fun PosScreen(
    products: List<Product>,
    cart: List<CartItem>,
    onAddProduct: (Product) -> Unit,
    onOpenCheckout: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        if (query.isBlank()) products
        else products.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.barcode.contains(query, ignoreCase = true)
        }
    }

    val totalItems = cart.sumOf { it.qty }
    val totalPrice = cart.sumOf { it.product.sellPrice * it.qty }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Cari nama atau barcode...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.id }) { product ->
                val inCartQty = cart.find { it.product.id == product.id }?.qty ?: 0
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onAddProduct(product) },
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(
                                "${product.barcode} • ${product.category} • Stok: ${product.stock}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatRupiah(product.sellPrice),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (inCartQty > 0) {
                                Text(
                                    "$inCartQty di keranjang",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (cart.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onOpenCheckout,
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$totalItems item • ${formatRupiah(totalPrice)}", fontWeight = FontWeight.Bold)
                    Text("BAYAR ->", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutSheet(
    cart: List<CartItem>,
    onDismiss: () -> Unit,
    onUpdateQty: (Long, Int) -> Unit,
    onConfirmPayment: (Long, Long, String) -> Unit
) {
    var discountText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("Tunai") }
    val methods = listOf("Tunai", "QRIS", "Transfer")

    val subtotal = cart.sumOf { it.product.sellPrice * it.qty }
    val discount = discountText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val total = (subtotal - discount).coerceAtLeast(0L)
    val paid = paidText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val change = (paid - total).coerceAtLeast(0L)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Keranjang & Pembayaran", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))

            cart.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.product.name, fontWeight = FontWeight.Medium)
                        Text(
                            "${formatRupiah(item.product.sellPrice)} x ${item.qty}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { onUpdateQty(item.product.id, -1) },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(34.dp)
                        ) { Text("-") }
                        Text("${item.qty}", modifier = Modifier.padding(horizontal = 10.dp))
                        OutlinedButton(
                            onClick = { onUpdateQty(item.product.id, 1) },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(34.dp)
                        ) { Text("+") }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal")
                Text(formatRupiah(subtotal), fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it.filter(Char::isDigit) },
                label = { Text("Diskon (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            Text("Metode Pembayaran", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                methods.forEach { m ->
                    FilterChip(
                        selected = paymentMethod == m,
                        onClick = {
                            paymentMethod = m
                            if (m != "Tunai") paidText = total.toString()
                        },
                        label = { Text(m) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = paidText,
                onValueChange = { paidText = it.filter(Char::isDigit) },
                label = { Text("Nominal Bayar (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Tagihan", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    formatRupiah(total),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Kembalian")
                Text(formatRupiah(change), fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onConfirmPayment(discount, paid, paymentMethod) },
                enabled = cart.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Selesaikan Transaksi", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ProductsScreen(
    products: List<Product>,
    onEdit: (Product) -> Unit,
    onDelete: (Product) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(products, key = { it.id }) { p ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Bold)
                        Text(
                            "${p.barcode} • ${p.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        Text(
                            "Modal: ${formatRupiah(p.buyPrice)} | Jual: ${formatRupiah(p.sellPrice)} | Stok: ${p.stock}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row {
                        IconButton(onClick = { onEdit(p) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Ubah")
                        }
                        IconButton(onClick = { onDelete(p) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFDC2626))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductFormDialog(
    initial: Product?,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Umum") }
    var buyPrice by remember { mutableStateOf(initial?.buyPrice?.toString() ?: "") }
    var sellPrice by remember { mutableStateOf(initial?.sellPrice?.toString() ?: "") }
    var stock by remember { mutableStateOf(initial?.stock?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Barang" else "Edit Barang") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(barcode, { barcode = it }, label = { Text("Barcode / SKU") }, singleLine = true)
                OutlinedTextField(name, { name = it }, label = { Text("Nama Barang") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Kategori") }, singleLine = true)
                OutlinedTextField(
                    buyPrice,
                    { buyPrice = it.filter(Char::isDigit) },
                    label = { Text("Harga Modal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    sellPrice,
                    { sellPrice = it.filter(Char::isDigit) },
                    label = { Text("Harga Jual (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    stock,
                    { stock = it.filter(Char::isDigit) },
                    label = { Text("Stok") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (barcode.isBlank() || name.isBlank()) return@Button
                    onSave(
                        Product(
                            id = initial?.id ?: 0L,
                            barcode = barcode,
                            name = name,
                            category = category,
                            buyPrice = buyPrice.toLongOrNull() ?: 0L,
                            sellPrice = sellPrice.toLongOrNull() ?: 0L,
                            stock = stock.toIntOrNull() ?: 0
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun ReportsScreen(report: SalesReport) {
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard("Transaksi", report.totalTransactions.toString(), Modifier.weight(1f))
            StatCard("Omzet", formatRupiah(report.totalRevenue), Modifier.weight(1.3f))
            StatCard("Laba", formatRupiah(report.totalProfit), Modifier.weight(1.3f))
        }

        Spacer(Modifier.height(14.dp))
        Text("Riwayat Transaksi Terbaru", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(report.recentTransactions, key = { it.id }) { tx ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(tx.invoiceNo, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "${tx.createdAt} • ${tx.paymentMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatRupiah(tx.total),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Laba: ${formatRupiah(tx.profit)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun ReceiptDialog(
    receipt: TransactionReceipt,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Struk Transaksi") },
        text = {
            Text(
                text = buildReceiptText(receipt),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            Button(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bagikan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

fun buildReceiptText(r: TransactionReceipt): String = buildString {
    appendLine("       TOKO KASIR ANDA")
    appendLine("================================")
    appendLine("No    : ${r.invoiceNo}")
    appendLine("Waktu : ${r.createdAt}")
    appendLine("Bayar : ${r.paymentMethod}")
    appendLine("--------------------------------")
    r.items.forEach { item ->
        appendLine(item.productName)
        appendLine("  ${item.qty} x ${formatRupiah(item.price)} = ${formatRupiah(item.subtotal)}")
    }
    appendLine("--------------------------------")
    appendLine("Subtotal  : ${formatRupiah(r.subtotal)}")
    appendLine("Diskon    : -${formatRupiah(r.discount)}")
    appendLine("TOTAL     : ${formatRupiah(r.total)}")
    appendLine("Bayar     : ${formatRupiah(r.paidAmount)}")
    appendLine("Kembalian : ${formatRupiah(r.changeAmount)}")
    appendLine("================================")
    appendLine("   Terima kasih sudah belanja!")
}

fun shareReceipt(context: Context, receipt: TransactionReceipt) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Struk ${receipt.invoiceNo}")
        putExtra(Intent.EXTRA_TEXT, buildReceiptText(receipt))
    }
    context.startActivity(Intent.createChooser(intent, "Kirim atau Cetak Struk"))
}
