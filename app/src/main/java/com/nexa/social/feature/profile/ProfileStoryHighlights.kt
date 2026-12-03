package com.nexa.social.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.gson.JsonObject
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.data.media.MediaBucket
import kotlinx.coroutines.launch

@Composable
internal fun ProfileStoryHighlights(profileId:String,owner:Boolean,activeStory:()->Unit){
    val container=rememberAppContainer()
    val source=container.ownerAdminDataSource
    val scope=rememberCoroutineScope()
    var highlights by remember(profileId){mutableStateOf<List<JsonObject>?>(null)}
    var archive by remember(profileId){mutableStateOf<List<JsonObject>?>(null)}
    var showArchive by remember(profileId){mutableStateOf(false)}
    var selected by remember(profileId){mutableStateOf<JsonObject?>(null)}
    var album by remember(profileId){mutableStateOf<String?>(null)}
    var albumRename by remember(profileId){mutableStateOf(false)}
    var albumTitle by remember(profileId){mutableStateOf("")}
    val albums=highlights.orEmpty().groupBy{it.profileValue("title").orEmpty().ifBlank{"قصص مميزة"}}
    var edit by remember(profileId){mutableStateOf<JsonObject?>(null)}
    var title by remember(profileId){mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var reload by remember{mutableIntStateOf(0)}
    LaunchedEffect(profileId,source,reload){highlights=source?.profileStories(profileId,false)}
    LaunchedEffect(showArchive,profileId,reload,owner){if(showArchive&&owner)archive=source?.profileStories(profileId,true)}
    if(owner||!highlights.isNullOrEmpty()){
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("القصص المميزة",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                if(owner)TextButton(onClick={showArchive=true}){Text("أرشيف القصص")}
            }
            if(owner&&highlights==null)Text("تعذر تحميل القصص المميزة",color=MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                if(owner)item{Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable(onClick=activeStory)){Box(Modifier.size(60.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),contentAlignment=Alignment.Center){Text("+",style=MaterialTheme.typography.headlineMedium)};Text("قصة جديدة",style=MaterialTheme.typography.labelSmall)}}
                items(albums.entries.toList(),key={it.key}){entry->
                    Column(Modifier.width(85.dp).clickable{album=entry.key},horizontalAlignment=Alignment.CenterHorizontally){
                        StoryThumb(entry.value.first(),Modifier.size(60.dp).clip(CircleShape))
                        Text(entry.key,maxLines=1,style=MaterialTheme.typography.labelSmall)
                        Text(entry.value.size.toString()+" قصة",style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    album?.let{name->
        AlertDialog(onDismissRequest={album=null},title={Text(name)},text={
            Column{
                if(owner)TextButton(onClick={albumTitle=name;albumRename=true}){Text("إعادة تسمية الألبوم")}
                LazyColumn(Modifier.heightIn(max=350.dp)){
                    items(albums[name].orEmpty(),key={it.profileValue("id").orEmpty()}){row->
                        Row(Modifier.fillMaxWidth().clickable{selected=row;album=null}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                            StoryThumb(row,Modifier.size(64.dp).clip(CircleShape))
                            Column(Modifier.weight(1f).padding(8.dp)){Text(row.profileValue("text").orEmpty().ifBlank{"قصة مصورة"},maxLines=2);Text(row.profileValue("created_at").orEmpty().take(10),style=MaterialTheme.typography.labelSmall)}
                            if(owner)TextButton(onClick={edit=row;title=name;album=null}){Text("نقل / إزالة")}
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick={album=null}){Text("إغلاق")}})
    }
    if(albumRename&&owner)AlertDialog(onDismissRequest={if(!busy)albumRename=false},title={Text("اسم الألبوم")},text={Column{OutlinedTextField(albumTitle,{albumTitle=it.take(40)},singleLine=true);if(status.isNotBlank())Text(status)}},confirmButton={TextButton(enabled=!busy&&albumTitle.isNotBlank(),onClick={scope.launch{busy=true;try{if(source?.renameProfileAlbum(album.orEmpty(),albumTitle.trim())==true){album=albumTitle.trim();albumRename=false;reload++;status=""}else status="تعذرت إعادة التسمية"}finally{busy=false}}}){Text("حفظ")}},dismissButton={TextButton(enabled=!busy,onClick={albumRename=false}){Text("إلغاء")}})
    if(showArchive&&owner)AlertDialog(onDismissRequest={showArchive=false},title={Text("أرشيف القصص")},text={
        Column{
            if(archive==null)Text("جارٍ التحميل أو تعذر الاتصال")
            if(archive?.isEmpty()==true)Text("لا توجد قصص محفوظة")
            LazyColumn(Modifier.heightIn(max=360.dp)){
                items(archive.orEmpty(),key={it.profileValue("id").orEmpty()}){row->
                    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                        StoryThumb(row,Modifier.size(48.dp).clip(CircleShape))
                        Column(Modifier.weight(1f).padding(horizontal=8.dp)){
                            Text(row.profileValue("title")?:row.profileValue("text")?.take(40)?.ifBlank{"قصة مصورة"}?:"قصة مصورة",maxLines=1)
                            Text(row.profileValue("created_at").orEmpty().take(10),style=MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick={edit=row;title=row.profileValue("title").orEmpty();showArchive=false}){Text("تمييز")}
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick={showArchive=false}){Text("إغلاق")}})
    selected?.let{row->AlertDialog(onDismissRequest={selected=null},title={Text(row.profileValue("title")?:"قصة مميزة")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            StoryThumb(row,Modifier.fillMaxWidth().aspectRatio(.7f),ContentScale.Fit)
            row.profileValue("text")?.takeIf{it.isNotBlank()}?.let{Text(it)}
        }
    },confirmButton={TextButton(onClick={selected=null}){Text("إغلاق")}},dismissButton={if(owner)TextButton(onClick={edit=row;title=row.profileValue("title").orEmpty();selected=null}){Text("إدارة")}})}
    edit?.let{row->AlertDialog(onDismissRequest={if(!busy)edit=null},title={Text("قصة مميزة")},text={Column{OutlinedTextField(title,{title=it.take(40)},label={Text("اسم ألبوم جديد أو موجود")},singleLine=true);albums.keys.forEach{existing->TextButton(onClick={title=existing}){Text(existing)}};if(status.isNotBlank())Text(status,color=MaterialTheme.colorScheme.error)}},confirmButton={TextButton(enabled=!busy&&title.isNotBlank(),onClick={scope.launch{busy=true;try{if(source?.profileHighlight(row.profileValue("id").orEmpty(),title.trim())==true){reload++;edit=null;status=""}else status="تعذر الحفظ"}finally{busy=false}}}){Text("حفظ")}},dismissButton={Row{if(row.profileValue("title")!=null)TextButton(enabled=!busy,onClick={scope.launch{busy=true;try{if(source?.profileHighlight(row.profileValue("id").orEmpty(),null)==true){reload++;edit=null;status=""}else status="تعذر الإزالة"}finally{busy=false}}}){Text("إزالة التمييز")};TextButton(enabled=!busy,onClick={edit=null;status=""}){Text("إلغاء")}}})}
}

@Composable private fun StoryThumb(row:JsonObject,modifier:Modifier,scale:ContentScale=ContentScale.Crop){
    val storage=rememberAppContainer().mediaStorage
    val path=row.profileValue("media_path")
    var url by remember(path){mutableStateOf<String?>(null)}
    LaunchedEffect(path,storage){
        if(!path.isNullOrBlank()&&storage!=null){
            val decoded=runCatching{java.net.URLDecoder.decode(path.replace("+","%2B"),"UTF-8")}.getOrDefault(path)
            val result=storage.signedUrl(MediaBucket.STORIES,decoded)
            if(result is Resource.Success)url=result.data
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
        if(url!=null)AsyncImage(url,"قصة",Modifier.fillMaxSize(),contentScale=scale)
        else Text(row.profileValue("text")?.take(100)?.ifBlank{"قصة"}?:"قصة",modifier=Modifier.padding(5.dp),maxLines=3)
    }
}
