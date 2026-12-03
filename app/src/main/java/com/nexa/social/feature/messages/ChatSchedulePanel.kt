package com.nexa.social.feature.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import java.time.OffsetDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ChatSchedulePanel(vm:ConversationViewModel,draft:String,onDismiss:()->Unit,onScheduled:(String)->Unit){
    val scope=rememberCoroutineScope()
    var text by remember{mutableStateOf(draft)}
    var at by remember{mutableStateOf(OffsetDateTime.now().plusHours(1).withSecond(0).withNano(0).toString())}
    var rows by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    suspend fun refresh(){val response=vm.scheduleOp("list");rows=runCatching{response?.asJsonArray?.map{it.asJsonObject}.orEmpty()}.getOrDefault(emptyList());if(response==null)error="تعذر تحميل الرسائل المجدولة"}
    LaunchedEffect(Unit){busy=true;try{refresh()}finally{busy=false}}
    fun action(op:String,id:String?=null){if(busy)return;busy=true;error="";scope.launch{try{
        val result=vm.scheduleOp(op,if(op=="create")text else null,if(op=="create")at else null,id)
        if(result==null||result.isJsonNull||(result.isJsonPrimitive&&result.asJsonPrimitive.isBoolean&&!result.asBoolean))error="تعذر تنفيذ العملية؛ تحقق من الاتصال والصلاحية"
        else {if(op=="create"){onScheduled(text);text=""};refresh()}
    }finally{busy=false}}}
    val valid=runCatching{val d=OffsetDateTime.parse(at);d.isAfter(OffsetDateTime.now().plusMinutes(1))&&d.isBefore(OffsetDateTime.now().plusDays(30))}.getOrDefault(false)
    ModalBottomSheet(onDismissRequest={if(!busy)onDismiss()}){
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("جدولة رسالة نصية",style=MaterialTheme.typography.titleLarge)
            Text("يُرسل الخادم الرسالة خلال دقيقة تقريبًا من الموعد، حتى لو أغلقت التطبيق. لا تتجاوز الجدولة 30 يومًا.",style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(text,{text=it.take(8000)},Modifier.fillMaxWidth(),label={Text("الرسالة")},maxLines=3)
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                FilterChip(selected=false,onClick={at=OffsetDateTime.now().plusHours(1).withSecond(0).withNano(0).toString()},label={Text("بعد ساعة")})
                FilterChip(selected=false,onClick={at=OffsetDateTime.now().plusDays(1).withSecond(0).withNano(0).toString()},label={Text("غدًا")})
            }
            OutlinedTextField(at,{at=it},Modifier.fillMaxWidth(),label={Text("التاريخ والوقت مع المنطقة الزمنية")},singleLine=true)
            Button(enabled=valid&&text.isNotBlank()&&!busy,onClick={action("create")},modifier=Modifier.fillMaxWidth()){Text("جدولة الإرسال")}
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max=220.dp)){
                items(rows,key={it.get("id").asString}){row->
                    val status=row.get("status").asString
                    Row(Modifier.fillMaxWidth().padding(vertical=4.dp)){Column(Modifier.weight(1f)){Text(if(status=="PENDING")row.get("body").asString else when(status){"SENT"->"أُرسلت";"CANCELLED"->"أُلغيت";else->"فشل الإرسال"});Text(row.get("send_at").asString,style=MaterialTheme.typography.labelSmall)};if(status=="PENDING")TextButton(enabled=!busy,onClick={action("cancel",row.get("id").asString)}){Text("إلغاء")}}
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
