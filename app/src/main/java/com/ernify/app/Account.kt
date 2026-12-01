package com.ernify.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom

private val AccLime = Color(0xFFCFEA6B)
private val AccBg = Color(0xFF0B0D0A)
private val AccSurface = Color(0xFF13160F)
private val AccMuted = Color(0xFF92998A)
private val AccText = Color(0xFFF3F5EF)

object AccountStore {
    private lateinit var secure: SharedPreferences
    private lateinit var plain: SharedPreferences

    var signedIn by mutableStateOf(false)
        private set
    var name by mutableStateOf("")
        private set
    var email by mutableStateOf("")
        private set
    var avatarIndex by mutableStateOf(0)
        private set
    var snowEnabled by mutableStateOf(true)
        private set

    private val avatars = listOf(R.drawable.avatar_tree, R.drawable.avatar_gift, R.drawable.avatar_snowman)

    fun avatarRes(): Int = avatars[avatarIndex.coerceIn(0, avatars.lastIndex)]
    fun avatarResources(): List<Int> = avatars

    fun init(context: Context) {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        secure = EncryptedSharedPreferences.create(
            context, "ernify_account", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        plain = context.getSharedPreferences("ernify_account_ui", Context.MODE_PRIVATE)
        signedIn = secure.getBoolean("signed_in", false)
        name = secure.getString("name", "") ?: ""
        email = secure.getString("email", "") ?: ""
        avatarIndex = plain.getInt("avatar", 0)
        snowEnabled = plain.getBoolean("snow", true)
    }

    fun hasAccount(): Boolean = secure.contains("hash")

    fun register(name: String, email: String, password: String): String? {
        if (hasAccount()) return "На этом устройстве уже есть аккаунт. Войдите в него."
        val cleanEmail = email.trim().lowercase()
        val cleanName = name.trim()
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        secure.edit()
            .putString("email", cleanEmail)
            .putString("name", cleanName)
            .putString("salt", salt)
            .putString("hash", hash(password, salt))
            .putBoolean("signed_in", true)
            .apply()
        this.email = cleanEmail
        this.name = cleanName
        signedIn = true
        return null
    }

    fun login(email: String, password: String): String? {
        if (!hasAccount()) return "Аккаунта нет. Сначала зарегистрируйтесь."
        val stored = secure.getString("email", "") ?: ""
        val salt = secure.getString("salt", "") ?: ""
        val storedHash = secure.getString("hash", "") ?: ""
        if (email.trim().lowercase() != stored || hash(password, salt) != storedHash) {
            return "Неверный email или пароль"
        }
        secure.edit().putBoolean("signed_in", true).apply()
        this.email = stored
        this.name = secure.getString("name", "") ?: ""
        signedIn = true
        return null
    }

    fun logout() {
        secure.edit().putBoolean("signed_in", false).apply()
        signedIn = false
    }

    fun updateName(newName: String) {
        name = newName.trim()
        secure.edit().putString("name", name).apply()
    }

    fun setAvatar(index: Int) {
        avatarIndex = index
        plain.edit().putInt("avatar", index).apply()
    }

    fun setSnow(on: Boolean) {
        snowEnabled = on
        plain.edit().putBoolean("snow", on).apply()
    }

    private fun hash(password: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + password).toByteArray()).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

@Composable
private fun AccField(value: String, onChange: (String) -> Unit, label: String, secret: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = AccText,
            unfocusedTextColor = AccText,
            focusedBorderColor = AccLime,
            unfocusedBorderColor = AccMuted.copy(alpha = 0.4f),
            focusedLabelColor = AccLime,
            unfocusedLabelColor = AccMuted,
            cursorColor = AccLime
        )
    )
}

@Composable
fun AuthScreen() {
    var registerMode by remember { mutableStateOf(!AccountStore.hasAccount()) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().background(AccBg).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.drawable.ic_snowflake), null, Modifier.size(44.dp))
        Spacer(Modifier.height(14.dp))
        Text("ERNIFY", color = AccLime, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        Spacer(Modifier.height(4.dp))
        Text(if (registerMode) "Создай аккаунт" else "Войди в аккаунт", color = AccMuted, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        if (registerMode) {
            AccField(name, { name = it }, "Имя")
            Spacer(Modifier.height(10.dp))
        }
        AccField(email, { email = it }, "Email")
        Spacer(Modifier.height(10.dp))
        AccField(password, { password = it }, "Пароль (минимум 8 символов)", secret = true)
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp)
        }
        Spacer(Modifier.height(18.dp))
        GradientButton(onClick = {
            error = if (registerMode) {
                if (name.isBlank() || !email.contains("@") || password.length < 8) {
                    "Заполни имя, email и пароль от 8 символов"
                } else AccountStore.register(name, email, password)
            } else {
                if (email.isBlank() || password.isBlank()) "Введите email и пароль"
                else AccountStore.login(email, password)
            }
        }) {
            Text(if (registerMode) "Зарегистрироваться" else "Войти", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = {
            registerMode = !registerMode
            error = null
        }) {
            Text(
                if (registerMode) "Уже есть аккаунт? Войти" else "Нет аккаунта? Регистрация",
                color = AccLime, fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = AccLime, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text(label, color = AccMuted, fontSize = 11.sp)
    }
}

@Composable
fun ProfileScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val favoritesCount = remember {
        context.getSharedPreferences("ernify_preferences", Context.MODE_PRIVATE)
            .getStringSet("favorites", emptySet<String>())?.size ?: 0
    }
    var editName by remember { mutableStateOf(AccountStore.name) }
    var savedNote by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().background(AccBg).statusBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onBack).padding(vertical = 8.dp)) {
            Text("← Назад", color = AccLime, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.size(104.dp).clip(CircleShape).background(AccSurface), contentAlignment = Alignment.Center) {
            Image(painterResource(AccountStore.avatarRes()), null, Modifier.size(72.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(AccountStore.name, color = AccText, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text(AccountStore.email, color = AccMuted, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))

        Text("Аватар", color = AccMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccountStore.avatarResources().forEachIndexed { index, res ->
                val selected = AccountStore.avatarIndex == index
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .background(if (selected) AccLime.copy(alpha = 0.18f) else AccSurface)
                        .clickable { AccountStore.setAvatar(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(res), null, Modifier.size(42.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AccSurface).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem("В избранном", favoritesCount.toString())
            StatItem("Просмотрено", "скоро")
        }
        Spacer(Modifier.height(16.dp))

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AccSurface).padding(16.dp)) {
            AccField(editName, { editName = it }, "Имя")
            Spacer(Modifier.height(10.dp))
            GradientButton(onClick = {
                if (editName.isNotBlank()) {
                    AccountStore.updateName(editName)
                    savedNote = "Имя сохранено"
                }
            }) {
                Text("Сохранить имя", fontWeight = FontWeight.Bold)
            }
            savedNote?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = AccMuted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(16.dp))

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AccSurface).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Снег", color = AccText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Падающий снег на экранах", color = AccMuted, fontSize = 11.sp)
            }
            Switch(
                checked = AccountStore.snowEnabled,
                onCheckedChange = { AccountStore.setSnow(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = AccBg, checkedTrackColor = AccLime)
            )
        }
        Spacer(Modifier.height(24.dp))

        OutlinedButton(onClick = { AccountStore.logout() }, modifier = Modifier.fillMaxWidth()) {
            Text("Выйти", color = AccLime)
        }
    }
}
