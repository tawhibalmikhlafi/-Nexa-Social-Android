package com.nexa.social.feature.messages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.domain.model.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable internal fun NewDirectChatDialog(accountId:String?,onDismiss:()->Unit,onOpen:(String)->Unit){
    val container=rememberAppContainer()
    val scope=rememberCoroutineScope()
    var query by remember(accountId){mutableStateOf("")}
    var users by remember(accountId){mutableStateOf<List<User>>(emptyList())}
    var loading by remember{mutableStateOf(false)}
    var creating by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    LaunchedEffect(query,accountId){
        users=emptyList();error=""
        if(accountId==null||query.trim().length<2){loading=false;return@LaunchedEffect}
        loading=true
        try{delay(300);users=container.userRepository.searchUsers(query.trim()).filter{it.id!=accountId}.distinctBy{it.id}}
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(_:Exception){error="تعذر البحث"}
        finally{loading=false}
    }
    AlertDialog(onDismissRequest={if(!creating)onDismiss()},title={Text("محادثة جديدة")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it.take(80)},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("الاسم أو اسم المستخدم")},enabled=!creating&&accountId!=null)
            if(accountId==null)Text("سجل الدخول أولاً")
            else if(query.trim().length<2)Text("اكتب حرفين على الأقل للبحث")
            if(loading||creating)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(!loading&&query.trim().length>=2&&users.isEmpty()&&error.isBlank())Text("لا توجد نتائج")
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            LazyColumn(Modifier.heightIn(max=320.dp)){
                items(users,key={it.id}){user->
                    Row(Modifier.fillMaxWidth().clickable(enabled=!creating){creating=true;error="";scope.launch{
                        try{val chat=container.messageRepository.startConversation(user.id);if(chat!=null)onOpen(chat.id)else error="تعذر إنشاء المحادثة. تحقق من الخصوصية والاتصال."}
                        catch(e:kotlinx.coroutines.CancellationException){throw e}
                        catch(_:Exception){error="تعذر إنشاء المحادثة"}
                        finally{creating=false}
                    }}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){Text(user.displayName);Text("@"+user.username,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                        Text("مراسلة",color=MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    },confirmButton={TextButton(enabled=!creating,onClick=onDismiss){Text("إغلاق")}})
}
