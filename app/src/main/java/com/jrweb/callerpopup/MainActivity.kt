package com.jrweb.callerpopup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jrweb.callerpopup.data.*
import com.jrweb.callerpopup.service.FloatingPopupService
import kotlinx.coroutines.launch

val NavyPurple = Color(0xFF2A1454)
val PrimaryPurple = Color(0xFF5E2B97)
val AccentOrange = Color(0xFFFF6F00)
val LightBg = Color(0xFFF7F5FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(this)

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = PrimaryPurple,
                        secondary = AccentOrange,
                        background = LightBg
                    )
                ) {
                    MainScreen(db)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(db: AppDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customers by db.dao().getAllCustomersWithDetails().collectAsState(initial = emptyList())
    val tags by db.dao().getAllTags().collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerFullDetails?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    LaunchedEffect(Unit) {
        val perms = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("یادداشت هوشمند تماس", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("طراحی و توسعه: JRweb.ir", fontSize = 11.sp, color = Color(0xFFFFCC80))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPurple,
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingCustomer = null
                        showCustomerDialog = true
                    },
                    containerColor = AccentOrange,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "افزودن شماره")
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.People, null) },
                    label = { Text("شماره‌ها") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Label, null) },
                    label = { Text("برچسب‌های رنگی") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, null) },
                    label = { Text("مجوزها و تست") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(LightBg)) {
            when (selectedTab) {
                0 -> CustomersTab(
                    customers = customers.filter {
                        it.customer.name.contains(searchQuery, true) ||
                                it.customer.rawPhone.contains(searchQuery) ||
                                it.fields.any { f -> f.fieldValue.contains(searchQuery, true) }
                    },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onEdit = {
                        editingCustomer = it
                        showCustomerDialog = true
                    },
                    onDelete = { scope.launch { db.dao().deleteCustomer(it.customer) } },
                    onTestPopup = { details ->
                        val intent = Intent(context, FloatingPopupService::class.java).apply {
                            putExtra("CUSTOMER_NAME", details.customer.name)
                            putExtra("CUSTOMER_PHONE", details.customer.rawPhone)
                            putExtra("TAG_NAME", details.tag?.name ?: "بدون برچسب")
                            putExtra("TAG_COLOR", details.tag?.colorHex ?: "#4A148C")
                            putExtra("FIELDS_TEXT", details.fields.joinToString("\n") { "• ${it.fieldKey}: ${it.fieldValue}" })
                        }
                        context.startService(intent)
                    }
                )
                1 -> TagsTab(tags = tags, db = db)
                2 -> PermissionsTab()
            }
        }

        if (showCustomerDialog) {
            CustomerEditorDialog(
                existing = editingCustomer,
                tags = tags,
                onDismiss = { showCustomerDialog = false },
                onSave = { rawPhone, name, tagId, fields ->
                    val normalized = AppDatabase.normalizePhone(rawPhone)
                    if (normalized.length < 7) {
                        Toast.makeText(context, "شماره تماس معتبر وارد کنید", Toast.LENGTH_SHORT).show()
                        return@CustomerEditorDialog
                    }
                    scope.launch {
                        val customer = CustomerEntity(normalized, rawPhone, name, tagId)
                        val fieldEntities = fields.filter { it.first.isNotBlank() && it.second.isNotBlank() }
                            .map { CustomerFieldEntity(customerPhone = normalized, fieldKey = it.first.trim(), fieldValue = it.second.trim()) }
                        db.dao().saveCustomerComplete(customer, fieldEntities)
                        showCustomerDialog = false
                    }
                }
            )
        }
    }
}

@Composable
fun CustomersTab(
    customers: List<CustomerFullDetails>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onEdit: (CustomerFullDetails) -> Unit,
    onDelete: (CustomerFullDetails) -> Unit,
    onTestPopup: (CustomerFullDetails) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("جستجوی نام، شماره، شناسه VPN...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(customers) { item ->
                val tagColor = try {
                    Color(android.graphics.Color.parseColor(item.tag?.colorHex ?: "#5E2B97"))
                } catch (_: Exception) { PrimaryPurple }

                Card(
                    modifier = Modifier.fillMaxWidth().border(2.dp, tagColor, RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .background(tagColor, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(item.tag?.name ?: "عمومی", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(item.customer.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onTestPopup(item) }) {
                                Icon(Icons.Default.Visibility, "تست پاپ‌آپ", tint = AccentOrange)
                            }
                            IconButton(onClick = { onEdit(item) }) {
                                Icon(Icons.Default.Edit, "ویرایش", tint = PrimaryPurple)
                            }
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(Icons.Default.Delete, "حذف", tint = Color.Red)
                            }
                        }
                        Text("شماره: ${item.customer.rawPhone}", color = Color.DarkGray, fontSize = 14.sp)
                        if (item.fields.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            item.fields.forEach { field ->
                                Text("• ${field.fieldKey}: ${field.fieldValue}", fontSize = 13.sp, color = NavyPurple)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerEditorDialog(
    existing: CustomerFullDetails?,
    tags: List<TagEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, Int?, List<Pair<String, String>>) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var phone by remember { mutableStateOf(existing?.customer?.rawPhone ?: "") }
    var name by remember { mutableStateOf(existing?.customer?.name ?: "") }
    var selectedTagId by remember { mutableStateOf(existing?.customer?.tagId ?: tags.firstOrNull()?.id) }
    val dynamicFields = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            if (existing != null && existing.fields.isNotEmpty()) {
                addAll(existing.fields.map { it.fieldKey to it.fieldValue })
            } else {
                add("توضیحات" to "")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "ثبت شماره جدید" else "ویرایش اطلاعات") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("شماره تماس") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        IconButton(onClick = {
                            clipboard.getText()?.text?.let { phone = it }
                        }) {
                            Icon(Icons.Default.ContentPaste, "چسباندن شماره", tint = AccentOrange)
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام یا عنوان مشتری") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    Text("انتخاب رنگ و دسته:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tags) { tag ->
                            val c = try { Color(android.graphics.Color.parseColor(tag.colorHex)) } catch (_: Exception) { PrimaryPurple }
                            FilterChip(
                                selected = selectedTagId == tag.id,
                                onClick = { selectedTagId = tag.id },
                                label = { Text(tag.name) },
                                leadingIcon = {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(c))
                                }
                            )
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("فیلدهای دلخواه (کلید - مقدار):", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { dynamicFields.add("" to "") }) {
                            Icon(Icons.Default.Add, null)
                            Text("فیلد جدید")
                        }
                    }
                }
                items(dynamicFields.size) { index ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = dynamicFields[index].first,
                            onValueChange = { dynamicFields[index] = it to dynamicFields[index].second },
                            label = { Text("عنوان (مثلاً VPN)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = dynamicFields[index].second,
                            onValueChange = { dynamicFields[index] = dynamicFields[index].first to it },
                            label = { Text("مقدار") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        IconButton(onClick = { dynamicFields.removeAt(index) }) {
                            Icon(Icons.Default.RemoveCircleOutline, null, tint = Color.Red)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(phone, name.ifBlank { "مشتری" }, selectedTagId, dynamicFields.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun TagsTab(tags: List<TagEntity>, db: AppDatabase) {
    val scope = rememberCoroutineScope()
    var newTagName by remember { mutableStateOf("") }
    val presetColors = listOf("#FF6F00", "#5E2B97", "#D32F2F", "#00897B", "#1565C0", "#2E7D32", "#C2185B")
    var selectedHex by remember { mutableStateOf(presetColors.first()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("تعریف برچسب رنگی جدید", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyPurple)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = newTagName,
            onValueChange = { newTagName = it },
            label = { Text("نام دسته (مثلاً: مشتری تعمیرات)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(presetColors) { hex ->
                val color = Color(android.graphics.Color.parseColor(hex))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(if (selectedHex == hex) 3.dp else 0.dp, Color.Black, CircleShape)
                        .clickable { selectedHex = hex }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (newTagName.isNotBlank()) {
                    scope.launch {
                        db.dao().insertTag(TagEntity(name = newTagName.trim(), colorHex = selectedHex))
                        newTagName = ""
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
            modifier = Modifier.fillMaxWidth()
        ) { Text("افزودن برچسب") }

        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tags) { tag ->
                val c = try { Color(android.graphics.Color.parseColor(tag.colorHex)) } catch (_: Exception) { PrimaryPurple }
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(c))
                        Spacer(Modifier.width(12.dp))
                        Text(tag.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        IconButton(onClick = { scope.launch { db.dao().deleteTag(tag) } }) {
                            Icon(Icons.Default.Delete, null, tint = Color.Red)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsTab() {
    val context = LocalContext.current
    val hasOverlay = Settings.canDrawOverlays(context)
    val hasPhone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("وضعیت مجوزهای ضروری برنامه", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyPurple)

        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp)) {
                Text("۱. مجوز نمایش روی سایر برنامه‌ها (Overlay)", fontWeight = FontWeight.Bold)
                Text(if (hasOverlay) "وضعیت: فعال است" else "وضعیت: غیرفعال (برای نمایش کادر هنگام زنگ خوردن ضروری است)")
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)
                ) { Text("باز کردن تنظیمات نمایش روی صفحه") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp)) {
                Text("۲. مجوز خواندن وضعیت تماس و گزارش تماس", fontWeight = FontWeight.Bold)
                Text(if (hasPhone) "وضعیت: فعال است" else "وضعیت: نیاز به تایید در تنظیمات برنامه")
            }
        }

        Text("توسعه داده شده توسط JRweb (jrweb.ir)", color = PrimaryPurple, fontSize = 12.sp)
    }
}
