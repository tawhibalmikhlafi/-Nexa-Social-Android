package com.nexa.social.feature.admin

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nexa.social.data.remote.SupabaseAuthDataSource
import com.nexa.social.ui.components.NexaTopBar
import kotlinx.coroutines.launch

private fun Context.findActivity():Activity? = when(this){is Activity->this;is ContextWrapper->baseContext.findActivity();else->null}

@Composable internal fun NexaMfaScreen(auth:SupabaseAuthDataSource?,onBack:()->Unit,onVerified:()->Unit){
    var factors by remember { mutableStateOf<List<SupabaseAuthDataSource.MfaFactor>?>(null) }
    var enrollment by remember { mutableStateOf<SupabaseAuthDataSource.MfaEnrollment?>(null) }
    var selected by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var level by remember { mutableStateOf(auth?.assuranceLevel() ?: "aal1") }
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    DisposableEffect(context){
        val window=context.findActivity()?.window
        val wasSecure=window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE)!=0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if(!wasSecure) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    LaunchedEffect(revision,auth){
        busy=true
        factors=auth?.mfaFactors()
        if(factors==null)message="تعذر قراءة وسائل المصادقة؛ تحقق من الاتصال."
        level=auth?.assuranceLevel()?:"aal1"
        busy=false
    }
    BackHandler { if(!busy)onBack() }
    Column(Modifier.fillMaxSize()){
        NexaTopBar(title="التحقق بخطوتين",onBack={if(!busy)onBack()})
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(if(level=="aal2")"تم التحقق من الجلسة الحالية" else "الجلسة الحالية لم تُؤكد بخطوتين",style=MaterialTheme.typography.titleLarge)
            Text("استخدم تطبيق مصادقة TOTP على جهاز موثوق. لا تشارك مفتاح الإعداد أو رمز التحقق مع أي شخص.")
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank()) Text(message)
            if(factors==null) OutlinedButton(onClick={revision++},enabled=!busy){Text("إعادة المحاولة")}
            factors.orEmpty().filter{it.verified}.forEach{factor->
                Card(onClick={if(!busy){selected=factor.id;enrollment=null;code=""}},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(12.dp)){Text(factor.label,style=MaterialTheme.typography.titleMedium);Text(if(selected==factor.id)"محدد للتحقق" else "وسيلة مصادقة مؤكدة")}
                }
            }
            factors.orEmpty().filter{!it.verified&&it.id!=enrollment?.id}.forEach{factor->
                Text("إعداد غير مكتمل: "+factor.label)
                OutlinedButton(enabled=!busy,onClick={
                    busy=true;scope.launch{try{message=if(auth?.removePendingMfa(factor.id)==true)"تم إلغاء الإعداد غير المكتمل" else "تعذر إلغاؤه";revision++}finally{busy=false}}
                }){Text("إلغاء الإعداد غير المكتمل")}
            }
            if(enrollment==null&&factors!=null) Button(enabled=!busy,onClick={
                busy=true;scope.launch{try{val result=auth?.enrollMfa();if(result!=null){enrollment=result;selected=result.id;code="";message=""}else message="تعذر بدء إعداد المصادقة."}finally{busy=false}}
            }){Text("إضافة تطبيق مصادقة")}
            enrollment?.let{pending->
                Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("أدخل مفتاح الإعداد يدويًا في تطبيق المصادقة (رمز يعتمد على الوقت).")
                    Text(pending.secret,style=MaterialTheme.typography.titleMedium)
                    Text("احتفظ بوسيلة الاسترداد الخاصة بحسابك قبل المتابعة.")
                }}
            }
            if(selected.isNotBlank()){
                OutlinedTextField(code,{code=it.filter(Char::isDigit).take(6)},Modifier.fillMaxWidth(),label={Text("رمز المصادقة المكوّن من 6 أرقام")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),visualTransformation=PasswordVisualTransformation(),singleLine=true)
                Button(enabled=!busy&&code.length==6,onClick={
                    busy=true;val entered=code;code="";scope.launch{try{
                        if(auth?.verifyMfa(selected,entered)==true){enrollment=null;selected="";level=auth.assuranceLevel();message="تم التحقق بنجاح";onVerified();revision++}else message="لم يتم التحقق؛ راجع الرمز وحاول مرة أخرى."
                    }finally{busy=false}}
                }){Text("تأكيد التحقق")}
            }
        }
    }
}
