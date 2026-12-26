package com.nexa.social.feature.admin

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.nexa.social.data.remote.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class OwnerDashboardViewModel:ViewModel(){
    val allowed=mutableStateOf<Boolean?>(null)
    val ownerUserId=mutableStateOf<String?>(null)
    val loading=mutableStateOf(false)
    val loadError=mutableStateOf<String?>(null)
    val stats=mutableStateOf<JsonObject?>(null)
    val users=mutableStateOf<List<OwnerUserRow>>(emptyList())
    val reports=mutableStateOf<List<OwnerReportRow>>(emptyList())
    val ads=mutableStateOf<List<OwnerAdRow>>(emptyList())
    val auditRows=mutableStateOf<List<JsonObject>>(emptyList())
    val settings=mutableStateOf<JsonObject?>(null)
    val offlineSnapshot=mutableStateOf<OwnerMetricsSnapshot?>(null)
    val statsCapturedAt=mutableStateOf<Long?>(null)
    private var job:Job?=null
    private var generation=0
    fun clearData(){
        stats.value=null;statsCapturedAt.value=null;users.value=emptyList();reports.value=emptyList();settings.value=null;ads.value=emptyList();auditRows.value=emptyList()
        ownerUserId.value=null
    }
    fun refresh(source:SupabaseOwnerAdminDataSource?,cache:OwnerMetricsCache,section:Int,search:String,offset:Int,reportFilter:String,onDenied:()->Unit){
        val current=++generation;job?.cancel();loading.value=true;loadError.value=null;offlineSnapshot.value=null
        job=viewModelScope.launch {
            try {
                if(source==null){allowed.value=null;clearData();loadError.value="اتصال Supabase غير مضبوط";onDenied();return@launch}
                val access=source.ownerAccess()
                if(current!=generation)return@launch
                allowed.value=access
                if(access!=true){
                    clearData();onDenied()
                    if(access==null){loadError.value=source.lastError?:"تعذر التحقق من صلاحية المالك";offlineSnapshot.value=source.currentUserId()?.let{cache.read(it)}}
                    else cache.clear()
                    return@launch
                }
                val uid=source.currentUserId()
                if(ownerUserId.value!=uid)clearData()
                ownerUserId.value=uid
                when(section){
                    -1,8,13->{val result=source.dashboardStats();if(current==generation){stats.value=result;if(result!=null){statsCapturedAt.value=System.currentTimeMillis();if(!uid.isNullOrBlank())cache.save(uid,result)}}}
                    0->{val result=source.listUsers(search,offset);if(current==generation)users.value=result}
                    1->{val result=source.listReports(reportFilter);if(current==generation)reports.value=result}
                    4->{val result=source.getSettings();if(current==generation)settings.value=result}
                    7->{val result=source.listAds();if(current==generation)ads.value=result}
                    9->{val result=source.listAudit();if(current==generation)auditRows.value=result}
                }
                if(current==generation)loadError.value=source.lastError
            }catch(e:CancellationException){throw e}catch(_:Exception){
                if(current==generation){allowed.value=null;clearData();onDenied();loadError.value="تعذر تحميل القسم؛ حاول مرة أخرى"}
            }finally{if(current==generation)loading.value=false}
        }
    }
    fun clear(){generation++;job?.cancel();clearData();allowed.value=null;loading.value=false;offlineSnapshot.value=null;loadError.value=null}
}
