package com.monii.moneycalendar.presentation.stats

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.TransactionMeta
import com.monii.moneycalendar.util.formatCompactVnd
import com.monii.moneycalendar.util.formatVnd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File
import kotlin.math.ln
import kotlin.math.roundToInt

private data class SpendingCluster(
    val id: String,
    val center: GeoPoint,
    val placeLabel: String,
    val totalVnd: Long,
    val transactions: List<Transaction>
)

/**
 * Interactive OpenStreetMap spending bubble map (no Google Maps API key required).
 * Groups transactions with real saved GPS coordinates into proportional amount bubbles
 * with dark transaction-count badges and an expandable summary sheet at the bottom.
 */
@Composable
fun StatsMapTab(
    transactions: List<Transaction>,
    selectedCategory: TransactionCategory?,
    onSelectCategory: (TransactionCategory?) -> Unit,
    metaVersion: Int,
    onMetaUpdated: () -> Unit,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasLocationPermission by remember {
        mutableStateOf(TransactionLocationStore.hasLocationPermission(context))
    }
    var sheetExpanded by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var selectedClusterId by remember { mutableStateOf<String?>(null) }
    var mapRef by remember { mutableStateOf<MapView?>(null) }
    var pinningMessage by remember { mutableStateOf<String?>(null) }

    val locationMetaMap = remember(metaVersion, transactions) {
        TransactionLocationStore.getAllMeta(context)
    }

    val filteredExpenses = remember(transactions, selectedCategory) {
        transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                (selectedCategory == null || tx.category == selectedCategory)
        }
    }

    val clusters = remember(filteredExpenses, locationMetaMap) {
        buildClusters(filteredExpenses, locationMetaMap)
    }
    val mappedTotal = remember(clusters) { clusters.sumOf { it.totalVnd } }
    val mappedTxCount = remember(clusters) { clusters.sumOf { it.transactions.size } }
    val unmappedCount = (filteredExpenses.size - mappedTxCount).coerceAtLeast(0)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            val loc = TransactionLocationStore.getLastKnownLocation(context)
            if (loc != null) {
                mapRef?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude), 14.5, 450L)
            }
        }
    }

    // Configure osmdroid cache safely before creating MapView
    val mapView = remember {
        runCatching {
            val cfg = Configuration.getInstance()
            cfg.userAgentValue = context.packageName
            val base = File(context.cacheDir, "osmdroid").apply { mkdirs() }
            cfg.osmdroidBasePath = base
            cfg.osmdroidTileCache = File(base, "tiles").apply { mkdirs() }
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(12.5)
            val initialCenter = clusters.firstOrNull()?.center
                ?: TransactionLocationStore.getLastKnownLocation(context)?.let {
                    GeoPoint(it.latitude, it.longitude)
                }
                ?: GeoPoint(16.0544, 108.2022) // Default overview (Đà Nẵng)
            controller.setCenter(initialCenter)
            mapRef = this
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { mapView.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { mapView.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { mapView.onDetach() }
        }
    }

    // Refresh bubble markers whenever clusters or selection change
    LaunchedEffect(clusters, selectedClusterId, isDarkTheme) {
        runCatching {
            mapView.overlays.clear()
            val maxAmount = clusters.maxOfOrNull { it.totalVnd }?.coerceAtLeast(1L) ?: 1L
            clusters.forEach { cluster ->
                val isSelected = selectedClusterId == cluster.id
                val marker = Marker(mapView).apply {
                    position = cluster.center
                    title = cluster.placeLabel
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createBubbleDrawable(
                        context = context,
                        amountText = formatMapBubbleAmount(cluster.totalVnd),
                        count = cluster.transactions.size,
                        ratio = (ln(cluster.totalVnd.toDouble().coerceAtLeast(1000.0)) /
                            ln(maxAmount.toDouble().coerceAtLeast(1000.0))).toFloat().coerceIn(0.4f, 1f),
                        isSelected = isSelected
                    )
                    setOnMarkerClickListener { _, _ ->
                        selectedClusterId = cluster.id
                        sheetExpanded = true
                        mapView.controller.animateTo(cluster.center, 14.5, 350L)
                        true
                    }
                }
                mapView.overlays.add(marker)
            }
            if (clusters.isNotEmpty() && selectedClusterId == null) {
                mapView.controller.animateTo(clusters.first().center)
            }
            mapView.invalidate()
        }
    }

    val cardBorder = if (isDarkTheme) CardBorderDark else CardBorderLight
    val pillBg = if (isDarkTheme) Color(0xFF1A2520) else Color.White

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        // Floating Top Filter Pill + My Location GPS Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable { showCategoryMenu = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = selectedCategory?.labelVi ?: "Tất cả danh mục",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                DropdownMenu(
                    expanded = showCategoryMenu,
                    onDismissRequest = { showCategoryMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Tất cả danh mục", fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            onSelectCategory(null)
                            showCategoryMenu = false
                        }
                    )
                    listOf(
                        TransactionCategory.FOOD,
                        TransactionCategory.DRINK,
                        TransactionCategory.TRANSPORT,
                        TransactionCategory.SHOPPING,
                        TransactionCategory.HOUSING,
                        TransactionCategory.ENTERTAINMENT,
                        TransactionCategory.HEALTH,
                        TransactionCategory.OTHER
                    ).forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.labelVi) },
                            onClick = {
                                onSelectCategory(cat)
                                showCategoryMenu = false
                            }
                        )
                    }
                }
            }

            // GPS Locate button
            Surface(
                shape = CircleShape,
                color = pillBg,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(40.dp)
                    .border(1.dp, cardBorder, CircleShape)
                    .clickable {
                        if (!hasLocationPermission) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            val loc = TransactionLocationStore.getLastKnownLocation(context)
                            if (loc != null) {
                                mapView.controller.animateTo(GeoPoint(loc.latitude, loc.longitude), 15.0, 450L)
                            } else {
                                pinningMessage = "Chưa lấy được vị trí GPS hiện tại. Hãy bật Vị trí trên máy."
                            }
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Vị trí của tôi",
                        tint = if (hasLocationPermission) ForestPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Expandable Bottom Summary Sheet ("X chỗ" + Total + Chevron)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = pillBg.copy(alpha = 0.97f),
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 92.dp)
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 8.dp)
                        .width(34.dp)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0xFF394D43) else Color(0xFFD2DDD3))
                )

                // Summary header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sheetExpanded = !sheetExpanded }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${clusters.size} chỗ",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (unmappedCount > 0) {
                            Text(
                                text = "$unmappedCount giao dịch chưa gắn GPS",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatVnd(mappedTotal),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = if (sheetExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (!pinningMessage.isNullOrBlank()) {
                    Text(
                        text = pinningMessage ?: "",
                        fontSize = 11.sp,
                        color = if (isDarkTheme) AmberWarningDark else AmberWarning,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                if (sheetExpanded) {
                    HorizontalDivider(color = cardBorder)
                    if (clusters.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Chưa có giao dịch nào gắn vị trí GPS trong tháng này.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    if (!hasLocationPermission) {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    } else {
                                        scope.launch {
                                            val loc = TransactionLocationStore.getLastKnownLocation(context)
                                            if (loc == null) {
                                                pinningMessage = "Hãy bật GPS trên thiết bị rồi thử lại."
                                                return@launch
                                            }
                                            withContext(Dispatchers.IO) {
                                                filteredExpenses.firstOrNull()?.let { latestTx ->
                                                    TransactionLocationStore.captureAndSaveForTransaction(
                                                        context = context,
                                                        txId = latestTx.id
                                                    )
                                                }
                                            }
                                            onMetaUpdated()
                                            pinningMessage = null
                                            mapView.controller.animateTo(GeoPoint(loc.latitude, loc.longitude), 14.5, 450L)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ForestPrimary,
                                    contentColor = Color.White
                                ),
                                shape = CircleShape,
                                modifier = Modifier.height(38.dp)
                            ) {
                                Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (!hasLocationPermission) "Cấp quyền vị trí GPS"
                                    else "Gắn GPS cho giao dịch gần nhất",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(clusters, key = { it.id }) { cluster ->
                                val active = selectedClusterId == cluster.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (active) {
                                                if (isDarkTheme) Color(0xFF23382C) else Color(0xFFEDF6EE)
                                            } else Color.Transparent
                                        )
                                        .clickable {
                                            selectedClusterId = cluster.id
                                            mapView.controller.animateTo(cluster.center, 15.0, 400L)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(if (isDarkTheme) Color(0xFF4757B8) else Color(0xFF5A67E8)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${cluster.transactions.size}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cluster.placeLabel,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${cluster.transactions.size} giao dịch",
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatVnd(cluster.totalVnd),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildClusters(
    expenses: List<Transaction>,
    metaMap: Map<String, TransactionMeta>
): List<SpendingCluster> {
    data class MappedTx(val tx: Transaction, val lat: Double, val lng: Double, val place: String?)

    val mapped = expenses.mapNotNull { tx ->
        val m = metaMap[tx.id] ?: return@mapNotNull null
        val lat = m.latitude ?: return@mapNotNull null
        val lng = m.longitude ?: return@mapNotNull null
        MappedTx(tx, lat, lng, m.placeName)
    }

    // Group transactions within ~200m into clean map bubbles
    return mapped
        .groupBy { item ->
            val latKey = (item.lat * 500.0).roundToInt()
            val lngKey = (item.lng * 500.0).roundToInt()
            "${latKey}_$lngKey"
        }
        .entries
        .map { (id, items) ->
            val avgLat = items.map { it.lat }.average()
            val avgLng = items.map { it.lng }.average()
            val total = items.sumOf { it.tx.amountVnd }
            val place = items.firstNotNullOfOrNull { it.place?.takeIf { p -> p.isNotBlank() } }
                ?: items.first().tx.title
            SpendingCluster(
                id = id,
                center = GeoPoint(avgLat, avgLng),
                placeLabel = place,
                totalVnd = total,
                transactions = items.map { it.tx }.sortedByDescending { it.amountVnd }
            )
        }
        .sortedByDescending { it.totalVnd }
}

private fun formatMapBubbleAmount(amount: Long): String {
    return when {
        amount >= 1_000_000L -> {
            val tr = amount.toDouble() / 1_000_000.0
            val formatted = if (tr % 1.0 < 0.05) "${tr.toInt()}tr"
            else String.format("%.1ftr", tr).replace('.', ',')
            formatted
        }
        amount >= 1_000L -> "${(amount / 1_000L)}k"
        else -> "$amount"
    }
}

private fun createBubbleDrawable(
    context: Context,
    amountText: String,
    count: Int,
    ratio: Float,
    isSelected: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val diameterDp = 38f + (ratio * 34f)
    val badgePadDp = 12f
    val totalPx = ((diameterDp + badgePadDp * 2f) * density).roundToInt()
    val cx = totalPx / 2f
    val cy = totalPx / 2f
    val radiusPx = (diameterDp / 2f) * density

    val bitmap = Bitmap.createBitmap(totalPx, totalPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Bubble fill (clean indigo-violet matching the screenshot style, or deep forest when selected)
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = if (isSelected) android.graphics.Color.parseColor("#234332")
        else android.graphics.Color.parseColor("#5B6AE6")
        setShadowLayer(4f * density, 0f, 2f * density, android.graphics.Color.argb(65, 0, 0, 0))
    }
    canvas.drawCircle(cx, cy, radiusPx, fillPaint)

    // Crisp white border ring
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (if (isSelected) 3f else 2f) * density
        color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, radiusPx, strokePaint)

    // Centered amount text
    val textSizeSp = if (diameterDp > 56f) 13.5f else if (diameterDp > 46f) 11.5f else 10.5f
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = textSizeSp * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val bounds = Rect()
    textPaint.getTextBounds(amountText, 0, amountText.length, bounds)
    canvas.drawText(amountText, cx, cy + bounds.height() / 2f, textPaint)

    // Dark transaction count badge at top-right when count > 1
    if (count > 1) {
        val bRadius = 9.5f * density
        val bx = cx + radiusPx * 0.72f
        val by = cy - radiusPx * 0.72f
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.parseColor("#1D232A")
        }
        canvas.drawCircle(bx, by, bRadius, badgeBg)
        canvas.drawCircle(bx, by, bRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
            color = android.graphics.Color.WHITE
        })
        val bText = count.toString()
        val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 9.5f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bBounds = Rect()
        bPaint.getTextBounds(bText, 0, bText.length, bBounds)
        canvas.drawText(bText, bx, by + bBounds.height() / 2f, bPaint)
    }

    return BitmapDrawable(context.resources, bitmap)
}
