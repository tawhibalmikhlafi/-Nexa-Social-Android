package com.nexa.social.feature.messages

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

private fun Context.activity():Activity?=when(this){is Activity->this;is ContextWrapper->baseContext.activity();else->null}
@Composable internal fun rememberChatAuthentication(onSuccess:()->Unit):()->Unit{
    val context=LocalContext.current
    val success by rememberUpdatedState(onSuccess)
    val signal=remember{mutableStateOf<CancellationSignal?>(null)}
    val credential=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){if(it.resultCode==Activity.RESULT_OK)success()}
    DisposableEffect(Unit){onDispose{signal.value?.cancel()}}
    return {
        val manager=context.getSystemService(KeyguardManager::class.java)
        val activity=context.activity()
        if(manager?.isDeviceSecure!=true||activity==null)Toast.makeText(context,"فعّل قفل شاشة الهاتف أولًا",Toast.LENGTH_LONG).show()
        else if(Build.VERSION.SDK_INT>=30){
            signal.value?.cancel()
            val cancellation=CancellationSignal();signal.value=cancellation
            runCatching{
                BiometricPrompt.Builder(activity).setTitle("حماية محادثة Nexa").setSubtitle("تحقق بالبصمة أو رمز قفل الجهاز")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                    .build().authenticate(cancellation,context.mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
                        override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){success()}
                    })
            }.onFailure{Toast.makeText(context,"تعذر بدء التحقق",Toast.LENGTH_SHORT).show()}
        }else {
            @Suppress("DEPRECATION")
            val intent=manager.createConfirmDeviceCredentialIntent("حماية المحادثة","تحقق من هويتك")
            if(intent!=null)credential.launch(intent)
        }
    }
}
