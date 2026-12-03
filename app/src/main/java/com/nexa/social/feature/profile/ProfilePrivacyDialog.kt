package com.nexa.social.feature.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.launch

internal val personalFields = listOf("bio" to "النبذة","city" to "المدينة","website" to "الموقع الإلكتروني","place_of_origin" to "المنشأ","current_residence" to "الإقامة","birth_date" to "تاريخ الميلاد","skills" to "المهارات","hobbies" to "الهوايات")

@Composable internal fun ProfilePrivacyDialog(id:String,source:SupabaseOwnerAdminDataSource?,onDismiss:()->Unit,onSaved:()->Unit){
    val scope=rememberCoroutineScope()
    var fields by remember(id){mutableStateOf<JsonObject?>(null)}
    val changes=remember(id){mutableStateMapOf<String,String>()}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    LaunchedEffect(id,source){fields=source?.profilePersonalFields(id)}
    AlertDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("خصوصية معلومات الملف")},text={
        Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("حدد جمهور كل معلومة. لن تظهر البيانات المخفية في نتائج قراءة الملف المباشرة.")
            if(fields==null)Text("جارٍ التحميل أو تعذر الاتصال")
            if(fields!=null)personalFields.forEach{(key,label)->
                Text(label,style=MaterialTheme.typography.titleSmall)
                val value=changes[key]?:fields.profileValue(key+"_audience")?:"PUBLIC"
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    listOf("PUBLIC" to "الجميع","FOLLOWERS" to "المتابعون","ONLY_ME" to "أنا فقط").forEach{(code,name)->
                        FilterChip(selected=value==code,onClick={changes[key]=code},label={Text(name)},enabled=!busy)
                    }
                }
            }
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(enabled=!busy&&fields!=null&&changes.isNotEmpty(),onClick={scope.launch{
        busy=true
        try{val patch=JsonObject().apply{changes.forEach{(k,v)->addProperty(k,v)}};if(source?.profileFieldAudiences(patch)==true){onSaved();onDismiss()}else error="تعذر حفظ الخصوصية"}finally{busy=false}
    }}){Text("حفظ")}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("إلغاء")}})
}

@Composable internal fun ProfileVisitorPreview(id:String,source:SupabaseOwnerAdminDataSource?,onDismiss:()->Unit){
    var audience by remember{mutableStateOf("PUBLIC")}
    var fields by remember{mutableStateOf<JsonObject?>(null)}
    LaunchedEffect(id,audience,source){fields=null;fields=source?.profilePersonalFields(id,audience)}
    AlertDialog(onDismissRequest=onDismiss,title={Text("معاينة خصوصية الملف")},text={
        Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                FilterChip(selected=audience=="PUBLIC",onClick={audience="PUBLIC"},label={Text("زائر غير متابع")})
                FilterChip(selected=audience=="FOLLOWERS",onClick={audience="FOLLOWERS"},label={Text("متابع")})
            }
            Text("المعلومات التالية محسوبة من الخادم وفق جمهور المعاينة. لا تحاكي حالة الحظر لشخص محدد.")
            if(fields==null)Text("جارٍ التحميل أو تعذر الاتصال")
            if(fields?.size()==0)Text("لا توجد معلومات مسموح بعرضها لهذا الجمهور")
            personalFields.forEach{(key,label)->
                fields?.get(key)?.takeUnless{it.isJsonNull}?.let{v->
                    val value=if(v.isJsonArray)v.asJsonArray.joinToString("، "){it.asString}else v.asString
                    if(value.isNotBlank()){Text(label,style=MaterialTheme.typography.labelMedium);Text(value)}
                }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("إغلاق")}})
}
