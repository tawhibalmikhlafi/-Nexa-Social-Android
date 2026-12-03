package com.nexa.social.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A single section owns its request and discards stale responses; no private state is persisted. */
internal data class OwnerLoadState<T>(val data:T?=null,val loading:Boolean=true,val error:String?=null)
internal open class OwnerReadViewModel<T>:ViewModel(){
    private val mutable=MutableStateFlow(OwnerLoadState<T>())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    private var generation=0
    protected fun request(load:suspend ()->Pair<T?,String?>){
        val current=++generation
        job?.cancel()
        mutable.value=OwnerLoadState()
        job=viewModelScope.launch{
            try {
                val (data,error)=load()
                if(current==generation)mutable.value=OwnerLoadState(data,false,error)
            }catch(e:CancellationException){throw e}catch(_:Exception){
                if(current==generation)mutable.value=OwnerLoadState(null,false,"تعذر تحميل البيانات")
            }
        }
    }
    fun clear(){generation++;job?.cancel();mutable.value=OwnerLoadState()}
}
internal data class CommunitySnapshot(val rows:List<JsonObject>?,val holds:Set<String>?)
internal class OwnerCommunityViewModel:OwnerReadViewModel<CommunitySnapshot>(){
    fun load(api:SupabaseOwnerAdminDataSource?,kind:String,search:String,page:Int)=request{
        val rows=api?.communityDirectory(kind,search,page.coerceAtLeast(0)*50)
        val error=if(rows==null)api?.lastError?:"تعذر تحميل الدليل" else null
        val holds=api?.ownerOperation("holds").asRows()?.filter{it.get("kind")?.asString==kind}?.mapNotNull{it.get("entity_id")?.asString}?.toSet()
        CommunitySnapshot(rows,holds) to (error?:if(holds==null)"تعذر قراءة حالات التجميد؛ لن تتاح إجراءات التجميد" else null)
    }
}
internal data class OperationsSnapshot(val rows:List<JsonObject>?=null,val health:JsonObject?=null,val cleanup:JsonObject?=null,val crashes:List<JsonObject>?=null)
internal class OwnerOperationsViewModel:OwnerReadViewModel<OperationsSnapshot>(){
    fun load(api:SupabaseOwnerAdminDataSource?,op:String)=request{
        val result=api?.ownerOperation(op)
        val error=if(result==null)api?.lastError?:"تعذر الاتصال" else null
        if(op=="health") {
            val health=runCatching{result?.asJsonObject}.getOrNull()
            OperationsSnapshot(health=health,cleanup=api?.cleanupStats(),crashes=api?.crashSummary()) to error
        }else OperationsSnapshot(rows=result.asRows()) to error
    }
}
internal class OwnerHelpdeskViewModel:OwnerReadViewModel<List<JsonObject>>(){
    fun load(api:SupabaseOwnerAdminDataSource?,owner:Boolean,op:String,args:JsonObject)=request{
        val result=if(owner)api?.ownerOperation(op,args) else api?.helpdeskOperation(op,args)
        val rows=result.asRows()
        rows to if(rows==null)api?.lastError?:"تعذر تحميل البيانات" else null
    }
}
internal class OwnerHistoryViewModel:OwnerReadViewModel<List<JsonObject>>(){
    fun load(api:SupabaseOwnerAdminDataSource?)=request{
        val rows=api?.ownerOperation("history").asRows()
        rows to if(rows==null)api?.lastError?:"تعذر تحميل التاريخ" else null
    }
}
