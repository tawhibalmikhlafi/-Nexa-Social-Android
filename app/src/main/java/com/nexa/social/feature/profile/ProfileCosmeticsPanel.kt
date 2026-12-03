package com.nexa.social.feature.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.feature.pulse.SupabaseDailyPulseRepository
import kotlinx.coroutines.launch

@Composable internal fun ProfileCosmeticsPanel(repository:SupabaseDailyPulseRepository?,onChanged:()->Unit){
    var open by remember{mutableStateOf(false)}
    var catalog by remember{mutableStateOf<List<JsonObject>?>(null)}
    var orders by remember{mutableStateOf<List<JsonObject>?>(null)}
    var equipped by remember{mutableStateOf<JsonObject?>(null)}
    var balance by remember{mutableStateOf<String?>(null)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var reload by remember{mutableIntStateOf(0)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(open,reload,repository){
        if(open&&repository!=null){
            catalog=repository.cityRows("catalog")
            orders=repository.cityRows("orders")
            equipped=repository.cityRows("equipped")?.firstOrNull()
            balance=repository.cityWallet().profileValue("balance")
        }
    }
    TextButton(onClick={open=true},enabled=repository!=null,modifier=Modifier.fillMaxWidth()){Text("تخصيص الإطار والثيم والوسام")}
    if(open)AlertDialog(onDismissRequest={if(!busy)open=false},title={Text("تخصيص الملف")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            balance?.let{Text("رصيد العملات: "+it)}
            if(catalog==null||orders==null)Text("جارٍ التحميل أو تعذر الاتصال")
            if(message.isNotBlank())Text(message,color=MaterialTheme.colorScheme.primary)
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.heightIn(max=360.dp)){
                items(catalog.orEmpty().filter{it.profileValue("category") in setOf("frame","theme","badge")},key={it.profileValue("id").orEmpty()}){item->
                    val id=item.profileValue("id").orEmpty()
                    val category=item.profileValue("category").orEmpty()
                    val owned=orders.orEmpty().any{it.profileValue("item_id")==id&&it.profileValue("buyer_id")==it.profileValue("recipient_id")}
                    val active=equipped.profileValue(category+"_id")==id
                    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){Text(item.profileValue("title").orEmpty());Text(if(active)"مفعّل" else if(owned)"مملوك" else (item.profileValue("price")?:"")+" عملة",style=MaterialTheme.typography.labelSmall)}
                        TextButton(enabled=!busy&&!active&&orders!=null,onClick={scope.launch{busy=true;try{val ok=repository?.cityAction(if(owned)"equip" else "buy",id)==true;message=if(ok)"تم تنفيذ الإجراء" else "تعذر التنفيذ";if(ok){reload++;onChanged()}}finally{busy=false}}}){Text(if(active)"مفعّل" else if(owned)"تفعيل" else "شراء")}
                    }
                }
            }
        }
    },confirmButton={TextButton(enabled=!busy,onClick={open=false}){Text("إغلاق")}})
}
