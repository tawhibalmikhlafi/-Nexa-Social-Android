package com.nexa.social.feature.admin

import android.net.Uri
import android.util.Base64
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

internal const val SUPPORT_FILE_MAX = 1048576
internal fun supportMime(bytes: ByteArray): String? = when {
    bytes.size >= 8 && bytes.take(8).map { it.toInt() and 255 } == listOf(137,80,78,71,13,10,26,10) -> "image/png"
    bytes.size >= 3 && bytes.take(3).map { it.toInt() and 255 } == listOf(255,216,255) -> "image/jpeg"
    bytes.size >= 5 && bytes.copyOfRange(0,5).contentEquals("%PDF-".toByteArray()) -> "application/pdf"
    else -> null
}
private fun JsonObject.value(k: String) = runCatching { get(k)?.asString.orEmpty() }.getOrDefault("")
internal data class AttachmentState(val rows:List<JsonObject> = emptyList(),val busy:Boolean=false,val error:String="",val loaded:Boolean=false)
internal class SupportAttachmentViewModel:ViewModel(){
    private val mutable=MutableStateFlow(AttachmentState())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    fun load(api:SupabaseOwnerAdminDataSource?,ticket:String){
        if(job?.isActive==true)return
        job=viewModelScope.launch{
            mutable.value=mutable.value.copy(busy=true,error="")
            try{
                val rows=api?.ticketFiles("list",ticket).asRows()
                mutable.value=AttachmentState(rows.orEmpty(),error=if(rows==null)api?.lastError?:"تعذر تحميل المرفقات" else "",loaded=rows!=null)
            }catch(e:CancellationException){throw e}catch(_:Exception){mutable.value=AttachmentState(error="تعذر تحميل المرفقات")}
        }
    }
    fun add(api:SupabaseOwnerAdminDataSource?,ticket:String,resolver:android.content.ContentResolver,uri:Uri){
        if(job?.isActive==true)return
        job=viewModelScope.launch{
            mutable.value=mutable.value.copy(busy=true,error="")
            try{
                val pair=withContext(Dispatchers.IO){
                    val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"attachment"
                    val bytes=resolver.openInputStream(uri)?.use{input->
                        val out=ByteArrayOutputStream();val buf=ByteArray(8192)
                        while(true){val n=input.read(buf);if(n<0)break;if(out.size()+n>SUPPORT_FILE_MAX)throw IllegalArgumentException("size");out.write(buf,0,n)}
                        out.toByteArray()
                    }?:throw IllegalArgumentException("file")
                    name to bytes
                }
                val mime=supportMime(pair.second)?:throw IllegalArgumentException("type")
                val encoded=withContext(Dispatchers.Default){Base64.encodeToString(pair.second,Base64.NO_WRAP)}
                val result=api?.ticketFiles("add",ticket,name=pair.first,mime=mime,data=encoded)
                if(result==null||result.isJsonNull){mutable.value=mutable.value.copy(busy=false,error=api?.lastError?:"تعذر الرفع");return@launch}
                val rows=api?.ticketFiles("list",ticket).asRows()
                mutable.value=AttachmentState(rows.orEmpty(),error=if(rows==null)"تم الرفع؛ أعد التحديث لعرض المرفق" else "",loaded=rows!=null)
            }catch(e:CancellationException){throw e}catch(_:Exception){mutable.value=mutable.value.copy(busy=false,error="اختر صورة JPG أو PNG أو PDF لا تتجاوز 1 ميجابايت")}
        }
    }
    fun save(api:SupabaseOwnerAdminDataSource?,ticket:String,id:String,resolver:android.content.ContentResolver,uri:Uri){
        if(job?.isActive==true)return
        job=viewModelScope.launch{
            mutable.value=mutable.value.copy(busy=true,error="")
            try{
                val response=api?.ticketFiles("get",ticket,file=id)?.asJsonObject?:throw IllegalStateException()
                withContext(Dispatchers.IO){
                    val bytes=Base64.decode(response.value("data"),Base64.DEFAULT)
                    require(bytes.size in 1..SUPPORT_FILE_MAX && supportMime(bytes)==response.value("mime"))
                    resolver.openOutputStream(uri,"w")?.use{it.write(bytes)}?:throw IllegalStateException()
                }
                mutable.value=mutable.value.copy(busy=false,error="تم حفظ المرفق")
            }catch(e:CancellationException){throw e}catch(_:Exception){mutable.value=mutable.value.copy(busy=false,error="تعذر حفظ المرفق")}
        }
    }
    fun remove(api:SupabaseOwnerAdminDataSource?,ticket:String,id:String){
        if(job?.isActive==true)return
        job=viewModelScope.launch{
            mutable.value=mutable.value.copy(busy=true,error="")
            try{
                if(api?.ticketFiles("remove",ticket,file=id).isTrue()){
                    val rows=api?.ticketFiles("list",ticket).asRows()
                    mutable.value=AttachmentState(rows.orEmpty(),error=if(rows==null)"تم الحذف؛ أعد التحديث" else "",loaded=rows!=null)
                }else mutable.value=mutable.value.copy(busy=false,error=api?.lastError?:"تعذر حذف المرفق")
            }catch(e:CancellationException){throw e}catch(_:Exception){mutable.value=mutable.value.copy(busy=false,error="تعذر حذف المرفق")}
        }
    }
    fun clear(){job?.cancel();mutable.value=AttachmentState()}
}
@Composable internal fun SupportAttachmentPanel(api:SupabaseOwnerAdminDataSource?,ticket:String,enabled:Boolean=true,vm:SupportAttachmentViewModel=viewModel(key="support_files_"+ticket)){
    val context=LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    var fileId by remember{mutableStateOf("")}
    var removeId by remember{mutableStateOf<String?>(null)}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)vm.add(api,ticket,context.contentResolver,uri)}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null&&fileId.isNotBlank())vm.save(api,ticket,fileId,context.contentResolver,uri)}
    LaunchedEffect(ticket,api){vm.load(api,ticket)}
    DisposableEffect(vm){onDispose{vm.clear()}}
    removeId?.let { id -> AlertDialog(onDismissRequest={removeId=null},title={Text("حذف المرفق؟")},text={Text("سيُحذف الملف من التذكرة، ولا يمكن التراجع.")},confirmButton={TextButton(onClick={removeId=null;vm.remove(api,ticket,id)}){Text("حذف")}},dismissButton={TextButton(onClick={removeId=null}){Text("إلغاء")}}) }
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("المرفقات الخاصة بالتذكرة",style=MaterialTheme.typography.titleMedium)
        Text("JPG / PNG / PDF • حتى 1 ميجابايت للملف، 10 ملفات لكل تذكرة",style=MaterialTheme.typography.bodySmall)
        if(state.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(state.error.isNotBlank())Text(state.error)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedButton(enabled=enabled&&!state.busy&&state.loaded&&state.rows.size<10,onClick={pick.launch(arrayOf("image/jpeg","image/png","application/pdf"))}){Text("إرفاق ملف")}
            TextButton(enabled=!state.busy,onClick={vm.load(api,ticket)}){Text("تحديث")}
        }
        state.rows.forEach{row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Column(Modifier.weight(1f)){Text(row.value("filename"));Text(row.value("size")+" بايت",style=MaterialTheme.typography.labelSmall)}
                TextButton(enabled=!state.busy,onClick={fileId=row.value("id");save.launch(row.value("filename").ifBlank{"attachment"})}){Text("حفظ")}
                if(row.value("can_remove")=="true")TextButton(enabled=enabled&&!state.busy,onClick={removeId=row.value("id")}){Text("حذف")}
            }
        }
    }}
}
