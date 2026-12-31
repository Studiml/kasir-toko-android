package com.toko.kasir

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.core.view.WindowCompat
import java.text.NumberFormat
import java.util.Locale

private val AmoledBlack = Color(0xFF000000)
private val AmoledSurface = Color(0xFF0D0D0F)
private val AmoledElevated = Color(0xFF141418)
private val AmoledBorder = Color(0xFF242429)
private val AmoledText = Color(0xFFF4F4F5)
private val AmoledMuted = Color(0xFFA1A1AA)
private val AmoledGreen = Color(0xFF22C55E)
private val AmoledGreenDim = Color(0xFF052E16)
private val AmoledGreenLight = Color(0xFF4ADE80)
private val AmoledDanger = Color(0xFFF87171)

private val AmoledColorScheme = darkColorScheme(
    primary = AmoledGreen,
    onPrimary = AmoledBlack,
    primaryContainer = AmoledGreenDim,
    onPrimaryContainer = AmoledGreenLight,
    secondary = AmoledGreenLight,
    onSecondary = AmoledBlack,
    background = AmoledBlack,
    onBackground = AmoledText,
    surface = AmoledBlack,
    onSurface = AmoledText,
    surfaceVariant = AmoledElevated,
    onSurfaceVariant = AmoledMuted,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledElevated,
    surfaceContainerHighest = Color(0xFF1C1C22),
    outline = AmoledBorder,
    outlineVariant = Color(0xFF1C1C21),
    error = AmoledDanger,
    onError = AmoledBlack
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = AndroidColor.BLACK
        window.navigationBarColor = AndroidColor.BLACK
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val db = DatabaseHelper(this)
        setContent {
            MaterialTheme(colorScheme = AmoledColorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = AmoledBlack
                ) {
                    KasirApp(db)
                }
            }
        }
    }
}

@Composable
fun amoledTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AmoledGreen,
    unfocusedBorderColor = AmoledBorder,
    focusedContainerColor = AmoledSurface,
    unfocusedContainerColor = AmoledSurface,
    focusedTextColor = AmoledText,
    unfocusedTextColor = AmoledText,
    focusedLabelColor = AmoledGreenLight,
    unfocusedLabelColor = AmoledMuted,
    focusedPlaceholderColor = AmoledMuted,
    unfocusedPlaceholderColor = AmoledMuted,
    focusedLeadingIconColor = AmoledGreenLight,
    unfocusedLeadingIconColor = AmoledMuted,
    cursorColor = AmoledGreen
)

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
        containerColor = AmoledBlack,
        contentColor = AmoledText,
        topBar = {
            Column {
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
                        containerColor = AmoledBlack,
                        titleContentColor = AmoledText
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = AmoledBorder)
            }
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    containerColor = AmoledGreen,
                    contentColor = AmoledBlack,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Barang")
                }
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = AmoledBorder)
                NavigationBar(
                    containerColor = AmoledBlack,
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmoledGreenLight,
                        selectedTextColor = AmoledGreenLight,
                        indicatorColor = AmoledGreenDim,
                        unselectedIconColor = AmoledMuted,
                        unselectedTextColor = AmoledMuted
                    )
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                        label = { Text("Kasir") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Menu, contentDescription = null) },
                        label = { Text("Barang") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = {
                            refreshAll()
                            selectedTab = 2
                        },
                        icon = { Icon(Icons.Default.Info, contentDescription = null) },
                        label = { Text("Laporan") },
                        colors = navColors
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(AmoledBlack)
        ) {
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
            shape = RoundedCornerShape(12.dp),
            colors = amoledTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.id }) { product ->
                val inCartQty = cart.find { it.product.id == product.id }?.qty ?: 0
                val isOutOfStock = product.stock <= 0
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onAddProduct(product) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AmoledSurface),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (inCartQty > 0) AmoledGreen else AmoledBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                product.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = if (isOutOfStock) AmoledMuted else AmoledText
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (isOutOfStock) "${product.barcode} • ${product.category} • Stok habis"
                                else "${product.barcode} • ${product.category} • Stok: ${product.stock}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOutOfStock) AmoledDanger else AmoledMuted
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatRupiah(product.sellPrice),
                                fontWeight = FontWeight.Bold,
                                color = if (isOutOfStock) AmoledMuted else AmoledGreenLight
                            )
                            if (inCartQty > 0) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "$inCartQty di keranjang",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmoledGreenLight,
                                    modifier = Modifier
                                        .background(AmoledGreenDim, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (cart.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpenCheckout,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmoledGreen,
                    contentColor = AmoledBlack
                ),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$totalItems item • ${formatRupiah(totalPrice)}", fontWeight = FontWeight.Bold)
                    Text("BAYAR →", fontWeight = FontWeight.Bold)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmoledElevated,
        contentColor = AmoledText,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Keranjang & Pembayaran", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = AmoledText)
            Spacer(Modifier.height(10.dp))

            cart.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.product.name, fontWeight = FontWeight.Medium, color = AmoledText)
                        Text(
                            "${formatRupiah(item.product.sellPrice)} x ${item.qty}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmoledMuted
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { onUpdateQty(item.product.id, -1) },
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AmoledBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmoledText),
                            modifier = Modifier.size(34.dp)
                        ) { Text("-") }
                        Text(
                            "${item.qty}",
                            color = AmoledText,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                        OutlinedButton(
                            onClick = { onUpdateQty(item.product.id, 1) },
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AmoledBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmoledText),
                            modifier = Modifier.size(34.dp)
                        ) { Text("+") }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = AmoledBorder)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal", color = AmoledMuted)
                Text(formatRupiah(subtotal), fontWeight = FontWeight.SemiBold, color = AmoledText)
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it.filter(Char::isDigit) },
                label = { Text("Diskon (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = amoledTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            Text("Metode Pembayaran", style = MaterialTheme.typography.labelMedium, color = AmoledMuted)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                methods.forEach { m ->
                    val isSelected = paymentMethod == m
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            paymentMethod = m
                            if (m != "Tunai") paidText = total.toString()
                        },
                        label = { Text(m) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmoledGreenDim,
                            selectedLabelColor = AmoledGreenLight,
                            containerColor = AmoledSurface,
                            labelColor = AmoledMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = AmoledBorder,
                            selectedBorderColor = AmoledGreen
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = paidText,
                onValueChange = { paidText = it.filter(Char::isDigit) },
                label = { Text("Nominal Bayar (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = amoledTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Tagihan", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AmoledText)
                Text(
                    formatRupiah(total),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = AmoledGreenLight
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Kembalian", color = AmoledMuted)
                Text(formatRupiah(change), fontWeight = FontWeight.SemiBold, color = AmoledText)
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onConfirmPayment(discount, paid, paymentMethod) },
                enabled = cart.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmoledGreen,
                    contentColor = AmoledBlack
                ),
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AmoledSurface),
                border = BorderStroke(1.dp, AmoledBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Bold, color = AmoledText)
                        Text(
                            "${p.barcode} • ${p.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmoledMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Modal: ${formatRupiah(p.buyPrice)} | Jual: ${formatRupiah(p.sellPrice)} | Stok: ${p.stock}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (p.stock <= 0) AmoledDanger else AmoledText
                        )
                    }
                    Row {
                        IconButton(onClick = { onEdit(p) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Ubah", tint = AmoledGreenLight)
                        }
                        IconButton(onClick = { onDelete(p) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = AmoledDanger)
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

    val fieldColors = amoledTextFieldColors()
    val fieldShape = RoundedCornerShape(10.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmoledElevated,
        titleContentColor = AmoledText,
        textContentColor = AmoledText,
        title = { Text(if (initial == null) "Tambah Barang" else "Edit Barang", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(barcode, { barcode = it }, label = { Text("Barcode / SKU") }, singleLine = true, shape = fieldShape, colors = fieldColors)
                OutlinedTextField(name, { name = it }, label = { Text("Nama Barang") }, singleLine = true, shape = fieldShape, colors = fieldColors)
                OutlinedTextField(category, { category = it }, label = { Text("Kategori") }, singleLine = true, shape = fieldShape, colors = fieldColors)
                OutlinedTextField(
                    buyPrice,
                    { buyPrice = it.filter(Char::isDigit) },
                    label = { Text("Harga Modal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors
                )
                OutlinedTextField(
                    sellPrice,
                    { sellPrice = it.filter(Char::isDigit) },
                    label = { Text("Harga Jual (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors
                )
                OutlinedTextField(
                    stock,
                    { stock = it.filter(Char::isDigit) },
                    label = { Text("Stok") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = AmoledGreen, contentColor = AmoledBlack),
                shape = RoundedCornerShape(10.dp),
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
            ) { Text("Simpan", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = AmoledMuted) }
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
            StatCard("Transaksi", report.totalTransactions.toString(), AmoledText, Modifier.weight(1f))
            StatCard("Omzet", formatRupiah(report.totalRevenue), AmoledText, Modifier.weight(1.3f))
            StatCard("Laba", formatRupiah(report.totalProfit), AmoledGreenLight, Modifier.weight(1.3f))
        }

        Spacer(Modifier.height(16.dp))
        Text("Riwayat Transaksi Terbaru", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AmoledText)
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(report.recentTransactions, key = { it.id }) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AmoledSurface),
                    border = BorderStroke(1.dp, AmoledBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(tx.invoiceNo, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AmoledText)
                            Text(
                                "${tx.createdAt} • ${tx.paymentMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmoledMuted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatRupiah(tx.total),
                                fontWeight = FontWeight.Bold,
                                color = AmoledGreenLight
                            )
                            Text(
                                "Laba: ${formatRupiah(tx.profit)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmoledMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledSurface),
        border = BorderStroke(1.dp, AmoledBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = AmoledMuted)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = valueColor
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
        containerColor = AmoledElevated,
        titleContentColor = AmoledText,
        textContentColor = AmoledText,
        title = { Text("Struk Transaksi", fontWeight = FontWeight.Bold) },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AmoledBlack, RoundedCornerShape(10.dp))
                    .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = buildReceiptText(receipt),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = AmoledText,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = AmoledGreen, contentColor = AmoledBlack),
                shape = RoundedCornerShape(10.dp),
                onClick = onShare
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bagikan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = AmoledMuted) }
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
