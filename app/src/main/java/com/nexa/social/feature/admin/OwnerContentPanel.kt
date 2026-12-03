package com.nexa.social.feature.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.JsonObject
import com.nexa.social.data.remote.OwnerContentRow
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class ContentSectionState(val kind:String="ALL",val search:String="",val page:Int=0,val rows:List<JsonObject> = emptyList(),val loading:Boolean=true,val error:String?=null)
internal class OwnerContentViewModel:ViewModel(){
    private val mutable=MutableStateFlow(ContentSectionState())
    val state=mutable.asStateFlow()
    private var request:Job?=null
    private var generation=0
    fun load(api:SupabaseOwnerAdminDataSource?,kind:String=mutable.value.kind,search:String=mutable.value.search,page:Int=mutable.value.page){
        val current=++generation;request?.cancel()
        mutable.value=ContentSectionState(kind,search,page.coerceAtLeast(0))
        request=viewModelScope.launch{
            val result=api?.contentPage(kind,search,page.coerceAtLeast(0)*50)
            if(current==generation) mutable.value=ContentSectionState(kind,search,page.coerceAtLeast(0),result.orEmpty(),false,if(result==null)api?.lastError?:"تعذر قراءة المحتوى" else null)
        }
    }
    fun clear(){generation++;request?.cancel();mutable.value=ContentSectionState()}
}
private val contentKinds=listOf("ALL" to "الكل","POST" to "المنشورات","CLIP" to "الريلز","STORY" to "القصص","COMMENT" to "تعليقات المنشورات","CLIP_COMMENT" to "تعليقات الريلز","GROUP_POST" to "منشورات المجموعات","GROUP_COMMENT" to "تعليقات المجموعات","WORLD_POST" to "منشورات العوالم","WORLD_COMMENT" to "تعليقات العوالم","PULSE_ENTRY" to "مشاركات النبض","PULSE_COMMENT" to "تعليقات النبض")
private fun JsonObject.vals(k:String)=runCatching{get(k)?.takeUnless{it.isJsonNull}?.asString.orEmpty()}.getOrDefault("")
private fun JsonObject.rowKey()=vals("content_type")+":"+vals("id")
private fun JsonObject.toContentRow()=OwnerContentRow(vals("id"),vals("content_type"),vals("body"),vals("author_name"),vals("created_at"),vals("group_name"))

@Composable internal fun OwnerContentPanel(api:SupabaseOwnerAdminDataSource?,modifier:Modifier=Modifier,vm:OwnerContentViewModel=viewModel(key="owner_content")){
    val state by vm.state.collectAsStateWithLifecycle()
    var search by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<Set<String>>(emptySet())}
    var targets by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var action by remember{mutableStateOf("")}
    var reason by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    LaunchedEffect(api){vm.load(api)}
    DisposableEffect(vm){onDispose{vm.clear()}}
    fun reload(){selected=emptySet();vm.load(api)}
    fun confirm(next:String,rows:List<JsonObject>){action=next;targets=rows;reason=""}
    if(action.isNotBlank()) AlertDialog(onDismissRequest={if(!busy)action=""},title={Text(when(action){"hide"->"إخفاء المحتوى";"restore"->"استعادة الظهور";else->"حذف المحتوى نهائيًا"})},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Text("العناصر المحددة: "+targets.size);Text(if(action=="delete")"الحذف غير قابل للتراجع، وتُنظف الملفات المؤهلة على الخادم." else "يتغير ظهور المحتوى دون حذف السجلات.");OutlinedTextField(reason,{reason=it.take(1000)},label={Text("سبب الإجراء")})}},
        confirmButton={TextButton(enabled=!busy&&reason.trim().length>=3&&targets.isNotEmpty(),onClick={
            busy=true;scope.launch{try{
                val ok=when(action){"hide","restore"->api?.setContentHidden(targets.first().vals("content_type"),targets.first().vals("id"),action=="hide",reason)==true;else->if(targets.size==1)api?.deleteContent(targets.first().vals("content_type"),targets.first().vals("id"),reason)==true else api?.deleteContentBatch(targets.map{it.toContentRow()},reason)==true}
                if(ok){message=if(action=="delete")"تم حذف السجلات؛ تنظيف الوسائط المؤهلة مجدول" else "تم تسجيل القرار";action="";reload()}else message=api?.lastError?:"لم يؤكد الخادم الإجراء"
            }finally{busy=false}}
        }){Text("تأكيد")}},dismissButton={TextButton(enabled=!busy,onClick={action=""}){Text("إلغاء")}})
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("إدارة المحتوى؛ تُعرض بيانات تعريفية فقط للمحتوى غير العام.")
        OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),label={Text("بحث بالمحتوى العام أو الاسم أو المعرّف")},singleLine=true)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Button(onClick={selected=emptySet();vm.load(api,state.kind,search,0)},enabled=!busy&&!state.loading){Text("بحث")};OutlinedButton(onClick={reload()},enabled=!busy){Text("تحديث")}}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            contentKinds.forEach{(k,label)->FilterChip(selected=state.kind==k,onClick={selected=emptySet();vm.load(api,k,search,0)},label={Text(label)})}
        }
        if(state.loading||busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        if(message.isNotBlank())Text(message)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            TextButton(onClick={selected=if(selected.size==state.rows.size)emptySet()else state.rows.map{it.rowKey()}.toSet()},enabled=state.rows.isNotEmpty()&&!busy){Text("تحديد الصفحة")}
            TextButton(enabled=selected.isNotEmpty()&&!busy,onClick={confirm("delete",state.rows.filter{it.rowKey() in selected})}){Text("حذف المحدد ("+selected.size+")")}
        }
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(state.rows.isEmpty()&&!state.loading&&state.error==null)item{Text("لا توجد نتائج")}
            items(state.rows,key={it.rowKey()}){row->
                val hidden=row.vals("hidden")=="true"
                Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Row{Checkbox(checked=row.rowKey() in selected,onCheckedChange={selected=if(it)selected+row.rowKey()else selected-row.rowKey()});Column{Text(contentKinds.firstOrNull{it.first==row.vals("content_type")}?.second?:row.vals("content_type"),style=MaterialTheme.typography.titleMedium);Text(if(hidden)"مخفي" else "غير مخفي إداريًا")}}
                    Text(row.vals("body").ifBlank{"بدون نص"})
                    Text(row.vals("author_name")+" • "+row.vals("group_name")+" • "+row.vals("created_at"),style=MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={confirm(if(hidden)"restore" else "hide",listOf(row))},enabled=!busy){Text(if(hidden)"استعادة" else "إخفاء")};TextButton(onClick={confirm("delete",listOf(row))},enabled=!busy){Text("حذف")}}
                }}
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(enabled=state.page>0&&!state.loading&&!busy,onClick={selected=emptySet();vm.load(api,page=state.page-1)}){Text("السابق")};Text("صفحة "+(state.page+1));OutlinedButton(enabled=state.rows.size==50&&!state.loading&&!busy,onClick={selected=emptySet();vm.load(api,page=state.page+1)}){Text("التالي")}}
    }
}

@Composable internal fun OwnerWorldReportsPanel(api:SupabaseOwnerAdminDataSource?,modifier:Modifier=Modifier){
    var rows by remember{mutableStateOf<List<JsonObject>?>(null)}
    var page by remember{mutableIntStateOf(0)}
    var revision by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(true)}
    var target by remember{mutableStateOf<JsonObject?>(null)}
    var status by remember{mutableStateOf("REVIEWED")}
    var reason by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    LaunchedEffect(page,revision){loading=true;rows=api?.worldReports(page*50);error=if(rows==null)api?.lastError?:"تعذر تحميل البلاغات" else "";loading=false}
    target?.let{row->AlertDialog(onDismissRequest={if(!busy)target=null},title={Text("قرار البلاغ")},text={Column{Row(Modifier.horizontalScroll(rememberScrollState())){listOf("REVIEWED" to "مراجعة","RESOLVED" to "معالجة","DISMISSED" to "رفض").forEach{(v,l)->FilterChip(selected=status==v,onClick={status=v},label={Text(l)})}};OutlinedTextField(reason,{reason=it},label={Text("سبب القرار")})}},confirmButton={TextButton(enabled=!busy&&reason.trim().length>=3,onClick={busy=true;scope.launch{try{if(api?.worldReportDecision(row.vals("id"),status,reason)==true){target=null;revision++}else error=api?.lastError?:"لم يؤكد الخادم القرار"}finally{busy=false}}}){Text("حفظ")}},dismissButton={TextButton(enabled=!busy,onClick={target=null}){Text("إلغاء")}})}
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("بلاغات العوالم")
        OutlinedButton(onClick={revision++},enabled=!loading&&!busy){Text("تحديث")}
        if(loading||busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(rows?.isEmpty()==true)item{Text("لا توجد بلاغات")}
            items(rows.orEmpty(),key={it.vals("id")}){row->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(row.vals("world_name"),style=MaterialTheme.typography.titleMedium);Text(row.vals("status")+" • "+row.vals("reporter_name"));Text(row.vals("reason"));Text(row.vals("preview"));Text(row.vals("note"));OutlinedButton(enabled=!busy,onClick={target=row;reason="";status="REVIEWED"}){Text("اتخاذ قرار")}}}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(enabled=page>0&&!loading,onClick={page--}){Text("السابق")};Text("صفحة "+(page+1));OutlinedButton(enabled=rows?.size==50&&!loading,onClick={page++}){Text("التالي")}}
    }
}
