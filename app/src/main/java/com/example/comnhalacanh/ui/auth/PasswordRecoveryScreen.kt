package com.example.comnhalacanh.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.data.auth.AuthPolicy
import com.example.comnhalacanh.data.auth.RemoteAuthRepository
import com.example.comnhalacanh.data.network.ApiClient
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import kotlinx.coroutines.launch

@Composable
fun PasswordRecoveryScreen(token: String?, onBack: () -> Unit, onResetDone: () -> Unit) {
    val repository = remember { RemoteAuthRepository(ApiClient.auth()) }
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    BackHandler { if (!busy) { if (done && token != null) onResetDone() else onBack() } }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(if (token == null) "Khôi phục mật khẩu" else "Đặt mật khẩu mới", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        if (done) {
            Text(if (token == null) "Nếu email có tài khoản phù hợp, chúng tôi sẽ gửi liên kết khôi phục. Hãy kiểm tra hộp thư và thư rác." else "Mật khẩu đã được thay đổi. Vui lòng đăng nhập lại.")
            TextButton(onClick = { if (token == null) onBack() else onResetDone() }) { Text("Về đăng nhập") }
        } else {
            if (token == null) {
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth())
            } else {
                Text("Mật khẩu cần có từ 15 đến 128 ký tự.")
                val passwordKeyboard = KeyboardOptions(keyboardType = KeyboardType.Password)
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Mật khẩu mới") }, keyboardOptions = passwordKeyboard, visualTransformation = PasswordVisualTransformation(), enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = confirmation, onValueChange = { confirmation = it }, label = { Text("Nhập lại mật khẩu") }, keyboardOptions = passwordKeyboard, visualTransformation = PasswordVisualTransformation(), enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(16.dp))
            Button(enabled = !busy, onClick = {
                if (token == null && !AuthPolicy.validEmail(email)) { message = "Nhập địa chỉ email hợp lệ."; return@Button }
                if (token != null && (!AuthPolicy.validUnicode(password) || AuthPolicy.codePoints(password) !in 15..128 || password != confirmation)) { message = "Kiểm tra độ dài mật khẩu và phần nhập lại."; return@Button }
                busy = true; message = null
                scope.launch {
                    val result = if (token == null) repository.forgotPassword(email) else repository.resetPassword(token, password)
                    busy = false
                    when (result) {
                        is AuthResult.Success -> { password = ""; confirmation = ""; done = true }
                        is AuthResult.Failure -> message = when (result.error.kind) {
                            AuthFailureKind.InvalidInput -> if (token == null) "Email không hợp lệ." else "Liên kết không hợp lệ, đã hết hạn hoặc đã được sử dụng."
                            AuthFailureKind.RateLimited -> "Bạn thao tác quá nhanh. Vui lòng thử lại sau."
                            else -> "Không thể kết nối lúc này. Vui lòng thử lại."
                        }
                    }
                }
            }) { Text(if (busy) "Đang xử lý…" else if (token == null) "Gửi liên kết" else "Đặt lại mật khẩu") }
            TextButton(onClick = onBack, enabled = !busy) { Text("Quay lại") }
        }
    }
}
