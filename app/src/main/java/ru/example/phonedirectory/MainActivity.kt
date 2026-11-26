package ru.example.phonedirectory

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DirectoryScreen()
                }
            }
        }
    }
}

fun readContact(context: Context, uri: Uri): Pair<String, String>? {
    var name = ""
    var contactId = ""
    context.contentResolver.query(
        uri,
        arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
        null, null, null
    )?.use { c ->
        if (c.moveToFirst()) {
            contactId = c.getString(0) ?: ""
            name = c.getString(1) ?: ""
        }
    }
    if (contactId.isEmpty()) return null
    var phone = ""
    context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
        ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
        arrayOf(contactId), null
    )?.use { p ->
        if (p.moveToFirst()) phone = p.getString(0) ?: ""
    }
    return name to phone
}

@Composable
fun DirectoryScreen() {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf(ContactStore.load(context)) }
    var query by remember { mutableStateOf("") }
    var dialogFor by remember { mutableStateOf<Contact?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Contact?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            message = null
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            }.getOrNull()
            if (text.isNullOrBlank()) {
                message = "Не удалось прочитать файл"
            } else {
                val parsed = runCatching { Csv.parseContacts(text) }.getOrDefault(emptyList())
                if (parsed.isEmpty()) {
                    message = "В файле не найдено записей"
                } else {
                    var maxId = contacts.maxOfOrNull { it.id } ?: 0L
                    contacts = contacts + parsed.map { it.copy(id = ++maxId) }
                    ContactStore.save(context, contacts)
                    message = "Импортировано записей: " + parsed.size
                }
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(Csv.toCsv(contacts).toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { message = "Экспорт сохранён" }
                .onFailure { message = "Ошибка экспорта: " + (it.message ?: "") }
        }
    }

    val filtered = remember(contacts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) contacts
        else contacts.filter { c -> c.fieldValues().any { it.lowercase().contains(q) } }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.height(0.dp))
                Text("Добавить")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                "Телефонный справочник",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Поиск: фамилия, телефон, адрес…") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        TextButton(onClick = { query = "" }) { Text("Очистить") }
                    }
                }
            )

            Spacer(Modifier.height(4.dp))
            Text(
                if (query.isBlank()) "Записей: " + contacts.size
                else "Найдено: " + filtered.size + " из " + contacts.size
            )

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = {
                    importLauncher.launch(arrayOf("text/*", "text/comma-separated-values", "application/vnd.ms-excel"))
                }) { Text("Импорт CSV") }
                TextButton(onClick = { exportLauncher.launch("справочник.csv") }) { Text("Экспорт CSV") }
            }

            HorizontalDivider()

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { contact ->
                    ContactCard(
                        contact = contact,
                        query = query,
                        onEdit = { dialogFor = contact },
                        onDelete = { pendingDelete = contact }
                    )
                }
            }
        }
    }

    if (showAdd) {
        ContactDialog(
            title = "Новая запись",
            initial = List(11) { "" },
            onDismiss = { showAdd = false }
        ) { values ->
            var maxId = contacts.maxOfOrNull { it.id } ?: 0L
            contacts = contacts + contactFrom(++maxId, values)
            ContactStore.save(context, contacts)
            showAdd = false
            message = "Запись добавлена"
        }
    }

    dialogFor?.let { contact ->
        ContactDialog(
            title = "Изменение записи",
            initial = contact.toList(),
            onDismiss = { dialogFor = null }
        ) { values ->
            contacts = contacts.map { if (it.id == contact.id) contactFrom(it.id, values) else it }
            ContactStore.save(context, contacts)
            dialogFor = null
            message = "Изменения сохранены"
        }
    }

    pendingDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить запись?") },
            text = { Text("«" + contact.fullName() + "» будет удалена безвозвратно.") },
            confirmButton = {
                TextButton(onClick = {
                    contacts = contacts.filterNot { it.id == contact.id }
                    ContactStore.save(context, contacts)
                    pendingDelete = null
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
fun ContactCard(contact: Contact, query: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (contact.fullName().isNotBlank()) {
                Text(
                    highlight(contact.fullName(), query),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
            val phones = listOf(contact.phone1, contact.phone2, contact.phone3, contact.phone4, contact.phone5)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            if (phones.isNotBlank()) {
                Text(highlight(phones, query), fontSize = 14.sp)
            }
            val address = listOf(contact.settlement, contact.street, contact.house)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            if (address.isNotBlank()) {
                Text(
                    highlight(address, query),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(modifier = Modifier.align(Alignment.End)) {
                TextButton(onClick = onEdit) { Text("Изменить") }
                TextButton(onClick = onDelete) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun ContactDialog(title: String, initial: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    val context = LocalContext.current
    val labels = listOf(
        "Фамилия", "Имя", "Отчество",
        "Телефон 1", "Телефон 2", "Телефон 3", "Телефон 4", "Телефон 5",
        "Населённый пункт", "Улица", "Дом / корпус / квартира"
    )
    val values = remember(initial) { initial.toMutableStateList() }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            val result = readContact(context, uri)
            if (result == null) {
                Toast.makeText(context, "Не удалось прочитать контакт", Toast.LENGTH_SHORT).show()
            } else {
                val (name, phone) = result
                val words = name.split(" ").filter { it.isNotBlank() }
                if (words.isNotEmpty()) values[0] = words[0]
                if (words.size > 1) values[1] = words[1]
                if (words.size > 2) values[2] = words[2]
                if (phone.isNotBlank()) values[3] = phone
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pickLauncher.launch(null)
        else Toast.makeText(context, "Нет доступа к контактам", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                        == PackageManager.PERMISSION_GRANTED
                    ) {
                        pickLauncher.launch(null)
                    } else {
                        permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                }) { Text("Взять из контактов") }
                labels.forEachIndexed { i, label ->
                    OutlinedTextField(
                        value = values[i],
                        onValueChange = { values[i] = it },
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(values.toList()) }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

fun highlight(text: String, query: String): AnnotatedString {
    val q = query.trim().lowercase()
    if (q.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    val ranges = mutableListOf<Pair<Int, Int>>()
    var start = 0
    while (true) {
        val i = lower.indexOf(q, start)
        if (i < 0) break
        ranges.add(i to i + q.length)
        start = i + q.length
    }
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        for ((s, e) in ranges) {
            addStyle(SpanStyle(background = Color(0xFFFFF59D)), s, e)
        }
    }
}
