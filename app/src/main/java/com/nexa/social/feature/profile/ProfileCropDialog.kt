package com.nexa.social.feature.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

private fun decodeProfileImage(context:Context,uri:Uri):Bitmap? {
    if(Build.VERSION.SDK_INT>=28){
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)){decoder,info,_->
            val factor=min(1f,2400f/maxOf(info.size.width,info.size.height))
            decoder.setTargetSize((info.size.width*factor).roundToInt().coerceAtLeast(1),(info.size.height*factor).roundToInt().coerceAtLeast(1))
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val resolver=context.contentResolver
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    resolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,bounds)}
    var sample=1
    while(maxOf(bounds.outWidth,bounds.outHeight)/sample>2400)sample*=2
    val raw=resolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}?:return null
    val orientation=runCatching{resolver.openInputStream(uri)?.use{android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1)}}.getOrNull()?:1
    val matrix=Matrix()
    when(orientation){2->matrix.setScale(-1f,1f);3->matrix.setRotate(180f);4->matrix.setScale(1f,-1f);5->{matrix.setRotate(90f);matrix.postScale(-1f,1f)};6->matrix.setRotate(90f);7->{matrix.setRotate(270f);matrix.postScale(-1f,1f)};8->matrix.setRotate(270f)}
    if(matrix.isIdentity)return raw
    val rotated=Bitmap.createBitmap(raw,0,0,raw.width,raw.height,matrix,true)
    if(rotated!==raw)raw.recycle()
    return rotated
}

private fun cropped(source:Bitmap,aspect:Float,zoom:Float,x:Float,y:Float):Bitmap{
    val baseWidth=min(source.width.toFloat(),source.height*aspect)
    val w=(baseWidth/zoom).roundToInt().coerceIn(1,source.width)
    val h=(w/aspect).roundToInt().coerceIn(1,source.height)
    return Bitmap.createBitmap(source,((source.width-w)*x).roundToInt().coerceIn(0,source.width-w),((source.height-h)*y).roundToInt().coerceIn(0,source.height-h),w,h)
}

@Composable internal fun ProfileCropDialog(uri:String,cover:Boolean,onDismiss:()->Unit,onSave:(String)->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val aspect=if(cover)2.2f else 1f
    var source by remember(uri){mutableStateOf<Bitmap?>(null)}
    var zoom by remember(uri){mutableStateOf(1f)}
    var x by remember(uri){mutableStateOf(.5f)}
    var y by remember(uri){mutableStateOf(.5f)}
    var busy by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    LaunchedEffect(uri){source=withContext(Dispatchers.IO){runCatching{decodeProfileImage(context,Uri.parse(uri))}.getOrNull()};failed=source==null}
    val preview=remember(source,zoom,x,y){source?.let{runCatching{cropped(it,aspect,zoom,x,y)}.getOrNull()}}
    AlertDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(cover)"اقتصاص الغلاف" else "اقتصاص الصورة الشخصية")},text={
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            preview?.let{Image(it.asImageBitmap(), "معاينة الاقتصاص",Modifier.fillMaxWidth().aspectRatio(aspect),contentScale=ContentScale.FillBounds)}
            if(source==null&&!failed)CircularProgressIndicator()
            if(failed)Text("تعذر قراءة الصورة أو حفظها",color=MaterialTheme.colorScheme.error)
            Text("التكبير");Slider(zoom,{zoom=it},valueRange=1f..3f,enabled=!busy&&source!=null)
            Text("الموضع الأفقي");Slider(x,{x=it},enabled=!busy&&source!=null)
            Text("الموضع العمودي");Slider(y,{y=it},enabled=!busy&&source!=null)
        }
    },confirmButton={TextButton(enabled=!busy&&source!=null,onClick={
        val bitmap=source?:return@TextButton
        busy=true
        scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{
                val crop=cropped(bitmap,aspect,zoom,x,y)
                val maxWidth=if(cover)1600 else 900
                val out=if(crop.width>maxWidth)Bitmap.createScaledBitmap(crop,maxWidth,(maxWidth/aspect).roundToInt(),true)else crop
                val dir=File(context.cacheDir,"profile_crops").apply{mkdirs()}
                val file=File.createTempFile("crop_",".jpg",dir)
                file.outputStream().use{check(out.compress(Bitmap.CompressFormat.JPEG,92,it))}
                Uri.fromFile(file).toString()
            }.getOrNull()}
            busy=false
            if(result!=null)onSave(result)else failed=true
        }
    }){Text(if(busy)"جارٍ الحفظ…" else "اعتماد الصورة")}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("إلغاء")}})
}
