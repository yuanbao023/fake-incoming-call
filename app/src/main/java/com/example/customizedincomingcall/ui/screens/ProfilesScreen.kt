package com.example.customizedincomingcall.ui.screens

import android.Manifest
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import com.example.customizedincomingcall.data.AppRepository
import com.example.customizedincomingcall.data.CallerProfile
import com.example.customizedincomingcall.util.ImageStore
import com.example.customizedincomingcall.util.Permissions
import java.util.UUID

@Composable
fun ProfilesScreen(repo: AppRepository) {
    val context = LocalContext.current
    var profiles by remember { mutableStateOf(repo.profiles) }
    var editing by remember { mutableStateOf<CallerProfile?>(null) }
    var showWarningFor by remember { mutableStateOf<Pair<CallerProfile, Boolean>?>(null) }

    fun refresh() { profiles = repo.profiles }

    val pickContactLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri != null) {
            editing = readContact(context, uri)
        }
    }
    val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) pickContactLauncher.launch(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("预设身份", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "这些身份会在模拟来电时显示。默认号码是虚构的；若填入真实号码，别人回拨会真的打给对方。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        profiles.forEach { profile ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatar(profile)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name, fontWeight = FontWeight.Medium)
                        Text(
                            profile.number,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { editing = profile }) {
                        Text("编辑", color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = {
                        repo.deleteProfile(profile.id)
                        refresh()
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "删除")
                    }
                }
            }
        }

        Button(
            onClick = {
                editing = CallerProfile(
                    id = UUID.randomUUID().toString(),
                    name = "",
                    number = "",
                    tint = (0xFF607D8B).toInt(),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("新增身份")
        }

        TextButton(
            onClick = {
                if (Permissions.hasContacts(context)) pickContactLauncher.launch(null)
                else contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("从通讯录导入联系人（自动带出姓名、号码、头像）") }
    }

    editing?.let { target ->
        ProfileEditorDialog(
            profile = target,
            isNew = profiles.none { it.id == target.id },
            onDismiss = { editing = null },
            onSave = { updated, isRealNumber ->
                editing = null
                val existed = profiles.any { it.id == updated.id }
                if (isRealNumber) {
                    showWarningFor = updated to existed
                } else {
                    if (existed) repo.updateProfile(updated) else repo.addProfile(updated)
                    refresh()
                }
            },
        )
    }

    showWarningFor?.let { (profile, existed) ->
        AlertDialog(
            onDismissRequest = { showWarningFor = null },
            title = { Text("确认使用真实号码？") },
            text = { Text("这个号码会被显示在模拟来电界面上。别人若回拨，会真的打到该号码的持有人。确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    if (existed) repo.updateProfile(profile) else repo.addProfile(profile)
                    refresh()
                    showWarningFor = null
                }) { Text("我知道风险") }
            },
            dismissButton = {
                TextButton(onClick = { showWarningFor = null }) { Text("取消") }
            },
        )
    }
}

private fun readContact(context: Context, uri: Uri): CallerProfile {
    var name = ""
    var number = ""
    var avatarPath: String? = null
    try {
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.Contacts.PHOTO_URI,
            ContactsContract.Contacts.HAS_PHONE_NUMBER,
        )
        context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)) ?: ""
                val photo = c.getString(c.getColumnIndex(ContactsContract.Contacts.PHOTO_URI))
                if (!photo.isNullOrBlank()) {
                    avatarPath = ImageStore.persist(context, Uri.parse(photo))
                }
                val hasPhone = c.getString(c.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)) == "1"
                val id = c.getString(c.getColumnIndex(ContactsContract.Contacts._ID))
                if (hasPhone) {
                    context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                        "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                        arrayOf(id),
                        null,
                    )?.use { pc ->
                        if (pc.moveToFirst()) {
                            number = pc.getString(pc.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)) ?: ""
                        }
                    }
                }
            }
        }
    } catch (_: Exception) {
    }
    return CallerProfile(
        id = UUID.randomUUID().toString(),
        name = name,
        number = number,
        avatarUri = avatarPath,
        tint = (0xFF607D8B).toInt(),
    )
}

@Composable
private fun ProfileAvatar(profile: CallerProfile) {
    val color = if (profile.tint != -1) Color(profile.tint) else Color(0xFF607D8B)
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        val avatarModel = profile.avatarUri?.let { path ->
            if (path.startsWith("/")) File(path) else path
        }
        if (avatarModel != null) {
            AsyncImage(
                model = avatarModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(profile.name.take(1), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    profile: CallerProfile,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (CallerProfile, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(profile.name) }
    var number by remember { mutableStateOf(profile.number) }
    var avatarUri by remember { mutableStateOf(profile.avatarUri) }
    val context = LocalContext.current

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) avatarUri = ImageStore.persist(context, uri) ?: uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "新增身份" else "编辑身份") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("显示姓名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("显示号码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { imagePicker.launch("image/*") }) {
                    Text(if (avatarUri == null) "选择头像（可选）" else "更换头像")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val digits = number.filter { it.isDigit() }
                val looksReal = digits.length in 10..11
                onSave(profile.copy(name = name, number = number, avatarUri = avatarUri), looksReal)
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
