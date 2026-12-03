package com.nexa.social.feature.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.launch

@Composable internal fun ProfileActivityDialog(source:SupabaseOwnerAdminDataSource?,onDismiss:()->Unit,onOpenPost:(String)->Unit){
    val scope=rememberCoroutineScope()
    val categories=listOf("ALL" to "الكل","POST" to "المنشورات","COMMENT" to "التعليقات","REACTION" to "التفاعلات","SAVE" to "المحفوظات")
    var kind by remember{mutableStateOf("ALL")}
    var rows by remember{mutableStateOf<List<JsonObject>?>(null)}
    var busy by remember{mutableStateOf(false)}
    var more by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var confirm by remember{mutableStateOf<JsonObject?>(null)}
    var refresh by remember{mutableIntStateOf(0)}
    LaunchedEffect(kind,refresh,source){busy=true;rows=null;try{rows=source?.profileActivity(kind,0);more=(rows?.size?:0)==30}finally{busy=false}}
    AlertDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("سجل النشاط")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){categories.forEach{(code,label)->FilterChip(selected=kind==code,onClick={kind=code;error=""},label={Text(label)},enabled=!busy)}}
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(!busy&&rows==null)TextButton(onClick={refresh++}){Text("تعذر التحميل، إعادة المحاولة")}
            if(rows?.isEmpty()==true)Text("لا يوجد نشاط في هذا القسم")
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            LazyColumn(Modifier.heightIn(max=350.dp)){
                items(rows.orEmpty(),key={it.profileValue("kind")+":"+it.profileValue("id")}){row->
                    Column(Modifier.fillMaxWidth().padding(vertical=8.dp)){
                        Text(categories.firstOrNull{it.first==row.profileValue("kind")}?.second.orEmpty(),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                        Text(row.profileValue("preview").orEmpty().ifBlank{"محتوى منشور"},maxLines=3)
                        Text(row.profileValue("created_at").orEmpty().take(10),style=MaterialTheme.typography.labelSmall)
                        Row{TextButton(onClick={onDismiss();onOpenPost(row.profileValue("post_id").orEmpty())}){Text("فتح")}
                            if(row.profileValue("kind")!="POST")TextButton(enabled=!busy,onClick={confirm=row}){Text("إزالة",color=MaterialTheme.colorScheme.error)}
                        }
                        HorizontalDivider()
                    }
                }
                if(more)item{TextButton(enabled=!busy,onClick={scope.launch{busy=true;try{val next=source?.profileActivity(kind,rows.orEmpty().size);if(next!=null){rows=(rows.orEmpty()+next).distinctBy{it.profileValue("kind")+":"+it.profileValue("id")};more=next.size==30}else error="تعذر تحميل المزيد"}finally{busy=false}}}){Text("تحميل المزيد")}}
            }
        }
    },confirmButton={TextButton(enabled=!busy,onClick=onDismiss){Text("إغلاق")}})
    confirm?.let{row->AlertDialog(onDismissRequest={if(!busy)confirm=null},title={Text("إزالة النشاط؟")},text={Text("سيُزال التعليق أو التفاعل أو الحفظ نفسه، وليس مجرد إخفائه من السجل.")},confirmButton={TextButton(enabled=!busy,onClick={scope.launch{busy=true;try{if(source?.removeProfileActivity(row.profileValue("kind").orEmpty(),row.profileValue("id").orEmpty())==true){confirm=null;refresh++}else error="تعذرت الإزالة"}finally{busy=false}}}){Text("تأكيد")}},dismissButton={TextButton(enabled=!busy,onClick={confirm=null}){Text("إلغاء")}})}
}
